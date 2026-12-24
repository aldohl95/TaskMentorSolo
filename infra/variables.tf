variable "domain" {
  type    = string
  default = "taskmentorhub.com"
}

variable "alert_email" {
  type        = string
  description = "Who is emailed about problems, new frontend errors included."
}

variable "server_cpu" {
  type        = number
  default     = 1024
  description = "1024 is one CPU. After launch week: 512, with server_memory 1024."
}

variable "server_memory" {
  type        = number
  default     = 2048
  description = "In MB."
}

variable "passwords_version" {
  type        = number
  default     = 1
  description = "Raise it to make a new database password and login key. Everyone is logged out."
}

variable "github_repository" {
  type    = string
  default = "aldohl95/TaskMentorSolo"
}
