resource "aws_sns_topic" "alerts" {
  name = "${local.app}-alerts"
}

resource "aws_sns_topic_subscription" "alerts" {
  topic_arn = aws_sns_topic.alerts.arn
  protocol  = "email"
  endpoint  = var.alert_email
}

resource "aws_cloudwatch_log_metric_filter" "errors" {
  name           = "${local.app}-errors"
  log_group_name = aws_cloudwatch_log_group.server.name
  pattern        = "\" ERROR \""

  metric_transformation {
    namespace = local.app
    name      = "Errors"
    value     = "1"
  }
}

locals {
  alarms = {
    server-errors = {
      about     = "The server logged an unexpected error, or gave up on an email. See the log group ${aws_cloudwatch_log_group.server.name}."
      namespace = local.app, metric = "Errors", statistic = "Sum", minutes = 5
      above     = 0, below = null, missing = "notBreaching", dimensions = {}
    }
    database-space = {
      about      = "The database has less than 4 GB free."
      namespace  = "AWS/RDS", metric = "FreeStorageSpace", statistic = "Minimum", minutes = 5
      above      = null, below = 4 * 1024 * 1024 * 1024, missing = "notBreaching"
      dimensions = { DBInstanceIdentifier = aws_db_instance.app.identifier }
    }
    email-bounces = {
      about     = "More than 2% of emails bounce. Amazon may pause sending."
      namespace = "AWS/SES", metric = "Reputation.BounceRate", statistic = "Maximum", minutes = 60
      above     = 0.02, below = null, missing = "notBreaching", dimensions = {}
    }
    email-complaints = {
      about     = "More than 0.05% of emails are marked as spam. Amazon may pause sending."
      namespace = "AWS/SES", metric = "Reputation.ComplaintRate", statistic = "Maximum", minutes = 60
      above     = 0.0005, below = null, missing = "notBreaching", dimensions = {}
    }
  }
}

resource "aws_cloudwatch_metric_alarm" "alerts" {
  for_each            = local.alarms
  alarm_name          = "${local.app}-${each.key}"
  alarm_description   = each.value.about
  namespace           = each.value.namespace
  metric_name         = each.value.metric
  statistic           = each.value.statistic
  dimensions          = each.value.dimensions
  period              = each.value.minutes * 60
  evaluation_periods  = 1
  comparison_operator = each.value.above != null ? "GreaterThanThreshold" : "LessThanThreshold"
  threshold           = each.value.above != null ? each.value.above : each.value.below
  treat_missing_data  = each.value.missing
  alarm_actions       = [aws_sns_topic.alerts.arn]
  ok_actions          = [aws_sns_topic.alerts.arn]
}

# With no server at all, AWS sends no number instead of 0, and an ordinary alarm waits. FILL counts the silence as 0.
resource "aws_cloudwatch_metric_alarm" "server_down" {
  alarm_name          = "${local.app}-server-down"
  alarm_description   = "No healthy server for 5 minutes."
  comparison_operator = "LessThanThreshold"
  threshold           = 1
  evaluation_periods  = 5
  treat_missing_data  = "breaching"
  alarm_actions       = [aws_sns_topic.alerts.arn]
  ok_actions          = [aws_sns_topic.alerts.arn]

  metric_query {
    id          = "healthy_or_zero"
    expression  = "FILL(healthy, 0)"
    label       = "Healthy servers"
    return_data = true
  }

  metric_query {
    id = "healthy"

    metric {
      namespace   = "AWS/ApplicationELB"
      metric_name = "HealthyHostCount"
      stat        = "Maximum"
      period      = 60
      dimensions = {
        LoadBalancer = aws_lb.app.arn_suffix
        TargetGroup  = aws_lb_target_group.server.arn_suffix
      }
    }
  }
}

moved {
  from = aws_cloudwatch_metric_alarm.alerts["server-down"]
  to   = aws_cloudwatch_metric_alarm.server_down
}
