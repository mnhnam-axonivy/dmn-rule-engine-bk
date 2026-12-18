package com.axonivy.utils.dmn.rule.engine.utils;

import java.util.List;

import org.kie.api.builder.Message.Level;
import org.kie.dmn.api.core.DMNMessage;

import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;
import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage.Severity;

/** Turns the messages of Apache KIE into errors and warnings; its INFO messages are left out. */
public final class DmnMessageUtils {

  private interface EngineTexts {
    String PREFIX = "DMN: ";
    String NO_FILE = "of DMN file: null - ";
    String READABLE_NO_FILE = "of the DMN file: ";
  }

  private DmnMessageUtils() {}

  public static List<DmnMessage> of(List<DMNMessage> messages) {
    return messages.stream()
        .filter(message -> message.getLevel() != Level.INFO)
        .map(DmnMessageUtils::message)
        .distinct()
        .toList();
  }

  /** Strips the engine's prefix and its "null" file name. */
  public static String readable(String text) {
    if (text == null) {
      return "";
    }
    String readable = text.strip();
    if (readable.startsWith(EngineTexts.PREFIX)) {
      readable = readable.substring(EngineTexts.PREFIX.length());
    }
    return readable.replace(EngineTexts.NO_FILE, EngineTexts.READABLE_NO_FILE);
  }

  private static DmnMessage message(DMNMessage message) {
    return new DmnMessage(severity(message.getLevel()), readable(message.getText()),
        message.getMessageType() == null ? null : message.getMessageType().name(), message.getSourceId());
  }

  private static Severity severity(Level level) {
    return level == Level.WARNING ? Severity.WARN : Severity.ERROR;
  }
}
