package com.axonivy.utils.dmn.rule.engine.dmn.internal;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import javax.xml.namespace.QName;

import org.kie.dmn.model.api.DMNElementReference;
import org.kie.dmn.model.api.Decision;
import org.kie.dmn.model.api.DecisionTable;
import org.kie.dmn.model.api.Definitions;
import org.kie.dmn.model.api.HitPolicy;
import org.kie.dmn.model.api.InformationItem;
import org.kie.dmn.model.api.InformationRequirement;
import org.kie.dmn.model.api.InputData;
import org.kie.dmn.model.api.ItemDefinition;
import org.kie.dmn.model.api.OutputClause;

import com.axonivy.utils.dmn.rule.engine.dmn.DmnModelInfo;
import com.axonivy.utils.dmn.rule.engine.mapping.DmnType;
import com.axonivy.utils.dmn.rule.engine.mapping.MappedType;
import com.axonivy.utils.dmn.rule.engine.utils.DmnUtils;

/** Reads the decisions and inputs of a .dmn file from the DMN model of Apache KIE. */
public final class DmnModelParser {

  /** The hit policies of a decision table that give every matching rule: its result is a list. */
  private static final Set<HitPolicy> HIT_POLICIES_OF_A_LIST = EnumSet.of(HitPolicy.COLLECT, HitPolicy.RULE_ORDER,
      HitPolicy.OUTPUT_ORDER);

  private record Requirements(List<String> inputIds, List<String> decisionIds) {}

  /**
   * The types of a file: a FEEL type as it is (<code>number</code>, <code>date and time</code>), an item definition
   * resolved to what it stands for (<code>tSupplierRating</code> → <code>string</code>), with the components of a
   * structure and the elements of a collection. Each item definition is read once: a structure may contain itself.
   */
  private static final class TypeReader {

    private final Map<String, ItemDefinition> itemDefinitions;
    private final Map<String, MappedType> read = new HashMap<>();

    TypeReader(Map<String, ItemDefinition> itemDefinitions) {
      this.itemDefinitions = itemDefinitions;
    }

    MappedType of(QName typeRef) {
      return typeRef == null ? MappedType.NO_TYPE : of(typeRef.getLocalPart());
    }

    private MappedType of(String typeRef) {
      if (typeRef.isBlank()) {
        return MappedType.NO_TYPE;
      }
      String name = typeRef.strip();
      int prefixEnd = name.indexOf(':');
      if (prefixEnd > 0 && !itemDefinitions.containsKey(name)) {
        name = name.substring(prefixEnd + 1); // feel:string in an item definition, where the prefix is part of the text
      }
      ItemDefinition item = itemDefinitions.get(name);
      if (item == null) {
        String feelType = name;
        return DmnType.ofDmn(feelType).<MappedType>map(MappedType.Value::new)
            .orElseGet(() -> new MappedType.Other(feelType));
      }
      MappedType known = read.get(name);
      return known != null ? known : definition(item, name);
    }

    /**
     * @param item an item definition, or an item component of a structure
     * @param name the name of the item definition; null for a component
     */
    private MappedType definition(ItemDefinition item, String name) {
      boolean collection = item.isIsCollection();
      List<ItemDefinition> components = item.getItemComponent();
      if (!components.isEmpty()) {
        var structure = new MappedType.Structure(name);
        MappedType type = collection ? new MappedType.ListOf(structure) : structure;
        remember(name, type); // before its components: one of them may be the structure itself
        components.forEach(component -> structure.addComponent(Objects.toString(component.getName(), ""),
            definition(component, null)));
        return type;
      }
      remember(name, new MappedType.Other(name)); // a definition that refers to itself stands for nothing
      MappedType base = item.getTypeRef() == null ? new MappedType.Other(name) : of(item.getTypeRef());
      MappedType type = collection ? new MappedType.ListOf(base) : base;
      remember(name, type);
      return type;
    }

    private void remember(String name, MappedType type) {
      if (name != null) {
        read.put(name, type);
      }
    }
  }

  private DmnModelParser() {}

  /** @throws IllegalArgumentException if the content is not a DMN file */
  public static DmnModelInfo parse(String xml) {
    Definitions definitions = DmnUtils.read(xml);
    var types = new TypeReader(itemDefinitions(definitions));
    List<DmnModelInfo.Input> inputs = inputs(definitions, types);
    List<DmnModelInfo.Decision> decisions = decisions(definitions, types, inputs);
    return new DmnModelInfo(Objects.toString(definitions.getName(), ""), Objects.toString(definitions.getNamespace(), ""),
        inputs, decisions);
  }

  private static Map<String, ItemDefinition> itemDefinitions(Definitions definitions) {
    var itemDefinitions = new HashMap<String, ItemDefinition>();
    definitions.getItemDefinition().forEach(item -> itemDefinitions.put(Objects.toString(item.getName(), ""), item));
    return itemDefinitions;
  }

  private static List<DmnModelInfo.Input> inputs(Definitions definitions, TypeReader types) {
    return elements(definitions, InputData.class).stream()
        .map(input -> {
          QName typeRef = typeRef(input.getVariable());
          return new DmnModelInfo.Input(Objects.toString(input.getId(), ""), Objects.toString(input.getName(), ""),
              declared(typeRef), types.of(typeRef));
        })
        .toList();
  }

  private static List<DmnModelInfo.Decision> decisions(Definitions definitions, TypeReader types,
      List<DmnModelInfo.Input> inputs) {
    List<Decision> decisions = elements(definitions, Decision.class);
    var requirementsById = new HashMap<String, Requirements>();
    decisions.forEach(decision -> requirementsById.put(Objects.toString(decision.getId(), ""), requirements(decision)));
    var inputNamesById = new HashMap<String, String>();
    inputs.forEach(input -> inputNamesById.put(input.id(), input.name()));
    return decisions.stream()
        .map(decision -> {
          String id = Objects.toString(decision.getId(), "");
          var inputIds = new LinkedHashSet<String>();
          collectInputs(id, requirementsById, inputIds, new LinkedHashSet<>());
          List<String> requiredInputs = inputIds.stream().map(inputNamesById::get).filter(Objects::nonNull).toList();
          return new DmnModelInfo.Decision(id, Objects.toString(decision.getName(), ""),
              declared(typeRef(decision.getVariable())), requiredInputs, outputs(decision, types));
        })
        .toList();
  }

  /**
   * One result named like the decision; or, when its decision table has several output columns, the entries of the
   * structure it gives, named like the columns. A table that gives every matching rule gives one result too: a list,
   * of its rows or of the values of its one column.
   */
  private static List<DmnModelInfo.Output> outputs(Decision decision, TypeReader types) {
    String name = Objects.toString(decision.getName(), "");
    QName typeRef = typeRef(decision.getVariable());
    if (decision.getExpression() instanceof DecisionTable table) {
      List<OutputClause> columns = table.getOutput();
      boolean everyRule = givesEveryRule(table);
      if (columns.size() > 1) {
        var row = row(columns, types, types.of(typeRef));
        return everyRule ? List.of(new DmnModelInfo.Output(name, new MappedType.ListOf(row)))
            : row.components().entrySet().stream()
                .map(column -> new DmnModelInfo.Output(column.getKey(), column.getValue())).toList();
      }
      if (typeRef == null && columns.size() == 1) {
        typeRef = columns.get(0).getTypeRef();
      }
      if (everyRule) {
        return List.of(new DmnModelInfo.Output(name, listOf(types.of(typeRef))));
      }
    }
    return List.of(new DmnModelInfo.Output(name, types.of(typeRef)));
  }

  /**
   * The row of a table with several output columns: a structure with a component per column. A column without a type
   * has the type of the component of the same name of the type of its decision, if it has one.
   */
  private static MappedType.Structure row(List<OutputClause> columns, TypeReader types, MappedType decisionType) {
    var row = new MappedType.Structure(null);
    for (OutputClause column : columns) {
      String name = column.getName() != null ? column.getName() : Objects.toString(column.getLabel(), "");
      MappedType type = types.of(column.getTypeRef());
      if (type instanceof MappedType.Other other && other.name() == null
          && decisionType instanceof MappedType.Structure structure && structure.components().containsKey(name)) {
        type = structure.components().get(name);
      }
      row.addComponent(name, type);
    }
    return row;
  }

  /** @return whether the table gives a list: every matching rule, not aggregated to one value like their sum */
  private static boolean givesEveryRule(DecisionTable table) {
    return HIT_POLICIES_OF_A_LIST.contains(table.getHitPolicy()) && table.getAggregation() == null;
  }

  /** @return the type of a list of that type; the type itself if the file declares the list already */
  private static MappedType listOf(MappedType type) {
    return type instanceof MappedType.ListOf ? type : new MappedType.ListOf(type);
  }

  private static Requirements requirements(Decision decision) {
    var inputIds = new ArrayList<String>();
    var decisionIds = new ArrayList<String>();
    for (InformationRequirement requirement : decision.getInformationRequirement()) {
      if (requirement.getRequiredInput() != null) {
        inputIds.add(idOf(requirement.getRequiredInput()));
      }
      if (requirement.getRequiredDecision() != null) {
        decisionIds.add(idOf(requirement.getRequiredDecision()));
      }
    }
    return new Requirements(inputIds, decisionIds);
  }

  private static void collectInputs(String decisionId, Map<String, Requirements> requirementsById, Set<String> inputIds,
      Set<String> visitedDecisionIds) {
    if (!visitedDecisionIds.add(decisionId)) {
      return;
    }
    var requirements = requirementsById.get(decisionId);
    if (requirements == null) {
      return;
    }
    inputIds.addAll(requirements.inputIds());
    requirements.decisionIds().forEach(id -> collectInputs(id, requirementsById, inputIds, visitedDecisionIds));
  }

  private static String idOf(DMNElementReference reference) {
    String href = Objects.toString(reference.getHref(), "");
    int hashIndex = href.lastIndexOf('#');
    return hashIndex < 0 ? href : href.substring(hashIndex + 1);
  }

  private static QName typeRef(InformationItem variable) {
    return variable == null ? null : variable.getTypeRef();
  }

  /** @return the type as the file declares it, with its prefix; null if it declares none */
  private static String declared(QName typeRef) {
    if (typeRef == null) {
      return null;
    }
    return typeRef.getPrefix().isEmpty() ? typeRef.getLocalPart() : typeRef.getPrefix() + ":" + typeRef.getLocalPart();
  }

  private static <T> List<T> elements(Definitions definitions, Class<T> type) {
    return definitions.getDrgElement().stream().filter(type::isInstance).map(type::cast).toList();
  }
}
