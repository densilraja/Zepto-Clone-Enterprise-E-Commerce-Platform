# Security policy

## Reporting a vulnerability

Please do not open a public issue for security problems. Email the maintainer
(see the GitHub profile of `densilraja`) with a description, steps to reproduce
and the affected version. You will get an answer within 7 days.

## Supported versions

Only the latest `main` branch receives security fixes.

## Secrets that were committed and must be rotated

Before version 1.0.0 the file `zepto-backend/src/main/resources/application.yml`
contained real credentials, and `docs/username.txt` contained a sample login.
They are removed from the current tree, but **they are still in git history**, so
treat every one of them as public and rotate it:

| Secret | Where it was | What to do |
| --- | --- | --- |
| MySQL `root` password | `spring.datasource.password` | Change the MySQL password; create a dedicated least-privilege user (`zepto_app`) instead of `root`. |
| JWT signing key | `jwt.secret-key` | Generate a new key: `openssl rand -base64 48` and set it as `JWT_SECRET`. All old tokens become invalid. |
| Razorpay test key id and secret | `razorpay.key-id`, `razorpay.key-secret` | Regenerate the API keys in the Razorpay dashboard (Settings → API Keys) and set `RAZORPAY_KEY_ID` / `RAZORPAY_KEY_SECRET`. |
| Hard-coded admin password `Admin@123` | `AdminInitializer` | Change the password of `admin@zepto.com` in every database where it was created, or delete that account and bootstrap a new admin with `ADMIN_BOOTSTRAP_EMAIL` / `ADMIN_BOOTSTRAP_PASSWORD`. |
| Sample login | `docs/username.txt` | If that email and password are used anywhere, change them. |

## Purging the secrets from git history (optional, done by the owner)

Rotating the secrets is what actually protects you. Rewriting history is
optional and **destructive** (every clone and fork must be re-cloned), so it is
not done automatically. If you decide to do it:

```bash
# 1. Make a fresh mirror clone
git clone --mirror https://github.com/densilraja/Zepto-Clone-Enterprise-E-Commerce-Platform.git
cd Zepto-Clone-Enterprise-E-Commerce-Platform.git

# 2. List the literal secret values to remove, one per line, in replacements.txt
#    (for example:  <old-db-password>==>REMOVED)

# 3. Rewrite history with git-filter-repo (pip install git-filter-repo)
git filter-repo --replace-text replacements.txt --invert-paths --path docs/username.txt

# 4. Force-push all branches and tags, then ask collaborators to re-clone
git push --force --mirror
```

GitHub keeps cached views of old commits for a while; contact GitHub Support to
purge them if needed.

## How secrets are handled now

* All secrets are read from environment variables (see `.env.example`); the
  application refuses to start if a required one is missing or too weak.
* `.env` files are git-ignored.
* Passwords are hashed with BCrypt; refresh tokens are stored as SHA-256 hashes.
* Logs never contain passwords, tokens, OTPs, payment signatures, and mask
  emails and phone numbers.
* CI runs OWASP Dependency-Check, CodeQL and Dependabot.
