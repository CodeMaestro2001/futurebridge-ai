from __future__ import annotations

from dataclasses import dataclass
import os
from typing import Any, Callable

from psycopg_pool import ConnectionPool


READINESS_QUERY = """
SELECT
    current_database() AS database_name,
    current_user AS database_user,
    1 AS probe,
    EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'vector') AS vector_available,
    ('[1,2,3]'::vector <-> '[1,2,4]'::vector) AS vector_distance
"""


@dataclass(frozen=True)
class DatabaseSettings:
    host: str
    port: int
    database: str
    user: str
    password: str
    min_pool_size: int = 1
    max_pool_size: int = 5
    connection_timeout_seconds: int = 3
    query_timeout_milliseconds: int = 3_000

    @classmethod
    def from_environment(cls) -> "DatabaseSettings":
        return cls(
            host=os.getenv("DB_HOST", "localhost"),
            port=int(os.getenv("DB_PORT", "5432")),
            database=os.getenv("KNOWLEDGE_DB_NAME", "futurebridge_knowledge"),
            user=os.getenv("KNOWLEDGE_DB_USERNAME", "futurebridge_ai"),
            password=os.getenv("KNOWLEDGE_DB_PASSWORD", ""),
            min_pool_size=int(os.getenv("DB_POOL_MIN_SIZE", "1")),
            max_pool_size=int(os.getenv("DB_POOL_MAX_SIZE", "5")),
            connection_timeout_seconds=int(os.getenv("DB_CONNECTION_TIMEOUT_SECONDS", "3")),
            query_timeout_milliseconds=int(os.getenv("DB_QUERY_TIMEOUT_MILLISECONDS", "3000")),
        )

    def connection_string(self) -> str:
        return (
            f"host={self.host} port={self.port} dbname={self.database} "
            f"user={self.user} password={self.password}"
        )


@dataclass(frozen=True)
class KnowledgeDatabaseReadiness:
    knowledge_database: str
    pgvector: str

    @property
    def is_ready(self) -> bool:
        return self.knowledge_database == "UP" and self.pgvector == "UP"


class KnowledgeDatabase:
    def __init__(
        self,
        settings: DatabaseSettings,
        pool_factory: Callable[..., Any] = ConnectionPool,
    ) -> None:
        self._settings = settings
        self._pool = pool_factory(
            conninfo=settings.connection_string(),
            min_size=settings.min_pool_size,
            max_size=settings.max_pool_size,
            timeout=settings.connection_timeout_seconds,
            open=False,
            kwargs={
                "autocommit": True,
                "connect_timeout": settings.connection_timeout_seconds,
                "options": f"-c statement_timeout={settings.query_timeout_milliseconds}",
            },
        )

    def open(self) -> None:
        self._pool.open(wait=False)

    def close(self) -> None:
        self._pool.close()

    def check_readiness(self) -> KnowledgeDatabaseReadiness:
        try:
            with self._pool.connection(timeout=self._settings.connection_timeout_seconds) as connection:
                with connection.cursor() as cursor:
                    cursor.execute(READINESS_QUERY)
                    row = cursor.fetchone()

            if row is None or len(row) != 5:
                return KnowledgeDatabaseReadiness("DOWN", "UNKNOWN")

            database_name, database_user, probe, vector_available, distance = row
            identity_is_valid = (
                database_name == self._settings.database
                and database_user == self._settings.user
                and probe == 1
            )
            if not identity_is_valid:
                return KnowledgeDatabaseReadiness("DOWN", "UNKNOWN")

            vector_is_valid = bool(vector_available) and abs(float(distance) - 1.0) < 1e-9
            return KnowledgeDatabaseReadiness("UP", "UP" if vector_is_valid else "DOWN")
        except Exception:
            # The public readiness contract intentionally excludes internal DB details.
            return KnowledgeDatabaseReadiness("DOWN", "UNKNOWN")
