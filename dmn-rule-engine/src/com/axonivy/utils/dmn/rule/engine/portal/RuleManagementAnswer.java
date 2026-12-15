package com.axonivy.utils.dmn.rule.engine.portal;

import java.util.Map;

/**
 * The answer of a call of {@link RuleManagement}: the result, or the error.
 *
 * @param result made of JDK types only: String, Integer, Boolean, List and Map
 * @param error null on success, else code, message and details
 */
public record RuleManagementAnswer(Object result, Map<String, Object> error) {

  /** The keys of the maps of an answer. */
  public interface Keys {
    // the error
    String CODE = "code";
    String MESSAGE = "message";
    String DETAILS = "details";

    // the engine
    String EDITOR_LINK = "editorLink";
    String ENGINE = "engine";
    String ENGINE_DESCRIPTION = "engineDescription";
    String EDITABLE = "editable";

    // a model
    String NAME = "name";
    String STORED = "stored";
    String ACTIVE_VERSION = "activeVersion";
    String LATEST_VERSION = "latestVersion";
    String VERSION_COUNT = "versionCount";
    String DECISIONS = "decisions";
    String PENDING_VERSION = "pendingVersion";
    String PENDING_FROM = "pendingFrom";
    String PROJECT = "project";
    String FILE = "file";

    // a version, and its content
    String MODEL = "model";
    String VERSION = "version";
    String STATUS = "status";
    String SOURCE = "source";
    String AUTHOR = "author";
    String DESCRIPTION = "description";
    String CREATED_AT = "createdAt";
    String EFFECTIVE_DATE = "effectiveDate";
    String ACTIVATED_BY = "activatedBy";
    String PREVIOUS_VERSION = "previousVersion";
    String CREATED = "created";
    String FIELD_CHANGES = "fieldChanges";
    String DMN = "dmn";

    // a check
    String VALID = "valid";
    String MESSAGES = "messages";
  }
}
