locals {
  mail_from    = "no-reply@${var.domain}"
  bounce_names = "mail.${var.domain}"
}

resource "aws_ses_domain_identity" "site" {
  domain = var.domain
}

resource "aws_ses_domain_dkim" "site" {
  domain = aws_ses_domain_identity.site.domain
}

resource "aws_ses_domain_mail_from" "site" {
  domain           = aws_ses_domain_identity.site.domain
  mail_from_domain = local.bounce_names
}

resource "aws_route53_record" "email_signature" {
  count   = 3
  zone_id = data.aws_route53_zone.site.zone_id
  name    = "${aws_ses_domain_dkim.site.dkim_tokens[count.index]}._domainkey.${var.domain}"
  type    = "CNAME"
  records = ["${aws_ses_domain_dkim.site.dkim_tokens[count.index]}.dkim.amazonses.com"]
  ttl     = 300
}

resource "aws_route53_record" "bounces" {
  zone_id = data.aws_route53_zone.site.zone_id
  name    = local.bounce_names
  type    = "MX"
  records = ["10 feedback-smtp.${local.region}.amazonses.com"]
  ttl     = 300
}

resource "aws_route53_record" "allowed_senders" {
  zone_id = data.aws_route53_zone.site.zone_id
  name    = local.bounce_names
  type    = "TXT"
  records = ["v=spf1 include:amazonses.com ~all"]
  ttl     = 300
}

resource "aws_route53_record" "forged_email" {
  zone_id = data.aws_route53_zone.site.zone_id
  name    = "_dmarc.${var.domain}"
  type    = "TXT"
  records = ["v=DMARC1; p=quarantine"]
  ttl     = 300
}

# email-password.mjs makes this user's password, so it never reaches Terraform's record.
resource "aws_iam_user" "email" {
  name = "${local.app}-email"
}

resource "aws_iam_user_policy" "email" {
  name = "send"
  user = aws_iam_user.email.name
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "ses:SendRawEmail"
      Resource  = "*"
      Condition = { StringEquals = { "ses:FromAddress" = local.mail_from } }
    }]
  })
}
