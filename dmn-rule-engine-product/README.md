# Axon Ivy Rules Engine

*[Deutsche Version](README_DE.md)*

Use business rules in your processes without writing code. Rules are [DMN](https://www.omg.org/dmn/) decision
tables, stored as `.dmn` files in your Ivy project. The DMN engine of Apache KIE (Kogito and Drools) evaluates them
inside the Axon Ivy Engine, so there is nothing else to install or run.

- **Business Rule Task**: a process element that evaluates a decision with your process data.
- **New DMN Rule**: generates a decision table from your data classes. You only fill in the rules.
- **Change rules without deployment**: edit, version, activate (now or at a date) and roll back rules in the Axon Ivy
  Portal or in a browser editor dialog.

## Demo

Start `InvoicePricingDemo/start.ivp` to see an invoice with six lines. Discounts are calculated by `dmn/invoice-discount.dmn`. Change the invoice and click **Apply rules** to see the discounts, total, and matched rules.

Try these scenarios:

1. **Customer tier:** Change Silver to Gold. The discount increases from 2% to 5%, plus 1% special discount for the 3 accessory lines.
2. **Line categories:** Change a line's category to see how accessory discounts change.
3. **Order value:** Increase laptops from 4 to 5. The total reaches 10,400, triggering the rule for orders of 10,000 or more.
4. **Live rule update:** In Portal → **Rule Management**, change "Silver customer" from 2% to 3%, then click **Save and activate**. Click **Apply rules** to see the change take effect without redeployment. Use **Rollback** to undo it.

How the demo is built:

- The callable `InvoicePricing`, `price(Invoice)`, sums the lines into `orderAmount`, runs a Business Rule Task with
  **Inputs from** and **Results to** both set to `in.invoice`, then applies the discounts. Errors are returned in
  `errorCode` and `errorMessage`.
- New DMN Rule generated the decision table `invoice_discount` from the data classes `Invoice` (input) and
  `InvoiceDiscount` (output). It has 16 rules and hit policy FIRST. Two of its columns compute values from the invoice
  lines in FEEL: `count(invoice.lines[category = "Accessories"])` and `count(distinct values(invoice.lines.category))`.

## Setup

### 1. Install and configure

- **`dmn-rule-engine`**: the connector, with the DMN engine built in. You can change its variables:

  ```yaml
  @variables.yaml@
  ```

- **`dmn-rule-engine-editor`** (optional): the browser editor for rules. It is a separate project because it is large
  (11 MB). Deploy it wherever rules are edited in the browser, including for the Portal. The Market installs it with
  the demo.
- **VS Code extension *Axon Ivy DMN Rules*** (`dmn-rule-engine-vscode` in this repository): adds New DMN Rule and the
  DMN Rules view. Install it next to the Axon Ivy Designer extension. The Designer must share the selected process
  element with other extensions.

### 2. Create a DMN rule

1. In VS Code, right-click a file of your project and choose **Axon Ivy › New › New DMN Rule**, or run **Axon Ivy: New
   DMN Rule** from the command palette. Enter a name such as `member-discount`. This creates `dmn/<name>.dmn`.
2. On the page that opens, choose an input data class and an output data class, then click **Create decision table**.
   **Skip** keeps a default table with one text input and one text output, for you to rename.
3. In the DMN editor, write your rules above the placeholder rule.

The input data class becomes one input, such as `invoice`, with a column for each field, including the fields of
nested data classes (`invoice.customer.tier`). The output data class gets a column for each field. Fields of
[unsupported types](#supported-types) are left out.

The model is named after its file. The name must be unique across your project and the projects it requires, but the
extension only checks your own project.

You can also copy an existing `.dmn` file into the `dmn` folder. To edit `.dmn` files in VS Code, use the
[Apache KIE DMN editor for VS Code](https://marketplace.visualstudio.com/items?itemName=kie-group.vscode-extension-kogito-bundle).

### 3. Use the rule in a process

1. Add a **BusinessRuleTask** (*Extensions › Program Elements*).
2. Select a **DMN decision** in the mask: `model › decision` or `model › all decisions`. The dropdown lists decisions from all project `.dmn` files, including their inputs and results.
3. Click **Rule Mapping** to open the **DMN Rules** view. Configure:
   - **Inputs from**: Object to read inputs from (e.g. `in.invoice`, `in`, or a calculation).
   - **Results to**: Object to write results to (e.g. `in.invoice` or `in`). Leave empty to skip writing results.

**Mapping is based on field names:**

- **Inputs:** Each input reads the field with the same name (e.g. `orderAmount` → `in.invoice.orderAmount`). If there is only one input and no matching field, the whole object is used. This supports the `invoice` input created by New DMN Rule.
- **Results:** Results first map to a field named after the decision. Otherwise, structured results map by output column names, preserving other fields. If neither applies, a single decision's result becomes the object itself (e.g. a number assigned to `in.invoice.discountPercent`).

**Validation before execution:**

- Missing fields or incompatible structure/list types raise `rule:engine:mapping`.
- Unused fields generate a warning in the Runtime Log, once per element.

**Existing elements:** Elements saved before **Inputs from** and **Results to** were introduced continue matching fields across the entire process data by name. A notice appears in the Runtime Log until you configure these objects.

### Supported types

Types are mapped in both directions:

| DMN | Process data |
| --- | --- |
| string | String |
| number | Number, Integer, Long, Short, Byte, Double, Float, BigDecimal, BigInteger and their primitives |
| boolean | Boolean, boolean |
| date | Date, java.time.LocalDate |
| time | Time, java.time.LocalTime |
| date and time | DateTime, java.util.Date, java.time.LocalDateTime |
| structure (item definition with components) | a data class: each component maps to the field with the same name |
| list (item definition that is a collection) | List or java.util.List of one of these types |

A type defined in the model counts as its base type. For example, a string with allowed values is a string.

- **Dates and times** are sent as ISO text without a zone: `2026-01-15`, `10:30:00`, `2026-01-15T10:30:00`. A date
  and time is local to the Axon Ivy Engine's time zone. A date-and-time result with an offset or a zone is converted
  to that time zone. A date and a date and time convert to each other: a date and time gives its day, and a date
  becomes a date and time at midnight.
- **Numbers**: a result with decimals, or one that is too large, raises `rule:engine:mapping` when its field holds
  whole numbers, such as Integer or Long.
- **Data classes** send only the components declared by the DMN structure. A component missing from the data class is
  an error. A structure written to a data class field creates a new object of that data class.
- **Empty fields** are sent as `null`.
- **Multiple matches**: hit policies that return every matching rule (COLLECT without aggregation, RULE ORDER, OUTPUT
  ORDER) return a list. It holds the rows, which fill a list of data classes, or the values of the table's single
  column.

Other types are refused, also inside a structure or a list:

- **In the model**: durations, functions, `Any`, and inputs or results without a type.
- **In the process data**: any field type not in the table above, such as an enum or a Duration, when an input or a
  result maps to it. Such a field that the model does not use is ignored.

Where they are caught:

- New DMN Rule leaves out fields of other types.
- The decision dropdown marks decisions that use such a type *not supported*.
- **Check** in the Portal and the editor reports them, and the model cannot be saved or activated.
- At runtime, a model with such a type is never stored. Every Business Rule Task that uses the model fails with
  `rule:engine:dmn` (code `UNSUPPORTED_TYPE`), even for a decision the dropdown does not mark.
- Process data whose type does not match the model raises `rule:engine:mapping`, with the location of the value.

### Errors and traceability

Catch errors with an Error Boundary Event or an Error Start Event. The code `rule:engine` catches all of them.

| BPMN error | Raised when |
| --- | --- |
| `rule:engine:timeout` | The engine did not answer within `com.axonivy.utils.dmn.rule.engine.timeoutSeconds`. |
| `rule:engine:dmn` | The model or decision is unknown, there is no active version, the DMN file is invalid or uses an unsupported type, or evaluation failed. The error attribute `ruleEngineCode` holds the detail, for example `NO_ACTIVE_VERSION`. |
| `rule:engine:mapping` | No decision is selected, there is no input object, a field is missing, a result does not fit its field, or a type is not supported. |

The task always evaluates the **active** version of a model and records that version on the case in the custom field
`ruleVersion_<model>`:

```java
ivy.case.customFields().stringField("ruleVersion_invoice-discount").getOrNull()
```

### Change rules in the Portal

If the Axon Ivy Portal runs in the same security context, Portal administrators (role `AXONIVY_PORTAL_ADMIN`) see a
**Rule Management** tab in **Admin Settings**. Without the rule engine the tab is hidden and the Portal works as
before.

- The tab lists every stored model with its active version, plus project `.dmn` files that are not stored yet.
- **Edit** opens the editor dialog in the tab. This needs `dmn-rule-engine-editor`, and the tab says so if it is
  missing. **Check** validates the model. **Save as draft** and **Save and activate** store a new version, with the
  current user as author. **Close** returns to the list.
- **Show versions** lists all versions. From there you can open, activate or roll back any of them.

Rule owners change conditions and results. If a version also changes the model's **fields**, meaning its decisions,
their inputs or their results, it is saved as a draft and cannot be activated, because processes map the fields of the
project's `.dmn` file. Adding, removing or retyping a component of a structure counts as a field change. To activate
such a version, a developer makes the same change in the project file, updates the Business Rule Tasks and deploys.
**Show versions** shows which fields a version changes.

### Edit rules in any process

`dmn-rule-engine-editor` contains the dialog `com.axonivy.utils.dmn.rule.engine.editor.RuleEditor` with the Apache KIE
DMN editor. It opens the active version of a model, a version you name, or the project's `.dmn` file if the model is
not stored yet. To change a table, select its decision in the diagram and click **Edit**. **Check**, **Save as draft**
and **Save and activate** work as in the Portal.

| Open it from | How |
| --- | --- |
| A process in a project that requires `dmn-rule-engine-editor` | Dialog Call of `RuleEditor`, `start(String model, Integer version)`. A null version opens the active one. |
| A link, or a project without the dependency | The process start `RuleEditor/editRule.ivp`, with the parameters `model` and optionally `version` |
| The Axon Ivy Portal | **Edit** in Rule Management |

For now, anyone can open the process start. A permission will follow. Its cases and tasks carry the custom field
`HIDE`, so the Portal does not list them.

### Rule versions

Every change creates a new version, and at most one version of a model is active.

| Status | Meaning |
| --- | --- |
| draft | Stored but not released. Can be evaluated explicitly for a test run. |
| approved | Released. With an effective date, it becomes active at that time. |
| active | Answers all evaluations of the model. |
| retired | Replaced or withdrawn. Still available for a rollback. |

**Storage.** Versions are files in the Ivy application's file area: `rule-engine/<model>/` holds `versions.json` and
the `.dmn` file of each version. Back them up with the engine's data directory. In a cluster, the data directory must
be on shared storage. In the Designer, redeploying the application clears the file area, so versions saved in the
Portal are lost there.

**Project versus live versions.** The project provides the first version, and the application holds the live ones.

- When a project starts, and whenever a `.dmn` file changes, the file is stored as a version with source *project*,
  unless the same content is already stored.
- A project version becomes active if no version is active yet, or if the active one also came from a project. So
  during development, a saved file is live with the next evaluation.
- A deployment never replaces a version activated in the Portal or through the API. The project version is stored as
  a draft instead, so you can activate it on purpose.
- To bring the live rules back into the project, export the version with `RuleEngine.export`.

**Java API**, for building your own rules UI:

```java
ModelVersion draft = RuleEngine.register("invoice-discount", dmnXml, "rule.editor", "Silver customers get 3%");
RuleEngine.approve("invoice-discount", draft.version());
RuleEngine.activate("invoice-discount", draft.version(), "rule.approver");            // live now
RuleEngine.activate("invoice-discount", draft.version(), "rule.approver", effective);  // live at a date
RuleEngine.rollback("invoice-discount", "rule.approver");                              // back to the previous version
List<ModelVersion> versions = RuleEngine.versions("invoice-discount");
```

### Migrate decision tables from XLS

1. Convert each XLS decision table into a `.dmn` file, with one column per condition and action and one rule per row.
   An AI assistant does this well. Review the result in the DMN editor.
2. Run the same test cases against the old XLS rules and the new model. You can evaluate a draft before activating it
   with `RuleEngine.evaluate(model, version, decision, input)`.
3. Count a table as migrated only when the results are identical.
