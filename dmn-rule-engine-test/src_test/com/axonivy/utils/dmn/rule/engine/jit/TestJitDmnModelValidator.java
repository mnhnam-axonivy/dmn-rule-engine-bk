package com.axonivy.utils.dmn.rule.engine.jit;

import static com.axonivy.utils.dmn.rule.engine.DmnModels.NO_DMN;
import static com.axonivy.utils.dmn.rule.engine.DmnModels.PMML_IMPORT;
import static com.axonivy.utils.dmn.rule.engine.DmnModels.discount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineApiException;

import ch.ivyteam.ivy.environment.IvyTest;

@IvyTest
class TestJitDmnModelValidator {

  private final JitDmnModelValidator validator = new JitDmnModelValidator();

  @Test
  void validate_acceptsTheModel() {
    assertThat(validator.validate(discount())).noneMatch(DmnMessage::isError);
  }

  @ParameterizedTest
  @MethodSource("com.axonivy.utils.dmn.rule.engine.DmnModels#unreadable")
  void validate_rejectsWithReadableMessage(String dmn, String message) {
    var errors = validator.validate(dmn).stream().filter(DmnMessage::isError).map(DmnMessage::message).toList();

    assertThat(errors).anySatisfy(error -> assertThat(error).contains(message).doesNotStartWith("DMN: "));
  }

  @Test
  void requireSupported_leavesWhatImportsNoPmmlToKie() {
    assertThatCode(() -> validator.requireSupported(discount())).doesNotThrowAnyException();
    assertThatCode(() -> validator.requireSupported(NO_DMN)).doesNotThrowAnyException();
  }

  @Test
  void requireSupported_rejectsPmmlImports() {
    assertThatThrownBy(() -> validator.requireSupported(PMML_IMPORT))
        .isInstanceOfSatisfying(RuleEngineApiException.class,
            ex -> assertThat(ex.code()).isEqualTo(RuleEngineApiException.INVALID_MODEL))
        .hasMessage("The DMN engine cannot import PMML models.");
  }
}
