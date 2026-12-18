package com.axonivy.utils.dmn.rule.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import com.axonivy.utils.dmn.rule.engine.engine.DmnEngine;
import com.axonivy.utils.dmn.rule.engine.engine.DmnResult;
import com.axonivy.utils.dmn.rule.engine.engine.RuleEngineClient;
import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineApiException;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineException;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineTimeoutException;

import ch.ivyteam.ivy.application.project.Project;
import ch.ivyteam.ivy.environment.IvyTest;

@IvyTest
class TestDmnEngines {

  private static final String NO_DMN = "<definitions>this is not DMN</definitions>";

  /** The other tests of this project replace the engine by MockDmnEngine. */
  @BeforeEach
  void realEngine() {
    RuleEngine.engine(null);
  }

  @Test
  void validate() {
    var client = RuleEngine.client();
    assertThat(client.validate(discount()).valid()).isTrue();

    var result = client.validate(NO_DMN);
    assertThat(result.valid()).isFalse();
    assertThat(result.messages()).extracting(DmnMessage::message)
        .anySatisfy(text -> assertThat(text).contains("Cannot find the declaration of element 'definitions'")
            .doesNotStartWith("DMN: "));
  }

  @ParameterizedTest
  @CsvSource(textBlock = """
      1200, Gold,   DE, 15
      1200, Silver, DE, 10
      700,  Gold,   CH, 8
      700,  Silver, DE, 5
      100,  Gold,   CH, 2
      100,  Bronze, DE, 0
      """)
  void evaluate(int purchaseAmount, String type, String country, String discount) {
    var decision = RuleEngine.client()
        .evaluate(discount(), Map.of("purchaseAmount", purchaseAmount, "type", type, "country", country))
        .decision("discount").orElseThrow();

    assertThat(decision.succeeded()).as(decision.messages().toString()).isTrue();
    assertThat(decision.result()).hasToString(discount);
  }

  @Test
  void evaluate_takesOnlyTheInputsOfTheModel() {
    var decision = RuleEngine.client()
        .evaluate(discount(), Map.of("purchaseAmount", 1200, "type", "Gold", "country", "DE", "discount", 99))
        .decision("discount").orElseThrow();

    assertThat(decision.succeeded()).isTrue();
    assertThat(decision.result()).hasToString("15");
  }

  @Test
  void evaluate_rejectsWhatIsNoDmn() {
    assertThatThrownBy(() -> RuleEngine.client().evaluate(NO_DMN, Map.of()))
        .isInstanceOfSatisfying(RuleEngineApiException.class,
            ex -> assertThat(ex.code()).isEqualTo(RuleEngineApiException.INVALID_MODEL));
  }

  @ParameterizedTest
  @MethodSource("failingEngines")
  void failingEngine_throwsRuleEngineException(DmnEngine engine, Class<? extends RuleEngineException> error,
      String message) {
    var client = RuleEngineClient.builder().engine(engine).timeoutMillis(200).build();

    assertThatThrownBy(() -> client.evaluate(NO_DMN, Map.of())).isExactlyInstanceOf(error)
        .hasMessageContaining(message);
  }

  @Test
  void interruptedCaller_throwsRuleEngineException() {
    var client = RuleEngineClient.builder().engine(engine(TestDmnEngines::slow)).build();
    Thread.currentThread().interrupt();
    try {
      assertThatThrownBy(() -> client.evaluate(NO_DMN, Map.of())).isExactlyInstanceOf(RuleEngineException.class)
          .hasMessageContaining("aborted");
      assertThat(Thread.currentThread().isInterrupted()).isTrue();
    } finally {
      Thread.interrupted();
    }
  }

  @SuppressWarnings("unused")
  static Stream<Arguments> failingEngines() {
    return Stream.of(
        argumentSet("slow", engine(TestDmnEngines::slow), RuleEngineTimeoutException.class, "200 ms"),
        argumentSet("broken", engine(() -> {
          throw new IllegalStateException("out of memory");
        }), RuleEngineException.class, "out of memory"));
  }

  private static DmnResult slow() {
    try {
      Thread.sleep(Duration.ofSeconds(10));
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
    }
    return new DmnResult(List.of(), List.of());
  }

  private static String discount() {
    try {
      return Files.readString(Project.current().directory().resolve("dmn/discount.dmn"));
    } catch (IOException ex) {
      throw new IllegalStateException(ex);
    }
  }

  private static DmnEngine engine(Supplier<DmnResult> evaluate) {
    return new DmnEngine() {

      @Override
      public List<DmnMessage> validate(String dmn) {
        return List.of();
      }

      @Override
      public DmnResult evaluate(String dmn, Map<String, Object> input) {
        return evaluate.get();
      }
    };
  }
}
