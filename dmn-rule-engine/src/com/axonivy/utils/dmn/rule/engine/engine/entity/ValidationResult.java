package com.axonivy.utils.dmn.rule.engine.engine.entity;

import java.util.List;

/**
 * Whether the DMN engine accepts a DMN file, and what it found.
 */
public record ValidationResult(boolean valid, List<DmnMessage> messages) {

  public List<DmnMessage> messages() {
    return messages == null ? List.of() : messages;
  }
}
