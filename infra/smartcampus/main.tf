# Infrastructure de SmartCampus : un réseau privé, une base PostgreSQL avec volume persistant, l'API.

resource "docker_network" "smartcampus" {
  name = "smartcampus-tf"
}

resource "docker_volume" "pgdata" {
  name = "smartcampus-tf-pgdata"
}

resource "docker_image" "postgres" {
  name         = "postgres:16-alpine"
  keep_locally = true
}

resource "docker_container" "db" {
  name    = "smartcampus-tf-db"
  image   = docker_image.postgres.image_id
  restart = "unless-stopped"

  env = [
    "POSTGRES_DB=smartcampus",
    "POSTGRES_USER=${var.db_user}",
    "POSTGRES_PASSWORD=${var.db_password}",
  ]

  networks_advanced {
    name    = docker_network.smartcampus.name
    aliases = ["db"]
  }

  volumes {
    volume_name    = docker_volume.pgdata.name
    container_path = "/var/lib/postgresql/data"
  }

  healthcheck {
    test     = ["CMD-SHELL", "pg_isready -U ${var.db_user} -d smartcampus"]
    interval = "5s"
    timeout  = "3s"
    retries  = 10
  }
  # pas de "ports" : la base n'est joignable que par l'API, sur le réseau privé
}

resource "docker_container" "api" {
  name    = "smartcampus-tf-api"
  image   = var.image            # une nouvelle image => Terraform remplace le conteneur
  restart = "unless-stopped"     # redémarre tant que PostgreSQL n'est pas prêt

  env = [
    "SPRING_PROFILES_ACTIVE=prod",
    "DB_URL=jdbc:postgresql://db:5432/smartcampus",
    "DB_USER=${var.db_user}",
    "DB_PASSWORD=${var.db_password}",
    "APP_JWT_SECRET=${var.jwt_secret}",
    "SPRING_JPA_HIBERNATE_DDL_AUTO=update",
    "APP_MAIL_ENABLED=false",
  ]

  networks_advanced {
    name = docker_network.smartcampus.name
  }

  ports {
    internal = 8090
    external = var.api_port
  }

  depends_on = [docker_container.db]
}
