from contextlib import AbstractContextManager
from typing import Any

from app.infrastructure.database import DatabaseSettings, KnowledgeDatabase


SETTINGS = DatabaseSettings(
    host="postgres",
    port=5432,
    database="futurebridge_knowledge",
    user="futurebridge_ai",
    password="",
)


class FakeCursor(AbstractContextManager):
    def __init__(self, row: tuple[Any, ...] | None = None, error: Exception | None = None):
        self.row = row
        self.error = error

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc_value, traceback):
        return False

    def execute(self, query: str) -> None:
        assert "current_database()" in query
        assert "<->" in query
        if self.error:
            raise self.error

    def fetchone(self):
        return self.row


class FakeConnection(AbstractContextManager):
    def __init__(self, cursor: FakeCursor):
        self._cursor = cursor

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc_value, traceback):
        return False

    def cursor(self) -> FakeCursor:
        return self._cursor


class FakePool:
    def __init__(self, *, cursor: FakeCursor, **kwargs: Any):
        self.cursor = cursor
        self.kwargs = kwargs
        self.open_calls: list[bool] = []
        self.closed = False

    def open(self, *, wait: bool) -> None:
        self.open_calls.append(wait)

    def close(self) -> None:
        self.closed = True

    def connection(self, *, timeout: int) -> FakeConnection:
        assert timeout == SETTINGS.connection_timeout_seconds
        return FakeConnection(self.cursor)


def build_database(cursor: FakeCursor):
    holder: dict[str, FakePool] = {}

    def factory(**kwargs: Any) -> FakePool:
        pool = FakePool(cursor=cursor, **kwargs)
        holder["pool"] = pool
        return pool

    return KnowledgeDatabase(SETTINGS, pool_factory=factory), holder


def test_database_check_verifies_identity_query_and_vector_distance() -> None:
    database, _ = build_database(FakeCursor(("futurebridge_knowledge", "futurebridge_ai", 1, True, 1.0)))
    readiness = database.check_readiness()
    assert readiness.knowledge_database == "UP"
    assert readiness.pgvector == "UP"


def test_database_query_failure_is_sanitized() -> None:
    database, _ = build_database(FakeCursor(error=RuntimeError("secret database error")))
    readiness = database.check_readiness()
    assert readiness.knowledge_database == "DOWN"
    assert readiness.pgvector == "UNKNOWN"


def test_missing_vector_extension_fails_pgvector_readiness() -> None:
    database, _ = build_database(FakeCursor(("futurebridge_knowledge", "futurebridge_ai", 1, False, 1.0)))
    readiness = database.check_readiness()
    assert readiness.knowledge_database == "UP"
    assert readiness.pgvector == "DOWN"


def test_pool_configuration_is_bounded_and_cleanup_closes_pool() -> None:
    database, holder = build_database(FakeCursor(("futurebridge_knowledge", "futurebridge_ai", 1, True, 1.0)))
    database.open()
    database.close()
    pool = holder["pool"]
    assert pool.kwargs["min_size"] == 1
    assert pool.kwargs["max_size"] == 5
    assert pool.kwargs["timeout"] == 3
    assert pool.kwargs["open"] is False
    assert pool.open_calls == [False]
    assert pool.closed is True
