from fastapi.testclient import TestClient

from app.infrastructure.database import KnowledgeDatabaseReadiness
from app.main import create_app


class FakeKnowledgeDatabase:
    def __init__(self, readiness: KnowledgeDatabaseReadiness) -> None:
        self.readiness = readiness
        self.opened = False
        self.closed = False

    def open(self) -> None:
        self.opened = True

    def close(self) -> None:
        self.closed = True

    def check_readiness(self) -> KnowledgeDatabaseReadiness:
        return self.readiness


def test_health_endpoint_remains_up_when_database_is_down() -> None:
    database = FakeKnowledgeDatabase(KnowledgeDatabaseReadiness("DOWN", "UNKNOWN"))
    with TestClient(create_app(database)) as client:
        response = client.get("/health")

    assert response.status_code == 200
    assert response.json() == {
        "status": "UP",
        "service": "futurebridge-ai-service",
    }


def test_readiness_endpoint_verifies_database_and_pgvector() -> None:
    database = FakeKnowledgeDatabase(KnowledgeDatabaseReadiness("UP", "UP"))
    with TestClient(create_app(database)) as client:
        response = client.get("/ready")

    assert response.status_code == 200
    assert response.json() == {
        "status": "UP",
        "service": "futurebridge-ai-service",
        "dependencies": {
            "knowledgeDatabase": "UP",
            "pgvector": "UP",
        },
    }


def test_readiness_returns_sanitized_503_for_database_failure() -> None:
    database = FakeKnowledgeDatabase(KnowledgeDatabaseReadiness("DOWN", "UNKNOWN"))
    with TestClient(create_app(database)) as client:
        response = client.get("/ready")

    assert response.status_code == 503
    assert response.json() == {
        "status": "DOWN",
        "service": "futurebridge-ai-service",
        "dependencies": {
            "knowledgeDatabase": "DOWN",
            "pgvector": "UNKNOWN",
        },
    }
    assert "password" not in response.text.lower()
    assert "exception" not in response.text.lower()


def test_readiness_reports_vector_failure_separately() -> None:
    database = FakeKnowledgeDatabase(KnowledgeDatabaseReadiness("UP", "DOWN"))
    with TestClient(create_app(database)) as client:
        response = client.get("/ready")

    assert response.status_code == 503
    assert response.json()["dependencies"] == {
        "knowledgeDatabase": "UP",
        "pgvector": "DOWN",
    }


def test_lifespan_opens_and_closes_database_resources() -> None:
    database = FakeKnowledgeDatabase(KnowledgeDatabaseReadiness("UP", "UP"))

    with TestClient(create_app(database)) as client:
        assert database.opened is True
        assert database.closed is False
        assert client.get("/health").status_code == 200

    assert database.closed is True
