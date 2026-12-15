import { extensions } from 'vscode';
import type { DesignerApi, DesignerExports } from './designer-api-types';

export type { DataClass, DesignerApi, ProjectContext } from './designer-api-types';

/** The Axon Ivy Designer, see the extensionDependencies of package.json. */
export const DESIGNER_EXTENSION = 'axonivy.vscode-designer-14';

/**
 * The API of the Designer, version 1, see designer-api-types.ts: a copy of the file of vscode-designer.
 *
 * @returns undefined for a Designer without it
 */
export const designerApi = async (): Promise<DesignerApi | undefined> => {
  const designer = extensions.getExtension<Partial<DesignerExports>>(DESIGNER_EXTENSION);
  if (!designer) {
    return undefined;
  }
  const exports = designer.isActive ? designer.exports : await designer.activate();
  try {
    return exports?.getApi?.(1);
  } catch {
    return undefined;
  }
};
