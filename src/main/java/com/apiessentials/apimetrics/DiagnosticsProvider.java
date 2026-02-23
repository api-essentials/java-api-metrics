package com.apiessentials.apimetrics;

public interface DiagnosticsProvider {
  String name();
  void ping() throws Exception;
  Object query(String q) throws Exception;
}
