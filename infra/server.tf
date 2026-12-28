locals {
  settings = {
    DB_URL                = "jdbc:postgresql://${aws_db_instance.app.address}:5432/${local.app}?sslmode=require"
    DB_USERNAME           = local.app
    ALLOWED_ORIGINS       = local.site
    APP_URL               = local.site
    CAMPUS_TIMEZONE       = "America/Los_Angeles"
    SIGN_UP_EMAIL_DOMAINS = join(",", var.college_email_domains)
    SUPPORT_EMAIL         = var.support_email
    ERROR_REPORTS_EMAIL   = var.alert_email
    MAIL_HOST             = "email-smtp.${local.region}.amazonaws.com"
    MAIL_PORT             = "587"
    MAIL_SMTP_AUTH        = "true"
    MAIL_STARTTLS         = "true"
    MAIL_FROM             = local.mail_from
  }

  secrets = {
    DB_PASSWORD   = "database-password"
    JWT_SECRET    = "login-key"
    MAIL_USERNAME = "email-username"
    MAIL_PASSWORD = "email-password"
  }

  secret_arns = { for name, parameter in local.secrets : name =>
  "arn:aws:ssm:${local.region}:${local.account}:parameter/${local.app}/${parameter}" }
}

resource "aws_ecr_repository" "server" {
  name                 = local.app
  image_tag_mutability = "IMMUTABLE"

  image_scanning_configuration {
    scan_on_push = true
  }
}

resource "aws_ecr_lifecycle_policy" "server" {
  repository = aws_ecr_repository.server.name
  policy = jsonencode({ rules = [{
    rulePriority = 1
    description  = "Keep the last 20 versions"
    selection    = { tagStatus = "any", countType = "imageCountMoreThan", countNumber = 20 }
    action       = { type = "expire" }
  }] })
}

resource "aws_cloudwatch_log_group" "server" {
  name              = "/${local.app}/server"
  retention_in_days = 30
}

resource "aws_iam_role" "start_server" {
  name = "${local.app}-start-server"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sts:AssumeRole"
      Principal = { Service = "ecs-tasks.amazonaws.com" }
    }]
  })
}

resource "aws_iam_role_policy_attachment" "start_server" {
  role       = aws_iam_role.start_server.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AmazonECSTaskExecutionRolePolicy"
}

resource "aws_iam_role_policy" "read_secrets" {
  name = "read-secrets"
  role = aws_iam_role.start_server.id
  policy = jsonencode({
    Version   = "2012-10-17"
    Statement = [{ Effect = "Allow", Action = "ssm:GetParameters", Resource = values(local.secret_arns) }]
  })
}

resource "aws_ecs_cluster" "app" {
  name = local.app
}

# The release script copies the newest version of this and fills in the image, so a change here takes effect at the next release.
resource "aws_ecs_task_definition" "server" {
  family                   = local.app
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = var.server_cpu
  memory                   = var.server_memory
  execution_role_arn       = aws_iam_role.start_server.arn

  runtime_platform {
    cpu_architecture        = "ARM64"
    operating_system_family = "LINUX"
  }

  container_definitions = jsonencode([{
    name         = "server"
    image        = "${aws_ecr_repository.server.repository_url}:set-by-release"
    essential    = true
    portMappings = [{ containerPort = 8080, protocol = "tcp" }]
    environment  = [for name, value in local.settings : { name = name, value = value }]
    secrets      = [for name, arn in local.secret_arns : { name = name, valueFrom = arn }]
    logConfiguration = {
      logDriver = "awslogs"
      options = {
        awslogs-group         = aws_cloudwatch_log_group.server.name
        awslogs-region        = local.region
        awslogs-stream-prefix = "server"
      }
    }
  }])
}

resource "aws_ecs_service" "server" {
  name                              = local.app
  cluster                           = aws_ecs_cluster.app.id
  task_definition                   = aws_ecs_task_definition.server.arn
  desired_count                     = 0
  launch_type                       = "FARGATE"
  health_check_grace_period_seconds = 120

  deployment_circuit_breaker {
    enable   = true
    rollback = true
  }

  network_configuration {
    subnets          = [for subnet in aws_subnet.public : subnet.id]
    security_groups  = [aws_security_group.server.id]
    assign_public_ip = true
  }

  load_balancer {
    target_group_arn = aws_lb_target_group.server.arn
    container_name   = "server"
    container_port   = 8080
  }

  # Set by the release script.
  lifecycle {
    ignore_changes = [
      task_definition, desired_count, deployment_minimum_healthy_percent, deployment_maximum_percent, availability_zone_rebalancing
    ]
  }

  depends_on = [aws_lb_listener.app]
}

resource "aws_lb" "app" {
  name                       = local.app
  internal                   = true
  load_balancer_type         = "application"
  security_groups            = [aws_security_group.load_balancer.id]
  subnets                    = [for subnet in aws_subnet.private : subnet.id]
  drop_invalid_header_fields = true
}

resource "aws_lb_target_group" "server" {
  name                 = local.app
  vpc_id               = aws_vpc.main.id
  target_type          = "ip"
  protocol             = "HTTP"
  port                 = 8080
  deregistration_delay = 30

  health_check {
    path                = "/api/health/liveness"
    interval            = 15
    healthy_threshold   = 2
    unhealthy_threshold = 4
  }
}

resource "aws_lb_listener" "app" {
  load_balancer_arn = aws_lb.app.arn
  protocol          = "HTTPS"
  port              = 443
  ssl_policy        = "ELBSecurityPolicy-TLS13-1-2-2021-06"
  certificate_arn   = aws_acm_certificate_validation.load_balancer.certificate_arn

  default_action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.server.arn
  }
}
