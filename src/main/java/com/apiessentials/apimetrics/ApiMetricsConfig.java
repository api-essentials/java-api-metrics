package com.apiessentials.apimetrics;

import javax.sql.DataSource;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ApiMetricsConfig {
  private String serviceName = "service";
  private String version = "";
  private String commit = "";
  private String buildTime = "";
  private String basePath = "/aem";

  private DataSource postgres;
  private DataSource clickhouse;

  private boolean allowDbQuery = false;
  private int maxRows = 200;
  private long pingTimeoutMs = 1000;
  private long queryTimeoutMs = 5000;

  private Map<String, DiagnosticsProvider> providers = new ConcurrentHashMap<>();

  public static Builder builder() { return new Builder(); }

  public static final class Builder {
    private final ApiMetricsConfig cfg = new ApiMetricsConfig();
    public Builder serviceName(String v){ cfg.serviceName=v; return this; }
    public Builder version(String v){ cfg.version=v; return this; }
    public Builder commit(String v){ cfg.commit=v; return this; }
    public Builder buildTime(String v){ cfg.buildTime=v; return this; }
    public Builder basePath(String v){ cfg.basePath=v; return this; }
    public Builder postgres(DataSource v){ cfg.postgres=v; return this; }
    public Builder clickhouse(DataSource v){ cfg.clickhouse=v; return this; }
    public Builder allowDbQuery(boolean v){ cfg.allowDbQuery=v; return this; }
    public Builder maxRows(int v){ cfg.maxRows=v; return this; }
    public Builder pingTimeoutMs(long v){ cfg.pingTimeoutMs=v; return this; }
    public Builder queryTimeoutMs(long v){ cfg.queryTimeoutMs=v; return this; }
    public Builder providers(Map<String, DiagnosticsProvider> v){ cfg.providers = v; return this; }
    public ApiMetricsConfig build(){ return cfg; }
  }

  public String getServiceName(){ return serviceName; }
  public String getVersion(){ return version; }
  public String getCommit(){ return commit; }
  public String getBuildTime(){ return buildTime; }
  public String getBasePath(){ return normalizeBasePath(basePath); }

  public DataSource getPostgres(){ return postgres; }
  public DataSource getClickhouse(){ return clickhouse; }

  public boolean isAllowDbQuery(){ return allowDbQuery; }
  public int getMaxRows(){ return maxRows; }
  public long getPingTimeoutMs(){ return pingTimeoutMs; }
  public long getQueryTimeoutMs(){ return queryTimeoutMs; }

  public Map<String, DiagnosticsProvider> getProviders(){ return providers; }

  private static String normalizeBasePath(String p){
    if (p == null || p.isBlank()) return "/aem";
    String t = p.trim();
    while (t.endsWith("/")) t = t.substring(0, t.length()-1);
    if (t.isEmpty()) return "/aem";
    if (!t.startsWith("/")) t = "/" + t;
    return t;
  }
}
