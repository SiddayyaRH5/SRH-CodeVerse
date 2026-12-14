# Aiven MySQL Read-Only Access Setup (Milestone 7B-1)

**Purpose:** Prepare a secure, least-privilege, read-only access procedure for the SRH CodeVerse production MySQL database on Aiven so Milestone 7B inspection can be executed by an authorized operator.
**Status:** Procedure prepared locally. **No production connection performed. No credentials handled.**
**Repo/branch/HEAD:** `SiddayyaRH5/SRH-CodeVerse` / `feature/automated-job-discovery` / `033416f3b37797ed87fa5464eb98b809ab2eade2`.

## 0. Safety (non-negotiable)
- Do not paste passwords, private keys, CA certs, service URIs, or connection strings into chat, Git, source code, tickets, screenshots, or terminal logs.
- Do not store credentials in repo files (no `.env` with secrets). Use a local secret manager or protected OS credential store.
- Do not connect to production without explicit authorization and confirmed DB identity.
- Do not run any mutating SQL (`INSERT`, `UPDATE`, `DELETE`, `ALTER`, `DROP`, `CREATE`, `TRUNCATE`) or Flyway migrate/baseline/repair.
- Do not disable TLS/certificate validation.

## 1. Inspect existing connection requirements (local, completed)

| Source | Requirement identified |
|---|---|
| `production-read-only-sql-checks.sql` | Read-only inspection queries only (SELECT). |
| `production-database-inspection-report.md` | Milestone 7B blocked pending authorized read-only access. |
| `production-preflight-checklist.md` | Requires read-only schema/duplicate/Flyway checks before migration planning. |
| `production-environment-variable-matrix.md` | Production DB is MySQL (Aiven), JDBC env vars exist; no secrets to be exposed. |

### Exact inspection SQL objects (drives least privilege)
The inspection script reads:
- Session/server metadata: `SELECT DATABASE()`, `@@hostname`, `@@port`, `@@version`, `@@version_comment`.
- `information_schema.ENGINES` (InnoDB row).
- `information_schema.TABLES` for current schema (table list / table presence).
- `information_schema.COLUMNS` for `job_ingestion_locks`, `job_ingestion_runs`, `job_postings`.
- `information_schema.STATISTICS` for `job_ingestion_locks`, `job_ingestion_runs`, `job_postings` (dedupe index).
- `flyway_schema_history` (SELECT; only if table exists).
- `job_postings` (read-only aggregate queries for duplicate/non-null `dedupe_key` counts; no job content selected).

No writes. No DDL. No Flyway commands. No stored procedures.

## 2. Least-privilege requirements (verify with authorized DBA/Aiven docs)

> **Do not invent grants.** The DBA must create the account using Aiven's approved admin process/current MySQL syntax and confirm effective privileges.

### Minimum privileges needed
- `SELECT` on the target production database schema objects required by the script:
  - `job_postings` (required for dedupe/duplicate checks)
  - `job_ingestion_locks` (if present)
  - `job_ingestion_runs` (if present)
  - `flyway_schema_history` (if present)
- Practical minimum (preferred for this inspection): `SELECT` on the target database schema (`<db_name>.*`) so information_schema metadata for those tables is visible and the preflight can confirm table presence/structure. This is still read-only.
- No `INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES, TRIGGER, CREATE ROUTINE, ALTER ROUTINE, EVENT, GRANT OPTION, SUPER, PROCESS, RELOAD, SHUTDOWN, FILE` etc.

### Why these are needed
| Privilege/object | Why |
|---|---|
| `SELECT` on `job_postings` | Dedupe column/index context and duplicate/null aggregate checks (D4-D6/E1). |
| `SELECT` on `job_ingestion_locks` / `job_ingestion_runs` | Optional row-level sanity only if DBA approves; structure is read via information_schema. Not required by current script. |
| `SELECT` on `flyway_schema_history` | Flyway status/failures/V1/checksum inspection (B1-B3/E2). |
| `SELECT` on target schema (DBA-approved scope) | Ensures information_schema shows columns/statistics for owned/visible tables; avoids missing-metadata false negatives. |
| TLS client access | Protects credentials and data in transit. |

### Privileges that must be absent
All mutation/admin privileges, including: `INSERT, UPDATE, DELETE, CREATE, DROP, ALTER, INDEX, TRUNCATE` (DDL), `GRANT`, `SUPER`, `FILE`, `PROCESS`, `RELOAD`, `SHUTDOWN`, `REPLICATION *`, event/routine admin.

## 3. Aiven dashboard / DBA setup instructions (generic; follow current Aiven UI/docs)

1. **Identify correct service:** Sign in to Aiven Console (authorized owner only). Confirm the correct **project** and **MySQL service** for SRH CodeVerse production with the service owner. Confirm host/port/db name match the intended production environment (never by guessing).
2. **Confirm production identity:** With DBA/owner, confirm database name and environment (production, not staging/dev). Record identity only as non-secret metadata in the inspection report.
3. **Create dedicated read-only user (DBA/owner action):** Use Aiven's approved user/admin workflow for the MySQL service (Aiven UI/CLI/API as authorized). Create a dedicated user named for purpose (e.g. `cv_preflight_ro`) â€” do not reuse app/admin credentials.
4. **Grant minimum permissions:** DBA grants read-only SELECT scope required above on the intended database. Use Aiven/MySQL-supported grant mechanism; verify with DBA.
5. **Confirm no mutation privileges:** DBA reviews grants and confirms no write/DDL/admin privileges.
6. **Require TLS/SSL:** Obtain Aiven service CA/certificate bundle from Aiven Console service overview/connection information (authorized user). Use TLS; verify certificate where supported.
7. **Store credentials securely:** Store username/password/host/port/db/CA path in a local secret manager or protected credential file outside the repo. Do not commit.
8. **Handoff:** Provide operator only the minimum connection details via an approved secure channel (not chat). Operator confirms identity before running checks.

*Note: Aiven UI labels/options may change; follow Aiven's current official documentation and your DBA's approved process.*

## 4. Secure local connection instructions

### General rules
- Use TLS/SSL. Do not use `--ssl-mode=DISABLED` or disable certificate verification.
- Do not put passwords in command arguments (`-pPASSWORD` is forbidden).
- Do not place secrets in shell history, repo files, or chat.
- Prefer a local secret manager or MySQL protected option file with strict permissions.

### MySQL Workbench
1. Create a new connection profile named clearly (e.g. `SRH-Aiven-PROD-READONLY`).
2. Set hostname, port, username, default schema from the authorized secure handoff.
3. Store password in OS/workbench secure vault (not plain text file in repo).
4. SSL tab: require SSL; provide CA file from Aiven; use verification mode that validates server certificate (Workbench: "Require and Verify CA/Identity" as supported by your version/cert).
5. Test connection; confirm it reaches intended DB.
6. Keep the connection read-only by practice and by DB grants.

### MySQL CLI (safe pattern)
1. Store connection params in a protected option file outside the repo (e.g. user profile directory), permissions readable only by current user.
2. Use `mysql --defaults-extra-file="<protected-path>" --ssl-mode=VERIFY_IDENTITY` (or the strongest mode supported by your client/cert setup). Do not include password on command line.
3. Alternatively use `mysql_config_editor` where available (local credential store) â€” do not print stored secrets.
4. Avoid commands that embed secrets in history. On PowerShell, do not pass password as argument.
5. After connect, run only `production-read-only-sql-checks.sql`.

### Approved local secret manager
- Store host/port/db/user/password/CA path in OS secret manager (Windows Credential Manager / macOS Keychain / Linux secret service) or enterprise vault.
- Retrieve into session only when needed; never echo values.

## 5. Least-privilege verification (authorized DBA/operator)

Verify before running inspection:
- [ ] Connection reaches intended production service/database.
- [ ] TLS active (`SHOW STATUS LIKE 'Ssl_cipher';` returns non-empty) â€” read-only.
- [ ] `SELECT DATABASE();` matches intended DB.
- [ ] `SELECT CURRENT_USER(), USER();` shows dedicated read-only user.
- [ ] Read-only checks in `production-read-only-sql-checks.sql` run successfully.
- [ ] Grants show only required SELECT scope (`SHOW GRANTS;` reviewed by DBA/operator; do not paste secrets).
- [ ] No write/DDL/admin grants present.
- [ ] DBA confirms account cannot mutate schema/data or run migrations.

Do **not** test denied privileges by attempting destructive statements.

## 6. Safe execution workflow (Milestone 7B handoff)
1. Authorized operator configures secure local credentials (outside repo).
2. Confirm target DB identity (host/db/service name via secure handoff).
3. Run `backend/src/main/resources/schema/production-read-only-sql-checks.sql` read-only.
4. Capture non-sensitive outputs (no secrets, no job descriptions, no personal data; duplicate query returns only dedupe_key/count).
5. Update `backend/src/main/resources/schema/production-database-inspection-report.md` with VERIFIED/NOT VERIFIED/BLOCKED/NOT APPLICABLE.
6. Report schema mismatches, duplicate keys, Flyway status, and blockers.
7. Stop for review. No migration/baseline/deploy/enablement.

## 7. Troubleshooting
- **TLS/cert error:** confirm Aiven CA file is the correct current CA; use supported TLS mode; do not disable verification.
- **Access denied to table:** DBA must grant SELECT on required schema/table; re-check target DB name.
- **information_schema missing rows:** metadata visibility depends on privileges; ensure SELECT on target tables/schema.
- **`flyway_schema_history` missing:** report as finding (not an error to "fix"); do not create it.
- **Wrong DB:** stop immediately; do not run remaining checks.
- **Client prompts password on command line:** use option file/secret manager; never `-p<password>`.

## 8. External prerequisites still outstanding
- Authorized DBA/owner to create/approve read-only Aiven MySQL user.
- Secure credential handoff channel.
- Confirmation of intended production DB identity.
- Authorized operator machine with MySQL client/Workbench and secret storage.
