# java-api-metrics

A small, importable Java library (Spring Boot friendly) that registers **Prometheus metrics**, **health/readiness**, **build info**, and a secure **DB diagnostics** endpoint under:

`/aem/...`

## Endpoints

Mounted under `/aem`:

- `GET  /aem/metrics` — Prometheus scrape endpoint
- `GET  /aem/health` — summarized health (live + ready)
- `GET  /aem/health/live` — liveness
- `GET  /aem/health/ready` — readiness (DB pings + provider pings)
- `GET  /aem/buildinfo` — service/version/commit/buildtime
- `POST /aem/db` — connectivity (empty body) OR secure query execution (guarded)
- `GET  /aem/` — index of routes

## Install (Maven)

Publish the jar to your internal Maven repo, then:

```xml
<dependency>
  <groupId>com.apiessentials</groupId>
  <artifactId>java-api-metrics</artifactId>
  <version>2.1.3</version>
</dependency>
```

## Quick start (Spring Boot)

```java
// In your application config
@Bean
public ApiMetricsConfig apiMetricsConfig() {
  return ApiMetricsConfig.builder()
    .serviceName("service-name")
    .version(System.getenv().getOrDefault("APP_VERSION", "dev"))
    .commit(System.getenv().getOrDefault("GIT_SHA", ""))
    .buildTime(System.getenv().getOrDefault("BUILD_TIME", ""))
    .allowDbQuery(false) // SAFE DEFAULT
    .build();
}
```

Ensure Spring component scanning finds the library (default with dependency). The library auto-registers routes.

## DB query rules

- **Empty body** => connectivity JSON (200/503).
- **Payload supplied and allowDbQuery=false** => **404**
- Queries must start with `aem:` (case-insensitive). Prefix is stripped before validation/execution.
- Read-only statements only (SELECT/WITH/SHOW/DESCRIBE/DESC/EXPLAIN).
- Mutating keywords, multi-statement, or invalid => **404**
- If query errors or returns zero rows => **404**

## Providers

Register additional targets by wiring a `Map<String, DiagnosticsProvider>` into config.

```java
config.getProviders().put("redis", new RedisProvider(redisClient));
```

Provider methods:
- `ping()` throws on failure
- `query(String q)` returns JSON-serializable object

## Versioning

Set the library version in `pom.xml` before publishing (and tag releases in Git).
