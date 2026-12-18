package com.axonivy.utils.dmn.rule.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.axonivy.utils.dmn.rule.engine.engine.DmnEngine;
import com.axonivy.utils.dmn.rule.engine.engine.DmnResult;
import com.axonivy.utils.dmn.rule.engine.engine.RuleEngineClient;
import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;
import com.axonivy.utils.dmn.rule.engine.engine.entity.ValidationResult;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineApiException;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineException;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineTimeoutException;
import com.axonivy.utils.dmn.rule.engine.engine.internal.Engines;

import ch.ivyteam.ivy.application.project.Project;
import ch.ivyteam.ivy.environment.IvyTest;

/** The internal JIT executor of the connector: the DMN engine of Apache KIE inside the Ivy Engine. */
@IvyTest
class TestDmnEngines {

  private static final String NO_DMN = "<definitions>this is not DMN</definitions>";

  @BeforeEach
  void setup() {
    RuleEngine.engine(null);
    Engines.forget();
  }

  @AfterEach
  void engineOfTheApplication() {
    RuleEngine.engine(null);
  }

  @Test
  void validate_acceptsAValidModel() {
    ValidationResult result = RuleEngine.client().validate(discount());

    assertThat(result.valid()).as("the real engine of Apache KIE").isTrue();
    assertThat(result.messages()).noneMatch(DmnMessage::isError);
  }

  @Test
  void validate_rejectsWhatIsNoDmn_withReadableMessage() {
    ValidationResult result = RuleEngine.client().validate(NO_DMN);

    assertThat(result.valid()).isFalse();
    assertThat(result.messages()).filteredOn(DmnMessage::isError).extracting(DmnMessage::message)
        .anySatisfy(text -> assertThat(text).contains("Cannot find the declaration of element 'definitions'")
            .doesNotStartWith("DMN: "));
  }

  @Test
  void evaluate_decidesByTheTable() {
    RuleEngineClient client = RuleEngine.client();

    assertThat(discount(client, 1200, "Gold", "DE")).as("Gold members with a large purchase").isEqualTo("15");
    assertThat(discount(client, 1200, "Silver", "DE")).as("every large purchase").isEqualTo("10");
    assertThat(discount(client, 700, "Gold", "CH")).as("Swiss Gold members").isEqualTo("8");
    assertThat(discount(client, 700, "Silver", "DE")).as("members with a medium purchase").isEqualTo("5");
    assertThat(discount(client, 100, "Gold", "CH")).as("Swiss Gold members with a small purchase").isEqualTo("2");
    assertThat(discount(client, 100, "Bronze", "DE")).as("everyone else").isEqualTo("0");
  }

  @Test
  void evaluate_givesEveryDecisionOfTheModel() {
    DmnResult result = RuleEngine.client().evaluate(discount(),
        Map.of("purchaseAmount", 1200, "type", "Gold", "country", "DE"));

    assertThat(result.decisionNames()).containsExactly("discount");
    assertThat(result.decision("unknown")).isEmpty();
  }

  @Test
  void evaluate_rejectsWhatIsNoDmn() {
    assertThatThrownBy(() -> RuleEngine.client().evaluate(NO_DMN, Map.of()))
        .isInstanceOfSatisfying(RuleEngineApiException.class,
            ex -> assertThat(ex.code()).isEqualTo(RuleEngineApiException.INVALID_MODEL));
  }

  @Test
  void slowEngine_timesOut() {
    DmnEngine slow = engine(() -> {
      try {
        Thread.sleep(Duration.ofSeconds(10));
      } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
      }
      return new DmnResult(List.of(), List.of());
    });
    RuleEngineClient client = RuleEngineClient.builder().engine(slow).timeoutMillis(200).build();

    assertThatThrownBy(() -> client.evaluate(discount(), Map.of()))
        .isInstanceOf(RuleEngineTimeoutException.class).hasMessageContaining("200 ms");
  }

  @Test
  void engineFailure_becomesRuleEngineException() {
    RuleEngine.engine(engine(() -> {
      throw new IllegalStateException("out of memory");
    }));

    assertThatThrownBy(() -> RuleEngine.client().evaluate(discount(), Map.of()))
        .isExactlyInstanceOf(RuleEngineException.class).hasMessageContaining("out of memory");
  }

  /** @return the discount in percent, as the engine gives it */
  private static String discount(RuleEngineClient client, int purchaseAmount, String type, String country) {
    DmnResult result = client.evaluate(discount(),
        Map.of("purchaseAmount", purchaseAmount, "type", type, "country", country));
    DmnResult.Decision decision = result.decision("discount").orElseThrow();
    assertThat(decision.succeeded()).as(decision.messages().toString()).isTrue();
    return String.valueOf(decision.result());
  }

  /** dmn/discount.dmn of this project */
  private static String discount() {
    try {
      return Files.readString(Project.current().directory().resolve("dmn/discount.dmn"));
    } catch (IOException ex) {
      throw new IllegalStateException(ex);
    }
  }

  /** @return an engine that accepts every file and evaluates with the call */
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
