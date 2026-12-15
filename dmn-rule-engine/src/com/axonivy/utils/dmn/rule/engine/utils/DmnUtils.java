package com.axonivy.utils.dmn.rule.engine.utils;

import org.kie.dmn.backend.marshalling.v1x.DMNMarshallerFactory;
import org.kie.dmn.model.api.Definitions;

public final class DmnUtils {

  private interface Errors {
    String UNREADABLE = "The DMN engine cannot read this file";
  }

  private DmnUtils() {}

  /**
   * @return the content of a .dmn file as the DMN model of Apache KIE
   * @throws IllegalArgumentException if Apache KIE cannot read the content
   */
  public static Definitions read(String xml) {
    Definitions definitions;
    try {
      definitions = DMNMarshallerFactory.newDefaultMarshaller().unmarshal(xml);
    } catch (RuntimeException ex) {
      throw new IllegalArgumentException(Errors.UNREADABLE, ex);
    }
    if (definitions == null) {
      throw new IllegalArgumentException(Errors.UNREADABLE);
    }
    return definitions;
  }
}
