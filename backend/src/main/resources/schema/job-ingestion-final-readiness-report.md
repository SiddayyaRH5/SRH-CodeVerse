# Job Ingestion Final Readiness Report (Phase 6C-20 + 6C-21)

**Date:** 2026-12-14 (local audit date)
**Repository:** `SiddayyaRH5/SRH-CodeVerse` (local worktree)
**Branch:** `feature/automated-job-discovery`
**HEAD:** `033416f3b37797ed87fa5464eb98b809ab2eade2` (unchanged)
**Scope:** Local inspection, local fixes, local/disposable-MySQL verification only. No production access, no production migration, no production bootstrap, no ingestion activation.

## 1. Executive verdict

**PASS WITH BLOCKERS** â€” Core implementation is verified, but specific prerequisites remain unresolved.

Core L1â€“L5 locking/protected-write behavior, Flyway V1 ingestion migration, bootstrap/authorization controls, and activation-safety guards are locally verified (including real MySQL 8.4 / two independent JVM processes). The feature is **not** production-ready to enable until the production-schema/migration, dedupe-index, config/secret, provider, and operational blockers below are resolved under authorized access.

## 2. Phase completion matrix

| Phase | Scope | Status | Evidence |
|---|---|---|---|
| L1â€“L5 | Distributed lock and protected writes | Verified locally | 6C-17/18/18A evidence retained; targeted lock/heartbeat/write/expiry suites PASS; 2-process MySQL harness PASS (4/4); external MySQL 8.4.13 PASS (13/13). |
| 6C-12â€“18A | Lock, heartbeat, recovery and multi-process verification | Verified locally | `JobIngestionLockIntegrationTest` 19/19, `JobIngestionHeartbeatRecoveryTest` 9/9, `JobIngestionHeartbeatIntegrationTest` 2/2, `JobIngestionLockMySqlIntegrationTest` 2/2, `JobIngestionWriteMySqlIntegrationTest` 12/12, `MultiProcessLockVerificationTest` 4/4, external MySQL 13/13. |
| 6C-19 | Explicit schema migration | Verified locally (scoped) | Flyway V1 + migration tests PASS (6/6). Fresh/adoption/conflict/bad-migration paths verified on disposable MySQL 8.4. Compatibility test PASS (1/1). Dedupe-index fresh-DB gap guarded by runtime schema guard + documented adoption procedure. |
| 6C-20 | Configuration, bootstrap and authorization | Verified locally with small safe fixes | Config/bootstrap/auth audited; gaps fixed locally (configurable target email, enabled-by-default-false ingestion/expiry flags, dedupe-index schema guard, auth test coverage). Bootstrap tests 13/13 total (8 integration + 5 unit), activation-safety 3/3, ingestion auth test expanded. |
| 6C-21 | Final readiness assessment | Complete (this report) | Full backend 489 tests, 6 failures, 0 errors, 13 skipped; failures are only known `ExecutionServiceTest` Docker baseline. |

## 3. Configuration matrix (audited)

| Setting | Current default | Production requirement | Validation | Risk |
|---|---|---|---|---|
| `job.ingestion.enabled` (`JOB_INGESTION_ENABLED`) | `false` | Keep `false` until all blockers cleared; enable only by explicit ops action | Boolean flag; scheduled/manual ingestion no-op/reject when false | Low after fix (was missing; scheduled run existed). |
| `job.expiry.enabled` (`JOB_EXPIRY_ENABLED`) | `false` | Enable only with approved schedule/ops | Boolean flag; scheduled expiry no-op when false | Low after fix. |
| `job.ingestion.cron` / `job.expiry.cron` | `0 0 6 * * *` / `0 30 6 * * *` | Confirm schedule with ops | Spring cron expression | Wrong schedule runs at wrong time if enabled. |
| Scheduler timezone | `Asia/Kolkata` (hard-coded in `@Scheduled`) | Must match business expectation | Code-level fixed zone | DST/region mismatch if ops expects UTC. |
| `job.ingestion.ashby-boards` | empty | Explicit `slug:Company` pairs; empty means no source | Parsed; invalid slugs ignored | Empty => no jobs; misconfigured slug => source fetch failure logged. |
| `job.ingestion.lever-boards` | empty | Explicit `slug:Company` pairs | Parsed; invalid slugs ignored | Same. |
| `job.ingestion.lever-api-base` | `https://api.lever.co` | `https://api.lever.co` or `https://api.eu.lever.co` as required | Host-allowlisted by `ProviderHttp`/Lever | Wrong endpoint => fetch failure. |
| `job.ingestion.greenhouse-boards` / feed urls | empty | Only approved sources; feed hosts must be allowlisted | Feed host safety checks exist in source code | Misconfigured feed could be unsafe if allowlist bypassed (reviewed; host safety used). |
| `job.ingestion.lock.lease/heartbeat/retry` | `PT15M` / `PT5M` / `PT10S` | Lease > heartbeat; heartbeat retry small; tune for run duration | ISO-8601 durations | Bad values can cause false expiry or noisy renewals. |
| `spring.flyway.enabled` (`FLYWAY_ENABLED`) | `false` | `true` only for controlled migration path | Spring Flyway property | Enabling on unmapped schema/history can fail startup (fail-safe). |
| `spring.jpa.hibernate.ddl-auto` (`JPA_DDL_AUTO`) | `update` | Keep `update` until full schema is Flyway-covered; do NOT switch global `validate` blindly | Env override | `validate` would break unmigrated app tables. |
| `bootstrap.super-admin.enabled` | `false` | `false` in production except controlled one-time use | Boolean + service checks | Dangerous if enabled with weak/missing secret. |
| `bootstrap.super-admin.target-email` | empty | Required when enabled; exact verified owner email | Required/format-validated when enabled | Mis-targeting prevented by exact match. |
| `bootstrap.super-admin.secret` | empty | Required when enabled; >=16 chars; env secret only | Min length + constant-time compare | Weak/missing secret rejected. |
| `DB_POOL_MAX_SIZE` | `3` | Keep small on Aiven free tier; coordinate with instances | Hikari config | Pool exhaustion under multi-instance load. |
| Resume/provider secrets | empty/defaults | Set via secrets; never logged | Env vars | Secret leak risk if logged (not observed). |

No secret values were inspected or recorded.

## 4. Security findings

### Authentication / authorization

| Method and URL | Authentication | Required roles | Service-level checks | Test evidence |
|---|---|---|---|---|
| `GET /api/admin/jobs/ingestion/status` | JWT required | `SUPER_ADMIN`,`ADMIN`,`ORG_ADMIN` (`@PreAuthorize` + SecurityConfig `/api/admin/**`) | Read-only status | `JobIngestionIntegrationTest#adminEndpointsAreProtected` (STUDENT/TRAINER/anonymous forbidden; ADMIN/ORG_ADMIN/SUPER_ADMIN allowed). |
| `GET /api/admin/jobs/ingestion/runs` | JWT required | same | Read-only run history | Same auth path + `adminCanTriggerIngestionAndSeeRunHistory` (ADMIN). |
| `POST /api/admin/jobs/ingestion/run` | JWT required | same | Manual ingestion gated by `job.ingestion.enabled`; schema guard; distributed lock; ownership-guarded writes | Auth test + run test; activation-safety disabled test (503). |
| `POST /api/admin/jobs/ingestion/expire` | JWT required | same | Expiry runs through conditional status-guarded DB updates; no lock bypass of ownership model | Auth test (ADMIN allowed, STUDENT forbidden). |
| `GET /api/admin/jobs/ingestion/job/{id}/source` | JWT required | same | Read-only posting source metadata; 404 when missing | Covered by class-level security/matcher (no dedicated controller test added; low risk, read-only). |

Findings:
- Anonymous requests rejected (401/unauthorized by Spring Security). Verified.
- STUDENT/TRAINER cannot access admin ingestion endpoints. Verified.
- ORG_ADMIN/ADMIN/SUPER_ADMIN allowed by policy. Verified.
- `/api/admin/**` is protected in `SecurityConfig` and controller has method-level `@PreAuthorize`. No accidental public exposure found.
- No frontend-only authorization.
- No endpoint bypasses lock/ownership checks for protected writes (run goes through `JobIngestionService` lock + guarded write service).

### Bootstrap

- Disabled by default (`bootstrap.super-admin.enabled=false`). Verified.
- Target email is now configurable and validated (`bootstrap.super-admin.target-email`, required/format-checked when enabled). **Local fix applied**.
- Secret required when enabled; min length 16 enforced; constant-time comparison used. Verified.
- Requires verified account evidence (emailVerifiedAt or consumed REGISTRATION OTP or OAuth identity) and no existing SUPER_ADMIN; row locked with `findByUsernameForUpdate`; only role changed. Verified.
- Existing password/username/profile preserved. Verified.
- Repeated startup: service rejects once SUPER_ADMIN exists; runner catches and logs warning (no secret). Verified.
- No secret logged. Runner logs email/previous role only (PII, not secret).

Residual bootstrap risk: production target email/account existence and real secret handling are not verifiable locally.

## 5. Reliability findings

- **Locking:** DB-backed lock row (`job_ingestion_locks`) with MySQL named lock / conditional SQL paths, owner-conditional release/renew, DB clock (`RepositoryDatabaseClock`), lease expiry, heartbeat + retry, ownership-loss handling, shutdown close barrier before release. Verified by integration/MySQL/harness tests.
- **Multi-process:** Two independent JVMs (separate Spring contexts/Hikari/heartbeat executors) against real MySQL 8.4 proved exclusive acquire, denial, no takeover while valid, no stale renewal/takeover/write, heartbeat renewal during provider I/O, abrupt kill + lease-expiry takeover, stale live worker rejection, graceful shutdown/release. Evidence: `MultiProcessLockVerificationTest` 4/4 PASS (includes PHASE18 evidence lines in surefire output/log).
- **Protected writes:** `JobIngestionWriteService` re-checks ownership/lease in write transactions; lock ordering consistent; run start/finalize/fail and job upsert guarded. `JobExpiryService` uses narrow read tx + outside-tx verification + conditional status-guarded update (`applyVerification` only when still PUBLISHED) preventing stale overwrite. Verified by tests.
- **Provider HTTP / transactions:** Provider fetch/verification runs outside DB transactions (heartbeat provider-IO tests, expiry design). No provider HTTP observed inside transaction.
- **Failure handling:** `runIngestion()` suppresses close/release secondary failures behind primary; heartbeat close does not skip owner-conditional release. Verified by lock integration tests.
- **Activation safety:** Ingestion/expiry scheduled execution disabled by default; manual ingestion rejects when disabled. Schema guard blocks ingestion when `job_postings.dedupe_key` unique index is missing. Verified by `JobIngestionActivationSafetyIntegrationTest`.

## 6. Database findings

- Flyway V1 present (`db/migration/mysql/V1__job_ingestion_schema.sql`), MySQL 8.4 / InnoDB / `DATETIME(6)`; creates lock/runs tables idempotently and conditionally creates `uk_job_dedupe` when `job_postings` exists and no unique dedupe index is present.
- `flyway_schema_history` verified in migration tests.
- Existing-schema adoption: blind migrate on non-empty non-baselined DB fails loudly (verified). Safe pattern: baseline version 0 then migrate (V1 executes conditionally/idempotently) after duplicate-key/schema inspection.
- Dedupe-index guarantee: **runtime guard added** (`JobIngestionSchemaGuard`) blocks ingestion unless a unique index on `job_postings.dedupe_key` exists (JDBC metadata check). This is the reliable local fail-closed guarantee. However, on a fresh DB where V1 runs before `job_postings` exists, V1 skips index creation and Hibernate may create it later â€” this is not a reliable migration-time guarantee by itself; guard blocks until index exists. Full app-schema Flyway coverage would be the clean guarantee (broader than this phase).
- Entity compatibility verified for ingestion tables/indexes and protected-write path on migrated MySQL schema.
- Hibernate `ddl-auto=update` remains default; global `validate` remains unsafe until all app tables are covered.

## 7. Provider and scheduler findings

- **Ashby:** public posting API (`api.ashbyhq.com`) allowed host; board config required; compensation only mapped when numeric; missing/invalid records filtered by validation; no production call made.
- **Lever:** public postings API (`api.lever.co` / configurable EU host) allowlisted; board config required; invalid/missing records filtered.
- **Greenhouse/JSON feed:** present in codebase; feed host allowlist/token config exists; not production-verified.
- **Common safety:** `ProviderHttp` uses timeout, no redirects, host validation, max bytes, retry/backoff/Retry-After, 429/5xx handling. No secrets logged by inspected code.
- **Rate limits:** handled partially via retry/backoff/Retry-After; no provider quota dashboard/alerting.
- **Scheduler:** enabled by `@EnableScheduling` but scheduled ingestion/expiry no-op by default flags (local fix). Duplicate runs prevented by DB lock. Missing provider config => no published jobs/errors per source; run may record PARTIAL depending on source behavior.
- **Credentials/connectivity:** cannot be verified locally without real provider board credentials/endpoints; no real provider contact performed.

## 8. Exact test evidence

Commands (PowerShell, workdir `C:\Users\siddu\AppData\Local\Temp\opencode\jobs-worktree\backend`):

```powershell
mvn.cmd -B -q -DskipTests test-compile
mvn.cmd -B "-Dtest=SuperAdminBootstrapServiceTest,SuperAdminBootstrapIntegrationTest,JobIngestionActivationSafetyIntegrationTest,JobIngestionIntegrationTest" test
mvn.cmd -B "-Dtest=JobIngestionSchemaMigrationMySqlIntegrationTest,JobIngestionSchemaMigrationCompatibilityMySqlTest,JobIngestionLockMySqlIntegrationTest,JobIngestionWriteMySqlIntegrationTest" test
mvn.cmd -B "-Dtest=JobIngestionLockServiceTest,JobIngestionLockIntegrationTest,JobIngestionLockLeaseConfigIntegrationTest,JobIngestionHeartbeatIntegrationTest,JobIngestionHeartbeatRecoveryTest,JobIngestionWriteServiceIntegrationTest,JobIngestionIntegrationTest,JobExpiryServiceIntegrationTest,JobIngestionLockMySqlIntegrationTest,JobIngestionWriteMySqlIntegrationTest,JobIngestionActivationSafetyIntegrationTest" test
mvn.cmd -B "-Dtest=JobIngestionLockIntegrationTest" test   # after fixing missing enabled property
mvn.cmd -B "-Dtest=MultiProcessLockVerificationTest" test
# External disposable MySQL 8.4.13 on 127.0.0.1:3307 (docker run mysql:8.4; removed after)
$env:MYSQL_TEST_URL="jdbc:mysql://127.0.0.1:3307/srh_lock_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"; $env:MYSQL_TEST_PW="<redacted>"; cmd /c "C:\Users\siddu\AppData\Local\Temp\opencode\run-external-mysql-test.cmd"
docker rm -f srh-lock-3307
mvn.cmd -B test
```

| Suite | Tests | Failures | Errors | Skipped | Result |
|---|---:|---:|---:|---:|---|
| Focused 6C-20 (bootstrap + activation safety + ingestion auth/integration) | 30 | 0 | 0 | 0 | PASS |
| Migration/schema (MySQL Testcontainers) | 6 | 0 | 0 | 0 | PASS |
| Migration/schema subset rerun in combined batch | 20 | 0 | 0 | 0 | PASS (after test property fix) |
| Targeted lock/heartbeat/write/expiry/safety (H2+MySQL Testcontainers) | 87 | 0 | 0 | 0 | PASS (after one test-property fix) |
| Lock integration rerun (property fix confirmation) | 19 | 0 | 0 | 0 | PASS |
| Two-process MySQL harness | 4 | 0 | 0 | 0 | PASS |
| External disposable MySQL 8.4.13 (`JobIngestionLockExternalMySqlIntegrationTest`) | 13 | 0 | 0 | 0 | PASS |
| Full backend regression | 489 | 6 | 0 | 13 | BUILD FAILURE (known baseline only) |

Known baseline failures only (unchanged, Docker-dependent, not modified):
- `ExecutionServiceTest.executesLinkedListExamplesWithBareMethod`
- `ExecutionServiceTest.executesLinkedListExamplesWithStudentDefinedNodes`
- `ExecutionServiceTest.executesTreeNodeFunctionWithStudentDefinedNodes`
- `ExecutionServiceTest.executesTwoSumFunctionStyleExamples`
- `ExecutionServiceTest.parsesNestedArraysAndStringsContainingCommas`
- `ExecutionServiceTest.preservesPythonAndJavaScriptExecutionPaths`

Skipped (13) = gated external MySQL test in default full-suite run (expected).

## 9. Outstanding blockers

| Blocker | Risk | Why unresolved | Required action | Local vs authorized production |
|---|---|---|---|---|
| Production DB schema/migration not inspected or applied | High | No production Aiven access/credentials; no prod SQL authorized | Run read-only inspection, duplicate-dedupe check, backup, then controlled Flyway adoption per plan | Authorized production access |
| `job_postings.dedupe_key` unique-index guarantee on fresh/prod path not production-verified | High | V1 conditionally skips when `job_postings` absent at migration time; Hibernate may create later but not guaranteed/migration-owned. Runtime guard blocks unsafe ingestion. | Verify/create unique index via controlled migration/adoption; confirm with MySQL metadata before enablement | Local migration design partially done; production verification required |
| Full application schema not Flyway-covered | High | Only ingestion tables covered by V1 | Keep `JPA_DDL_AUTO=update`; do not global-validate. Plan broader schema migrations | Local/prod planning |
| Real provider configuration/credentials/connectivity unverified (Ashby/Lever/feeds) | Medium | No real provider calls/credentials used | Configure approved boards/endpoints/secrets in staging/prod, run controlled smoke fetch | Authorized environment |
| Bootstrap target account not confirmed in production | Medium | No prod DB/user access | Confirm verified owner account exists; set target email/secret only for controlled one-time bootstrap; remove after | Authorized production access |
| No production monitoring/alerts/metrics for ingestion runs/lock/heartbeat | Medium | Code logs exist but ops telemetry not provisioned | Add dashboards/alerts for run failures, lock contention, heartbeat loss, stale RUNNING runs, expiry counts | Ops/prod work |
| Ingestion/expiry remain disabled by default | Low (safe) | Intentional fail-closed | Enable only after all blockers/checks pass | Authorized production config |
| Known ExecutionServiceTest Docker failures (6) | Low for ingestion, existing baseline | Docker/image behavior in test environment; out of scope | Fix separately; do not attribute to ingestion | Local codebase issue |

No destructive data cleanup performed. No automatic duplicate reconciliation.

## 10. Production deployment checklist (documentation only â€” do not execute)

1. **Backup / rollback prep:** take Aiven backup/snapshot; confirm restore point; record app/DB versions.
2. **Read-only schema inspection:** verify `job_postings`, `job_ingestion_locks`, `job_ingestion_runs` existence/columns/types/nullability/PK/UK/indexes/engine/DATETIME(6).
3. **Duplicate-key detection (mandatory):**
   ```sql
   SELECT dedupe_key, COUNT(*) c FROM job_postings WHERE dedupe_key IS NOT NULL GROUP BY dedupe_key HAVING c > 1;
   ```
   If rows return: STOP. Manual reconciliation only (preserve applications/history). No auto-delete.
4. **Flyway adoption/migration:** keep ingestion disabled. For existing non-empty schema, baseline version 0 then migrate V1 (after inspection). Do not blindly migrate non-empty DB without history. For fresh DB, run Flyway but still verify dedupe unique index end-state.
5. **Unique-index verification:** confirm a UNIQUE index on `job_postings(dedupe_key)` exists (MySQL metadata). Do not enable ingestion without it.
6. **Environment config:** set `FLYWAY_ENABLED`/`JPA_DDL_AUTO` per adoption plan (`update` until full schema migrated), set provider boards/hosts only when approved, keep `JOB_INGESTION_ENABLED=false` and `JOB_EXPIRY_ENABLED=false` initially, set lock lease/heartbeat only with reviewed values.
7. **Admin/bootstrap verification:** confirm intended admin accounts/roles exist. If one-time bootstrap is required, use controlled env vars, verified target account, strong secret, then remove bootstrap config.
8. **Provider credentials/connectivity:** verify Ashby/Lever board slugs/endpoints over approved network; confirm no secrets in logs.
9. **Deployment ordering:** deploy code with ingestion disabled -> run/verify migration -> verify schema/indexes -> smoke-test read-only admin status endpoint -> enable expiry/ingestion only after explicit approval.
10. **Read-only smoke tests:** admin status/runs endpoints with authorized admin; confirm no active unintended run; lock row behavior in staging.
11. **Monitoring/recovery:** alert on failed runs, ownership-loss, heartbeat failure, stale RUNNING rows, lock held too long, provider 429/5xx spikes, duplicate-key conflicts.
12. **Explicit approval gate:** obtain explicit approval before setting `JOB_INGESTION_ENABLED=true` / `JOB_EXPIRY_ENABLED=true`.

## 11. Final Git report

- **Branch:** `feature/automated-job-discovery`
- **HEAD:** `033416f3b37797ed87fa5464eb98b809ab2eade2` (unchanged)
- **Starting status (this session):** 14 modified, 22 untracked (including pre-existing 6C-17/18/19 work).
- **Final status:** 14 modified, 25 untracked (pre-existing preserved; this phase added only the files listed below).

**New/modified by this 6C-20/6C-21 local audit (uncommitted):**
- Modified: `backend/src/main/resources/application.properties` (safe default ingestion/expiry/bootstrap config keys; no secrets)
- Modified: `backend/src/main/java/com/srhcodeverse/backend/jobs/service/JobIngestionService.java` (fail-closed `job.ingestion.enabled` gate + dedupe-index schema guard)
- Modified: `backend/src/main/java/com/srhcodeverse/backend/jobs/service/JobExpiryService.java` (fail-closed `job.expiry.enabled` gate for scheduled expiry)
- Modified: `backend/src/main/java/com/srhcodeverse/backend/service/SuperAdminBootstrapService.java` (configurable/validated target email; safe missing-config failure)
- Modified: `backend/src/test/java/com/srhcodeverse/backend/jobs/JobIngestionIntegrationTest.java` (enabled flag for test context + expanded admin/role auth coverage)
- Modified: `backend/src/test/java/com/srhcodeverse/backend/jobs/JobIngestionLockIntegrationTest.java` (enabled flag for test context)
- Modified: `backend/src/test/java/com/srhcodeverse/backend/jobs/JobIngestionHeartbeatIntegrationTest.java` (enabled flag for test context)
- Modified: `backend/src/test/java/com/srhcodeverse/backend/jobs/JobIngestionWriteMySqlIntegrationTest.java` (enabled flag for test context)
- Modified: `backend/src/test/java/com/srhcodeverse/backend/jobs/multiprocess/MultiProcessLockVerificationTest.java` (harness args include enabled/disabled flags)
- Modified: `backend/src/test/java/com/srhcodeverse/harness/HarnessApplication.java` (imports schema guard for harness context)
- Modified: `backend/src/test/java/com/srhcodeverse/backend/service/SuperAdminBootstrapIntegrationTest.java` (configurable target email property)
- Created: `backend/src/main/java/com/srhcodeverse/backend/jobs/service/JobIngestionSchemaGuard.java`
- Created: `backend/src/test/java/com/srhcodeverse/backend/jobs/JobIngestionActivationSafetyIntegrationTest.java`
- Created: `backend/src/test/java/com/srhcodeverse/backend/service/SuperAdminBootstrapServiceTest.java`
- Created: `backend/src/main/resources/schema/job-ingestion-final-readiness-report.md`

**Confirmation:**
- Pre-existing modified/untracked files were preserved.
- No `ExecutionServiceTest` / `DockerExecutionService` changes.
- No commit, push, merge, deployment, or production operation occurred.
- No production Aiven/Render/Vercel access, no production migration/SQL, no production bootstrap, no ingestion activation.
