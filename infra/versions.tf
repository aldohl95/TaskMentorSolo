terraform {
  required_version = ">= 1.11"

  backend "s3" {
    key          = "taskmentor.tfstate"
    region       = "us-west-2"
    encrypt      = true
    use_lockfile = true
  }

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.75"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.9"
    }
  }
}

provider "aws" {
  region = "us-west-2"

  default_tags {
    tags = { app = local.app }
  }
}

data "aws_caller_identity" "current" {}

locals {
  app     = "taskmentor"
  region  = "us-west-2"
  account = data.aws_caller_identity.current.account_id
  site    = "https://${var.domain}"
}
