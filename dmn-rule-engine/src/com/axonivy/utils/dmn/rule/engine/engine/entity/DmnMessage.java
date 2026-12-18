package com.axonivy.utils.dmn.rule.engine.engine.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;

/**
 * An error or a warning of the DMN engine: its compiler, validator or evaluation.
 *
 * @param severity ERROR or WARN
 * @param message readable text
 * @param type kind of the error or warning, e.g. ERROR_EVAL_NODE
 * @param sourceId id of the DMN element it belongs to
 */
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
