package com.axonivy.utils.dmn.rule.engine;

import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import java.io.IOException;
import java.nio.file.Files;
import java.util.stream.Stream;

import org.junit.jupiter.params.provider.Arguments;

import ch.ivyteam.ivy.application.project.Project;

public final class DmnModels {

  public static final String NO_DMN = "<definitions>this is not DMN</definitions>";
  public static final String PMML_IMPORT = """
      <definitions xmlns="https://www.omg.org/spec/DMN/20230324/MODEL/" id="pmml" name="pmml"
          namespace="https://axonivy.com/dmn/pmml">
        <import importType="http://www.dmg.org/PMML-4_3" namespace="https://axonivy.com/pmml" name="score"
            locationURI="score.pmml"/>
      </definitions>
      """;

  private DmnModels() {}

  public static String discount() {
    try {
      return Files.readString(Project.current().directory().resolve("dmn/discount.dmn"));
    } catch (IOException ex) {
      throw new IllegalStateException(ex);
    }
  }

  public static Stream<Arguments> unreadable() {
    return Stream.of(
        argumentSet("no DMN", NO_DMN, "Cannot find the declaration of element 'definitions'"),
        argumentSet("PMML import", PMML_IMPORT, "cannot import PMML"));
  }
}
