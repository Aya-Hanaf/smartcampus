variable "image" {
  description = "Image de l'API construite par le pipeline, ex. smartcampus:42"
  type        = string
}

variable "api_port" {
  description = "Port de la VM sur lequel l'API est publiée"
  type        = number
  default     = 8092
}

variable "db_user" {
  type    = string
  default = "smartcampus"
}

# Secrets : jamais dans Git. Jenkins les fournit (credentials) via TF_VAR_db_password et TF_VAR_jwt_secret.
variable "db_password" {
  type      = string
  sensitive = true
}

variable "jwt_secret" {
  type      = string
  sensitive = true
}
