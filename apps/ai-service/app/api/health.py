from typing import Literal

from fastapi import APIRouter, Request, Response, status
from pydantic import BaseModel

from app.infrastructure.database import KnowledgeDatabase

router = APIRouter(tags=["Health"])


@router.get("/health")
def health_check() -> dict[str, str]:
    return {
        "status": "UP",
        "service": "futurebridge-ai-service"
    }


class ReadinessDependencies(BaseModel):
    knowledgeDatabase: Literal["UP", "DOWN", "UNKNOWN"]
    pgvector: Literal["UP", "DOWN", "UNKNOWN"]


class ReadinessResponse(BaseModel):
    status: Literal["UP", "DOWN"]
    service: str
    dependencies: ReadinessDependencies


@router.get(
    "/ready",
    response_model=ReadinessResponse,
    responses={status.HTTP_503_SERVICE_UNAVAILABLE: {"model": ReadinessResponse}},
)
def readiness_check(request: Request, response: Response) -> ReadinessResponse:
    database: KnowledgeDatabase = request.app.state.knowledge_database
    readiness = database.check_readiness()
    if not readiness.is_ready:
        response.status_code = status.HTTP_503_SERVICE_UNAVAILABLE

    return ReadinessResponse(
        status="UP" if readiness.is_ready else "DOWN",
        service="futurebridge-ai-service",
        dependencies=ReadinessDependencies(
            knowledgeDatabase=readiness.knowledge_database,
            pgvector=readiness.pgvector,
        ),
    )
