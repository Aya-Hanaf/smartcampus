pipeline {
    agent any

    tools {
        maven 'maven-3.9'
    }

    options {
        timeout(time: 60, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '15'))
    }

    environment {
        IMAGE = "smartcampus:${env.BUILD_NUMBER}"           // une image par build, traçable
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Build') {
            steps {
                sh 'mvn -B clean package -DskipTests'
            }
        }

        stage('Test') {
            steps {
                sh 'mvn -B test'
            }
            post {
                always {
                    junit 'target/surefire-reports/*.xml'
                }
            }
        }

        // SC-67 : le frontend React est installé, vérifié et compilé à chaque build
        stage('Frontend') {
            steps {
                dir('frontend') {
                    sh 'npm ci'
                    sh 'npm run lint'
                    sh 'npm run build'
                    sh 'npm audit --omit=dev --audit-level=critical'   // SC-29 : dépendances npm critiques
                }
            }
        }

        // SC-29 : analyse statique du code Java
        stage('Analyse statique (SonarQube)') {
            steps {
                withSonarQubeEnv('sonarqube') {
                    sh 'mvn -B org.sonarsource.scanner.maven:sonar-maven-plugin:5.0.0.4389:sonar'
                }
            }
        }

        stage('Quality Gate') {
            steps {
                timeout(time: 10, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true    // échec si SonarQube refuse le code
                }
            }
        }

        stage('Image Docker') {
            steps {
                sh 'docker build -t $IMAGE .'
            }
        }

        // SC-29 : scan de l'image (système + bibliothèques Java de app.jar) ;
        // échec s'il reste une vulnérabilité CRITICAL corrigeable
        stage('Scan image (Trivy)') {
            steps {
                sh 'trivy image --no-progress --timeout 15m --scanners vuln --severity HIGH,CRITICAL --format table -o trivy-report.txt $IMAGE'
                sh 'trivy image --no-progress --timeout 15m --scanners vuln --severity CRITICAL --ignore-unfixed --exit-code 1 $IMAGE'
            }
            post {
                always {
                    archiveArtifacts artifacts: 'trivy-report.txt', allowEmptyArchive: true
                }
            }
        }

        // Infrastructure as Code : Terraform crée le réseau, la base PostgreSQL et l'API (image de ce build)
        stage('Déploiement (Terraform)') {
            steps {
                withCredentials([
                    string(credentialsId: 'sc-db-password', variable: 'TF_VAR_db_password'),
                    string(credentialsId: 'sc-jwt-secret',  variable: 'TF_VAR_jwt_secret')
                ]) {
                    dir('infra/smartcampus') {
                        sh 'terraform init -input=false'
                        sh 'terraform validate'
                        sh 'terraform plan -input=false -out=tfplan -var "image=$IMAGE"'
                        sh 'terraform apply -input=false -auto-approve tfplan'
                    }
                }
            }
        }

        // Ansible vérifie que l'application déployée fonctionne (conteneurs, santé, métriques, sécurité)
        stage('Vérification (Ansible)') {
            steps {
                sh 'ansible-playbook -i infra/ansible/inventory.ini infra/ansible/smoke-test.yml -e api_url=http://localhost:8092'
            }
        }
    }

    post {
        success {
            archiveArtifacts artifacts: 'target/*.jar, frontend/dist/**', fingerprint: true
        }
    }
}
