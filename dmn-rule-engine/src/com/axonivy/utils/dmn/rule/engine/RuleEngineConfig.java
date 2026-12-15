package com.axonivy.utils.dmn.rule.engine;

import java.time.Duration;

import com.axonivy.utils.dmn.rule.engine.utils.IvyVar;

/** @param timeout how long the DMN engine may take for a call */
public record RuleEngineConfig(Duration timeout) {

  public interface Var {
    String TIMEOUT_SECONDS = "com.axonivy.utils.dmn.rule.engine.timeoutSeconds";
  }

  public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);

  public static RuleEngineConfig fromVariables() {
    double timeoutSeconds = IvyVar.decimal(Var.TIMEOUT_SECONDS, DEFAULT_TIMEOUT.toSeconds());
    return new RuleEngineConfig(timeoutSeconds <= 0 ? DEFAULT_TIMEOUT : seconds(timeoutSeconds));
  }

  public static Duration seconds(Number seconds) {
    return Duration.ofMillis(Math.max(1, Math.round(seconds.doubleValue() * 1000)));
  }
}
