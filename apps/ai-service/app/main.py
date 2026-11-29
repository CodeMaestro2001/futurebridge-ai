from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI
from app.api.health import router as health_router
from app.infrastructure.database import DatabaseSettings, KnowledgeDatabase


def create_app(database: KnowledgeDatabase | None = None) -> FastAPI:
    knowledge_database = database or KnowledgeDatabase(DatabaseSettings.from_environment())

    @asynccontextmanager
    async def lifespan(application: FastAPI) -> AsyncIterator[None]:
        application.state.knowledge_database = knowledge_database
        knowledge_database.open()
        try:
            yield
        finally:
            knowledge_database.close()

    application = FastAPI(lifespan=lifespan)
    application.include_router(health_router)

    @application.get("/")
    def root() -> dict[str, str]:
        return {"message": "FutureBridge AI service is running"}

    return application


app = create_app()
