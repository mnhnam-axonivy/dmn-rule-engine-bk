package com.axonivy.utils.dmn.rule.engine.portal.internal;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.apache.commons.lang3.StringUtils;

import com.axonivy.utils.dmn.rule.engine.dmn.DmnModelInfo;
import com.axonivy.utils.dmn.rule.engine.dmn.ProjectDmnFiles.DmnFile;
import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;
import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage.Severity;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineApiException;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineTimeoutException;
import com.axonivy.utils.dmn.rule.engine.portal.RuleManagement;
import com.axonivy.utils.dmn.rule.engine.portal.RuleManagementAnswer;
import com.axonivy.utils.dmn.rule.engine.portal.RuleManagementAnswer.Keys;
import com.axonivy.utils.dmn.rule.engine.version.entity.ModelVersion;

import ch.ivyteam.ivy.environment.Ivy;

public final class RuleManagementAnswers {

  private interface Logs {
    String FAILED_CALL = "Rule management: the call failed";
  }

  private RuleManagementAnswers() {}

  public static RuleManagementAnswer answer(Supplier<Object> call) {
    try {
      return new RuleManagementAnswer(call.get(), null);
    } catch (RuleEngineTimeoutException ex) {
      return failure(RuleManagement.TIMEOUT, ex.getMessage(), List.of());
    } catch (RuleEngineApiException ex) {
      return failure(ex.code(), ex.getMessage(), ex.details().stream().map(RuleManagementAnswers::text).toList());
    } catch (IllegalStateException ex) {
      return failure(RuleManagement.FAILED, ex.getMessage(), List.of());
    } catch (RuntimeException ex) {
      Ivy.log().error(Logs.FAILED_CALL, ex);
      return failure(RuleManagement.FAILED, StringUtils.defaultIfBlank(ex.getMessage(), ex.getClass().getSimpleName()),
          List.of());
    }
  }

  public static Map<String, Object> storedModel(String name, List<ModelVersion> versions, Integer activeVersion,
      DmnModelInfo shownInfo, Optional<ModelVersion> pending) {
    var model = new LinkedHashMap<String, Object>();
    model.put(Keys.NAME, name);
    model.put(Keys.STORED, true);
    model.put(Keys.ACTIVE_VERSION, activeVersion);
    model.put(Keys.LATEST_VERSION, versions.get(0).version());
    model.put(Keys.VERSION_COUNT, versions.size());
    model.put(Keys.DECISIONS, decisionNames(shownInfo));
    pending.ifPresent(version -> {
      model.put(Keys.PENDING_VERSION, version.version());
      model.put(Keys.PENDING_FROM, version.author());
    });
    return model;
  }

  public static Map<String, Object> notStoredModel(String name, DmnModelInfo info) {
    var model = new LinkedHashMap<String, Object>();
    model.put(Keys.NAME, name);
    model.put(Keys.STORED, false);
    model.put(Keys.VERSION_COUNT, 0);
    model.put(Keys.DECISIONS, decisionNames(info));
    return model;
  }

  public static void addProjectFile(Map<String, Object> model, DmnFile file) {
    model.putIfAbsent(Keys.PROJECT, file.project());
    model.putIfAbsent(Keys.FILE, file.path().getFileName().toString());
  }

  /** @param version null for a project file */
  public static Map<String, Object> content(String model, Integer version, String dmn, String project) {
    var content = new LinkedHashMap<String, Object>();
    content.put(Keys.MODEL, model);
    content.put(Keys.VERSION, version);
    if (project != null) {
      content.put(Keys.PROJECT, project);
    }
    content.put(Keys.DMN, dmn);
    return content;
  }

  public static Map<String, Object> validation(boolean valid, List<String> messages) {
    var validation = new LinkedHashMap<String, Object>();
    validation.put(Keys.VALID, valid);
    validation.put(Keys.MESSAGES, messages);
    return validation;
  }

  public static Map<String, Object> version(ModelVersion version) {
    var map = new LinkedHashMap<String, Object>();
    map.put(Keys.MODEL, version.model());
    map.put(Keys.VERSION, version.version());
    map.put(Keys.STATUS, version.status() == null ? null : version.status().name());
    map.put(Keys.SOURCE, version.source() == null ? null : version.source().name());
    map.put(Keys.AUTHOR, version.author());
    map.put(Keys.DESCRIPTION, version.description());
    map.put(Keys.CREATED_AT, text(version.createdAt()));
    map.put(Keys.EFFECTIVE_DATE, text(version.effectiveDate()));
    map.put(Keys.ACTIVATED_BY, version.activatedBy());
    map.put(Keys.PREVIOUS_VERSION, version.previousVersion());
    map.put(Keys.CREATED, version.created());
    return map;
  }

  public static Map<String, Object> version(ModelVersion version, List<String> fieldChanges) {
    var map = version(version);
    map.put(Keys.FIELD_CHANGES, fieldChanges);
    return map;
  }

  public static String text(DmnMessage message) {
    Severity severity = Objects.requireNonNullElse(message.severity(), Severity.ERROR);
    String source = StringUtils.isBlank(message.sourceId()) ? "" : " (" + message.sourceId() + ")";
    return severity + ": " + message.message() + source;
  }

  private static List<String> decisionNames(DmnModelInfo info) {
    return info == null ? List.of() : info.decisionNames();
  }

  private static RuleManagementAnswer failure(String code, String message, List<String> details) {
    var error = new LinkedHashMap<String, Object>();
    error.put(Keys.CODE, code);
    error.put(Keys.MESSAGE, message);
    error.put(Keys.DETAILS, details);
    return new RuleManagementAnswer(null, error);
  }

  private static String text(OffsetDateTime time) {
    return time == null ? null : time.toString();
  }
}
