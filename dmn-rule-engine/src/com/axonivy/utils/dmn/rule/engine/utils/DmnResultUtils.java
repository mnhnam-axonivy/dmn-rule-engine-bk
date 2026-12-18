package com.axonivy.utils.dmn.rule.engine.utils;

import java.lang.reflect.Array;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.IntStream;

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

  /** Through JSON, so that e.g. a whole number is an Integer, not a BigDecimal. */
  private static Object asJson(Object result) {
    var stub = MarshallingStubUtils.stubDMNResult(withoutArrays(result), String::valueOf);
    return stub == null ? null : JsonUtils.fromJson(JsonUtils.toJson(stub), Object.class);
  }

  /** KIE's stub fails on Java arrays, which a decision can return, e.g. from an input of type Any. */
  private static Object withoutArrays(Object value) {
    if (value != null && value.getClass().isArray()) {
      return IntStream.range(0, Array.getLength(value)).mapToObj(index -> withoutArrays(Array.get(value, index)))
          .toList();
    }
    if (value instanceof Map<?, ?> map) {
      var copy = new LinkedHashMap<Object, Object>();
      map.forEach((key, item) -> copy.put(key, withoutArrays(item)));
      return copy;
    }
    if (value instanceof Collection<?> items) {
      return items.stream().map(DmnResultUtils::withoutArrays).toList();
    }
    return value;
  }
}
