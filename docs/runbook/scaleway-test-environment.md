# Runbook: the test environment on Scaleway

Sets up the test environment of ADR 0010 by hand, in the Scaleway console: `app.test.taldo.eu` (entry point and BFF)
and `auth.test.taldo.eu` (Keycloak), with taldo-api and the BFF on a Private Network only. The images and their
variables are described in [deployment](../application/deployment.md); this page is the order of work. Steps marked
**Check** are things nobody has seen on Scaleway yet: note the outcome in this runbook or ADR 0010.

Everything lives in region **Amsterdam (`nl-ams`)**, in one Scaleway Project of its own. The region matters: a Private
Network exists within one region only, so a container in another region cannot reach the database.

## What you need

- Owner rights in the Scaleway Organization, and access to the DNS of `taldo.eu`.
- Docker, the JDK 25 build of this repository, and taldo-web next to it (for the Keycloak theme).
- A Mistral API key for the test environment.
- Secrets generated once and kept in a password manager (never in a file in the repository):

  ```
  openssl rand -base64 36   # one each: TALDO_WEB_CLIENT_SECRET, TALDO_BACKEND_CLIENT_SECRET, Keycloak admin password
  ```

## 1. Project and API keys

1. Create the Project `taldo-test`. Every resource below goes in it.
2. IAM: create an application `taldo-test-deploy` with access to Container Registry and Serverless Containers in this
   Project only, and an API key for it. You push images with this key.
3. IAM: create an application `taldo-test-smtp` with Transactional Email sending rights in this Project only, and an
   API key for it. Its secret key is Keycloak's SMTP password.

## 2. Private Network

VPC → create a Private Network `taldo-test` (no dots, no top-level domain as name). The default CIDR is plenty: each
running container instance takes an address, twice during a redeploy.

## 3. Managed PostgreSQL

1. Create a Database Instance: PostgreSQL 17, node `DB-DEV-S`, 10 GB Block Storage, no High Availability. Attach it to
   the Private Network `taldo-test`. Its private endpoint (IP and port `5432`) is on the instance's Private Network
   tab; **the containers always connect through it**.
2. The public endpoint is only for your own tools (psql, the IDE). Restrict its allowed IPs to your own IP (`/32`), or
   remove it. Never allow `0.0.0.0/0`, and never point a container at it: Serverless Containers have no fixed outgoing
   IP, so the allowlist refuses them. The public endpoint has a port of its own (e.g. `15077`), shown next to its IP.
3. Databases: `taldo` (taldo-api), `bff` (taldo-bff), and Scaleway's default database `rdb` for Keycloak.
4. Users, each with permission **All** on its own database only: `taldo_api` → `taldo`, `taldo_bff` → `bff`,
   `keycloak` → `rdb`. Hibernate (`ddl-auto: update`), Keycloak and Spring Session create their tables at startup, so
   the user must be allowed to create tables in the `public` schema.
5. **Renew** the TLS certificate after the Private Network is attached, then download it as `db-ca.pem`. Only the
   renewed certificate holds the private IP; without renewing, `verify-full` against the private endpoint fails.
6. Check that the private IP is in the certificate (`sslmode=verify-full` compares the host in the JDBC URL with it):

   ```
   openssl x509 -in db-ca.pem -noout -ext subjectAltName
   ```

   Seen on 2026-11-29: the public IPs, the public host name `rw-<id>.rdb.nl-ams.scw.cloud` and, after renewing, the
   private IP as `IP Address:172.16.4.2`. No `.internal` host name: **every JDBC URL uses the private IP**.
7. Optional, if you kept the public endpoint: check the certificate, a user, its password and its database from your
   own machine before you configure any container. A `taldo=>` prompt means all four are right.

   ```
   psql "host=<public IP> port=<public port> dbname=taldo user=taldo_api sslmode=verify-full sslrootcert=db-ca.pem"
   ```

## 4. Mail: Transactional Email

1. Transactional Email → add the domain `test.taldo.eu` and create at your DNS provider the records Scaleway lists
   (SPF, DKIM, and the recommended MX and DMARC). Wait until the domain is verified.
2. Keycloak sends from `no-reply@test.taldo.eu` through `smtp.tem.scaleway.com:587` with STARTTLS; the username is the
   Project ID, the password the secret key of `taldo-test-smtp`. Serverless Containers may only reach SMTP ports of
   Transactional Email.

## 5. Images

Container Registry → create a **private** namespace `taldo-test`. Then, from the repository root on a clean, merged
`main`:

```
REGISTRY=rg.nl-ams.scw.cloud/taldo-test
TAG=$(git rev-parse --short HEAD)
echo "$SCW_SECRET_KEY" | docker login "$REGISTRY" -u nologin --password-stdin   # key of taldo-test-deploy

./mvnw package
(cd ../taldo-web && npm run build-keycloak-theme)
docker build --platform linux/amd64 -f docker/java/Dockerfile --build-arg MODULE=taldo-api -t "$REGISTRY/taldo-api:$TAG" .
docker build --platform linux/amd64 -f docker/java/Dockerfile --build-arg MODULE=taldo-bff -t "$REGISTRY/taldo-bff:$TAG" .
docker build --platform linux/amd64 -f docker/keycloak/Dockerfile \
  --build-context taldo-keycloak-theme=../taldo-web/dist_keycloak -t "$REGISTRY/taldo-keycloak:$TAG" .
docker build --platform linux/amd64 -f docker/entry/Dockerfile -t "$REGISTRY/taldo-entry:$TAG" .
for image in taldo-api taldo-bff taldo-keycloak taldo-entry; do docker push "$REGISTRY/$image:$TAG"; done
```

## 6. Containers

Serverless → Containers → create a namespace `taldo-test`. Create the containers in this order: each needs an address
of the one before. Put every password, secret and key under **secrets**, the rest under environment variables.

Every container is attached to the Private Network `taldo-test`. Download the **private endpoint CA** once (a
container's Network & Domains tab, or the Serverless Containers API) as `private-endpoint-ca.pem`.

`TRUSTED_CA_CERTS_BASE64` is our own variable, not a Spring one: the image's entry point adds its certificates to
the JVM's truststore, which the JDBC driver uses through `sslfactory=…DefaultJavaSSLFactory`
([deployment](../application/deployment.md#extra-certificate-authorities)). Its value is the output of a command run
on your own machine, pasted into the console; a certificate is no secret, so it is an environment variable:

```
base64 < db-ca.pem | tr -d '\n' | pbcopy                          # copies the value to the clipboard
pbpaste | base64 -d | openssl x509 -noout -ext subjectAltName     # check: shows the certificate's host names
```

### 6.1 Keycloak

Image `taldo-keycloak`, port 8080, 1 vCPU, 2 GB, scaling min 0 / **max 1** (no cluster, ADR 0010), public endpoint on.

| Variable | Value |
|----------|-------|
| `KC_HOSTNAME` | `https://auth.test.taldo.eu` |
| `KC_DB_URL` | `jdbc:postgresql://<db private IP from step 3>:5432/rdb?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory` |
| `KC_DB_USERNAME` / `KC_DB_PASSWORD` (secret) | `keycloak` / its password |
| `TRUSTED_CA_CERTS_BASE64` | base64 of `db-ca.pem` |
| `KC_BOOTSTRAP_ADMIN_USERNAME` / `KC_BOOTSTRAP_ADMIN_PASSWORD` (secret) | an admin name / the generated password; keep this user, the start script logs in with it |
| `TALDO_WEB_CLIENT_SECRET`, `TALDO_BACKEND_CLIENT_SECRET` (secrets) | the generated client secrets |
| `TALDO_WEB_BASE_URL` | `https://app.test.taldo.eu` |
| `KEYCLOAK_SMTP_HOST` / `_PORT` / `_STARTTLS` / `_AUTH` | `smtp.tem.scaleway.com` / `587` / `true` / `true` |
| `KEYCLOAK_SMTP_USER` / `KEYCLOAK_SMTP_PASSWORD` (secret) | the Project ID / the secret key of `taldo-test-smtp` |
| `KEYCLOAK_SMTP_FROM` | `no-reply@test.taldo.eu` |
| `KEYCLOAK_ACCESS_TOKEN_LIFESPAN_SECONDS` / `KEYCLOAK_SSO_SESSION_IDLE_SECONDS` / `KEYCLOAK_SSO_SESSION_MAX_SECONDS` | `600` / `86400` / `129600` |

Custom domain: create a CNAME `auth.test.taldo.eu` → the container's default endpoint at your DNS provider first, then
add the custom domain on the container; Scaleway gets the certificate once the CNAME resolves. The first start creates
Keycloak's schema and takes longer than later ones; the log ends with `Realm taldo configured`. **Check** that the
platform does not give up on that first start; if it does, raise the container's startup health-check timeout.

### 6.2 taldo-api

Image `taldo-api`, port 8090, 1 vCPU, 1 GB, scaling min 0 / max 1, **private endpoint on, public endpoint off**.

| Variable | Value |
|----------|-------|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<db private IP>:5432/taldo?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory` |
| `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` (secret) | `taldo_api` / its password |
| `TRUSTED_CA_CERTS_BASE64` | base64 of `db-ca.pem` |
| `KEYCLOAK_BASE_URL` | `https://auth.test.taldo.eu` |
| `KEYCLOAK_CLIENT_SECRET` (secret) | `TALDO_BACKEND_CLIENT_SECRET` |
| `MISTRAL_API_KEY` (secret) | the test environment's key |

Note its private endpoint, `https://<container-id>.<private-network-id>.internal`.

### 6.3 taldo-bff

Image `taldo-bff`, port 8081, 1 vCPU, 1 GB, scaling min 0 / max 1, **private endpoint on, public endpoint off**.

| Variable | Value |
|----------|-------|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<db private IP>:5432/bff?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory` |
| `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` (secret) | `taldo_bff` / its password |
| `TRUSTED_CA_CERTS_BASE64` | base64 of `db-ca.pem` and `private-endpoint-ca.pem` together (`cat db-ca.pem private-endpoint-ca.pem \| base64 \| tr -d '\n'`) |
| `KEYCLOAK_ISSUER_URI` | `https://auth.test.taldo.eu/realms/taldo` |
| `KEYCLOAK_CLIENT_SECRET` (secret) | `TALDO_WEB_CLIENT_SECRET` |
| `TALDO_API_BASE_URL` | taldo-api's private endpoint |

The BFF reads Keycloak's discovery document when it starts, so Keycloak must be reachable on its custom domain first.

### 6.4 Entry point

Image `taldo-entry`, port 8080, the smallest size (e.g. 0.25 vCPU, 256 MB), scaling min 0 / max 1, public endpoint on.

| Variable | Value |
|----------|-------|
| `TALDO_BFF_URL` | the BFF's private endpoint |
| `TRUSTED_CA_CERTS_BASE64` | base64 of `private-endpoint-ca.pem` |

Custom domain `app.test.taldo.eu`, the same way as Keycloak's.

## 7. Smoke test

1. `https://app.test.taldo.eu` shows the placeholder page: "You are not logged in".
2. **Log in** → Keycloak's login page in the Taldo theme on `auth.test.taldo.eu`. Register with a work e-mail address;
   the verification mail arrives (Transactional Email). After verifying you are back on the placeholder page: "You are
   logged in … Account status: ONBOARDING_REQUIRED" — the request went through the entry point, the BFF and taldo-api.
3. **Log out** → Keycloak's logout, back to "You are not logged in".
4. taldo-api and the BFF are not reachable from the internet: their default public endpoints do not answer.
5. **Check** the cold start (ADR 0010, consequences): leave the environment alone until every container has scaled to
   zero, then log in again. If the BFF fails to start because Keycloak was not up within 30 seconds, set Keycloak's
   minimum scale to 1 and record it in ADR 0010.

Logs are in Cockpit, per container.

## Deploying a new version

Build and push the images with the new commit's tag (step 5), then change the image tag of the containers that
changed and deploy them. Keycloak imports the realm on its first start only: a later change to
`docker/keycloak/taldo-realm.json` or to its placeholder variables (redirect URIs, SMTP) is made in the admin console
as well. Settings of `configure-realm.sh` (lifetimes, required actions, theme) are applied on every start.

**Renewing the database certificate** replaces it: download it again and update `TRUSTED_CA_CERTS_BASE64` on
Keycloak, taldo-api and the BFF (the BFF's together with the private endpoint CA), then redeploy all three. Until
then they cannot connect to the database.

## Troubleshooting: the database connection

`Unable to determine Dialect without JDBC metadata` (taldo-api, the BFF) means the application could not connect to
the database: Hibernate asks the database which dialect to use. Never set `hibernate.dialect` to make it go away; the
connection still fails, a step later.

The cause is logged in a separate entry just before it: `Exception during pool initialization` (HikariCP) or `Could not
obtain connection to query JDBC database metadata` (Hibernate). Cockpit lists the newest lines first, so the lines of
one stack trace appear in reverse order. Filter the container's logs to find the cause:

```
|~ "org.postgresql|PKIX|SSL|refused|timed out|authentication|hostname|does not exist|UnknownHost"
```

| What you see | Cause |
|--------------|-------|
| No `Trusting 1 extra certificate authorities` at the start | `TRUSTED_CA_CERTS_BASE64` is not set on this container |
| `PKIX path building failed` | The certificate in `TRUSTED_CA_CERTS_BASE64` is missing or old (renewing replaces it) |
| `hostname … could not be verified` | The host in the JDBC URL is not in the certificate: use the private IP, after renewing (step 3) |
| A timeout, about 10 seconds after `HikariPool-1 - Starting...` | The container cannot reach the database: not on the Private Network, in another region, or the URL points at the public endpoint |
| `password authentication failed`, `database … does not exist` | User, password or database name; check them with psql (step 3) |

## Costs

The database is the fixed cost (about €11.40 a month plus storage and backups); containers that scale to zero cost
little more than the free tier (ADR 0010). Deleting the database and the containers stops both; the registry only
bills its storage.
