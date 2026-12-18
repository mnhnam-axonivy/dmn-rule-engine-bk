package com.axonivy.utils.dmn.rule.engine.engine.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;

@JsonInclude(Include.NON_NULL)
public record DmnMessage(Severity severity, String message, String type, String sourceId) {

  public enum Severity {
    ERROR,
    WARN
  }

  @JsonIgnore
  public boolean isError() {
    return severity == Severity.ERROR;
  }
}
