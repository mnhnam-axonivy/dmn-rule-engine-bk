# DMN Rule Engine for VS Code

A VS Code extension for DMN rules in Axon Ivy projects, next to the Axon Ivy Designer. What it does for its users is in [extension/README.md](extension/README.md), its page in the `.vsix`.

| Folder      | Content       |
| ----------- | ------------- |
| `extension` | The extension |

## Development

The Node.js of `.nvmrc` and pnpm, in this folder: the extension is a pnpm workspace of its own, beside the Ivy projects of the repository. The layout, the scripts and the settings follow [vscode-designer](https://github.com/axonivy/vscode-designer).

| Command            | What it does                                                                                                                                            |
| ------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `pnpm install`     | Installs the dependencies; `@axonivy` packages come from `npmjs-registry.ivyteam.ch`                                                                    |
| `pnpm run build`   | Builds the extension into `extension/dist`                                                                                                              |
| `pnpm run test`    | Runs the tests of the extension and runs them again on every change                                                                                     |
| `pnpm run check`   | Type check, lint, format check, tests and the check of the texts, as the CI: lint into `eslint.xml`, tests into `extension/report.xml` when `CI` is set |
| `pnpm run i18n`    | Adds the missing keys to the translations and fills them                                                                                                |
| `pnpm run package` | Builds for production and packages `extension/dmn-rule-engine-<version>.vsix`                                                                           |

**Run Extension** in VS Code (F5), with the root of the repository open, watches the extension and starts a window with this extension and the installed Designer.
