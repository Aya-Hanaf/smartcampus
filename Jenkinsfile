pipeline {
    agent any

    tools {
        maven 'maven-3.9'
    }

    options {
        timeout(time: 60, unit: 'MINUTES')                  // le premier scan OWASP télécharge sa base (long)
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

        // SC-29 : dépendances Maven vulnérables ; échec si une faille a un score CVSS >= 9 (voir pom.xml)
        stage('Dépendances (OWASP Dependency-Check)') {
            steps {
                withCredentials([string(credentialsId: 'nvd-api-key', variable: 'NVD_API_KEY')]) {
                    sh 'mvn -B org.owasp:dependency-check-maven:check -DnvdApiKey=$NVD_API_KEY'
                }
            }
            post {
                always {
                    archiveArtifacts artifacts: 'target/dependency-check-report.html', allowEmptyArchive: true
                }
            }
        }

        stage('Image Docker') {
            steps {
                sh 'docker build -t $IMAGE .'
            }
        }

        // SC-29 : scan de l'image ; échec s'il reste une vulnérabilité CRITICAL corrigeable
        stage('Scan image (Trivy)') {
            steps {
                sh 'trivy image --no-progress --severity HIGH,CRITICAL --format table -o trivy-report.txt $IMAGE'
                sh 'trivy image --no-progress --severity CRITICAL --ignore-unfixed --exit-code 1 $IMAGE'
            }
            post {
                always {
                    archiveArtifacts artifacts: 'trivy-report.txt', allowEmptyArchive: true
                }
            }
        }

        stage('Deploy') {
            steps {
                sh '''
                    pkill -f smartcampus-0.0.1-SNAPSHOT.jar || true
                    sleep 2
                    JENKINS_NODE_COOKIE=dontKillMe BUILD_ID=dontKillMe \
                      nohup java -jar "$WORKSPACE/target/smartcampus-0.0.1-SNAPSHOT.jar" \
                      > /var/lib/jenkins/smartcampus.log 2>&1 &
                    for i in $(seq 1 30); do
                      if curl -s http://localhost:8090/api/health | grep -q UP; then
                        echo "SmartCampus est UP sur le port 8090"; exit 0
                      fi
                      sleep 2
                    done
                    echo "ECHEC"; tail -50 /var/lib/jenkins/smartcampus.log; exit 1
                '''
            }
        }
    }

    post {
        success {
            archiveArtifacts artifacts: 'target/*.jar, frontend/dist/**', fingerprint: true
        }
    }
}
