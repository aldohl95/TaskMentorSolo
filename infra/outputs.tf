output "github_variables" {
  description = "Set these in GitHub, under Settings, Environments, production, Environment variables."
  value = {
    AWS_ROLE    = aws_iam_role.release.arn
    IMAGE_NAME  = aws_ecr_repository.server.repository_url
    SITE_BUCKET = aws_s3_bucket.site.id
    SITE_URL    = local.site
  }
}
