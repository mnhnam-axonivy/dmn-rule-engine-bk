package com.axonivy.utils.dmn.rule.engine.engine.exception;

import java.util.List;

import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;

public class RuleEngineApiException extends RuleEngineException {

  private static final long serialVersionUID = 1L;

  public static final String MODEL_NOT_FOUND = "MODEL_NOT_FOUND";
  public static final String VERSION_NOT_FOUND = "VERSION_NOT_FOUND";
  public static final String DECISION_NOT_FOUND = "DECISION_NOT_FOUND";
  public static final String NO_ACTIVE_VERSION = "NO_ACTIVE_VERSION";
  public static final String INVALID_MODEL = "INVALID_MODEL";
  public static final String INVALID_STATE = "INVALID_STATE";
  public static final String INVALID_REQUEST = "INVALID_REQUEST";
  public static final String EVALUATION_FAILED = "EVALUATION_FAILED";
  /** The version changes fields that processes map. */
  public static final String FIELDS_CHANGED = "FIELDS_CHANGED";
  public static final String UNSUPPORTED_TYPE = "UNSUPPORTED_TYPE";
  public static final String UNKNOWN = "UNKNOWN";

  private final String code;
  private final transient List<DmnMessage> details;

  public RuleEngineApiException(String code, String message, List<DmnMessage> details, Throwable cause) {
    super(message, cause);
    this.code = code == null ? UNKNOWN : code;
    this.details = details == null ? List.of() : List.copyOf(details);
  }

  public static RuleEngineApiException of(String code, String message) {
    return of(code, message, null, null);
  }

  public static RuleEngineApiException of(String code, String message, List<DmnMessage> details) {
    return of(code, message, details, null);
  }

  public static RuleEngineApiException of(String code, String message, List<DmnMessage> details, Throwable cause) {
    return new RuleEngineApiException(code, message, details, cause);
  }

  public String code() {
    return code;
  }

  public List<DmnMessage> details() {
    return details == null ? List.of() : details;
  }
}
