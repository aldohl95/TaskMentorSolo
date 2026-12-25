# Running TaskMentor on AWS

```text
browser ── CloudFront ─┬─ pages (S3)
           limits      └─ /api ── private load balancer ── server (Fargate) ── PostgreSQL (private)
                                                              └── email (SES)
```

You change the setup from your computer with Terraform. GitHub can only release a new version of the app. Everything is in Oregon
(`us-west-2`), except what CloudFront needs in `us-east-1`. About $60 to $70 a month, and about $14 more with one full CPU.

## First time

You need the domain, an AWS account with two-step login, and:

```bash
brew install hashicorp/tap/terraform awscli
```

1. **Sign in** with `aws login`, then check the account with `aws sts get-caller-identity`.
2. **The domain** must have a public hosted zone in Route 53. Buying it there creates one. If it was bought elsewhere, create the zone and
   give its four name servers to the seller.
3. **Make a private place for Terraform's record** of the setup:
   ```bash
   BUCKET=taskmentor-setup-$(aws sts get-caller-identity --query Account --output text)
   aws s3api create-bucket --bucket $BUCKET --region us-west-2 --create-bucket-configuration LocationConstraint=us-west-2
   aws s3api put-bucket-versioning --bucket $BUCKET --versioning-configuration Status=Enabled
   aws s3api put-public-access-block --bucket $BUCKET --public-access-block-configuration BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true
   ```
4. **Say who gets alerts, and where people write for help,** in `infra/terraform.tfvars`, which git ignores:
   ```hcl
   alert_email   = "you@example.com"
   support_email = "help@example.com"
   ```
5. **Create everything.** Read the plan before typing `yes`. It takes 15 to 30 minutes. If AWS says something isn't ready yet, run
   `terraform apply` again.
   ```bash
   cd infra
   terraform init -backend-config="bucket=$BUCKET"
   terraform apply
   ```
6. **Confirm the alerts** in the email AWS sends. Until the first release, one alert will say the server is down.
7. **Make the email password.** It goes straight to AWS's encrypted store and is never shown:
   ```bash
   node email-password.mjs
   ```
8. **Set up GitHub.** Under Settings, Environments, create `production`. Allow only the `main` branch, then add the four variables from
   `terraform output github_variables`.
9. **Release** the app, as below.
10. **Ask Amazon for full email sending** in the SES console, once the site is up. Until it says yes, email reaches only addresses you
    verify there.
11. **Check the cost budget** counts costs before credits. Otherwise it stays at zero until the credits run out.

## Releasing

In GitHub: Actions, Release, Run workflow. It runs every test, builds, copies the database, starts the new server, then changes the pages.
The new server starts before the old one stops, so both run for a minute or two. If the new one isn't healthy, AWS goes back to the old one
and the pages stay as they were.

- **A database change the old version can't work with:** tick "Stop the old server first". The site is down for a minute or two, and going
  back to the old version won't work.
- **Going back to an older version:** run it again with that commit. Database changes aren't undone, so check that the older version works
  with them.

The database copies are named `release-…` and deleted by the first release after they are 7 days old.

## Changing the setup

Edit the files, then `terraform apply`. A change to the server's settings or size takes effect at the next release.

- **After launch week,** make the server smaller by adding to `terraform.tfvars`, applying, and releasing:
  ```hcl
  server_cpu    = 512
  server_memory = 1024
  ```
- **The limits for each network address** are in `limits.tf`. AWS's console shows how often each one blocked a request.
- **New database password and login key:** raise `passwords_version`, apply, and release at once. Everyone is logged out.
- **New email password:** run `node email-password.mjs`, release, then delete the old key of the user `taskmentor-email`.

## Reaching the database

It can't be reached from the internet. In AWS's console, open CloudShell and choose Actions, Create VPC environment, with the VPC
`taskmentor`, a subnet named `taskmentor-private-…` and the security group `taskmentor-terminal`.

Copy the password on your computer, without showing it:

```bash
aws ssm get-parameter --with-decryption --name /taskmentor/database-password --query Parameter.Value --output text | tr -d '\n' | pbcopy
```

Then, in CloudShell, with the address from the RDS console:

```bash
psql "host=ADDRESS user=taskmentor dbname=taskmentor sslmode=require"
```

### Starting with an empty database

Do this once, after testing and before inviting anyone. **It deletes everything in the database.**

1. Stop the server: `aws ecs update-service --cluster taskmentor --service taskmentor --desired-count 0`
2. In CloudShell, connect with `dbname=postgres`, then:
   ```sql
   DROP DATABASE taskmentor WITH (FORCE);
   CREATE DATABASE taskmentor TEMPLATE template0 ENCODING 'UTF8' LOCALE 'en_US.UTF-8';
   ```
3. Start it again with `--desired-count 1`. It creates its tables. Then make the first admin, as in the main README. If your address isn't a
   college one, its first step lets it sign up.

## Restoring a backup

AWS can restore the database to any moment in the last 7 days, always as a new database beside the old one:

```bash
aws rds restore-db-instance-to-point-in-time --source-db-instance-identifier taskmentor \
  --target-db-instance-identifier taskmentor-restored --restore-time 2027-01-05T18:00:00Z \
  --db-subnet-group-name taskmentor --vpc-security-group-ids SECURITY_GROUP_ID --no-publicly-accessible
aws rds wait db-instance-available --db-instance-identifier taskmentor-restored
```

`SECURITY_GROUP_ID` is the one named `taskmentor-database`. The password stays the same.

**To practice:** connect to the restored one, count the rows in `users` and `bookings`, then delete it. It costs money while it exists.

**To use it for real:**

1. Stop the server, as above.
2. Rename `taskmentor` to `taskmentor-broken`, wait until that finishes, then rename `taskmentor-restored` to `taskmentor`:
   `aws rds modify-db-instance --db-instance-identifier OLD --new-db-instance-identifier NEW --apply-immediately`. The address follows the
   name, so the server needs no change.
3. Start the server and check the site.
4. Give Terraform the restored one: `terraform state rm aws_db_instance.app`, then `terraform import aws_db_instance.app taskmentor`, then
   `terraform apply`, which protects it from deletion.

## When an alert arrives

| Alert | First look |
|---|---|
| `server-errors` | CloudWatch, Logs Insights, `/taskmentor/server`: `fields @timestamp, @message \| filter @message like " ERROR "` |
| `server-down` | ECS, cluster `taskmentor`: the service's events say why it stopped |
| `database-space` | It grows by itself up to 50 GB. Look for a table growing fast |
| `email-bounces`, `email-complaints` | SES, Reputation metrics. Amazon may pause sending, and nobody can sign up without email |
