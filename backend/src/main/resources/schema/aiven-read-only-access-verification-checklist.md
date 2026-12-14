# Aiven Read-Only Access Verification Checklist (Milestone 7B-1)

Use this checklist only after an authorized DBA/owner provisions the dedicated read-only account and provides connection details through a secure channel. **Do not paste secrets into chat or repo.**

## A. Authorization / scope
- [ ] Authorized owner/DBA approved production read-only inspection.
- [ ] Correct Aiven project identified.
- [ ] Correct Aiven MySQL service identified (production SRH CodeVerse).
- [ ] Correct database name confirmed with owner/DBA.
- [ ] Inspection window/change communication agreed (read-only, but production).

## B. Dedicated least-privilege account
- [ ] Dedicated user created for this inspection (not app/admin/shared user).
- [ ] Account scope limited to intended database.
- [ ] Account has SELECT needed for `production-read-only-sql-checks.sql` objects (`job_postings`, `flyway_schema_history` if present, ingestion tables metadata visibility as needed).
- [ ] Account has no `INSERT` privilege.
- [ ] Account has no `UPDATE` privilege.
- [ ] Account has no `DELETE` privilege.
- [ ] Account has no `CREATE` privilege.
- [ ] Account has no `ALTER` privilege.
- [ ] Account has no `DROP` privilege.
- [ ] Account has no `TRUNCATE`/DDL admin capability.
- [ ] Account has no `GRANT OPTION` / admin/super/file/process/reload privileges.
- [ ] DBA reviewed effective grants.

## C. Secure credential handling
- [ ] Credentials received via approved secure channel (not chat/email plaintext ticket).
- [ ] No password/token/cert/connection string stored in Git or repo files.
- [ ] No `.env` credential file created in repo.
- [ ] Credentials stored in local secret manager / protected option file with restricted permissions.
- [ ] CA certificate stored locally outside repo with restricted permissions.
- [ ] Terminal history does not contain password.

## D. TLS / connection security
- [ ] TLS/SSL enabled.
- [ ] CA certificate configured.
- [ ] Certificate verification enabled (no disabled verification).
- [ ] Connection tested successfully over TLS.
- [ ] `Ssl_cipher` (or equivalent evidence) confirms encrypted session.

## E. Identity / target verification
- [ ] Connected host/service matches intended production Aiven MySQL.
- [ ] `SELECT DATABASE()` returns intended production database.
- [ ] `SELECT @@version` confirms expected MySQL 8.4 family (record actual).
- [ ] `CURRENT_USER()` is the dedicated read-only inspection user.
- [ ] No uncertainty about target identity (if uncertain: STOP).

## F. Read-only inspection readiness
- [ ] `production-read-only-sql-checks.sql` reviewed as non-mutating.
- [ ] Operator can run SELECT queries.
- [ ] `information_schema` metadata visible for required tables.
- [ ] `flyway_schema_history` readable if present.
- [ ] `job_postings` aggregate duplicate check readable.
- [ ] Output capture path is local and does not expose secrets.

## G. Mutation safety
- [ ] No Flyway migrate/baseline/repair command prepared for execution.
- [ ] No DDL/DML scripts open for execution.
- [ ] Workbench/CLI session configured for manual read-only use.
- [ ] Operator understands to stop on unexpected identity/schema/duplicate findings.

## H. Milestone 7B handoff
- [ ] Preflight checklist reviewed (`production-preflight-checklist.md`).
- [ ] Run read-only SQL checks and archive non-sensitive output.
- [ ] Update `production-database-inspection-report.md` with actual evidence.
- [ ] Report schema mismatches, duplicate dedupe keys, Flyway status, blockers.
- [ ] Stop for review before any migration/deploy/config/enablement decision.