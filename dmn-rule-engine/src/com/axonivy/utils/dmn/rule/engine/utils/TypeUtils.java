package com.axonivy.utils.dmn.rule.engine.utils;

import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.List;

public final class TypeUtils {

  private static final List<String> FRAMEWORK_PACKAGES = List.of("java.", "javax.", "jakarta.", "ch.ivyteam.");

  private TypeUtils() {}

  /** @return e.g. List for <code>List&lt;String&gt;</code>; Object for a type without a class */
  public static Class<?> rawType(Type type) {
    if (type instanceof Class<?> raw) {
      return raw;
    }
    if (type instanceof ParameterizedType parameterized && parameterized.getRawType() instanceof Class<?> raw) {
      return raw;
    }
    return Object.class;
  }

  /** @return whether the class belongs to the JDK, Jakarta or Axon Ivy */
  public static boolean isFrameworkClass(Class<?> type) {
    String name = type.getName();
    return FRAMEWORK_PACKAGES.stream().anyMatch(name::startsWith);
  }

  /** @return whether it is a class of a project: no framework class, enum or interface */
  public static boolean isProjectClass(Class<?> type) {
    return type != null && !type.isPrimitive() && !type.isEnum() && !type.isArray() && !type.isInterface()
        && !isFrameworkClass(type);
  }

  /** @return whether it is a class of a project that is not abstract */
  public static boolean isDataClass(Class<?> type) {
    return isProjectClass(type) && !Modifier.isAbstract(type.getModifiers());
  }
}
