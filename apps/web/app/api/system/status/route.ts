import { NextResponse } from "next/server";

import {
  fetchBackendSystemStatus,
  type SystemStatus,
} from "@/lib/system-status";

export async function GET() {
  if ((process.env.APP_ENV ?? "development") !== "development") {
    return NextResponse.json({ status: "NOT_FOUND" }, { status: 404 });
  }

  try {
    const result = await fetchBackendSystemStatus();
    return NextResponse.json(result.body, { status: result.httpStatus });
  } catch {
    const response: SystemStatus = {
      status: "DOWN",
      services: {
        api: "DOWN",
        applicationDatabase: "UNKNOWN",
        aiService: "UNKNOWN",
        knowledgeDatabase: "UNKNOWN",
      },
      checkedAt: new Date().toISOString(),
    };
    return NextResponse.json(response, { status: 503 });
  }
}
