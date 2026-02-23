package com.apiessentials.apimetrics;

import io.micrometer.prometheus.PrometheusMeterRegistry;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.*;

@RestController
public class ApiMetricsController {

  private final ApiMetricsConfig cfg;
  private final PrometheusMeterRegistry prom;

  public ApiMetricsController(ApiMetricsConfig cfg, PrometheusMeterRegistry prom){
    this.cfg = cfg;
    this.prom = prom;
  }

  @GetMapping(path = "${api.metrics.base-path:/aem}/", produces = MediaType.APPLICATION_JSON_VALUE)
  public Map<String,Object> index(){
    String b = cfg.getBasePath();
    return Map.of(
        "ok", true,
        "service", cfg.getServiceName(),
        "routes", List.of(
            b + "/metrics",
            b + "/health",
            b + "/health/live",
            b + "/health/ready",
            b + "/buildinfo",
            b + "/db"
        )
    );
  }

  @GetMapping(path = "${api.metrics.base-path:/aem}/metrics", produces = MediaType.TEXT_PLAIN_VALUE)
  public String metrics(){
    return prom.scrape();
  }

  @GetMapping(path = "${api.metrics.base-path:/aem}/buildinfo", produces = MediaType.APPLICATION_JSON_VALUE)
  public Map<String,Object> buildinfo(){
    return new LinkedHashMap<>(){{
      put("ok", true);
      put("service", cfg.getServiceName());
      put("version", cfg.getVersion());
      put("commit", cfg.getCommit());
      put("build_time", cfg.getBuildTime());
      put("timestamp", Instant.now().toString());
    }};
  }

  @GetMapping(path = "${api.metrics.base-path:/aem}/health/live", produces = MediaType.APPLICATION_JSON_VALUE)
  public Map<String,Object> live(){
    return Map.of("ok", true, "live", true, "timestamp", Instant.now().toString());
  }

  @GetMapping(path = "${api.metrics.base-path:/aem}/health/ready", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Map<String,Object>> ready(){
    Map<String,Object> r = readiness();
    boolean ok = Boolean.TRUE.equals(r.get("ok"));
    return ResponseEntity.status(ok ? 200 : 503).body(r);
  }

  @GetMapping(path = "${api.metrics.base-path:/aem}/health", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Map<String,Object>> health(){
    Map<String,Object> r = readiness();
    boolean ok = Boolean.TRUE.equals(r.get("ok"));
    Map<String,Object> out = new LinkedHashMap<>();
    out.put("ok", ok);
    out.put("live", true);
    out.put("ready", r);
    out.put("timestamp", Instant.now().toString());
    return ResponseEntity.status(ok ? 200 : 503).body(out);
  }

  public static final class DbRequest {
    public String target;
    public String query;
  }

  @PostMapping(path = "${api.metrics.base-path:/aem}/db", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Map<String,Object>> db(@RequestBody(required = false) String body){
    String b = body == null ? "" : body.trim();

    // empty => connectivity (even if allowDbQuery=false)
    if (b.isEmpty()){
      Map<String,Object> r = readiness();
      boolean ok = Boolean.TRUE.equals(r.get("ok"));
      return ResponseEntity.status(ok ? 200 : 503).body(r);
    }

    // payload but disabled => 404
    if (!cfg.isAllowDbQuery()){
      return ResponseEntity.status(404).body(Map.of("ok", false));
    }

    DbRequest req;
    try {
      // very small parser: accept {"target":"..","query":".."} otherwise treat body as raw query
      if (b.startsWith("{")){
        req = JsonMini.parseDbRequest(b);
      } else {
        req = new DbRequest();
        req.query = b;
      }
    } catch (Exception e){
      req = new DbRequest();
      req.query = b;
    }

    String q = req.query == null ? "" : req.query.trim();
    if (q.isEmpty()){
      return ResponseEntity.status(404).body(Map.of("ok", false));
    }

    String stripped = SqlGuard.stripAemPrefixOrNull(q);
    if (stripped == null){
      return ResponseEntity.status(404).body(Map.of("ok", false));
    }
    if (SqlGuard.isMutatingOrDangerous(stripped)){
      return ResponseEntity.status(404).body(Map.of("ok", false));
    }

    String target = (req.target == null ? "" : req.target.trim().toLowerCase(Locale.ROOT));
    if (target.isEmpty()) target = "postgres";
    if (target.equals("pg")) target = "postgres";
    if (target.equals("ch")) target = "clickhouse";

    try {
      Object resultObj;
      List<String> cols = List.of();
      List<Map<String,Object>> rows = List.of();

      if (target.equals("postgres") || target.equals("clickhouse")){
        DataSource ds = target.equals("postgres") ? cfg.getPostgres() : cfg.getClickhouse();
        if (ds == null) return ResponseEntity.status(404).body(Map.of("ok", false));

        JdbcQuery.QueryResult qr = JdbcQuery.query(ds, stripped, cfg.getMaxRows());
        cols = qr.columns();
        rows = qr.rows();
        if (cols.isEmpty() || rows.isEmpty()){
          return ResponseEntity.status(404).body(Map.of("ok", false));
        }
        String resultsJson = JsonMini.toJson(rows);

        Map<String,Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("target", target);
        out.put("query", stripped);
        out.put("columns", cols);
        out.put("row_count", rows.size());
        out.put("rows", rows);
        out.put("results_json", resultsJson);
        out.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(out);
      }

      DiagnosticsProvider p = cfg.getProviders().get(target);
      if (p == null) return ResponseEntity.status(404).body(Map.of("ok", false));

      resultObj = p.query(stripped);
      if (JsonMini.isEmptyResult(resultObj)){
        return ResponseEntity.status(404).body(Map.of("ok", false));
      }

      String resultsJson = JsonMini.toJson(resultObj);
      Map<String,Object> out = new LinkedHashMap<>();
      out.put("ok", true);
      out.put("target", target);
      out.put("query", stripped);
      out.put("result", resultObj);
      out.put("results_json", resultsJson);
      out.put("timestamp", Instant.now().toString());
      return ResponseEntity.ok(out);

    } catch (Exception e){
      return ResponseEntity.status(404).body(Map.of("ok", false));
    }
  }

  private Map<String,Object> readiness(){
    Map<String,Object> resp = new LinkedHashMap<>();
    resp.put("ok", true);
    resp.put("service", cfg.getServiceName());
    resp.put("timestamp", Instant.now().toString());

    Map<String,Object> pg = connectivity(cfg.getPostgres());
    Map<String,Object> ch = connectivity(cfg.getClickhouse());
    resp.put("postgres", pg);
    resp.put("clickhouse", ch);

    if (cfg.getProviders() != null && !cfg.getProviders().isEmpty()){
      Map<String,Object> prov = new LinkedHashMap<>();
      for (var e : cfg.getProviders().entrySet()){
        prov.put(e.getKey(), providerConnectivity(e.getValue()));
      }
      resp.put("providers", prov);
    }

    boolean ok = true;
    ok = ok && !(Boolean.TRUE.equals(pg.get("configured")) && !Boolean.TRUE.equals(pg.get("ok")));
    ok = ok && !(Boolean.TRUE.equals(ch.get("configured")) && !Boolean.TRUE.equals(ch.get("ok")));
    if (resp.containsKey("providers")){
      Map<?,?> pm = (Map<?,?>) resp.get("providers");
      for (Object v : pm.values()){
        Map<?,?> m = (Map<?,?>) v;
        boolean configured = Boolean.TRUE.equals(m.get("configured"));
        boolean okv = Boolean.TRUE.equals(m.get("ok"));
        if (configured && !okv){ ok = false; break; }
      }
    }
    resp.put("ok", ok);
    return resp;
  }

  private Map<String,Object> connectivity(DataSource ds){
    if (ds == null) return Map.of("configured", false);
    try (var c = ds.getConnection()){
      // best-effort validation without depending on driver-specific ping
      boolean valid = c.isValid((int) Math.max(1, cfg.getPingTimeoutMs()/1000));
      if (!valid) return Map.of("configured", true, "ok", false, "error", "connection not valid");
      return Map.of("configured", true, "ok", true);
    } catch (Exception e){
      return Map.of("configured", true, "ok", false, "error", e.getMessage());
    }
  }

  private Map<String,Object> providerConnectivity(DiagnosticsProvider p){
    if (p == null) return Map.of("configured", false);
    try {
      p.ping();
      return Map.of("configured", true, "ok", true);
    } catch (Exception e){
      return Map.of("configured", true, "ok", false, "error", e.getMessage());
    }
  }
}
