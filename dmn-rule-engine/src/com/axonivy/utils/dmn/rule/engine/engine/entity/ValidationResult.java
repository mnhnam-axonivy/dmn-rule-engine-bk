package com.axonivy.utils.dmn.rule.engine.engine.entity;

import java.util.List;

public record ValidationResult(boolean valid, List<DmnMessage> messages) {

  public ValidationResult {
    messages = messages == null ? List.of() : List.copyOf(messages);
  }
}
