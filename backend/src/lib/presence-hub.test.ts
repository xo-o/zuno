import assert from "node:assert/strict";
import test from "node:test";
import { InMemoryPresenceBroker, InMemoryPresenceStore, type PresenceBroadcastEvent } from "./presence-hub.js";

test("InMemoryPresenceStore tracks multi-device connections accurately", async () => {
  const store = new InMemoryPresenceStore();
  const meta = { targetLanguage: "en", openToSpeak: true, onboardingCompleted: true };

  // First device connects -> becameOnline = true
  const first = await store.addConnection("u1", "c1", meta);
  assert.equal(first.becameOnline, true);
  assert.equal(store.isOnlineSync("u1"), true);
  assert.deepEqual(await store.getOnlineUserIdsForLanguage("en"), ["u1"]);

  // Second device connects -> becameOnline = false
  const second = await store.addConnection("u1", "c2", meta);
  assert.equal(second.becameOnline, false);
  assert.equal(store.isOnlineSync("u1"), true);

  // First device disconnects -> still online via second device
  const rem1 = await store.removeConnection("u1", "c1");
  assert.equal(rem1.becameOffline, false);
  assert.equal(store.isOnlineSync("u1"), true);
  assert.equal(store.wasExplicitlyDisconnected("u1"), false);

  // Second device disconnects -> becameOffline = true
  const rem2 = await store.removeConnection("u1", "c2");
  assert.equal(rem2.becameOffline, true);
  assert.equal(store.isOnlineSync("u1"), false);
  assert.equal(store.wasExplicitlyDisconnected("u1"), true);
  assert.deepEqual(await store.getOnlineUserIdsForLanguage("en"), []);
});

test("InMemoryPresenceStore re-indexes language on updateMeta", async () => {
  const store = new InMemoryPresenceStore();
  await store.addConnection("u1", "c1", {
    targetLanguage: "es",
    openToSpeak: true,
    onboardingCompleted: true,
  });
  assert.deepEqual(await store.getOnlineUserIdsForLanguage("es"), ["u1"]);
  assert.deepEqual(await store.getOnlineUserIdsForLanguage("en"), []);

  const updated = await store.updateMeta("u1", {
    targetLanguage: "en",
    openToSpeak: true,
    onboardingCompleted: true,
  });
  assert.equal(updated.online, true);
  assert.equal(updated.prevMeta?.targetLanguage, "es");
  assert.deepEqual(await store.getOnlineUserIdsForLanguage("es"), []);
  assert.deepEqual(await store.getOnlineUserIdsForLanguage("en"), ["u1"]);
});

test("InMemoryPresenceBroker delivers events only to subscribed channel", async () => {
  const broker = new InMemoryPresenceBroker();
  const receivedEn: PresenceBroadcastEvent[] = [];
  const receivedEs: PresenceBroadcastEvent[] = [];

  const unsubEn = broker.subscribe("lang:en", (e) => receivedEn.push(e));
  const unsubEs = broker.subscribe("lang:es", (e) => receivedEs.push(e));

  await broker.publish("lang:en", {
    type: "presence:offline",
    userId: "u1",
    lastSeenAt: "2026-12-10T00:00:00.000Z",
  });

  assert.equal(receivedEn.length, 1);
  assert.equal(receivedEs.length, 0);

  unsubEn();
  unsubEs();

  await broker.publish("lang:en", {
    type: "presence:offline",
    userId: "u2",
    lastSeenAt: "2026-12-10T00:00:00.000Z",
  });
  assert.equal(receivedEn.length, 1);
});
