"""Signed internal HTTP client allowing voice-agent to persist lesson checkpoints & evaluations."""

from __future__ import annotations

import asyncio
import logging
import os
from typing import Any

import aiohttp

logger = logging.getLogger("voice-agent.backend")


class BackendLessonClient:
    """Posts signed checkpoints & lesson completions to backend `/api/internal/agent/*`."""

    def __init__(
        self,
        *,
        base_url: str | None = None,
        secret: str | None = None,
    ) -> None:
        raw_url = (base_url or os.getenv("BACKEND_URL") or os.getenv("API_BASE_URL") or "").strip()
        self.base_url = raw_url.rstrip("/")
        self.secret = (secret or os.getenv("INTERNAL_AGENT_SECRET") or "").strip()
        self._session: aiohttp.ClientSession | None = None

    @property
    def enabled(self) -> bool:
        return bool(self.base_url and self.secret)

    async def _ensure_session(self) -> aiohttp.ClientSession:
        if self._session is None or self._session.closed:
            timeout = aiohttp.ClientTimeout(total=8.0)
            self._session = aiohttp.ClientSession(timeout=timeout)
        return self._session

    async def _post(self, path: str, payload: dict[str, Any]) -> bool:
        if not self.enabled:
            return False
        url = f"{self.base_url}{path}"
        headers = {
            "Content-Type": "application/json",
            "X-Agent-Secret": self.secret,
        }
        session = await self._ensure_session()
        for attempt in range(2):
            try:
                async with session.post(url, json=payload, headers=headers) as resp:
                    if 200 <= resp.status < 300:
                        return True
                    body = await resp.text()
                    logger.warning("Backend callback %s returned %s: %s", path, resp.status, body[:200])
                    if resp.status < 500:
                        return False
            except Exception as err:
                logger.warning("Backend callback %s attempt %d failed: %s", path, attempt + 1, err)
            if attempt == 0:
                await asyncio.sleep(0.4)
        return False

    async def save_checkpoint(self, payload: dict[str, Any]) -> bool:
        return await self._post("/api/internal/agent/lesson-checkpoint", payload)

    async def save_completion(self, payload: dict[str, Any]) -> bool:
        return await self._post("/api/internal/agent/lesson-complete", payload)

    async def aclose(self) -> None:
        if self._session is not None and not self._session.closed:
            await self._session.close()
        self._session = None
