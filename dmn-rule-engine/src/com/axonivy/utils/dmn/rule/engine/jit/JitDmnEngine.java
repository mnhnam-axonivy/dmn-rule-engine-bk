package com.axonivy.utils.dmn.rule.engine.jit;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.kie.dmn.api.core.DMNMessage;
import org.kie.dmn.api.core.DMNModel;
import org.kie.dmn.api.core.DMNRuntime;
import org.kie.dmn.core.internal.utils.DMNRuntimeBuilder;
import org.kie.dmn.core.internal.utils.DynamicDMNContextBuilder;
import org.kie.internal.io.ResourceFactory;

import com.axonivy.utils.dmn.rule.engine.engine.DmnEngine;
import com.axonivy.utils.dmn.rule.engine.engine.DmnResult;
import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineApiException;
import com.axonivy.utils.dmn.rule.engine.engine.internal.KieClassLoader;
import com.axonivy.utils.dmn.rule.engine.utils.DmnMessageUtils;
import com.axonivy.utils.dmn.rule.engine.utils.DmnResultUtils;

public final class JitDmnEngine implements DmnEngine {

  private interface Errors {
    String UNREADABLE_MODEL = "The DMN engine cannot read the model: %s";
  }

  private static final JitDmnEngine INSTANCE = new JitDmnEngine();

  private final JitDmnModelValidator validator = new JitDmnModelValidator();

  private record Compiled(DMNRuntime runtime, DMNModel model) {}

  private JitDmnEngine() {}

  public static JitDmnEngine instance() {
    return INSTANCE;
  }

  @Override
  public List<DmnMessage> validate(String dmn) {
    return validator.validate(dmn == null ? "" : dmn);
  }

  @Override
  public DmnResult evaluate(String dmn, Map<String, Object> input) {
    return KieClassLoader.run(() -> {
      Compiled model = compile(dmn == null ? "" : dmn);
      var context = new DynamicDMNContextBuilder(model.runtime().newContext(), model.model())
          .populateContextWith(inputsOf(model.model(), input));
      return DmnResultUtils.of(model.runtime().evaluateAll(model.model(), context));
    });
  }

  /** KIE would take a key with the name of a decision as its result, and skip the decision. */
  private static Map<String, Object> inputsOf(DMNModel model, Map<String, Object> input) {
    var inputs = new HashMap<String, Object>();
    input.forEach((name, value) -> {
      if (model.getInputByName(name) != null) {
        inputs.put(name, value);
      }
    });
    return inputs;
  }

  private Compiled compile(String dmn) {
    validator.requireSupported(dmn);
    try {
      var resource = ResourceFactory.newReaderResource(new StringReader(dmn), StandardCharsets.UTF_8.name());
      DMNRuntime runtime = DMNRuntimeBuilder.fromDefaults().buildConfiguration().fromResources(List.of(resource))
          .getOrElseThrow(ex -> new IllegalStateException(ex.getMessage(), ex));
      DMNModel model = runtime.getModels().get(0);
      if (model.hasErrors()) {
        throw new IllegalStateException(model.getMessages(DMNMessage.Severity.ERROR).stream()
            .map(DMNMessage::getText).collect(Collectors.joining(", ")));
      }
      return new Compiled(runtime, model);
    } catch (RuntimeException ex) {
      throw RuleEngineApiException.of(RuleEngineApiException.INVALID_MODEL,
          Errors.UNREADABLE_MODEL.formatted(DmnMessageUtils.readable(ex.getMessage())), null, ex);
    }
  }
}
