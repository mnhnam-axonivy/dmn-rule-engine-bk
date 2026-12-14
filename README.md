# Axon Ivy Rules Engine

Replacement of the built-in Drools engine of Axon Ivy: DMN rules are evaluated by a DMN engine of Apache KIE and are
used in processes through the program element **Business Rule Task**. A VS Code extension beside the Axon Ivy Designer
creates the rules from the data classes of a project.

## Modules

| Module | Content |
| --- | --- |
| [dmn-rule-engine](dmn-rule-engine) | Ivy connector: the program element Business Rule Task, the versions of the models and the DMN engine. |
| [dmn-rule-engine-editor](dmn-rule-engine-editor) | The DMN editor dialog, a project of its own beside the connector. |
| [dmn-rule-engine-demo](dmn-rule-engine-demo) | The demo. |
| [dmn-rule-engine-test](dmn-rule-engine-test) | Tests of the connector. |
| [dmn-rule-engine-product](dmn-rule-engine-product) | Market product: README, product.json. |
| [dmn-rule-engine-vscode](dmn-rule-engine-vscode) | The VS Code extension beside the Axon Ivy Designer. A pnpm workspace, not a Maven module, see its [README](dmn-rule-engine-vscode/README.md). |

## Build and test

| Command | What runs |
| --- | --- |
| `mvn verify` | Java 25 and Maven: the Ivy projects, built with the project-build-plugin, which runs the tests in an Ivy engine. |
| `pnpm run check` in `dmn-rule-engine-vscode` | The VS Code extension, with Node.js 24 and pnpm: type check, lint, format check, tests and the check of the texts. `pnpm run package` builds its `.vsix`. |

CI: `.github/workflows/ci.yml` builds the Ivy projects with the shared build of the Axon Ivy Market, for pull
requests, on main and every night, and `.github/workflows/dev.yml` builds them against the nightly build of
the Axon Ivy Engine. `.github/workflows/vscode.yml` checks and packages the extension when
`dmn-rule-engine-vscode` changes. The release workflows are the shared ones of the Axon Ivy Market.
