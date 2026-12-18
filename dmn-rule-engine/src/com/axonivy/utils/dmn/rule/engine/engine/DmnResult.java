package com.axonivy.utils.dmn.rule.engine.engine;

import java.util.List;
import java.util.Optional;

import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;

/** KIE evaluates every decision of the model: one may fail, e.g. for a missing input, without affecting the others. */
public record DmnResult(List<Decision> decisions, List<DmnMessage> messages) {

  public record Decision(String name, Object result, String status, List<DmnMessage> messages) {

    public static final String SUCCEEDED = "SUCCEEDED";

    public boolean succeeded() {
      return SUCCEEDED.equals(status) && messages.stream().noneMatch(DmnMessage::isError);
    }
  }

  public Optional<Decision> decision(String name) {
    return decisions.stream().filter(decision -> decision.name().equals(name)).findFirst();
  }

  public List<String> decisionNames() {
    return decisions.stream().map(Decision::name).toList();
  }
}
