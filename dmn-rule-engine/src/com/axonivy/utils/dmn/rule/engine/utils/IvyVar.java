package com.axonivy.utils.dmn.rule.engine.utils;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import ch.ivyteam.ivy.environment.Ivy;

public final class IvyVar {

  private IvyVar() {}

  public static double decimal(String name, double defaultValue) {
    return NumberUtils.toDouble(StringUtils.trimToEmpty(Ivy.var().get(name)), defaultValue);
  }
}
