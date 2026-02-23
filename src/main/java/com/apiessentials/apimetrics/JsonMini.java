package com.apiessentials.apimetrics;

import java.util.*;

public final class JsonMini {
  private JsonMini(){}

  public static ApiMetricsController.DbRequest parseDbRequest(String json){
    ApiMetricsController.DbRequest r = new ApiMetricsController.DbRequest();
    // extremely small/naive: expects flat JSON with string values for target/query
    // Example: {"target":"postgres","query":"aem:SELECT now()"}
    Map<String,String> m = parseFlatStringMap(json);
    r.target = m.getOrDefault("target", "");
    r.query = m.getOrDefault("query", "");
    return r;
  }

  private static Map<String,String> parseFlatStringMap(String json){
    String s = json.trim();
    Map<String,String> out = new HashMap<>();
    if (!s.startsWith("{") || !s.endsWith("}")) return out;
    s = s.substring(1, s.length()-1);

    // split on commas not in quotes (naive but ok for our limited use)
    List<String> parts = new ArrayList<>();
    StringBuilder cur = new StringBuilder();
    boolean inQ = false;
    for (int i=0;i<s.length();i++){
      char c = s.charAt(i);
      if (c=='"' && (i==0 || s.charAt(i-1)!='\\')) inQ = !inQ;
      if (c==',' && !inQ){
        parts.add(cur.toString()); cur.setLength(0);
      } else {
        cur.append(c);
      }
    }
    if (cur.length()>0) parts.add(cur.toString());

    for (String p : parts){
      int idx = p.indexOf(':');
      if (idx<0) continue;
      String k = unquote(p.substring(0, idx).trim());
      String v = unquote(p.substring(idx+1).trim());
      if (!k.isEmpty()) out.put(k, v);
    }
    return out;
  }

  private static String unquote(String s){
    String t = s.trim();
    if (t.startsWith(""") && t.endsWith(""") && t.length()>=2){
      t = t.substring(1, t.length()-1);
      t = t.replace("\\"", """);
      t = t.replace("\\n", "\n");
      t = t.replace("\\t", "\t");
      t = t.replace("\\r", "\r");
      t = t.replace("\\\\", "\\");
    }
    return t;
  }

  public static boolean isEmptyResult(Object v){
    if (v == null) return true;
    if (v instanceof CharSequence cs) return cs.toString().trim().isEmpty();
    if (v instanceof Collection<?> c) return c.isEmpty();
    if (v instanceof Map<?,?> m) return m.isEmpty();
    return false;
  }

  public static String toJson(Object v){
    // Minimal JSON serializer for Maps/Lists/Strings/Numbers/Booleans/null
    StringBuilder sb = new StringBuilder();
    writeJson(sb, v);
    return sb.toString();
  }

  private static void writeJson(StringBuilder sb, Object v){
    if (v == null){ sb.append("null"); return; }
    if (v instanceof String s){ sb.append('"').append(escape(s)).append('"'); return; }
    if (v instanceof CharSequence cs){ sb.append('"').append(escape(cs.toString())).append('"'); return; }
    if (v instanceof Number || v instanceof Boolean){ sb.append(v.toString()); return; }
    if (v instanceof Map<?,?> m){
      sb.append('{');
      boolean first = true;
      for (var e : m.entrySet()){
        if (!first) sb.append(',');
        first = false;
        sb.append('"').append(escape(String.valueOf(e.getKey()))).append('"').append(':');
        writeJson(sb, e.getValue());
      }
      sb.append('}');
      return;
    }
    if (v instanceof Iterable<?> it){
      sb.append('[');
      boolean first = true;
      for (Object x : it){
        if (!first) sb.append(',');
        first = false;
        writeJson(sb, x);
      }
      sb.append(']');
      return;
    }
    // fallback
    sb.append('"').append(escape(String.valueOf(v))).append('"');
  }

  private static String escape(String s){
    StringBuilder out = new StringBuilder(s.length()+16);
    for (int i=0;i<s.length();i++){
      char c = s.charAt(i);
      switch (c){
        case '"' -> out.append("\\"");
        case '\\' -> out.append("\\\\");
        case '\n' -> out.append("\\n");
        case '\r' -> out.append("\\r");
        case '\t' -> out.append("\\t");
        default -> {
          if (c < 0x20) out.append(String.format("\\u%04x", (int)c));
          else out.append(c);
        }
      }
    }
    return out.toString();
  }
}
