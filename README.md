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
