package com.axonivy.utils.dmn.rule.engine.jit;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.kie.dmn.api.core.DMNMessage;
import org.kie.dmn.api.core.DMNModel;
import org.kie.dmn.api.core.DMNRuntime;
import org.kie.dmn.api.marshalling.DMNMarshaller;
import org.kie.dmn.backend.marshalling.v1x.DMNMarshallerFactory;
import org.kie.dmn.core.compiler.profiles.ExtendedDMNProfile;
import org.kie.dmn.core.internal.utils.DMNRuntimeBuilder;
import org.kie.dmn.core.internal.utils.DynamicDMNContextBuilder;
import org.kie.dmn.validation.DMNValidator;
import org.kie.dmn.validation.DMNValidator.Validation;
import org.kie.dmn.validation.DMNValidatorFactory;
import org.kie.internal.io.ResourceFactory;

import com.axonivy.utils.dmn.rule.engine.engine.DmnEngine;
import com.axonivy.utils.dmn.rule.engine.engine.DmnResult;
import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;
import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage.Severity;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineApiException;
import com.axonivy.utils.dmn.rule.engine.utils.DmnMessageUtils;
import com.axonivy.utils.dmn.rule.engine.utils.DmnResultUtils;

public final class JitDmnEngine implements DmnEngine {

  private interface Errors {
    String UNREADABLE_MODEL = "The DMN engine cannot read the model: %s";
    String PMML = "The DMN engine cannot import PMML models.";
  }

  private static final String PMML_IMPORT_TYPE = "http://www.dmg.org/PMML";

  private static final JitDmnEngine INSTANCE = new JitDmnEngine();

  private record Compiled(DMNRuntime runtime, DMNModel model) {}

  /** Lazy, so that KIE creates them inside {@link #inEngine(Supplier)}. */
  private static final class Validator {
    static final DMNValidator INSTANCE = DMNValidatorFactory.newValidator(List.of(new ExtendedDMNProfile()));
  }

  private static final class Marshaller {
    static final DMNMarshaller INSTANCE = DMNMarshallerFactory.newDefaultMarshaller();
  }

  private JitDmnEngine() {}

  public static JitDmnEngine instance() {
    return INSTANCE;
  }

  @Override
  public List<DmnMessage> validate(String dmn) {
    var source = dmn == null ? "" : dmn;
    return inEngine(() -> importsPmml(source)
        ? List.of(new DmnMessage(Severity.ERROR, Errors.PMML, null, null))
        : DmnMessageUtils.of(Validator.INSTANCE.validate(new StringReader(source), Validation.VALIDATE_SCHEMA,
            Validation.VALIDATE_MODEL, Validation.VALIDATE_COMPILATION, Validation.ANALYZE_DECISION_TABLE)));
  }

  @Override
  public DmnResult evaluate(String dmn, Map<String, Object> input) {
    return inEngine(() -> {
      Compiled model = compile(dmn);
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

  private static Compiled compile(String dmn) {
    var source = dmn == null ? "" : dmn;
    if (importsPmml(source)) {
      throw RuleEngineApiException.of(RuleEngineApiException.INVALID_MODEL, Errors.PMML);
    }
    try {
      var resource = ResourceFactory.newReaderResource(new StringReader(source), StandardCharsets.UTF_8.name());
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

  /** Without the PMML jars, which the connector leaves out, KIE fails on a PMML import with no readable error. */
  private static boolean importsPmml(String dmn) {
    try {
      var definitions = Marshaller.INSTANCE.unmarshal(dmn);
      return definitions != null && definitions.getImport().stream()
          .anyMatch(anImport -> StringUtils.startsWith(anImport.getImportType(), PMML_IMPORT_TYPE));
    } catch (RuntimeException ex) {
      return false;
    }
  }

  /** KIE loads its services through the context class loader. */
  private static <T> T inEngine(Supplier<T> call) {
    var thread = Thread.currentThread();
    var previous = thread.getContextClassLoader();
    thread.setContextClassLoader(JitDmnEngine.class.getClassLoader());
    try {
      return call.get();
    } finally {
      thread.setContextClassLoader(previous);
    }
  }
}
