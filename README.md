# SmartCampus

Plateforme de gestion et de réservation des salles du campus — projet fil rouge DevOps, ENSA Khouribga.

**Équipe :** Aya Hanaf · Douaa Ait Bella · Aymen Igri · Mustapha Fahmi
**Suivi du travail :** Jira, projet `SC`

## Lancer le projet

Prérequis : Java 21, Maven 3.9+.

```bash
mvn clean install          # compile, teste et produit target/smartcampus-0.0.1-SNAPSHOT.jar
java -jar target/smartcampus-0.0.1-SNAPSHOT.jar
```

L'API démarre sur le port **8090** :
- `GET http://localhost:8090/api/health` → `{"status":"UP", ...}`
- Console H2 (profil dev) : `http://localhost:8090/h2-console` (JDBC URL : `jdbc:h2:mem:smartcampus`)

Profil production (PostgreSQL) :
```bash
DB_URL=jdbc:postgresql://host:5432/smartcampus DB_USER=... DB_PASSWORD=... \
  java -jar target/smartcampus-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

Pour une base PostgreSQL existante utilisée avec `ddl-auto: validate`, ajouter la colonne de la fiche salle avant le déploiement :

```sql
ALTER TABLE rooms ADD COLUMN IF NOT EXISTS floor INTEGER;
```

Renseigner ensuite les étages connus (`0` pour le rez-de-chaussée).

## Organisation du code

```
src/main/java/ma/ensak/smartcampus/
├── controller/   # endpoints REST (/api/...)
├── service/      # logique métier
├── repository/   # accès base de données (Spring Data JPA)
├── model/        # entités JPA (User, Room, Booking...)
├── dto/          # objets échangés avec le client
└── config/       # configuration (sécurité, CORS...)
```

## Convention Git (traçabilité Jira → code)

Chaque modification est liée à un ticket Jira `SC-<n>`.

| Élément | Format | Exemple |
|---|---|---|
| Branche | `feature/SC-<n>-<description>` | `feature/SC-9-login` |
| Correctif | `fix/SC-<n>-<description>` | `fix/SC-13-message-echecs` |
| Commit | `SC-<n> <message>` | `SC-9 Ajoute la validation des identifiants` |
| Pull Request | `SC-<n> — <titre>` | `SC-9 — Implémenter la connexion utilisateur` |

Règles :
- On ne pousse jamais directement sur `main` : on passe par une Pull Request.
- Chaque Pull Request est relue par au moins un autre membre avant fusion.
- Le build Jenkins doit être vert avant la fusion.

## Répartition par domaine

| Domaine (Epic Jira) | Responsable |
|---|---|
| AUTH (SC-6) + NOTIF (SC-20) | Douaa |
| ROOM (SC-7) + ADMIN (SC-19) | Aymen |
| BOOK (SC-8) + DEVOPS (SC-22) | Aya |
| UI — frontend (SC-21) | Mustapha |

## Déployer sur Kubernetes (Minikube)

Les manifestes sont dans `k8s/` : API (3 répliques, sondes sur `/api/health`), PostgreSQL (volume persistant), ConfigMap et Secret.

```bash
minikube start --driver=docker --cpus=2 --memory=4096
docker build -t smartcampus:1.0 .
docker save smartcampus:1.0 -o /tmp/smartcampus-1.0.tar && minikube image load /tmp/smartcampus-1.0.tar
kubectl apply -f k8s/
kubectl get pods -w                               # attendre 3 Pods smartcampus en 1/1
kubectl port-forward svc/smartcampus 8085:80      # puis : curl localhost:8085/api/health
```

Le fichier `k8s/secret.yaml` ne contient que des valeurs fictives : en environnement réel, le Secret est créé avec
`kubectl create secret generic smartcampus-secret --from-literal=DB_PASSWORD=... --from-literal=APP_JWT_SECRET=...`.

## Supervision (Prometheus + Grafana)

`docker compose up -d --build` lance aussi Prometheus et Grafana (ajouter `GRAFANA_ADMIN_PASSWORD` dans `.env`).

| Outil | Adresse | Rôle |
|---|---|---|
| Métriques de l'API | `http://localhost:8090/actuator/prometheus` | Exposées par Spring Boot Actuator |
| Prometheus | `http://localhost:9090` | Collecte les métriques toutes les 15 s |
| Grafana | `http://localhost:3000` (admin) | Tableau de bord « SmartCampus — API » : requêtes/s, temps de réponse p95, erreurs 5xx, mémoire |

## Pipeline Jenkins

`Checkout → Build → Test → Frontend (npm ci, lint, build, audit) → SonarQube + Quality Gate → Image Docker → Trivy → Déploiement (Terraform) → Vérification (Ansible)`

Le pipeline échoue, et rien n'est déployé, si un test échoue, si le frontend ne compile pas, si SonarQube refuse le code
ou si une vulnérabilité critique est trouvée (dépendances npm, image Docker : système et bibliothèques Java).

OWASP Dependency-Check reste configuré dans le `pom.xml` (`mvn dependency-check:check`) mais n'est pas lancé par
le pipeline : sa première synchronisation avec la base NVD dépasse les ressources de la VM. Trivy couvre les mêmes
bibliothèques Java en analysant l'image.

Préparer la VM Jenkins (une seule fois) :

1. Node.js 22 : `curl -fsSL https://deb.nodesource.com/setup_22.x | sudo -E bash - && sudo apt-get install -y nodejs`
2. Docker pour Jenkins : `sudo usermod -aG docker jenkins && sudo systemctl restart jenkins`
3. Trivy : voir https://trivy.dev (paquet apt `trivy`)
4. SonarQube : `sudo sysctl -w vm.max_map_count=262144` puis
   `docker run -d --name sonarqube --restart unless-stopped -p 9000:9000 sonarqube:lts-community`.
   Dans Jenkins : plugin « SonarQube Scanner », serveur nommé `sonarqube` (URL `http://localhost:9000`, jeton SonarQube en credential).
   Dans SonarQube : webhook vers `http://172.17.0.1:8080/sonarqube-webhook/` (pour le Quality Gate).

## Infrastructure as Code (Terraform + Ansible) dans le pipeline

- `infra/smartcampus/` (Terraform) : crée le réseau `smartcampus-tf`, PostgreSQL avec un volume persistant et l'API
  avec l'image construite par le build (`smartcampus:<numéro du build>`), publiée sur `http://localhost:8092`.
  Les secrets (`sc-db-password`, `sc-jwt-secret`) sont des credentials Jenkins, transmis en `TF_VAR_...`.
- `infra/ansible/smoke-test.yml` : après le déploiement, vérifie les conteneurs, `/api/health` (UP), les métriques
  Prometheus et qu'une route protégée refuse un appel sans jeton (401).
- `infra/ansible/setup-vm.yml` : prépare une VM neuve pour le pipeline (Node.js, Trivy, Terraform, Docker pour Jenkins,
  SonarQube) : `ansible-playbook -i infra/ansible/inventory.ini infra/ansible/setup-vm.yml --ask-become-pass`.
- `infra/terraform/` : exercice du TP6 (module `web`, deux conteneurs nginx), conservé tel quel.
