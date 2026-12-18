package com.axonivy.utils.dmn.rule.engine.engine.entity;

import java.util.List;

public record ValidationResult(boolean valid, List<DmnMessage> messages) {

  public List<DmnMessage> messages() {
    return messages == null ? List.of() : messages;
  }
}
