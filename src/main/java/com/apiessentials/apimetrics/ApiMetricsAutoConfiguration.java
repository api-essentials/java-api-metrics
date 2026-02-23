package com.apiessentials.apimetrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.prometheus.PrometheusConfig;
import io.micrometer.prometheus.PrometheusMeterRegistry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class ApiMetricsAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  public ApiMetricsConfig apiMetricsConfig(){
    // defaults (user can @Bean override, or mutate providers afterwards)
    return ApiMetricsConfig.builder().serviceName("service").build();
  }

  @Bean
  @ConditionalOnMissingBean(PrometheusMeterRegistry.class)
  public PrometheusMeterRegistry prometheusMeterRegistry(){
    return new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
  }

  @Bean
  @ConditionalOnMissingBean
  public MeterRegistry meterRegistry(PrometheusMeterRegistry prom){
    // expose as generic registry too
    return prom;
  }
}
