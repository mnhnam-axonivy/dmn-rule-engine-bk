package com.axonivy.utils.dmn.rule.engine.jit;

import java.io.StringReader;
import java.util.List;

import org.apache.commons.lang3.Strings;
import org.kie.dmn.api.marshalling.DMNMarshaller;
import org.kie.dmn.backend.marshalling.v1x.DMNMarshallerFactory;
import org.kie.dmn.core.compiler.profiles.ExtendedDMNProfile;
import org.kie.dmn.validation.DMNValidator;
import org.kie.dmn.validation.DMNValidator.Validation;
import org.kie.dmn.validation.DMNValidatorFactory;

import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;
import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage.Severity;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineApiException;
import com.axonivy.utils.dmn.rule.engine.engine.internal.KieClassLoader;
import com.axonivy.utils.dmn.rule.engine.utils.DmnMessageUtils;

public final class JitDmnModelValidator {

  private interface Errors {
    String PMML = "The DMN engine cannot import PMML models.";
  }

  private static final String PMML_IMPORT_TYPE = "http://www.dmg.org/PMML";

  /** Lazy, so that KIE creates them inside {@link KieClassLoader#run}. */
  private static final class Validator {
    static final DMNValidator INSTANCE = DMNValidatorFactory.newValidator(List.of(new ExtendedDMNProfile()));
  }

  private static final class Marshaller {
    static final DMNMarshaller INSTANCE = DMNMarshallerFactory.newDefaultMarshaller();
  }

  /** validateUsing compiles the model once; validate(Reader, ...) would compile it once per check. */
  public List<DmnMessage> validate(String dmn) {
    return KieClassLoader.run(() -> importsPmml(dmn)
        ? List.of(new DmnMessage(Severity.ERROR, Errors.PMML, null, null))
        : DmnMessageUtils.of(Validator.INSTANCE.validateUsing(Validation.VALIDATE_SCHEMA, Validation.VALIDATE_MODEL,
            Validation.VALIDATE_COMPILATION, Validation.ANALYZE_DECISION_TABLE).theseModels(new StringReader(dmn))));
  }

  public void requireSupported(String dmn) {
    if (KieClassLoader.run(() -> importsPmml(dmn))) {
      throw RuleEngineApiException.of(RuleEngineApiException.INVALID_MODEL, Errors.PMML);
    }
  }

  /** Without the PMML jars, which the connector leaves out, KIE fails on a PMML import with no readable error. */
  private static boolean importsPmml(String dmn) {
    try {
      var definitions = Marshaller.INSTANCE.unmarshal(dmn);
      return definitions != null && definitions.getImport().stream()
          .anyMatch(anImport -> Strings.CI.startsWith(anImport.getImportType(), PMML_IMPORT_TYPE));
    } catch (RuntimeException ex) {
      return false;
    }
  }
}
