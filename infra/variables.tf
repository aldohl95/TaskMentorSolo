variable "domain" {
  type    = string
  default = "taskmentorhub.com"
}

variable "alert_email" {
  type        = string
  description = "Who is emailed about problems, new frontend errors included."
}

variable "support_email" {
  type        = string
  description = "Where people write for help, or to ask to join with an address from outside the college. The app shows it."
}

variable "college_email_domains" {
  type        = list(string)
  default     = ["mysvc.skagit.edu", "skagit.edu"]
  description = "Who can sign up: the part of the email after the @. Admins can allow other addresses in the app."

  validation {
    condition     = length(var.college_email_domains) > 0 && !contains(var.college_email_domains, "*")
    error_message = "List the college's domains. An asterisk would let anyone join."
  }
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
