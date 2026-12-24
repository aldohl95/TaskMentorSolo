ephemeral "random_password" "database" {
  length  = 40
  special = false
}

ephemeral "random_password" "login_key" {
  length  = 64
  special = false
}

resource "aws_ssm_parameter" "database_password" {
  name             = "/${local.app}/database-password"
  type             = "SecureString"
  value_wo         = ephemeral.random_password.database.result
  value_wo_version = var.passwords_version
}

resource "aws_ssm_parameter" "login_key" {
  name             = "/${local.app}/login-key"
  type             = "SecureString"
  value_wo         = ephemeral.random_password.login_key.result
  value_wo_version = var.passwords_version
}

resource "aws_db_subnet_group" "app" {
  name       = local.app
  subnet_ids = [for subnet in aws_subnet.private : subnet.id]
}

resource "aws_db_instance" "app" {
  identifier            = local.app
  engine                = "postgres"
  engine_version        = "16"
  instance_class        = "db.t4g.micro"
  allocated_storage     = 20
  max_allocated_storage = 50
  storage_type          = "gp3"
  storage_encrypted     = true

  db_name             = local.app
  username            = local.app
  password_wo         = ephemeral.random_password.database.result
  password_wo_version = var.passwords_version

  db_subnet_group_name   = aws_db_subnet_group.app.name
  vpc_security_group_ids = [aws_security_group.database.id]
  publicly_accessible    = false

  backup_retention_period   = 7
  backup_window             = "10:00-10:30"
  maintenance_window        = "sun:11:00-sun:12:00"
  copy_tags_to_snapshot     = true
  deletion_protection       = true
  final_snapshot_identifier = "${local.app}-final"

  lifecycle {
    prevent_destroy = true
  }
}
