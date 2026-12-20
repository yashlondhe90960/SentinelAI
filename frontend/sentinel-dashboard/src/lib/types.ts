export interface UserProfile {
  id: string;
  email: string;
  fullName: string;
  roles: string[];
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  expiresInMs: number;
  user: UserProfile;
}

export interface ServiceNode {
  id: string;
  serviceName: string;
  environment: string;
  serviceType: string;
  healthStatus: "HEALTHY" | "DEGRADED" | "DOWN" | "UNKNOWN";
  ownerTeam?: string;
  lastSeenAt: string;
}

export interface DependencyEdge {
  id: string;
  sourceService: string;
  targetService: string;
  dependencyType: string;
  status: string;
}

export interface TopologyGraph {
  nodes: ServiceNode[];
  edges: DependencyEdge[];
}

export interface LogRecord {
  id: string;
  serviceName: string;
  environment: string;
  logLevel: string;
  message: string;
  traceId?: string;
  eventTimestamp: string;
}

export interface MetricRecord {
  id: string;
  serviceName: string;
  environment: string;
  metricName: string;
  metricValue: number;
  unit?: string;
  eventTimestamp: string;
}

export interface TraceRecord {
  id: string;
  traceId: string;
  spanId: string;
  serviceName: string;
  operationName: string;
  durationMs: number;
  status: string;
  startTime: string;
}

export interface Anomaly {
  id: string;
  serviceName: string;
  environment: string;
  anomalyType: string;
  metricName: string;
  observedValue: number;
  baselineValue?: number;
  severity: "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";
  lifecycleStatus: "DETECTED" | "INVESTIGATING" | "DIAGNOSED" | "RESOLVED";
  traceId?: string;
  correlationGroupId?: string;
  detectedAt: string;
}

export interface CorrelationGroup {
  id: string;
  candidateRootService: string;
  affectedServicesJson: string;
  correlationScore: number;
  rationale: string;
  status: string;
  createdAt: string;
}

export interface DiagnosisSummary {
  id: string;
  anomalyId?: string;
  primaryService: string;
  summary: string;
  severity: string;
  status: string;
  createdAt: string;
}

export interface DiagnosisDetail {
  diagnosisId: string;
  anomalyId?: string;
  primaryService: string;
  status: string;
  summary: string;
  severity: string;
  rootCauseHypotheses: { cause: string; confidence: number; evidence: string[] }[];
  affectedServices: string[];
  recommendedInvestigations: string[];
  missingEvidence: string[];
  limitations: string[];
  modelName?: string;
  promptVersion?: string;
  temperature?: number;
  inputTokens?: number;
  outputTokens?: number;
  latencyMs?: number;
  confidenceDisclaimer: string;
  createdAt: string;
}

export interface EvaluationDataset {
  id: string;
  name: string;
  version: string;
  description?: string;
  createdAt: string;
}

export interface EvaluationCase {
  id: string;
  datasetId: string;
  scenarioCode: string;
  title: string;
  description: string;
  primaryService: string;
  expectedRootCause: string;
  expectedAffectedServicesJson: string;
  inputTelemetryJson: string;
}

export interface EvaluationRun {
  id: string;
  datasetId?: string;
  runMode: string;
  targetModel: string;
  diagnosisPromptVersion: string;
  temperature?: number;
  toolsEnabled: boolean;
  repetitions: number;
  status: string;
  regressionDetected: boolean;
  aggregateMetricsJson?: string;
  regressionReportJson?: string;
  startedAt: string;
  completedAt?: string;
}

export interface EvaluationResult {
  id: string;
  runId: string;
  scenarioCode?: string;
  diagnosisId?: string;
  repetitionIndex: number;
  schemaValid: boolean;
  rootCauseAccuracy?: number;
  evidenceGroundingScore: number;
  hallucinationCount: number;
  affectedServicesF1?: number;
  completenessScore: number;
  latencyMs: number;
  inputTokens?: number;
  outputTokens?: number;
  estimatedCostUsd?: number;
  judgeRelevance?: number;
  judgeReasoning?: number;
  judgeRecommendationQuality?: number;
  judgeClarity?: number;
  judgeConfidence?: number;
  deterministicDetailsJson?: string;
  evaluatedAt: string;
}

export interface RunComparison {
  runAId: string;
  runBId: string;
  modelA: string;
  modelB: string;
  promptA: string;
  promptB: string;
  metricsA: Record<string, number>;
  metricsB: Record<string, number>;
  deltasBMinusA: Record<string, number>;
}
