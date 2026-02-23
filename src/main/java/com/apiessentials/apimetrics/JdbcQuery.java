package com.apiessentials.apimetrics;

import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

public final class JdbcQuery {
  private JdbcQuery(){}

  public static QueryResult query(DataSource ds, String sql, int maxRows) throws SQLException {
    try (Connection c = ds.getConnection();
         Statement st = c.createStatement()) {
      st.setMaxRows(Math.max(1, maxRows));
      try (ResultSet rs = st.executeQuery(sql)) {
        ResultSetMetaData md = rs.getMetaData();
        int n = md.getColumnCount();
        List<String> cols = new ArrayList<>(n);
        for (int i=1;i<=n;i++) cols.add(md.getColumnLabel(i));

        List<Map<String,Object>> rows = new ArrayList<>();
        while (rs.next()){
          Map<String,Object> row = new LinkedHashMap<>();
          for (int i=1;i<=n;i++){
            Object v = rs.getObject(i);
            row.put(cols.get(i-1), v);
          }
          rows.add(row);
          if (rows.size() >= maxRows) break;
        }
        return new QueryResult(cols, rows);
      }
    }
  }

  public record QueryResult(List<String> columns, List<Map<String,Object>> rows) {}
}
