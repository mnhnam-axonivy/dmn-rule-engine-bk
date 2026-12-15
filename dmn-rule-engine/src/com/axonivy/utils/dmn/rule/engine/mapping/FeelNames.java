package com.axonivy.utils.dmn.rule.engine.mapping;

import java.util.regex.Pattern;

import org.kie.dmn.feel.parser.feel11.FEELParser;

/**
 * The way back from the name of a DMN input or result to the field it was named after. New DMN Rule of the Designer
 * names an input like its field; a field named like a word of FEEL gets a suffix there.
 */
public final class FeelNames {

  /** Only a plain word can be a word of the FEEL grammar. */
  private static final Pattern WORD = Pattern.compile("[A-Za-z]+");

  /** Suffix that makes a reserved word a usable name, e.g. <code>function</code> becomes <code>function_</code>. */
  public static final String RESERVED_SUFFIX = "_";

  private FeelNames() {}

  /** @return whether it is a word of the FEEL grammar, e.g. <code>function</code>: Apache KIE refuses it as a name */
  public static boolean isReserved(String name) {
    return name != null && WORD.matcher(name).matches() && !FEELParser.isVariableNameValid(name);
  }

  /**
   * @return the field name a FEEL name was derived from, e.g. <code>function</code> for <code>function_</code>
   */
  public static String toFieldName(String feelName) {
    if (feelName != null && feelName.endsWith(RESERVED_SUFFIX)) {
      var stripped = feelName.substring(0, feelName.length() - RESERVED_SUFFIX.length());
      if (isReserved(stripped)) {
        return stripped;
      }
    }
    return feelName;
  }
}
