package com.apiessentials.apimetrics;

import java.util.Locale;
import java.util.regex.Pattern;

public final class SqlGuard {
  private SqlGuard(){}

  private static final Pattern MUTATING =
      Pattern.compile("\\b(insert|update|delete|merge|upsert|replace|truncate|alter|drop|create|grant|revoke|comment|rename|attach|detach|optimize|vacuum|reindex|cluster|analyze|refresh|materialized|set|reset|copy|call|execute|prepare|deallocate|lock|unlock)\\b",
          Pattern.CASE_INSENSITIVE);

  public static String stripAemPrefixOrNull(String q){
    if (q == null) return null;
    String t = q.trim();
    if (t.isEmpty()) return null;
    if (!t.regionMatches(true, 0, "aem:", 0, 4)) return null;
    String rest = t.substring(4).trim();
    return rest.isEmpty() ? null : rest;
  }

  public static boolean isMutatingOrDangerous(String q){
    if (q == null) return true;
    String qq = q.trim();
    if (qq.isEmpty()) return true;

    if (qq.contains(";")){
      int count = 0;
      for (int i=0;i<qq.length();i++) if (qq.charAt(i)==';') count++;
      if (!(count==1 && qq.endsWith(";"))) return true;
      qq = qq.substring(0, qq.length()-1).trim();
      if (qq.isEmpty()) return true;
    }

    String l = qq.toLowerCase(Locale.ROOT);
    if (!(l.startsWith("select") || l.startsWith("with") || l.startsWith("show") || l.startsWith("describe") || l.startsWith("desc") || l.startsWith("explain"))){
      return true;
    }

    // basic line comment stripping for '--'
    StringBuilder sb = new StringBuilder();
    for (String line : qq.split("\\R")){
      int idx = line.indexOf("--");
      sb.append(idx>=0 ? line.substring(0, idx) : line).append("\n");
    }
    String stripped = sb.toString();

    return MUTATING.matcher(stripped).find();
  }
}
