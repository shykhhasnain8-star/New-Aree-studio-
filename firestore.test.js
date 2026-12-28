import { readFileSync } from "node:fs";
import { createRequire } from "node:module";
import { describe, it, before, after, beforeEach } from "node:test";
import assert from "node:assert/strict";

const require = createRequire(import.meta.url);
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("/usr/local/lib/node_modules/@firebase/rules-unit-testing");
const {
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  serverTimestamp,
} = require("/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/firestore");

const PROJECT_ID = "demo-no-project";
const DATABASE_ID = "ai-studio-android-aree2-3641b2c8-0c3c-4294-8870-54965a6df3b9";
let testEnv;

function validUserPayload(uid) {
  return {
    userId: uid,
    displayName: "My Heart",
    themeId: "rosewood_dusk",
    logoId: "classic",
    onboardingDone: true,
    rotationEnabled: true,
    autoLockSeconds: 30,
    dashboardOrder: ["greeting", "prayer", "overview"],
    hiddenCards: [],
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  };
}

function validReminderPayload(uid) {
  return {
    userId: uid,
    category: "NAMAZ",
    title: "Fajr",
    description: "Morning prayer",
    hour: 5,
    minute: 15,
    repeatMode: "DAILY",
    weekdaysMask: 127,
    enabled: true,
    soundEnabled: true,
    vibrationEnabled: true,
    presetCategoryId: "namaz_fajr",
    customMessage: "Time for Fajr prayer.",
    rotateMessages: true,
    clientUpdatedAt: Date.now() - 1000,
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  };
}

describe("Aree Firestore Security Rules", () => {
  before(async () => {
    const rules = readFileSync("firestore.rules", "utf8");
    const hostPort = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        host: hostPort[0],
        port: Number(hostPort[1]),
        rules,
      },
    });
  });

  after(async () => {
    if (testEnv) await testEnv.cleanup();
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  it("denies unauthenticated reads and writes", async () => {
    const db = testEnv.unauthenticatedContext().firestore();
    await assertFails(getDoc(doc(db, "users", "alice")));
    await assertFails(setDoc(doc(db, "users", "alice"), validUserPayload("alice")));
    await assertFails(getDocs(collection(db, "users", "alice", "reminders")));
  });

  it("allows owner CRUD on user profile, denies list and cross-user access", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();

    await assertSucceeds(setDoc(doc(aliceDb, "users", "alice"), validUserPayload("alice")));
    await assertSucceeds(getDoc(doc(aliceDb, "users", "alice")));
    await assertFails(getDocs(collection(aliceDb, "users")));
    await assertFails(getDoc(doc(bobDb, "users", "alice")));
    await assertFails(updateDoc(doc(bobDb, "users", "alice"), { themeId: "emerald_noir", updatedAt: serverTimestamp() }));

    await assertSucceeds(
      updateDoc(doc(aliceDb, "users", "alice"), {
        themeId: "emerald_noir",
        logoId: "emerald",
        updatedAt: serverTimestamp(),
      })
    );

    // Rejects future timestamp
    await assertFails(
      updateDoc(doc(aliceDb, "users", "alice"), {
        themeId: "midnight_velvet",
        updatedAt: new Date(Date.now() + 600000),
      })
    );

    // Rejects immutable userId mutation
    await assertFails(
      updateDoc(doc(aliceDb, "users", "alice"), {
        userId: "bob",
        updatedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(deleteDoc(doc(aliceDb, "users", "alice")));
  });

  it("allows owner CRUD and list on reminders while blocking invalid payloads and other users", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    const remRef = doc(aliceDb, "users", "alice", "reminders", "rem_1");

    await assertSucceeds(setDoc(remRef, validReminderPayload("alice")));
    await assertSucceeds(getDoc(remRef));
    await assertSucceeds(getDocs(collection(aliceDb, "users", "alice", "reminders")));
    await assertFails(getDocs(collection(bobDb, "users", "alice", "reminders")));
    await assertFails(getDoc(doc(bobDb, "users", "alice", "reminders", "rem_1")));

    // Rejects unexpected "id" field
    await assertFails(
      setDoc(doc(aliceDb, "users", "alice", "reminders", "rem_bad"), {
        ...validReminderPayload("alice"),
        id: "rem_bad",
      })
    );

    // Rejects invalid category
    await assertFails(
      setDoc(doc(aliceDb, "users", "alice", "reminders", "rem_bad2"), {
        ...validReminderPayload("alice"),
        category: "INVALID_CAT",
      })
    );

    await assertSucceeds(
      updateDoc(remRef, {
        title: "Fajr Prayer",
        hour: 5,
        minute: 20,
        clientUpdatedAt: Date.now(),
        updatedAt: serverTimestamp(),
      })
    );
    await assertSucceeds(deleteDoc(remRef));
  });

  it("allows owner CRUD on messagePresets, entries, albums and playlists", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();

    const presetRef = doc(aliceDb, "users", "alice", "messagePresets", "preset_1");
    await assertSucceeds(
      setDoc(presetRef, {
        userId: "alice",
        name: "Wake-up",
        messages: ["Good morning, my heart."],
        respectful: false,
        rotationEnabled: true,
        clientUpdatedAt: Date.now() - 1000,
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
    );
    await assertFails(getDoc(doc(bobDb, "users", "alice", "messagePresets", "preset_1")));

    const entryRef = doc(aliceDb, "users", "alice", "entries", "entry_1");
    await assertSucceeds(
      setDoc(entryRef, {
        userId: "alice",
        kind: "SHAYARI",
        title: "Evening",
        body: "Everything for u my heart",
        category: "Love",
        author: "Aree",
        pinned: true,
        favorite: true,
        dateMillis: Date.now() - 1000,
        clientUpdatedAt: Date.now() - 1000,
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
    );
    await assertSucceeds(getDocs(collection(aliceDb, "users", "alice", "entries")));
    await assertFails(deleteDoc(doc(bobDb, "users", "alice", "entries", "entry_1")));

    const albumRef = doc(aliceDb, "users", "alice", "albums", "album_1");
    await assertSucceeds(
      setDoc(albumRef, {
        userId: "alice",
        name: "Memories",
        itemCount: 3,
        clientUpdatedAt: Date.now() - 1000,
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
    );

    const playlistRef = doc(aliceDb, "users", "alice", "playlists", "pl_1");
    await assertSucceeds(
      setDoc(playlistRef, {
        userId: "alice",
        name: "Calm Nights",
        trackTitles: ["Soft Piano"],
        clientUpdatedAt: Date.now() - 1000,
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
    );
  });
});
