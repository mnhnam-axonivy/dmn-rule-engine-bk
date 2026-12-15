package com.axonivy.utils.dmn.rule.engine.program.internal;

import java.lang.reflect.Type;
import java.util.function.UnaryOperator;

import com.axonivy.utils.dmn.rule.engine.mapping.MappedType;
import com.axonivy.utils.dmn.rule.engine.mapping.StructureFit;

final class MappingChecks {

  private static final String SEPARATOR = "; ";

  private MappingChecks() {}

  /** A structure or a list must fit its field: a mapping error if not, a warning logged once. */
  public static void fits(MappedType type, Type field, UnaryOperator<String> error, UnaryOperator<String> warning) {
    if (!(type instanceof MappedType.Structure || type instanceof MappedType.ListOf)) {
      return;
    }
    var fit = StructureFit.of(type, field);
    if (!fit.fits()) {
      throw RuleErrors.mapping(error.apply(String.join(SEPARATOR, fit.errors())));
    }
    if (!fit.warnings().isEmpty()) {
      Warnings.once(warning.apply(String.join(SEPARATOR, fit.warnings())));
    }
  }
}
