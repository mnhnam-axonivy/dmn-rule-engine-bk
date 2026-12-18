package com.axonivy.utils.dmn.rule.engine.jit;

import static org.kie.dmn.validation.DMNValidator.Validation.ANALYZE_DECISION_TABLE;
import static org.kie.dmn.validation.DMNValidator.Validation.VALIDATE_COMPILATION;
import static org.kie.dmn.validation.DMNValidator.Validation.VALIDATE_MODEL;
import static org.kie.dmn.validation.DMNValidator.Validation.VALIDATE_SCHEMA;

import java.io.StringReader;
import java.util.List;

import org.apache.commons.lang3.Strings;
import org.kie.dmn.api.core.DMNMessage;
import org.kie.dmn.api.marshalling.DMNMarshaller;
import org.kie.dmn.backend.marshalling.v1x.DMNMarshallerFactory;
import org.kie.dmn.core.compiler.profiles.ExtendedDMNProfile;
import org.kie.dmn.model.api.Import;
import org.kie.dmn.validation.DMNValidator;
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

  public List<DmnMessage> validate(String dmn) {
    return KieClassLoader.run(() -> {
      if (importsPmml(dmn)) {
        var pmmlError = new DmnMessage(Severity.ERROR, Errors.PMML, null, null);
        return List.of(pmmlError);
      }
      return validateWithKie(dmn);
    });
  }

  public void requireSupported(String dmn) {
    boolean pmmlImported = KieClassLoader.run(() -> importsPmml(dmn));
    if (pmmlImported) {
      throw RuleEngineApiException.of(RuleEngineApiException.INVALID_MODEL, Errors.PMML);
    }
  }

  /** validateUsing compiles the model once; validate(Reader, ...) would compile it once per check. */
  private static List<DmnMessage> validateWithKie(String dmn) {
    var checks = Validator.INSTANCE.validateUsing(VALIDATE_SCHEMA, VALIDATE_MODEL, VALIDATE_COMPILATION,
        ANALYZE_DECISION_TABLE);
    List<DMNMessage> messages = checks.theseModels(new StringReader(dmn));
    return DmnMessageUtils.of(messages);
  }

  /** Without the PMML jars, which the connector leaves out, KIE fails on a PMML import with no readable error. */
  private static boolean importsPmml(String dmn) {
    try {
      var definitions = Marshaller.INSTANCE.unmarshal(dmn);
      if (definitions == null) {
        return false;
      }
      return definitions.getImport().stream()
          .map(Import::getImportType)
          .anyMatch(importType -> Strings.CI.startsWith(importType, PMML_IMPORT_TYPE));
    } catch (RuntimeException ex) {
      return false;
    }
  }
}
