# TaskForge

TaskForge helps small software teams plan work, follow it into a deployed application, and investigate what happens after delivery.

**Epic → story/task → pull request → build → deployed version → health and logs → incident and corrective work.**

The product is being developed in three releases: a complete work-management board, deployment tracking and operational investigation, then MCP access. The delivery plan also turns a spare PC into the private home server that runs TaskForge.

## Why TaskForge exists

A work board can tell a team that a story is done without showing whether it shipped, which services and environments contain it, or what happened after deployment. TaskForge will connect those answers so developers can move from planned work to delivery evidence and operational investigation in one product.

It is designed for small software teams that want to answer four questions:

- What are we building, and who is working on it?
- Which pull requests, builds and deployed versions contain that work?
- Is the deployed application healthy, and what do its logs and traces show?
- Which incidents and corrective tasks should we follow up on?

## An example journey

A team plans a checkout story in a 14-day sprint and splits it into implementation tasks. They link its GitHub pull request; the resulting build produces an immutable artifact with a record of included work. Operator-run scripts deploy that artifact, and TaskForge records the deployment receipt for each service and environment.

If checkout errors appear, the team can inspect the deployed version's health, bounded logs and trace links, record an incident, and link corrective work. An authorised MCP client will also be able to read that evidence and create an issue. A deployment containing the story establishes an association, not proof that the story caused the errors.

This is the planned end-to-end experience, not a description of features already available. TaskForge observes deployments; it does not execute deployments or rollbacks. It connects to observability backends rather than replacing their raw telemetry storage.

## Current implementation

Repository inspection on 2026-09-19 found:

| Area | Present now | Planned |
|---|---|---|
<<<<<<< Updated upstream
| Backend | Java 17 target, Spring Boot 3.4.5, Maven, Spring MVC, JPA/Hibernate, validation and Actuator | Supported-version review, complete domain and security |
| Persistence | PostgreSQL driver, Liquibase changelog, users, organisations, memberships and project entity | Issues, hierarchy, sprints, delivery metadata and incidents |
| API | User create/read/update and organisation creation code | Complete authenticated product APIs |
=======
| Backend | Java 25 target, Spring Boot 3.4.5, Maven, Spring MVC, JPA/Hibernate, validation and Actuator | Supported-version review, complete domain and security |
| Persistence | PostgreSQL driver, Liquibase changelog, users, organisations, memberships, projects and tasks | Issues, hierarchy, sprints, delivery metadata and incidents |
| API | User create/read/update and organisation, project and task CRUD | Complete authenticated product APIs |
>>>>>>> Stashed changes
| Tests | Unit and MVC tests; PostgreSQL 17 Testcontainers repository configuration | Release acceptance, concurrency, tenant, browser and recovery coverage |
| Frontend | No Angular application yet | Angular/TypeScript board and investigation screens |
| Infrastructure | Dockerfiles, private Compose stack, Maven wrapper, GitHub Actions test/package pipeline and digest-pinned UAT deployment workflow | Verified server deployment, VPN, backups and observability |
| Integrations | No deployment, telemetry or MCP implementation | GitHub/Actions, Grafana stack and MCP tools |

Testcontainers and the Compose stack both use PostgreSQL 17. Successful publication on `master` automatically triggers UAT deployment on a prepared, isolated homelab runner. Confirm the deployment job succeeds to establish that the image is running on the server.

## Planned product

- Organisations, invitations, roles and projects.
- Epics, stories, child tasks, standalone bugs and 14-day project sprints.
- A fixed Kanban workflow with assignments, priorities, labels, comments, filters and audit history.
- Work-item links to pull requests, builds, artifacts and deployments across services/environments.
- Deployment health, bounded application logs, trace links, alerts and incidents.
- Authenticated MCP access to work and operational evidence.

Work completion, deployment success and runtime health are separate facts. TaskForge records and investigates deployments; operator-controlled deployment scripts execute them.

## Architecture direction

Angular → Spring Boot modular monolith → PostgreSQL.

The backend integrates with GitHub/Actions and queries Prometheus, Loki and Tempo through authorised application boundaries. Grafana provides deeper investigation. Raw telemetry stays in those systems; TaskForge stores relationships, delivery records, incidents and audit metadata.

The first host is an Ubuntu Server LTS PC accessed through LAN/private VPN, using Docker Compose and separate UAT/release data. Cognito supplies release identity. See the [system overview](docs/architecture/system-overview.md) and [server build plan](docs/delivery/server-build-plan.md).

## Run with Docker Compose

The stack builds the Java 17 API image and starts PostgreSQL 17 with a persistent named volume. Liquibase applies migrations at startup and Hibernate validates the resulting schema. The database is not published to the host. The API listens on host loopback only, using HTTP on port 8081 by default, leaving port 8080 available for DSA Tracker. This is intended for private local or homelab use. The existing API has no authentication and is not ready for public exposure.

Install Docker Engine and the Compose plugin, then run the following from this directory:

~~~sh
umask 077
# Only create .env if you do not already have one; preserve it for existing databases.
printf 'DB_PASSWORD=%s\n' "$(openssl rand -hex 32)" > .env
docker compose up --build -d
docker compose ps
curl -fsS http://127.0.0.1:8081/actuator/health/readiness
docker compose logs -f app
~~~

Keep `.env` private and retain it for subsequent starts; the password is provided to both containers as an environment variable and is visible to Docker administrators. It is ignored by Git. A simple password such as `taskpass` is for local development only; use a strong, unique password for deployed environments. Set `APP_PORT` in `.env` to change the host port, or `BIND_ADDRESS` to change the bind address. Stop the stack with `docker compose down` (without `-v`, so the database volume is preserved). PostgreSQL initializes the password only on first creation of the volume: changing `.env` alone does not rotate an existing database password. Back up the database separately and test restoration; a Docker volume is not a backup.

### Access from another PC through the existing Windows Caddy proxy

On the homelab, run TaskForge in WSL and confirm `http://127.0.0.1:8081/actuator/health/readiness` works both in WSL and on the Windows host. Confirm port 8081 is free first. Windows localhost forwarding must be working. Add the following separate site block to the existing `C:\caddy\Caddyfile`, preserving the DSA Tracker site:

~~~caddyfile
http://taskforge.home.arpa {
    reverse_proxy 127.0.0.1:8081
}
~~~

On Windows, validate and reload the existing Caddy configuration:

~~~powershell
C:\caddy\caddy.exe validate --config C:\caddy\Caddyfile --adapter caddyfile
C:\caddy\caddy.exe reload --config C:\caddy\Caddyfile --adapter caddyfile
~~~

Point `taskforge.home.arpa` at the Windows host's current LAN IP in local DNS or each client's hosts file. From another PC on the trusted LAN, check `http://taskforge.home.arpa/actuator/health/readiness`. A bare IP address continues to select the existing IP-based Caddy site; it does not select TaskForge. Ensure the existing Windows firewall rule allows the client subnet to reach Caddy's port 80. Keep this HTTP, unauthenticated setup on a trusted LAN; do not forward it from the internet. For broader access, add authentication and HTTPS.

For separate UAT and release instances, use distinct Compose project names, private environment files, ports and independently generated passwords, for example `docker compose -p tf-uat --env-file .env.uat up --build -d`. The project name scopes the database volume and network. Keep each environment file for future commands, and never use `down -v` unless intentionally destroying its database. See the [homelab platform runbook](docs/delivery/tf-009-container-platform-runbook.md) for host preparation and isolation checks.

The local image build skips tests; run the Maven test suite separately before deployment. CI tests the backend, packages the verified JAR, and smoke-tests the resulting image before publishing it. Building and starting the stack, migration compatibility, restart behavior, backup/restore and security controls still need verification on the target host. Compose health checks report status but do not automatically restart an unhealthy container.

## Develop the existing backend

Run commands from this directory, which contains pom.xml.

Prerequisites:

- A JDK compatible with the current Java 17 target. The committed Maven wrapper downloads the pinned Maven version.
- Docker for the PostgreSQL Testcontainers tests, including permission to download the configured image.
- A reachable PostgreSQL database for application startup.
- Locally configured database credentials.

Inspect [application.properties](src/main/resources/application.properties) and [application-local.properties](src/main/resources/application-local.properties). Override configuration privately; do not copy committed credentials or certificate material into a server deployment.

| Environment variable | Purpose |
|---|---|
| DB_URL | Your PostgreSQL JDBC URL |
| DB_USERNAME | Database user |
| DB_PASSWORD | Database password |
| SERVER_PORT | HTTP listen port |

Set these through your shell, IDE or private configuration mechanism before starting. Both the default and `local` profiles currently use HTTP on port 8080. Liquibase runs migrations and Hibernate validates the schema.

~~~sh
./mvnw test
./mvnw package
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
~~~

The first two commands require Docker because the suite includes PostgreSQL tests. The startup command uses your separately configured application database, not a Testcontainers database. These are commands supported by the current Maven project, not a claim that they passed on this machine.

After successful startup, inspect [local health](http://localhost:8080/actuator/health). Existing APIs use the /taskforge prefix. There is currently no web board to open.

### Work API

All routes below use the `/taskforge` prefix and accept requests without login or authentication. Use `POST` to create and `GET` to list at the collection path. Append `/{id}` to read with `GET`, update with `PUT`, or delete with `DELETE`. Responses from create, read and update include the resource UUID.

| Collection | Create body | Update body | Optional list filter |
| --- | --- | --- | --- |
| `/organisation` | `{"name":"Engineering","ownerId":"<user UUID>"}` | `{"name":"Product Engineering"}` | |
| `/projects` | `{"title":"Website","organisationId":"<organisation UUID>"}` | Same fields as create | `?organisationId=<UUID>` |
| `/tasks` | `{"title":"Publish homepage","projectId":"<project UUID>","description":"Review copy","status":"TODO"}` | Same fields as create | `?projectId=<UUID>` |

To obtain an owner UUID, use `GET /taskforge/users/mail?email=<email>` and read the `id` field. To create an owner first, send `{"name":"Alex","email":"alex@example.com"}` to `POST /taskforge/users`. Renaming an organisation preserves its owner and memberships.

A task accepts `TODO`, `IN_PROGRESS` or `DONE`. On both create and full replacement with `PUT`, omitting `status` sets it to `TODO` and omitting `description` sets it to null.

Organisation creation returns `200`. Project and task creation return `201`. A successful delete returns `204`. Deleting a project with tasks or an organisation with projects returns `409`. Delete or move the children first.

With the API running, exercise the full CRUD flow using Python 3. The default URL targets Docker Compose. For a local Spring Boot run, pass `--base-url http://127.0.0.1:8080/taskforge`.

```sh
python3 scripts/test-work-api.py
```

The script removes its test organisation, project and task. By default it creates or reuses one owner at `taskforge-api-test@example.invalid`. Pass `--owner-id <UUID>` to use an existing owner. A failed check exits with a nonzero status.

## Delivery forecast

Every sprint lasts **14 calendar days**, with 4–5 focused hours per week. The initial forecast is **64 sprints / 128 weeks**; dates remain unset and estimates are revisited using actual progress.

| Milestone | Forecast | Acceptance |
|---|---|---|
| Server foundation | S08 | Private server, existing-backend deployment and recovery evidence |
| Release 1 | S32 | Complete authenticated board, hierarchy and sprint planning |
| Release 2 | S56 | Deployment tracking, logs, health, alerts and incidents |
| MCP v1 | S64 | Supported client completes the authorised work-to-operations journey |

## Documentation

- [CI/CD runbook for the homelab runner](docs/CI-CD.md)
- [How the CI/CD pipeline works under the hood](docs/CI-CD-CONCEPTS.md)
- [Product charter and measurable goals](docs/product/product-charter.md)
- [Release 1 scope](docs/product/release-1-scope.md), [Release 2 scope](docs/product/release-2-scope.md), [MCP v1 scope](docs/product/mcp-v1-scope.md)
- [64-sprint roadmap and story cards](docs/delivery/sprint-roadmap.md)
- [Master delivery plan](docs/delivery/master-plan.md) and [epic backlog](docs/delivery/backlog.md)
- [Server build plan](docs/delivery/server-build-plan.md) and [home-lab acceptance checklist](docs/delivery/homelab-delivery-checklist.md)
- [System overview](docs/architecture/system-overview.md), [decisions](docs/architecture/decision-log.md), [risks](docs/delivery/risk-register.md)
- [Delivery guide and story template](docs/product/product-scope-and-delivery-guide.md)

Existing ER, class and normalisation documents describe earlier design work. They must be reconciled with the release contracts before implementing new domain models.
