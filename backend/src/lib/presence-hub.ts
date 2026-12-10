import { randomUUID } from "node:crypto";
import type { IncomingMessage, Server as HttpServer } from "node:http";
import type { Duplex } from "node:stream";
import { and, eq, or } from "drizzle-orm";
import { WebSocket, WebSocketServer } from "ws";
import { blockedLearner, userProfile } from "../db/app-schema.js";
import { db } from "../db/index.js";
import { auth } from "./auth.js";
import { updateTimeZone } from "./notifications.js";
import { isValidTimeZone } from "./time.js";

export type PresenceUserMeta = {
  targetLanguage: string;
  openToSpeak: boolean;
  onboardingCompleted: boolean;
};

export type SerializedPresenceLearner = {
  id: string;
  name: string;
  shortName: string;
  initial: string;
  image: string | null;
  language: string;
  languageName: string;
  level: string;
  nativeLanguage: string;
  streakDays: number;
  sessionsCount: number;
  interests: string[];
  openToSpeak: boolean;
  online: boolean;
  isPartner: boolean;
  activeLabel: string;
  isSeeded: boolean;
};

export type PresenceBroadcastEvent =
  | { type: "presence:online"; learner: SerializedPresenceLearner }
  | { type: "presence:updated"; learner: SerializedPresenceLearner }
  | { type: "presence:offline"; userId: string; lastSeenAt: string };

/**
 * Storage contract for active presence connections.
 * Swap `InMemoryPresenceStore` for a Redis-backed implementation when scaling horizontally.
 */
export interface PresenceStore {
  addConnection(
    userId: string,
    connId: string,
    meta: PresenceUserMeta,
  ): Promise<{ becameOnline: boolean; prevMeta: PresenceUserMeta | null }>;
  removeConnection(
    userId: string,
    connId: string,
  ): Promise<{ becameOffline: boolean; lastMeta: PresenceUserMeta | null }>;
  updateMeta(
    userId: string,
    nextMeta: PresenceUserMeta,
  ): Promise<{ prevMeta: PresenceUserMeta | null; online: boolean }>;
  isOnline(userId: string): Promise<boolean>;
  isOnlineSync(userId: string): boolean;
  wasExplicitlyDisconnected(userId: string): boolean;
  getOnlineUserIdsForLanguage(targetLanguage: string): Promise<string[]>;
  getMeta(userId: string): Promise<PresenceUserMeta | null>;
}

/**
 * Pub/Sub broker contract for presence events.
 * Swap `InMemoryPresenceBroker` for Redis Pub/Sub when running multiple backend replicas.
 */
export interface PresenceBroker {
  publish(channel: string, event: PresenceBroadcastEvent): Promise<void>;
  subscribe(channel: string, listener: (event: PresenceBroadcastEvent) => void): () => void;
}

export class InMemoryPresenceStore implements PresenceStore {
  private readonly connections = new Map<string, Set<string>>();
  private readonly userMeta = new Map<string, PresenceUserMeta>();
  private readonly languageUsers = new Map<string, Set<string>>();
  /** Tracks users who disconnected cleanly via WS within the legacy HTTP window so they show offline immediately. */
  private readonly recentDisconnects = new Map<string, number>();

  async addConnection(
    userId: string,
    connId: string,
    meta: PresenceUserMeta,
  ): Promise<{ becameOnline: boolean; prevMeta: PresenceUserMeta | null }> {
    const prevMeta = this.userMeta.get(userId) ?? null;
    let conns = this.connections.get(userId);
    const becameOnline = !conns || conns.size === 0;
    if (!conns) {
      conns = new Set();
      this.connections.set(userId, conns);
    }
    conns.add(connId);
    this.recentDisconnects.delete(userId);

    if (prevMeta && prevMeta.targetLanguage !== meta.targetLanguage) {
      this.removeFromLanguageIndex(prevMeta.targetLanguage, userId);
    }
    this.userMeta.set(userId, meta);
    this.addToLanguageIndex(meta.targetLanguage, userId);

    return { becameOnline, prevMeta };
  }

  async removeConnection(
    userId: string,
    connId: string,
  ): Promise<{ becameOffline: boolean; lastMeta: PresenceUserMeta | null }> {
    const conns = this.connections.get(userId);
    const lastMeta = this.userMeta.get(userId) ?? null;
    if (!conns) return { becameOffline: false, lastMeta };

    conns.delete(connId);
    if (conns.size > 0) {
      return { becameOffline: false, lastMeta };
    }

    this.connections.delete(userId);
    this.userMeta.delete(userId);
    if (lastMeta) {
      this.removeFromLanguageIndex(lastMeta.targetLanguage, userId);
    }
    this.recentDisconnects.set(userId, Date.now());
    this.pruneRecentDisconnects();
    return { becameOffline: true, lastMeta };
  }

  async updateMeta(
    userId: string,
    nextMeta: PresenceUserMeta,
  ): Promise<{ prevMeta: PresenceUserMeta | null; online: boolean }> {
    const prevMeta = this.userMeta.get(userId) ?? null;
    const online = this.isOnlineSync(userId);
    if (!online) return { prevMeta, online: false };

    if (prevMeta && prevMeta.targetLanguage !== nextMeta.targetLanguage) {
      this.removeFromLanguageIndex(prevMeta.targetLanguage, userId);
    }
    this.userMeta.set(userId, nextMeta);
    this.addToLanguageIndex(nextMeta.targetLanguage, userId);
    return { prevMeta, online: true };
  }

  async isOnline(userId: string): Promise<boolean> {
    return this.isOnlineSync(userId);
  }

  isOnlineSync(userId: string): boolean {
    const conns = this.connections.get(userId);
    return Boolean(conns && conns.size > 0);
  }

  wasExplicitlyDisconnected(userId: string): boolean {
    const ts = this.recentDisconnects.get(userId);
    if (!ts) return false;
    if (Date.now() - ts > 5 * 60_000) {
      this.recentDisconnects.delete(userId);
      return false;
    }
    return !this.isOnlineSync(userId);
  }

  async getOnlineUserIdsForLanguage(targetLanguage: string): Promise<string[]> {
    const set = this.languageUsers.get(targetLanguage);
    return set ? [...set] : [];
  }

  async getMeta(userId: string): Promise<PresenceUserMeta | null> {
    return this.userMeta.get(userId) ?? null;
  }

  private addToLanguageIndex(language: string, userId: string): void {
    let set = this.languageUsers.get(language);
    if (!set) {
      set = new Set();
      this.languageUsers.set(language, set);
    }
    set.add(userId);
  }

  private removeFromLanguageIndex(language: string, userId: string): void {
    const set = this.languageUsers.get(language);
    if (!set) return;
    set.delete(userId);
    if (set.size === 0) this.languageUsers.delete(language);
  }

  private pruneRecentDisconnects(): void {
    if (this.recentDisconnects.size < 500) return;
    const cutoff = Date.now() - 5 * 60_000;
    for (const [uid, ts] of this.recentDisconnects) {
      if (ts < cutoff) this.recentDisconnects.delete(uid);
    }
  }
}

export class InMemoryPresenceBroker implements PresenceBroker {
  private readonly channels = new Map<string, Set<(event: PresenceBroadcastEvent) => void>>();

  async publish(channel: string, event: PresenceBroadcastEvent): Promise<void> {
    const listeners = this.channels.get(channel);
    if (!listeners || listeners.size === 0) return;
    for (const listener of [...listeners]) {
      try {
        listener(event);
      } catch (err) {
        console.warn("PresenceBroker listener error:", err);
      }
    }
  }

  subscribe(channel: string, listener: (event: PresenceBroadcastEvent) => void): () => void {
    let set = this.channels.get(channel);
    if (!set) {
      set = new Set();
      this.channels.set(channel, set);
    }
    set.add(listener);
    return () => {
      const current = this.channels.get(channel);
      if (!current) return;
      current.delete(listener);
      if (current.size === 0) this.channels.delete(channel);
    };
  }
}

type LocalSocketEntry = {
  connId: string;
  userId: string;
  ws: WebSocket;
  targetLanguage: string;
  blockedIds: Set<string>;
  isAlive: boolean;
  unsubscribe: () => void;
};

type LearnerLoader = (
  userId: string,
  targetLanguage: string,
  isPartner: boolean,
) => Promise<SerializedPresenceLearner | null>;

const PING_INTERVAL_MS = 20_000;

function langChannel(targetLanguage: string): string {
  return `lang:${targetLanguage}`;
}

async function fetchBlockedIds(userId: string): Promise<Set<string>> {
  const rows = await db
    .select({
      userId: blockedLearner.userId,
      blockedUserId: blockedLearner.blockedUserId,
    })
    .from(blockedLearner)
    .where(or(eq(blockedLearner.userId, userId), eq(blockedLearner.blockedUserId, userId)));
  const blocked = new Set<string>();
  for (const r of rows) {
    if (r.userId === userId) blocked.add(r.blockedUserId);
    if (r.blockedUserId === userId) blocked.add(r.userId);
  }
  return blocked;
}

async function fetchUserMeta(userId: string): Promise<PresenceUserMeta | null> {
  const [row] = await db
    .select({
      targetLanguage: userProfile.targetLanguage,
      openToSpeak: userProfile.openToSpeak,
      onboardingCompletedAt: userProfile.onboardingCompletedAt,
    })
    .from(userProfile)
    .where(eq(userProfile.userId, userId));
  if (!row) return null;
  return {
    targetLanguage: row.targetLanguage,
    openToSpeak: row.openToSpeak,
    onboardingCompleted: row.onboardingCompletedAt !== null,
  };
}

export class PresenceHub {
  private readonly localSockets = new Map<string, LocalSocketEntry>();
  private readonly userSocketIds = new Map<string, Set<string>>();
  private learnerLoader: LearnerLoader | null = null;
  private pingTimer: ReturnType<typeof setInterval> | null = null;
  private wss: WebSocketServer | null = null;

  constructor(
    public readonly store: PresenceStore = new InMemoryPresenceStore(),
    public readonly broker: PresenceBroker = new InMemoryPresenceBroker(),
  ) {}

  setLearnerLoader(loader: LearnerLoader): void {
    this.learnerLoader = loader;
  }

  isOnlineSync(userId: string): boolean {
    return this.store.isOnlineSync(userId);
  }

  wasExplicitlyDisconnected(userId: string): boolean {
    return this.store.wasExplicitlyDisconnected(userId);
  }

  async getOnlineUserIdsForLanguage(targetLanguage: string): Promise<string[]> {
    return this.store.getOnlineUserIdsForLanguage(targetLanguage);
  }

  attachToServer(server: HttpServer, path = "/api/ws/presence"): void {
    if (this.wss) return;
    const wss = new WebSocketServer({ noServer: true });
    this.wss = wss;

    server.on("upgrade", (req: IncomingMessage, socket: Duplex, head: Buffer) => {
      const url = new URL(req.url ?? "/", `http://${req.headers.host ?? "localhost"}`);
      if (url.pathname !== path) {
        socket.destroy();
        return;
      }
      void this.handleUpgrade(wss, req, socket, head);
    });

    this.pingTimer = setInterval(() => {
      for (const entry of this.localSockets.values()) {
        if (!entry.isAlive) {
          entry.ws.terminate();
          continue;
        }
        entry.isAlive = false;
        try {
          entry.ws.ping();
        } catch {
          entry.ws.terminate();
        }
      }
    }, PING_INTERVAL_MS);
    this.pingTimer.unref?.();
  }

  private async handleUpgrade(
    wss: WebSocketServer,
    req: IncomingMessage,
    socket: Duplex,
    head: Buffer,
  ): Promise<void> {
    try {
      const headers = new Headers();
      for (const [k, v] of Object.entries(req.headers)) {
        if (typeof v === "string") headers.set(k, v);
        else if (Array.isArray(v)) headers.set(k, v.join(", "));
      }
      const session = await auth.api.getSession({ headers });
      if (!session) {
        socket.write("HTTP/1.1 401 Unauthorized\r\nConnection: close\r\n\r\n");
        socket.destroy();
        return;
      }

      const userId = session.user.id;
      const tz = headers.get("x-timezone")?.trim();

      wss.handleUpgrade(req, socket, head, (ws) => {
        void this.onSocketConnected(ws, userId, tz);
      });
    } catch (err) {
      console.warn("Presence WS upgrade error:", err);
      socket.write("HTTP/1.1 500 Internal Server Error\r\nConnection: close\r\n\r\n");
      socket.destroy();
    }
  }

  private async onSocketConnected(ws: WebSocket, userId: string, timeZone?: string): Promise<void> {
    const connId = randomUUID();
    const [meta, blockedIds] = await Promise.all([fetchUserMeta(userId), fetchBlockedIds(userId)]);
    const effectiveMeta: PresenceUserMeta = meta ?? {
      targetLanguage: "es",
      openToSpeak: true,
      onboardingCompleted: false,
    };

    if (ws.readyState !== WebSocket.OPEN) return;

    const { becameOnline } = await this.store.addConnection(userId, connId, effectiveMeta);

    const entry: LocalSocketEntry = {
      connId,
      userId,
      ws,
      targetLanguage: effectiveMeta.targetLanguage,
      blockedIds,
      isAlive: true,
      unsubscribe: () => {},
    };
    entry.unsubscribe = this.subscribeSocketToLanguage(entry, effectiveMeta.targetLanguage);
    this.localSockets.set(connId, entry);
    let userSet = this.userSocketIds.get(userId);
    if (!userSet) {
      userSet = new Set();
      this.userSocketIds.set(userId, userSet);
    }
    userSet.add(connId);

    // Persist lastSeenAt & optional timezone without blocking the handshake.
    db.update(userProfile)
      .set({ lastSeenAt: new Date() })
      .where(eq(userProfile.userId, userId))
      .catch(() => {});
    if (timeZone && isValidTimeZone(timeZone)) {
      updateTimeZone(userId, timeZone).catch(() => {});
    }

    this.safeSend(ws, {
      type: "connected",
      userId,
      targetLanguage: effectiveMeta.targetLanguage,
      openToSpeak: effectiveMeta.openToSpeak,
    });

    if (becameOnline && effectiveMeta.openToSpeak && effectiveMeta.onboardingCompleted) {
      await this.publishLearnerEvent("presence:online", userId, effectiveMeta.targetLanguage);
    }

    ws.on("pong", () => {
      entry.isAlive = true;
    });

    ws.on("message", (raw) => {
      entry.isAlive = true;
      try {
        const msg = JSON.parse(String(raw));
        if (msg?.type === "ping") {
          this.safeSend(ws, { type: "pong" });
        }
      } catch {
        // Ignore malformed client frames.
      }
    });

    ws.on("close", () => {
      void this.onSocketClosed(connId);
    });

    ws.on("error", () => {
      ws.terminate();
    });
  }

  private async onSocketClosed(connId: string): Promise<void> {
    const entry = this.localSockets.get(connId);
    if (!entry) return;
    this.localSockets.delete(connId);
    entry.unsubscribe();

    const userSet = this.userSocketIds.get(entry.userId);
    if (userSet) {
      userSet.delete(connId);
      if (userSet.size === 0) this.userSocketIds.delete(entry.userId);
    }

    const { becameOffline, lastMeta } = await this.store.removeConnection(entry.userId, connId);
    if (!becameOffline) return;

    const now = new Date();
    db.update(userProfile)
      .set({ lastSeenAt: now })
      .where(eq(userProfile.userId, entry.userId))
      .catch(() => {});

    const targetLang = lastMeta?.targetLanguage ?? entry.targetLanguage;
    await this.broker.publish(langChannel(targetLang), {
      type: "presence:offline",
      userId: entry.userId,
      lastSeenAt: now.toISOString(),
    });
  }

  /**
   * Call whenever a user changes `targetLanguage`, `openToSpeak`, completes onboarding,
   * or updates profile metadata visible on the People card (name, level, interests, avatar).
   */
  async notifyUserChanged(userId: string): Promise<void> {
    const nextMeta = await fetchUserMeta(userId);
    if (!nextMeta) return;

    const { prevMeta, online } = await this.store.updateMeta(userId, nextMeta);
    if (!online) return;

    const oldLang = prevMeta?.targetLanguage;
    const langChanged = Boolean(oldLang && oldLang !== nextMeta.targetLanguage);

    if (langChanged) {
      const sockIds = this.userSocketIds.get(userId);
      if (sockIds) {
        for (const connId of sockIds) {
          const entry = this.localSockets.get(connId);
          if (!entry) continue;
          entry.unsubscribe();
          entry.targetLanguage = nextMeta.targetLanguage;
          entry.unsubscribe = this.subscribeSocketToLanguage(entry, nextMeta.targetLanguage);
          this.safeSend(entry.ws, {
            type: "channel:changed",
            targetLanguage: nextMeta.targetLanguage,
          });
        }
      }
      if (oldLang) {
        await this.broker.publish(langChannel(oldLang), {
          type: "presence:offline",
          userId,
          lastSeenAt: new Date().toISOString(),
        });
      }
    }

    const wasVisible = Boolean(prevMeta?.openToSpeak && prevMeta?.onboardingCompleted);
    const isVisible = nextMeta.openToSpeak && nextMeta.onboardingCompleted;

    if (!isVisible) {
      if (wasVisible && !langChanged) {
        await this.broker.publish(langChannel(nextMeta.targetLanguage), {
          type: "presence:offline",
          userId,
          lastSeenAt: new Date().toISOString(),
        });
      }
      return;
    }

    const eventType = !wasVisible || langChanged ? "presence:online" : "presence:updated";
    await this.publishLearnerEvent(eventType, userId, nextMeta.targetLanguage);
  }

  async notifyBlockChanged(userId: string, otherUserId: string): Promise<void> {
    const nowIso = new Date().toISOString();
    await Promise.all([
      this.refreshBlockedForUser(userId, otherUserId, nowIso),
      this.refreshBlockedForUser(otherUserId, userId, nowIso),
    ]);
  }

  private async refreshBlockedForUser(userId: string, otherUserId: string, nowIso: string): Promise<void> {
    const sockIds = this.userSocketIds.get(userId);
    if (!sockIds || sockIds.size === 0) return;
    const blocked = await fetchBlockedIds(userId);
    for (const connId of sockIds) {
      const entry = this.localSockets.get(connId);
      if (!entry) continue;
      entry.blockedIds = blocked;
      if (blocked.has(otherUserId)) {
        this.safeSend(entry.ws, {
          type: "presence:offline",
          userId: otherUserId,
          lastSeenAt: nowIso,
        });
      }
    }
  }

  private subscribeSocketToLanguage(entry: LocalSocketEntry, targetLanguage: string): () => void {
    return this.broker.subscribe(langChannel(targetLanguage), (event) => {
      const subjectId = event.type === "presence:offline" ? event.userId : event.learner.id;
      if (subjectId === entry.userId) return;
      if (event.type !== "presence:offline" && entry.blockedIds.has(subjectId)) return;
      this.safeSend(entry.ws, event);
    });
  }

  private async publishLearnerEvent(
    type: "presence:online" | "presence:updated",
    userId: string,
    targetLanguage: string,
  ): Promise<void> {
    if (!this.learnerLoader) return;
    const learner = await this.learnerLoader(userId, targetLanguage, false);
    if (!learner) return;
    await this.broker.publish(langChannel(targetLanguage), {
      type,
      learner: {
        ...learner,
        online: true,
        activeLabel: learner.openToSpeak ? "Open to speak" : "Online",
      },
    });
  }

  private safeSend(ws: WebSocket, payload: unknown): void {
    if (ws.readyState !== WebSocket.OPEN) return;
    try {
      ws.send(JSON.stringify(payload));
    } catch {
      // Ignore send errors on closing sockets.
    }
  }
}

export const presenceHub = new PresenceHub();
