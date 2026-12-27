mock_provider "aws" {}
mock_provider "random" {}

variables {
  alert_email   = "owner@example.com"
  support_email = "help@example.com"
}

override_resource {
  target          = aws_acm_certificate.site
  override_during = plan
  values = {
    arn = "arn:aws:acm:us-east-1:123456789012:certificate/site"
    domain_validation_options = [
      { domain_name = "taskmentorhub.com", resource_record_name = "_a.taskmentorhub.com", resource_record_type = "CNAME", resource_record_value = "a.example" },
      { domain_name = "www.taskmentorhub.com", resource_record_name = "_b.taskmentorhub.com", resource_record_type = "CNAME", resource_record_value = "b.example" },
    ]
  }
}

override_resource {
  target          = aws_acm_certificate.load_balancer
  override_during = plan
  values          = { arn = "arn:aws:acm:us-west-2:123456789012:certificate/load-balancer" }
}

override_resource {
  target          = aws_ses_domain_dkim.site
  override_during = plan
  values          = { dkim_tokens = ["a", "b", "c"] }
}

override_resource {
  target          = aws_db_instance.app
  override_during = plan
  values          = { address = "db.example" }
}

override_resource {
  target          = aws_iam_openid_connect_provider.github
  override_during = plan
  values          = { arn = "arn:aws:iam::123456789012:oidc-provider/token.actions.githubusercontent.com" }
}

run "student_data_is_protected" {
  command = plan

  assert {
    condition     = !aws_db_instance.app.publicly_accessible && aws_db_instance.app.storage_encrypted
    error_message = "The database must be private and encrypted."
  }
  assert {
    condition     = aws_db_instance.app.deletion_protection && aws_db_instance.app.backup_retention_period == 7
    error_message = "The database must be protected from deletion and backed up for 7 days."
  }
  assert {
    condition     = strcontains(local.settings.DB_URL, "sslmode=require")
    error_message = "The server must encrypt its connection to the database."
  }
}

run "nobody_can_go_around_the_limits" {
  command = plan

  assert {
    condition     = aws_lb.app.internal
    error_message = "The load balancer must be private, or requests can skip the address limits."
  }
  assert {
    condition     = !aws_cloudfront_distribution.site.is_ipv6_enabled
    error_message = "With IPv6, one person can use endless addresses."
  }
  assert {
    condition     = keys(aws_vpc_security_group_ingress_rule.server) == ["load_balancer"]
    error_message = "Only the load balancer may connect to the server."
  }
}

run "one_network_gets_the_agreed_limits" {
  command = plan

  assert {
    condition     = local.limits.sign_up.limit == 100 && local.limits.accounts.limit == 300 && local.limits.everything.limit == 10000
    error_message = "The limits must be the agreed ones."
  }
  assert {
    condition = alltrue([for rule in aws_wafv2_web_acl.site.rule :
      rule.action[0].block[0].custom_response[0].response_code == 429 &&
      rule.statement[0].rate_based_statement[0].evaluation_window_sec == 300 &&
    rule.statement[0].rate_based_statement[0].aggregate_key_type == "IP"])
    error_message = "Every limit must count each address over 5 minutes and answer 429."
  }
}

run "the_app_knows_its_address" {
  command = plan

  assert {
    condition     = local.settings.ALLOWED_ORIGINS == "https://taskmentorhub.com" && local.settings.APP_URL == "https://taskmentorhub.com"
    error_message = "A wrong address means nobody can log in, and emailed links don't work."
  }
  assert {
    condition     = !contains(keys(local.settings), "LOGIN_COOKIE_SECURE")
    error_message = "The login cookie must stay HTTPS only."
  }
}

run "only_the_release_button_can_change_the_app" {
  command = plan

  assert {
    condition = jsondecode(aws_iam_role.release.assume_role_policy).Statement[0].Condition == {
      StringEquals = {
        "token.actions.githubusercontent.com:aud" = "sts.amazonaws.com"
        "token.actions.githubusercontent.com:sub" = "repo:aldohl95/TaskMentorSolo:environment:production"
      }
    }
    error_message = "Only this repository's production environment may release."
  }
}

run "only_the_college_can_sign_up" {
  command = plan

  assert {
    condition     = local.settings.SIGN_UP_EMAIL_DOMAINS == "mysvc.skagit.edu,skagit.edu"
    error_message = "Only Skagit's students and staff may sign up by themselves."
  }
}

run "nobody_can_open_sign_up_to_everyone" {
  command         = plan
  expect_failures = [var.college_email_domains]

  variables {
    college_email_domains = ["*"]
  }
}

run "a_missing_server_raises_the_alarm" {
  command = plan

  assert {
    condition     = contains([for query in aws_cloudwatch_metric_alarm.server_down.metric_query : query.expression], "FILL(healthy, 0)")
    error_message = "With no server, AWS sends no number. It must count as 0, or the alarm waits."
  }
}
