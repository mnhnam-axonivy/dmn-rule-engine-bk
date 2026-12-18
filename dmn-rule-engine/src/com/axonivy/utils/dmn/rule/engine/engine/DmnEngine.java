package com.axonivy.utils.dmn.rule.engine.engine;

import java.util.List;
import java.util.Map;

import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;

/**
 * Checks and evaluates DMN files. It keeps nothing: every call carries the DMN file.
 */
public interface DmnEngine {

  /** @return the errors and warnings of the check, no error for a valid file */
  List<DmnMessage> validate(String dmn);

  /**
   * @throws com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineApiException INVALID_MODEL if the engine
   *         cannot read the DMN file
   */
  DmnResult evaluate(String dmn, Map<String, Object> input);
}
