export type SpecStatus =
  | 'New'
  | 'Validated'
  | 'Under Review'
  | 'Implemented'
  | 'Tested'
  | 'Released';

export const SPEC_STATUSES: SpecStatus[] = [
  'New',
  'Validated',
  'Under Review',
  'Implemented',
  'Tested',
  'Released',
];

export interface ModuleDefinition {
  id: string;
  code: string;
  name: string;
  description: string;
}

export interface SpecActor {
  id: string;
  name: string;
  role: string;
  responsibilities: string[];
}

export interface GlossaryEntry {
  term: string;
  definition: string;
  previousTerm?: string;
}

export interface ProjectMeta {
  name: string;
  description: string;
  modules: ModuleDefinition[];
  actors: SpecActor[];
  glossary: GlossaryEntry[];
}

export interface SpecItem {
  id: string;
  moduleId: string;
  subModule: string;
  title: string;
  description: string;
  status: SpecStatus;
  businessRules: string[];
  acceptanceCriteria: string[];
  entities: string[];
  dependencies: string[];
  notes?: string;
  _rawYaml?: string;
}

export interface AiChatProposal {
  action: 'upsert_spec' | 'upsert_entity';
  label: string;
  reason: string;
  spec?: Partial<SpecItem> & { id: string };
  entity?: Partial<EntityDefinition> & { name: string };
}

export interface AiChatMessage {
  id: string;
  role: 'user' | 'assistant';
  content: string;
  proposals?: AiChatProposal[];
  timestamp: string;
}

export interface EntityField {
  name: string;
  type: string;
  required: boolean;
  key?: 'PK' | 'FK' | 'UQ' | '';
  description?: string;
}

export interface EntityRelation {
  target: string;
  cardinality: '1..1' | '1..*' | '*..1' | '*..*' | '1..0..1';
  label: string;
}

export interface EntityDefinition {
  name: string;
  description: string;
  category?: string;
  fields: EntityField[];
  relations: EntityRelation[];
  _rawYaml?: string;
}

export interface GitChange {
  code: string;
  path: string;
}

export interface GitStatus {
  isGitRepo: boolean;
  branch: string;
  remoteUrl: string;
  changes: GitChange[];
  headHash: string;
  headMessage: string;
}

export interface GitRef {
  ref: string;
  shortHash: string;
  date: string;
  author: string;
  message: string;
  tags: string[];
}

export interface ProjectRegistryEntry {
  id: string;
  name: string;
  description: string;
  path: string;
  git: GitStatus;
}

export interface ProjectSnapshot {
  ref: string;
  meta: ProjectMeta;
  specs: SpecItem[];
  entities: EntityDefinition[];
}

export interface AiConfig {
  provider: 'gemini' | 'openai-compatible';
  apiKey: string;
  model: string;
  baseUrl: string;
}

export type CheckSeverity = 'error' | 'warning' | 'info';
export type CheckCategory = 'contradiction' | 'gap' | 'entity_mismatch' | 'clarity';

export interface CheckFinding {
  id: string;
  specId: string;
  severity: CheckSeverity;
  category: CheckCategory;
  message: string;
  suggestion?: string;
  relatedSpecIds?: string[];
}

export interface CheckReport {
  checkedAt: string;
  summary: string;
  findings: CheckFinding[];
}
