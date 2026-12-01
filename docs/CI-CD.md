# TaskForge CI/CD and homelab deployment

TaskForge uses GitHub-hosted runners for untrusted build work and the homelab self-hosted runner only for deploying a previously tested, immutable image. The default branch is `master`; the container repository is `ghcr.io/santhosh25420/taskforge`.

## Pipeline

| Stage | Trigger | Runner | Result |
|---|---|---|---|
| Test backend | Pull request to, or push on, `master` | `ubuntu-24.04` | Maven tests, Liquibase/Testcontainers checks, and a JAR with no embedded keystore |
| Package and smoke-test | Successful test | `ubuntu-24.04` | Runtime image starts successfully with a fresh PostgreSQL 17 database |
| Publish immutable image | Successful package on a push to `master` | `ubuntu-24.04` | Tested image is pushed to GHCR and its digest is written to the run summary |
| Deploy UAT | Successful publication on `master`, or manual redeployment | `[self-hosted, linux, taskforge-uat]` | Published digest is pulled, started, identity-checked, and readiness-checked |

The implementation is in:

- `.github/workflows/ci.yml`
- `.github/workflows/deploy-uat.yml`
- `Dockerfile.ci`
- `compose.image.yaml`
- `scripts/deploy.sh`

The Docker image is handed from package to publish as a short-lived workflow artifact, so the published bytes are the bytes that passed the smoke test. Deployment accepts only a `sha256:...` digest, never a mutable tag.

## Repository and GitHub setup

1. Protect `master` under **Settings → Rules → Rulesets** or branch protection. Require the `Test backend` and `Package and smoke-test image` checks after their first successful pull request run.
2. Under **Settings → Actions → General**, allow GitHub Actions to create packages. If the GHCR package already exists, grant this repository write access under the package's **Manage Actions access** settings.
3. Create a GitHub environment named `uat` and restrict it to `master`. For unattended UAT deployment, leave required reviewers and wait timers disabled. Existing environment protection rules still apply and can pause the job. The deployment workflow has no repository or package token permissions.
4. Under **Settings → Actions → Runners**, ensure the deployment runner is online and has the labels `self-hosted`, `linux`, and `taskforge-uat`.
5. Keep pull-request jobs on GitHub-hosted runners. Runner labels route jobs; they are not a security boundary. Do not grant unrelated repositories or untrusted workflows access to the homelab deployment runner.

CI uses the Maven installation included on the GitHub-hosted Ubuntu runner and logs its version before running the build with Java 17. CI resolves Maven Central dependencies through the [Google Cloud mirror settings](../.github/maven-settings.xml) to avoid rate limits on the default endpoint. The Maven wrapper pins Maven 3.9.11 for local builds. The test and deployment Docker daemons must support Linux containers and Docker Compose v2.

## Prepare the homelab runner

As the dedicated runner/deploy account, verify the required tools:

```sh
uname -m
docker info
docker compose version
command -v bash curl flock
```

Create an isolated UAT installation. Run these commands while signed in as the dedicated runner/deploy account; the directories are assigned to that account so it can create the deployment lock and private environment file.

```sh
sudo install -d -m 0750 -o "$USER" -g "$(id -gn)" /opt/taskforge/bin /opt/taskforge/uat
sudo install -m 0755 scripts/deploy.sh /opt/taskforge/bin/deploy.sh
sudo install -m 0644 compose.yaml compose.image.yaml /opt/taskforge/uat/
```

Create `/opt/taskforge/uat/.env` with mode `0600`. Preserve this file after the database has initialized; changing it alone does not rotate the password in an existing PostgreSQL volume.

```dotenv
APP_PORT=8081
BIND_ADDRESS=127.0.0.1
DB_PASSWORD=replace-with-a-strong-random-value
```

A safe first-time password can be generated with `openssl rand -hex 32`. The UAT stack uses Compose project name `tf-uat`, which isolates its network and `postgres_data` volume from other TaskForge environments.

For a private GHCR package, authenticate once as the deploy account. Use a fine-grained mechanism that can read the package, or a classic personal access token scoped only to `read:packages`, and configure a Docker credential helper where available.

```sh
docker login ghcr.io
docker pull postgres:17-alpine
```

Install reviewed copies of the Compose and deployment files outside the runner checkout. The deployment workflow intentionally does not check out or execute repository code on the homelab server.

## Verify CI and deploy UAT

Open a pull request and confirm both test and package checks pass. After merging to `master`, **TaskForge CI** tests and packages the merged revision, publishes the image, and automatically calls **Deploy TaskForge to UAT** with the digest produced by that publish job. The run now continues through a deployment stage on the homelab runner. Pull-request runs stop after testing and packaging.

The homelab must already have the installed deployment script, Compose files, private `.env`, PostgreSQL image, and any required GHCR login described above. A successful publish followed by a queued deployment usually means the runner is unavailable or an environment gate is waiting. Check the deployment job result to confirm the image reached UAT.

For a manual redeployment or a compatible rollback, open **Actions → Deploy TaskForge to UAT → Run workflow**, choose `master`, and enter the full `sha256:...` digest from a successful publication. Both automatic and manual paths call:

```sh
/opt/taskforge/bin/deploy.sh uat 'sha256:<64 hexadecimal characters>'
```

The script serializes deployments with `flock`, validates Compose configuration, pulls the requested digest, waits for health checks, verifies the running container's image ID, and checks the readiness endpoint on `127.0.0.1:8081`.

For diagnostics on the server:

```sh
cd /opt/taskforge/uat
export TASKFORGE_IMAGE='ghcr.io/santhosh25420/taskforge@sha256:<deployed digest>'
docker compose -p tf-uat --env-file .env -f compose.yaml -f compose.image.yaml ps
docker compose -p tf-uat --env-file .env -f compose.yaml -f compose.image.yaml logs --tail 100 app db
curl -fsS http://127.0.0.1:8081/actuator/health/readiness
```

## Release promotion and rollback

The same script supports a separately prepared `/opt/taskforge/release` installation using project `tf-release` and port `8082`:

```sh
/opt/taskforge/bin/deploy.sh release 'sha256:<digest-that-passed-UAT>'
```

Keep release promotion manual until the GitHub `release` environment has approval rules and a separately scoped runner. Before promotion, record the current digest and confirm a recent, restorable database backup. Liquibase migrations run at application startup, so image rollback is safe only when the previous application remains compatible with the migrated schema. Otherwise restore using the tested recovery procedure or deploy a reviewed forward fix.

Never run `docker compose down -v` during an ordinary deployment or rollback; that deletes the environment's database volume. Test application rollback and database restore in UAT before relying on them for release.

## Remaining one-time security work

`src/main/resources/certificate.pk12` is still tracked from earlier local development, but the application no longer uses it and currently serves HTTP. Maven excludes PKCS12/JKS material from the JAR and CI rejects any embedded keystore. The certificate should still be considered exposed: replace it if it has ever protected anything important and remove it from the repository in a dedicated reviewed change.
