import assert from "node:assert/strict";
import test from "node:test";

import { fetchBackendSystemStatus } from "../lib/system-status";

const UP_RESPONSE = {
  status: "UP" as const,
  services: {
    api: "UP" as const,
    applicationDatabase: "UP" as const,
    aiService: "UP" as const,
    knowledgeDatabase: "UP" as const,
  },
  checkedAt: "2026-11-29T10:00:00Z",
};

test("accepts a successful typed backend response", async () => {
  const result = await fetchBackendSystemStatus({
    baseUrl: "http://api:8080",
    fetchImplementation: async () => Response.json(UP_RESPONSE, { status: 200 }),
  });
  assert.equal(result.httpStatus, 200);
  assert.deepEqual(result.body, UP_RESPONSE);
});

test("preserves a valid backend dependency failure", async () => {
  const downResponse = {
    ...UP_RESPONSE,
    status: "DOWN" as const,
    services: { ...UP_RESPONSE.services, aiService: "DOWN" as const },
  };
  const result = await fetchBackendSystemStatus({
    fetchImplementation: async () => Response.json(downResponse, { status: 503 }),
  });
  assert.equal(result.httpStatus, 503);
  assert.equal(result.body.services.aiService, "DOWN");
});

test("rejects malformed backend responses", async () => {
  await assert.rejects(
    fetchBackendSystemStatus({
      fetchImplementation: async () => Response.json({ status: "UP" }),
    }),
    /Invalid backend status response/,
  );
});

test("aborts a backend request after the bounded timeout", async () => {
  const hangingFetch: typeof fetch = (_input, init) =>
    new Promise((_resolve, reject) => {
      init?.signal?.addEventListener("abort", () => reject(new DOMException("Aborted", "AbortError")));
    });

  await assert.rejects(
    fetchBackendSystemStatus({ fetchImplementation: hangingFetch, timeoutMs: 5 }),
    (error: unknown) => error instanceof DOMException && error.name === "AbortError",
  );
});

test("rejects unexpected backend HTTP errors", async () => {
  await assert.rejects(
    fetchBackendSystemStatus({
      fetchImplementation: async () => new Response(null, { status: 500 }),
    }),
    /Unexpected backend status code/,
  );
});
