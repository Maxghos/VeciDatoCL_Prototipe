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
    in_flight: bool
    status_code: int | None
    body: Any
    created_at: float
    expires_at: float


class IdempotencyStore:
    """Almacén en memoria con TTL y reserva en vuelo para deduplicar mediante Idempotency-Key."""

    def __init__(self, ttl_seconds: int = 86400, max_entries: int = 10000) -> None:
        self._ttl_seconds = ttl_seconds
        self._max_entries = max_entries
        self._lock = threading.Lock()
        self._cond = threading.Condition(self._lock)
        self._entries: dict[tuple[str, str, str, str], _Entry] = {}

    @staticmethod
    def compute_payload_hash(payload: dict[str, Any]) -> str:
        serialized = json.dumps(payload, sort_keys=True, default=str, ensure_ascii=False)
        return hashlib.sha256(serialized.encode("utf-8")).hexdigest()

    @staticmethod
    def _composite_key(
        actor_id: UUID,
        method: str,
        path: str,
        idempotency_key: str,
    ) -> tuple[str, str, str, str]:
        return (str(actor_id), method.upper(), path, idempotency_key)

    def _evict_if_needed_locked(self, now: float, target_size: int) -> None:
        expired_keys = [
            k for k, v in self._entries.items() if not v.in_flight and v.expires_at <= now
        ]
        for key in expired_keys:
            del self._entries[key]

        if len(self._entries) > target_size:
            for key in list(self._entries.keys()):
                if len(self._entries) <= target_size:
                    break
                if not self._entries[key].in_flight:
                    del self._entries[key]

    def begin(
        self,
        actor_id: UUID,
        method: str,
        path: str,
        idempotency_key: str,
        payload_hash: str,
    ) -> tuple[int, Any] | None:
        composite_key = self._composite_key(actor_id, method, path, idempotency_key)
        with self._cond:
            while True:
                now = time.monotonic()
                entry = self._entries.get(composite_key)
                if entry is not None:
                    if entry.in_flight:
                        if entry.payload_hash != payload_hash:
                            raise ApiError(
                                409,
                                "CONFLICTO_ESTADO",
                                "La clave Idempotency-Key ya fue usada con un cuerpo de solicitud distinto.",
                            )
                        self._cond.wait()
                        continue

                    if entry.expires_at <= now:
                        del self._entries[composite_key]
                    else:
                        if entry.payload_hash != payload_hash:
                            raise ApiError(
                                409,
                                "CONFLICTO_ESTADO",
                                "La clave Idempotency-Key ya fue usada con un cuerpo de solicitud distinto.",
                            )
                        assert entry.status_code is not None
                        return entry.status_code, entry.body

                if len(self._entries) >= self._max_entries:
                    self._evict_if_needed_locked(now, max(self._max_entries - 1, 0))

                self._entries[composite_key] = _Entry(
                    payload_hash=payload_hash,
                    in_flight=True,
                    status_code=None,
                    body=None,
                    created_at=now,
                    expires_at=now + self._ttl_seconds,
                )
                return None

    def complete(
        self,
        actor_id: UUID,
        method: str,
        path: str,
        idempotency_key: str,
        payload_hash: str,
        status_code: int,
        body: Any,
    ) -> None:
        composite_key = self._composite_key(actor_id, method, path, idempotency_key)
        with self._cond:
            now = time.monotonic()
            self._entries.pop(composite_key, None)
            self._entries[composite_key] = _Entry(
                payload_hash=payload_hash,
                in_flight=False,
                status_code=status_code,
                body=body,
                created_at=now,
                expires_at=now + self._ttl_seconds,
            )
            if len(self._entries) > self._max_entries:
                self._evict_if_needed_locked(now, self._max_entries)
            self._cond.notify_all()

    def abort(
        self,
        actor_id: UUID,
        method: str,
        path: str,
        idempotency_key: str,
    ) -> None:
        composite_key = self._composite_key(actor_id, method, path, idempotency_key)
        with self._cond:
            entry = self._entries.get(composite_key)
            if entry is not None and entry.in_flight:
                del self._entries[composite_key]
            self._cond.notify_all()


_store_lock = threading.Lock()
_store: IdempotencyStore | None = None


def get_idempotency_store(ttl_seconds: int = 86400) -> IdempotencyStore:
    global _store
    with _store_lock:
        if _store is None:
            _store = IdempotencyStore(ttl_seconds=ttl_seconds)
        return _store
