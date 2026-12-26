# Redis + Caffeine Hybrid Cache — Deployment & Phase 1 Verification Guide

This guide configures the optional L2 Redis cache in **SRH CodeVerse** using environment variables only (no secrets in Git, no changes required for single-instance local dev).

## 1. Environment Variables

| Variable | Default | Production Recommendation |
|---|---|---|
| `CACHE_ENABLED` | `true` | `true` |
| `CACHE_KEY_NAMESPACE` | `srhcv:v1` | Bump on breaking DTO changes (e.g. `srhcv:v2`) |
| `REDIS_ENABLED` | `false` | `true` only after Redis instance is provisioned |
| `REDIS_HOST` | *(blank)* | Managed Redis hostname (Render Key Value / Upstash / Redis Cloud) |
| `REDIS_PORT` | `6379` | Provider TLS port |
| `REDIS_USERNAME` | *(blank)* | Provider ACL username (if required) |
| `REDIS_PASSWORD` | *(blank)* | Provider secret (set in Render Secrets only) |
| `REDIS_DATABASE` | `0` | `0` |
| `REDIS_SSL_ENABLED` | `false` | `true` for external TLS endpoints |
| `REDIS_CONNECT_TIMEOUT` | `2s` | `2s` |
| `REDIS_TIMEOUT` | `1s` | `1s` |
| `REDIS_FAILURE_COOLDOWN` | `30s` | `30s` (circuit breaker falls back to L1/DB) |
| `REDIS_INVALIDATION_CHANNEL` | `srhcv:cache:invalidation` | Keep consistent across all instances |

## 2. Cache Regions & TTLs

| Region | L1 (Caffeine) | L2 (Redis) | Scope / Safety |
|---|---|---|---|
| `publicCourseCatalog` | 2m (max 16) | 4m | Public metadata only (`progressPercent = 0`) |
| `publicCourseDetail` | 2m (max 200) | 8m | Public course metadata only |
| `publicCourseCategories` | 15m (max 16) | 45m | Public categories |
| `publicProblemCatalog` | 2m (max 16) | 3m | Public metadata only (`solved = false`) |
| `publicProblemDetail` | 2m (max 500) | 8m | Public statement/examples (no hints, no hidden tests) |
| `publicProblemMetadata` | 15m (max 32) | 45m | Public topics/difficulties |
| `publicLeaderboard` | 30s (max 4) | 60s | Shared leaderboard |
| `publicDailyChallenge` | 30s (max 8) | 60s | Shared challenge (`solvedToday` computed live) |
| `publicSearch` | 30s (max 200) | 60s | Bounded SHA-256 search keys |
| `dashboardStudent` | 30s (max 1000) | 90s | Strictly keyed by `dashboard:student:{userId}` |
| `dashboardTrainer` | 30s (max 200) | 90s | Strictly keyed by `dashboard:trainer:{userId}` |
| `learningProgress` | 30s (max 1000) | 60s | Strictly keyed by `progress:{userId}:{slug}` |

**Never cached:** payment state, entitlements, gated lesson bodies, hidden test cases, solutions, submission ownership, active execution status, or security permissions.

## 3. Variable-Key Region Invalidation Trade-off

To avoid blocking `KEYS *` / `SCAN` commands on production Redis:
- Exact known keys (`slug`, `problemId`, `all`, `today`, `dashboard:student:{userId}`, `dashboard:trainer:{userId}`) are explicitly deleted via `DEL`.
- Variable-key regions (`publicSearch`, bulk `dashboardTrainer`) evict L1 immediately via Redis Pub/Sub and expire in L2 via short TTLs (60–90s).

## 4. Windows PowerShell Verification Commands

Run from the repository root (requires JDK 21 and Docker for the Testcontainers test):

```powershell
# 1. Full backend unit/integration suite (skips Testcontainers if Docker is off)
Set-Location backend
.\mvnw.cmd -s settings.xml clean test

# 2. Targeted cache unit tests + optional Redis 7 Testcontainers test
.\mvnw.cmd -s settings.xml test -Dtest=HybridCacheServiceTest,CacheInvalidationServiceTest,RedisHybridCacheIntegrationTest

# 3. Optional local Redis for manual testing
docker run --name srhcv-redis -p 6379:6379 -d redis:7-alpine
```

## 5. Before/After SQL & Latency Measurement (Staging / Local)

Run before and after applying `backend/src/main/resources/schema/performance-indexes.sql`:

```sql
EXPLAIN SELECT * FROM submissions WHERE student_id = 1 ORDER BY submitted_at DESC LIMIT 20;
EXPLAIN SELECT * FROM payment_orders WHERE user_id = 1 ORDER BY created_at DESC;
EXPLAIN SELECT * FROM problems WHERE difficulty = 'EASY' AND topic = 'Arrays';
EXPLAIN SELECT * FROM courses WHERE published = 1 AND course_type = 'FREE' AND archived = 0;
```

Check Actuator health and privacy-safe cache metrics (admin token required for `/actuator/metrics/**`):

```powershell
curl.exe -i https://<your-backend-host>/actuator/health
curl.exe -i -H "Authorization: Bearer <ADMIN_JWT>" https://<your-backend-host>/actuator/metrics/codeverse.cache.l1.hits
```
