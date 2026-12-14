package com.axonivy.utils.dmn.rule.engine;

import com.axonivy.utils.dmn.rule.engine.engine.DmnEngine;
import com.axonivy.utils.dmn.rule.engine.engine.RuleEngineClient;
import com.axonivy.utils.dmn.rule.engine.engine.internal.Engines;

/** Java API of the rule engine: evaluate decisions and manage the versions of DMN models. */
public final class RuleEngine {

  private static volatile DmnEngine engine;

  private RuleEngine() {}

  /**
   * @return the client of the internal JIT executor
   */
  public static RuleEngineClient client() {
    return client(RuleEngineConfig.fromVariables());
  }

  public static RuleEngineClient client(RuleEngineConfig config) {
    if (engine != null) {
      return RuleEngineClient.builder().engine(engine).timeout(config.timeout()).build();
    }
    return Engines.client(config);
  }

  /** Overrides the engine, e.g. in tests; null restores the application's engine. */
  public static void engine(DmnEngine replacement) {
    engine = replacement;
  }
}
