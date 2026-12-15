package com.axonivy.utils.dmn.rule.engine.demo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.kie.dmn.model.api.Decision;
import org.kie.dmn.model.api.DecisionRule;
import org.kie.dmn.model.api.DecisionTable;
import org.kie.dmn.model.api.Definitions;
import org.kie.dmn.model.api.HitPolicy;
import org.kie.dmn.model.api.InputClause;

import com.axonivy.utils.dmn.rule.engine.dmn.ProjectDmnFiles;
import com.axonivy.utils.dmn.rule.engine.utils.DmnUtils;
import com.axonivy.utils.dmn.rule.engine.version.VersionStore;

import ch.ivyteam.ivy.application.project.Project;
import ch.ivyteam.ivy.environment.Ivy;

/**
 * A decision table of the model invoice-discount, as the page of the demo shows it: every cell as its FEEL text, read
 * from the version that decided.
 */
public final class DiscountTable {

  public static final String MODEL = "invoice-discount";
  /** The decision New DMN Rule named after the model. */
  public static final String DECISION = "invoice_discount";
  /** The tables the page shows, in this order. */
  public static final List<String> DECISIONS = List.of(DECISION);

  /**
   * @param inputs the labels of the input columns, e.g. accessory lines
   * @param inputExpressions the FEEL of each input column, e.g. <code>count(invoice.lines[category = "Accessories"])</code>
   * @param outputs the output columns, e.g. discountPercent
   */
  public record Table(String decision, String hitPolicy, List<String> inputs, List<String> inputExpressions,
      List<String> outputs, List<RuleRow> rules) {

    /**
     * The DMN engine answers the result, not the rule. With the hit policy FIRST the rule that decided is the first one
     * whose outputs are the result.
     *
     * @return the number of that rule, null if no rule has these outputs
     */
    public Integer matching(Invoice invoice) {
      var result = new HashMap<String, Object>();
      result.put("discountPercent", invoice.getDiscountPercent());
      result.put("discountReason", invoice.getDiscountReason());
      result.put("specialDiscountPercent", invoice.getSpecialDiscountPercent());
      result.put("specialDiscountReason", invoice.getSpecialDiscountReason());
      for (RuleRow rule : rules) {
        if (gives(rule, result)) {
          return rule.getNumber();
        }
      }
      return null;
    }

    private boolean gives(RuleRow rule, Map<String, Object> result) {
      for (int i = 0; i < outputs.size() && i < rule.getOutputs().size(); i++) {
        Object value = result.get(outputs.get(i));
        if (value != null && !same(rule.getOutputs().get(i), value)) {
          return false;
        }
      }
      return true;
    }

    private static boolean same(String feel, Object value) {
      String text = feel.trim();
      if (value instanceof BigDecimal number) {
        try {
          return new BigDecimal(text).compareTo(number) == 0;
        } catch (NumberFormatException notANumber) {
          return false;
        }
      }
      return text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")
          && text.substring(1, text.length() - 1).equals(value);
    }
  }

  private DiscountTable() {}

  /** @param version a stored version of the model, e.g. the one that decided; null for the project file */
  public static Table of(Integer version) {
    return of(version, DECISION);
  }

  public static Table of(Integer version, String decision) {
    return read(dmn(version), decision);
  }

  /** @return the table invoice_discount of a DMN file */
  public static Table read(String dmn) {
    return read(dmn, DECISION);
  }

  public static Table read(String dmn, String decision) {
    DecisionTable table = decisionTable(definitions(dmn), decision);
    List<String> expressions = table.getInput().stream().map(DiscountTable::expression).toList();
    List<String> inputs = table.getInput().stream()
        .map(input -> StringUtils.defaultIfEmpty(input.getLabel(), expression(input))).toList();
    List<String> outputs = table.getOutput().stream()
        .map(output -> StringUtils.defaultIfEmpty(output.getName(), StringUtils.defaultIfEmpty(output.getLabel(), "")))
        .toList();
    var rules = new ArrayList<RuleRow>();
    table.getRule().forEach(rule -> rules.add(rule(rule, rules.size() + 1)));
    HitPolicy hitPolicy = table.getHitPolicy() == null ? HitPolicy.UNIQUE : table.getHitPolicy();
    return new Table(decision, hitPolicy.value(), inputs, expressions, outputs, rules);
  }

  private static RuleRow rule(DecisionRule rule, int number) {
    List<String> inputs = rule.getInputEntry().stream().map(entry -> StringUtils.trimToEmpty(entry.getText())).toList();
    List<String> outputs = rule.getOutputEntry().stream().map(entry -> StringUtils.trimToEmpty(entry.getText())).toList();
    var row = new RuleRow();
    row.setNumber(number);
    row.setInputs(ch.ivyteam.ivy.scripting.objects.List.create(String.class, inputs));
    row.setOutputs(ch.ivyteam.ivy.scripting.objects.List.create(String.class, outputs));
    row.setMatched(false);
    return row;
  }

  private static DecisionTable decisionTable(Definitions definitions, String name) {
    return definitions.getDrgElement().stream()
        .filter(Decision.class::isInstance).map(Decision.class::cast)
        .filter(decision -> name.equals(decision.getName()))
        .map(Decision::getExpression)
        .filter(DecisionTable.class::isInstance).map(DecisionTable.class::cast)
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("The model has no decision table '" + name + "'."));
  }

  private static String expression(InputClause input) {
    return input.getInputExpression() == null ? "" : StringUtils.trimToEmpty(input.getInputExpression().getText());
  }

  /** @return the content of a stored version, or of the project file if there is no version to read */
  private static String dmn(Integer version) {
    if (version != null) {
      try {
        return VersionStore.current().content(MODEL, version);
      } catch (RuntimeException ex) {
        Ivy.log().info("Rule engine demo: version " + version + " of " + MODEL + " cannot be read, showing the project file. "
            + ex.getMessage());
      }
    }
    return ProjectDmnFiles.find(Project.current(), MODEL)
        .map(ProjectDmnFiles::load)
        .map(ProjectDmnFiles.LoadedDmn::content)
        .orElseThrow(() -> new IllegalStateException("The project has no dmn/" + MODEL + ".dmn"));
  }

  private static Definitions definitions(String dmn) {
    try {
      return DmnUtils.read(dmn);
    } catch (IllegalArgumentException ex) {
      throw new IllegalStateException(ex.getMessage(), ex);
    }
  }
}
