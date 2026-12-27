# Déploiement de SmartCampus par Terraform, lancé par le pipeline Jenkins (étape « Déploiement (Terraform) »).
terraform {
  required_version = ">= 1.5"

  required_providers {
    docker = {
      source  = "kreuzwerker/docker"
      version = "~> 3.6"
    }
  }
}

# Docker de la VM Jenkins (socket Unix)
provider "docker" {
  host = "unix:///var/run/docker.sock"
}
