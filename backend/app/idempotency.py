from __future__ import annotations

from dataclasses import dataclass
import hashlib
import json
import threading
import time
from typing import Any
from uuid import UUID

from app.errors import ApiError


@dataclass
class _Entry:
    payload_hash: str
    status_code: int
    body: Any
    expires_at: float


class IdempotencyStore:
    """Almacén en memoria con TTL para deduplicar creaciones mediante Idempotency-Key."""

    def __init__(self, ttl_seconds: int = 86400) -> None:
        self._ttl_seconds = ttl_seconds
        self._lock = threading.Lock()
        self._entries: dict[tuple[str, str, str, str], _Entry] = {}

    @staticmethod
    def compute_payload_hash(payload: dict[str, Any]) -> str:
        serialized = json.dumps(payload, sort_keys=True, default=str, ensure_ascii=False)
        return hashlib.sha256(serialized.encode("utf-8")).hexdigest()

    def _purge_expired_locked(self, now: float) -> None:
        expired_keys = [k for k, v in self._entries.items() if v.expires_at <= now]
        for key in expired_keys:
            del self._entries[key]

    def get(
        self,
        actor_id: UUID,
        method: str,
        path: str,
        idempotency_key: str,
        payload_hash: str,
    ) -> tuple[int, Any] | None:
        now = time.monotonic()
        composite_key = (str(actor_id), method.upper(), path, idempotency_key)
        with self._lock:
            self._purge_expired_locked(now)
            entry = self._entries.get(composite_key)
            if entry is None:
                return None
            if entry.payload_hash != payload_hash:
                raise ApiError(
                    409,
                    "CONFLICTO_ESTADO",
                    "La clave Idempotency-Key ya fue usada con un cuerpo de solicitud distinto.",
                )
            return entry.status_code, entry.body

    def set(
        self,
        actor_id: UUID,
        method: str,
        path: str,
        idempotency_key: str,
        payload_hash: str,
        status_code: int,
        body: Any,
    ) -> None:
        now = time.monotonic()
        composite_key = (str(actor_id), method.upper(), path, idempotency_key)
        with self._lock:
            self._purge_expired_locked(now)
            self._entries[composite_key] = _Entry(
                payload_hash=payload_hash,
                status_code=status_code,
                body=body,
                expires_at=now + self._ttl_seconds,
            )


_store: IdempotencyStore | None = None


def get_idempotency_store(ttl_seconds: int = 86400) -> IdempotencyStore:
    global _store
    if _store is None:
        _store = IdempotencyStore(ttl_seconds=ttl_seconds)
    return _store
