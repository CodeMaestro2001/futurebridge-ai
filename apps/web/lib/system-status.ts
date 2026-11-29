export type DependencyStatus = "UP" | "DOWN" | "UNKNOWN";

export interface SystemStatus {
  status: "UP" | "DOWN";
  services: {
    api: DependencyStatus;
    applicationDatabase: DependencyStatus;
    aiService: DependencyStatus;
    knowledgeDatabase: DependencyStatus;
  };
  checkedAt: string;
}

export interface SystemStatusResult {
  httpStatus: 200 | 503;
  body: SystemStatus;
}

interface ClientOptions {
  baseUrl?: string;
  timeoutMs?: number;
  fetchImplementation?: typeof fetch;
}

const DEPENDENCY_STATUSES = new Set(["UP", "DOWN", "UNKNOWN"]);

export async function fetchBackendSystemStatus(
  options: ClientOptions = {},
): Promise<SystemStatusResult> {
  const baseUrl = options.baseUrl ?? process.env.API_INTERNAL_URL ?? "http://localhost:8080";
  const timeoutMs = options.timeoutMs ?? 4_000;
  const fetchImplementation = options.fetchImplementation ?? fetch;
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), timeoutMs);

  try {
    const response = await fetchImplementation(`${baseUrl}/api/v1/system/status`, {
      cache: "no-store",
      headers: { Accept: "application/json" },
      signal: controller.signal,
    });

    if (response.status !== 200 && response.status !== 503) {
      throw new Error("Unexpected backend status code");
    }

    const payload: unknown = await response.json();
    if (!isSystemStatus(payload)) {
      throw new Error("Invalid backend status response");
    }

    return { httpStatus: response.status, body: payload };
  } finally {
    clearTimeout(timeout);
  }
}

function isDependencyStatus(value: unknown): value is DependencyStatus {
  return typeof value === "string" && DEPENDENCY_STATUSES.has(value);
}

function isSystemStatus(value: unknown): value is SystemStatus {
  if (typeof value !== "object" || value === null) return false;
  const candidate = value as Partial<SystemStatus>;
  const services = candidate.services;
  return (
    (candidate.status === "UP" || candidate.status === "DOWN") &&
    typeof candidate.checkedAt === "string" &&
    typeof services === "object" &&
    services !== null &&
    isDependencyStatus(services.api) &&
    isDependencyStatus(services.applicationDatabase) &&
    isDependencyStatus(services.aiService) &&
    isDependencyStatus(services.knowledgeDatabase)
  );
}
