package com.axonivy.utils.dmn.rule.engine;

import static com.axonivy.utils.dmn.rule.engine.DmnModels.NO_DMN;
import static com.axonivy.utils.dmn.rule.engine.DmnModels.discount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.axonivy.utils.dmn.rule.engine.engine.DmnEngine;
import com.axonivy.utils.dmn.rule.engine.engine.DmnResult;
import com.axonivy.utils.dmn.rule.engine.engine.RuleEngineClient;
import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineException;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineTimeoutException;

import ch.ivyteam.ivy.environment.IvyTest;

@IvyTest
class TestDmnEngines {

  /** The other tests of this project replace the engine by MockDmnEngine. */
  @BeforeEach
  void realEngine() {
    RuleEngine.engine(null);
  }

  @Test
  void client_usesTheJitEngine() {
    var client = RuleEngine.client();
    Map<String, Object> input = Map.of("purchaseAmount", 1200, "type", "Gold", "country", "DE");

    var decision = client.evaluate(discount(), input).decision("discount").orElseThrow();

    assertThat(client.validate(discount()).valid()).isTrue();
    assertThat(client.validate(NO_DMN).valid()).isFalse();
    assertThat(decision.result()).hasToString("15");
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

  @ParameterizedTest
  @ValueSource(longs = {0, -1})
  void timeoutOfZeroOrLess_isRejected(long timeoutMillis) {
    var builder = RuleEngineClient.builder();

    assertThatThrownBy(() -> builder.timeoutMillis(timeoutMillis)).isExactlyInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("not " + timeoutMillis + " ms");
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
