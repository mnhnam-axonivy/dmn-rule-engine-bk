package com.axonivy.utils.dmn.rule.engine.utils;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.kie.dmn.api.core.DMNMessage;
import org.kie.dmn.api.core.DMNMessageType;
import org.kie.dmn.core.impl.DMNMessageImpl;
import org.kie.dmn.model.v1_5.TDecision;

import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;
import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage.Severity;

class TestDmnMessageUtils {

  @ParameterizedTest
  @CsvSource(textBlock = """
      ERROR, ERROR
      WARN,  WARN
      INFO,
      TRACE,
      """)
  void of_keepsOnlyErrorsAndWarnings(DMNMessage.Severity level, Severity severity) {
    var messages = DmnMessageUtils.of(List.of(message(level)));

    List<Severity> expected = severity == null ? List.of() : List.of(severity);
    assertThat(messages).extracting(DmnMessage::severity).containsExactlyElementsOf(expected);
  }

  @Test
  void of_convertsEachMessageOnce() {
    var duplicates = List.of(message(DMNMessage.Severity.ERROR), message(DMNMessage.Severity.ERROR));

    var messages = DmnMessageUtils.of(duplicates);

    assertThat(messages).containsExactly(new DmnMessage(Severity.ERROR,
        "Required input 'country' not found (DMN id: _discount, The referenced node was not found)",
        "REQ_NOT_FOUND", "_discount"));
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', nullValues = "null", textBlock = """
      DMN: Cannot find the declaration | Cannot find the declaration
      '  DMN: padded  '                | padded
      Error of DMN file: null - line 3 | Error of the DMN file: line 3
      Already readable                 | Already readable
      null                             | ''
      """)
  void readable(String text, String readable) {
    assertThat(DmnMessageUtils.readable(text)).isEqualTo(readable);
  }

  private static DMNMessage message(DMNMessage.Severity severity) {
    var decision = new TDecision();
    decision.setId("_discount");
    return new DMNMessageImpl(severity, "Required input 'country' not found", DMNMessageType.REQ_NOT_FOUND, decision);
  }
}
