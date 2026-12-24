# Each network address, over 5 minutes. A whole class can share one address.
locals {
  limits = {
    sign_up    = { priority = 1, limit = 100, paths = ["/api/auth/register"] }
    accounts   = { priority = 2, limit = 300, paths = ["/api/auth/", "/api/error-reports"] }
    everything = { priority = 3, limit = 10000, paths = [] }
  }
}

resource "aws_wafv2_web_acl" "site" {
  region = "us-east-1"
  name   = local.app
  scope  = "CLOUDFRONT"

  default_action {
    allow {}
  }

  custom_response_body {
    key          = "blocked"
    content_type = "APPLICATION_JSON"
    content      = file("${path.module}/blocked.json")
  }

  dynamic "rule" {
    for_each = local.limits

    content {
      name     = rule.key
      priority = rule.value.priority

      action {
        block {
          custom_response {
            response_code            = 429
            custom_response_body_key = "blocked"
          }
        }
      }

      statement {
        rate_based_statement {
          limit                 = rule.value.limit
          evaluation_window_sec = 300
          aggregate_key_type    = "IP"

          dynamic "scope_down_statement" {
            for_each = length(rule.value.paths) > 0 ? [rule.value.paths] : []

            content {
              regex_match_statement {
                regex_string = "^(${join("|", scope_down_statement.value)})"

                field_to_match {
                  uri_path {}
                }

                text_transformation {
                  priority = 0
                  type     = "URL_DECODE"
                }
                text_transformation {
                  priority = 1
                  type     = "NORMALIZE_PATH"
                }
              }
            }
          }
        }
      }

      visibility_config {
        metric_name                = "${local.app}-${rule.key}"
        cloudwatch_metrics_enabled = true
        sampled_requests_enabled   = false
      }
    }
  }

  visibility_config {
    metric_name                = local.app
    cloudwatch_metrics_enabled = true
    sampled_requests_enabled   = false
  }
}
