package com.axonivy.utils.dmn.rule.engine.utils;

import org.kie.dmn.api.core.DMNDecisionResult;
import org.kie.dmn.api.core.DMNResult;
import org.kie.dmn.core.internal.utils.MarshallingStubUtils;

import com.axonivy.utils.dmn.rule.engine.engine.DmnResult;

public final class DmnResultUtils {

  private DmnResultUtils() {}

  public static DmnResult of(DMNResult result) {
    var decisions = result.getDecisionResults().stream().map(DmnResultUtils::decision).toList();
    return new DmnResult(decisions, DmnMessageUtils.of(result.getMessages()));
  }

  private static DmnResult.Decision decision(DMNDecisionResult decision) {
    return new DmnResult.Decision(decision.getDecisionName(), asJson(decision.getResult()),
        decision.getEvaluationStatus().name(), DmnMessageUtils.of(decision.getMessages()));
  }

  /** As in the JSON of the JIT runner, e.g. a whole number as Integer, not BigDecimal. */
  private static Object asJson(Object result) {
    var stub = MarshallingStubUtils.stubDMNResult(result, String::valueOf);
    return stub == null ? null : JsonUtils.fromJson(JsonUtils.toJson(stub), Object.class);
  }
}
