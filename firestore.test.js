const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const ALICE_AUTH = { email: "alice.host+live@gmail.com", email_verified: true };
const BOB_AUTH = { email: "bob.host@gmail.com", email_verified: true };

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makeValidProfile(uid, email, created, overrides = {}) {
  return {
    userId: uid,
    displayName: "ربيع العراقي",
    email,
    tiktokUsername: "rabie_live",
    developerTiktokUrl: "https://www.tiktok.com/@rabieealiraqi",
    wssBridgeUrl: "wss://ws.eulerstream.com/live",
    showAvatars: true,
    autoAdvanceQueue: false,
    smartArabicMatch: true,
    privacyMaskInQueue: true,
    createdAt: created,
    updatedAt: created,
    ...overrides,
  };
}

function makeValidQueueItem(uid, orderIndex, created, overrides = {}) {
  return {
    userId: uid,
    orderIndex,
    promptLabel: `السؤال ${orderIndex + 1}`,
    answers: ["الرياض", "مدينة الرياض"],
    normalizedAnswers: ["الرياض", "مدينه الرياض"],
    status: "WAITING",
    itemInstanceId: `inst_test_${orderIndex}_a`,
    createdAt: created,
    updatedAt: created,
    ...overrides,
  };
}

function makeValidRound(uid, created, overrides = {}) {
  return {
    userId: uid,
    promptLabel: "عاصمة المملكة",
    revealedAnswer: "—",
    tiktokUsername: "taraqqub_host",
    totalParticipants: 18,
    topWinners: [
      { rank: 1, username: "ahmed", comment: "", deltaMs: 240 },
    ],
    mode: "SIMULATION",
    createdAt: created,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

// --- 1. Unauthenticated & Cross-User Isolation ---

test("Unauthenticated user cannot read, list, create, update, or delete any document", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${ALICE_UID}`).set(makeValidProfile(ALICE_UID, ALICE_AUTH.email, created));
    await db.doc(`users/${ALICE_UID}/answer_queue/slot_0`).set(makeValidQueueItem(ALICE_UID, 0, created));
    await db.doc(`users/${ALICE_UID}/rounds/round_1`).set(makeValidRound(ALICE_UID, created));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.doc(`users/${ALICE_UID}`).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/answer_queue`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/rounds`).get());
  await assertFails(unauthDb.doc(`users/${ALICE_UID}`).set(makeValidProfile(ALICE_UID, ALICE_AUTH.email, created)));
  await assertFails(unauthDb.doc(`users/${ALICE_UID}`).update({ showAvatars: false, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(unauthDb.doc(`users/${ALICE_UID}`).delete());
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/answer_queue/slot_0`).delete());
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/rounds/round_1`).delete());
});

test("Strict cross-user isolation between Alice and Bob and users list denial", async () => {
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${ALICE_UID}`).set(makeValidProfile(ALICE_UID, ALICE_AUTH.email, created));
    await db.doc(`users/${ALICE_UID}/answer_queue/slot_0`).set(makeValidQueueItem(ALICE_UID, 0, created));
    await db.doc(`users/${ALICE_UID}/rounds/round_1`).set(makeValidRound(ALICE_UID, created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID, BOB_AUTH).firestore();
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}`).update({ showAvatars: false, updatedAt: updated }));
  await assertFails(bobDb.doc(`users/${ALICE_UID}`).delete());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/answer_queue/slot_0`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/answer_queue`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/answer_queue/slot_1`).set(makeValidQueueItem(ALICE_UID, 1, created)));
  await assertFails(bobDb.doc(`users/${ALICE_UID}/answer_queue/slot_0`).update({ status: "ACTIVE", updatedAt: updated }));
  await assertFails(bobDb.doc(`users/${ALICE_UID}/answer_queue/slot_0`).delete());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/rounds/round_1`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/rounds`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/rounds/round_2`).set(makeValidRound(ALICE_UID, created)));
  await assertFails(bobDb.doc(`users/${ALICE_UID}/rounds/round_1`).delete());
});

// --- 2. R-02: Verified Gmail, Original Lowercase Email, Legacy Normalized Email, Self-Heal ---

test("R-02: Verified Gmail auth enforced; unverified, non-Gmail, spoofed, and missing email rejected", async () => {
  const created = new Date(Date.now() - 10000);

  // Valid original Gmail preserving dots and +alias
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_AUTH).firestore();
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).set(makeValidProfile(ALICE_UID, "alice.host+live@gmail.com", created))
  );

  // Spoofed email on create rejected
  const bobDb = testEnv.authenticatedContext(BOB_UID, BOB_AUTH).firestore();
  await assertFails(
    bobDb.doc(`users/${BOB_UID}`).set(makeValidProfile(BOB_UID, "alice.host+live@gmail.com", created))
  );

  // Missing email on create rejected
  const noEmail = makeValidProfile(BOB_UID, BOB_AUTH.email, created);
  delete noEmail.email;
  await assertFails(bobDb.doc(`users/${BOB_UID}`).set(noEmail));

  // Unverified Gmail rejected on create
  const unverifiedDb = testEnv.authenticatedContext("u_unver", {
    email: "unver@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(
    unverifiedDb.doc("users/u_unver").set(makeValidProfile("u_unver", "unver@gmail.com", created))
  );

  // Non-Gmail domain rejected on create
  const yahooDb = testEnv.authenticatedContext("u_yahoo", {
    email: "user@yahoo.com",
    email_verified: true,
  }).firestore();
  await assertFails(
    yahooDb.doc("users/u_yahoo").set(makeValidProfile("u_yahoo", "user@yahoo.com", created))
  );

  // Owner cannot mutate email via normal settings update
  const updated = new Date(Date.now() - 1000);
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      email: "alicehost@gmail.com",
      updatedAt: updated,
    })
  );

  // Owner CAN delete their own data even if token lacks verified Gmail
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc("users/u_unver").set(makeValidProfile("u_unver", "unver@gmail.com", created));
  });
  await assertSucceeds(unverifiedDb.doc("users/u_unver").delete());
});

test("R-02: Legacy normalized email profile can update settings and self-heal once to token email", async () => {
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);
  const legacyEmail = "alicehost@gmail.com"; // Old dot/+alias stripped form

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE_UID}`).set(makeValidProfile(ALICE_UID, legacyEmail, created));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_AUTH).firestore();

  // Normal settings update MUST keep succeeding without breaking legacy user
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      showAvatars: false,
      tiktokUsername: "taraqqub_host",
      updatedAt: updated,
    })
  );

  // Attempting to spoof email to someone else fails
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      email: "attacker@gmail.com",
      updatedAt: updated,
    })
  );

  // Self-heal mixed with another field fails (must be ONLY email + updatedAt)
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      email: ALICE_AUTH.email,
      displayName: "اسم جديد",
      updatedAt: updated,
    })
  );

  // One-time self-healing upgrade to exact auth token email succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      email: ALICE_AUTH.email,
      updatedAt: updated,
    })
  );

  // Changing email after self-heal (to a different normalized or unrelated value) MUST fail
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      email: "alicehost@gmail.com",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      email: "other@gmail.com",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

// --- 3. R-03: slot_0..slot_39, Legacy Migration, Slot Replacement & itemInstanceId ---

test("R-03: Deterministic slot_0..slot_39 enforced; random new IDs and slot_40 rejected; legacy docs migratable", async () => {
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_AUTH).firestore();

  // Seed legacy random-ID doc without itemInstanceId
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const legacy = makeValidQueueItem(ALICE_UID, 0, created);
    delete legacy.itemInstanceId;
    await ctx.firestore().doc(`users/${ALICE_UID}/answer_queue/legacy_abc123`).set(legacy);
  });

  // New random-ID creation is rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/random_xyz`).set(makeValidQueueItem(ALICE_UID, 1, created))
  );

  // Creating 40 deterministic slots (slot_0..slot_39) succeeds
  for (let i = 0; i < 40; i++) {
    await assertSucceeds(
      aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_${i}`).set(makeValidQueueItem(ALICE_UID, i, created))
    );
  }

  // slot_40 and orderIndex 40 rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_40`).set(makeValidQueueItem(ALICE_UID, 39, created))
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_0`).update({ orderIndex: 40, updatedAt: updated })
  );

  // Missing itemInstanceId on create rejected
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_5`).delete());
  const noInst = makeValidQueueItem(ALICE_UID, 5, created);
  delete noInst.itemInstanceId;
  await assertFails(aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_5`).set(noInst));

  // Legacy doc remains readable, updatable (without itemInstanceId), and deletable for migration
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/answer_queue/legacy_abc123`).get());
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/legacy_abc123`).update({ status: "ACTIVE", updatedAt: updated })
  );
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/answer_queue/legacy_abc123`).delete());

  // Repository list query works
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/answer_queue`).orderBy("orderIndex").get()
  );

  // Normal edit preserves itemInstanceId and createdAt
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_0`).update({
      promptLabel: "تعديل عنوان",
      orderIndex: 2,
      updatedAt: updated,
    })
  );

  // Normal update attempting to silently swap itemInstanceId fails
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_0`).update({
      itemInstanceId: "inst_hijacked",
      updatedAt: updated,
    })
  );

  // Full slot replacement MUST rotate itemInstanceId (same instanceId rejected)
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_0`).set(
      makeValidQueueItem(ALICE_UID, 0, updated, {
        promptLabel: "سؤال جديد بنفس النسخة",
        itemInstanceId: "inst_test_0_a",
      })
    )
  );

  // Full slot replacement WITH rotated itemInstanceId succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_0`).set(
      makeValidQueueItem(ALICE_UID, 0, updated, {
        promptLabel: "سؤال جديد بنسخة جديدة",
        itemInstanceId: "inst_test_0_rotated_b",
      })
    )
  );

  // Unexpected @DocumentId 'id' key rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_5`).set(
      makeValidQueueItem(ALICE_UID, 5, created, { id: "slot_5" })
    )
  );
});

// --- 4. R-04 & R-15: Multi-value WSS URLs, HTTPS URLs, and isValidId(userId) ---

test("R-04 & R-15: WSS multi-value validation, HTTPS TikTok URLs, and invalid userId rejected", async () => {
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_AUTH).firestore();

  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}`).set(makeValidProfile(ALICE_UID, ALICE_AUTH.email, created)));

  // Valid WSS lists across comma, semicolon, newline, space, and empty
  for (const validWss of [
    "",
    "wss://ws.eulerstream.com/live",
    "wss://relay1.example.com/ws,wss://relay2.example.org:8443/live",
    "wss://relay1.example.com/ws; wss://relay2.example.org/ws\nwss://relay3.example.net/v1",
  ]) {
    await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}`).update({ wssBridgeUrl: validWss, updatedAt: updated }));
  }

  // Invalid WSS lists MUST fail
  for (const badWss of [
    "ws://insecure.example.com",
    "wss://a.example.com,http://evil.com",
    "wss://a.example.com;ws://b.example.com",
    "wss://user:pass@relay.example.com/ws",
    "wss://localhost:8080/ws",
    "wss://127.0.0.1/ws",
    "wss://192.168.1.10/ws",
    "wss://10.0.0.5/ws",
    "wss://172.16.0.1/ws",
    "wss://notdotted/ws",
  ]) {
    await assertFails(aliceDb.doc(`users/${ALICE_UID}`).update({ wssBridgeUrl: badWss, updatedAt: updated }));
  }

  // Valid HTTPS URL containing '@' in path (TikTok default profile URL) succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      developerTiktokUrl: "https://www.tiktok.com/@rabieealiraqi",
      updatedAt: updated,
    })
  );

  // Invalid HTTPS URLs (userinfo '@', private IP, localhost, spaces) fail
  for (const badHttps of [
    "https://user:pass@tiktok.com/@rabie",
    "https://127.0.0.1/profile",
    "https://localhost/profile",
    "https://example.com/has space",
    "http://www.tiktok.com/@rabie",
  ]) {
    await assertFails(
      aliceDb.doc(`users/${ALICE_UID}`).update({
        developerTiktokUrl: badHttps,
        updatedAt: updated,
      })
    );
  }

  // Invalid userId on list rejected
  const badUidDb = testEnv.authenticatedContext("bad!uid", { email: "baduid@gmail.com", email_verified: true }).firestore();
  await assertFails(badUidDb.collection("users/bad!uid/answer_queue").get());
  await assertFails(badUidDb.collection("users/bad!uid/rounds").get());
});

// --- 5. R-05: ALL answers & normalizedAnswers elements (indices 0..9) ---

test("R-05: All answers and normalizedAnswers elements (0..9) and equal list lengths enforced", async () => {
  const created = new Date(Date.now() - 10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_AUTH).firestore();

  const tenAnswers = Array.from({ length: 10 }, (_, i) => `اجابة_${i}`);
  const replaced = new Date(Date.now() - 2000);
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_0`).set(
      makeValidQueueItem(ALICE_UID, 0, created, {
        answers: tenAnswers,
        normalizedAnswers: tenAnswers,
        itemInstanceId: "inst_ten_a",
      })
    )
  );
  // Full replacement with 10 answers & rotated itemInstanceId must succeed under 1,000-expression limit
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_0`).set(
      makeValidQueueItem(ALICE_UID, 0, replaced, {
        promptLabel: "استبدال 10 إجابات",
        answers: tenAnswers,
        normalizedAnswers: tenAnswers,
        itemInstanceId: "inst_ten_b",
      })
    )
  );
  // Normal edit on 10-answer slot must also succeed
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_0`).update({
      promptLabel: "تعديل 10 إجابات",
      orderIndex: 1,
      answers: tenAnswers,
      normalizedAnswers: tenAnswers,
      status: "ACTIVE",
      updatedAt: replaced,
    })
  );

  // Non-string at index 1 rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_1`).set(
      makeValidQueueItem(ALICE_UID, 1, created, {
        answers: ["صح", 123],
        normalizedAnswers: ["صح", "123"],
      })
    )
  );

  // Oversized string (>240) at index 9 rejected
  const oversizedAnswers = [...tenAnswers];
  oversizedAnswers[9] = "أ".repeat(241);
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_2`).set(
      makeValidQueueItem(ALICE_UID, 2, created, {
        answers: oversizedAnswers,
        normalizedAnswers: tenAnswers,
      })
    )
  );

  // Empty string at index 2 rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_3`).set(
      makeValidQueueItem(ALICE_UID, 3, created, {
        answers: ["أ", "ب", ""],
        normalizedAnswers: ["ا", "ب", "ت"],
      })
    )
  );

  // Mismatched lengths rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_4`).set(
      makeValidQueueItem(ALICE_UID, 4, created, {
        answers: ["أ", "ب"],
        normalizedAnswers: ["ا"],
      })
    )
  );

  // 11 elements rejected
  const eleven = Array.from({ length: 11 }, (_, i) => `ج_${i}`);
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_5`).set(
      makeValidQueueItem(ALICE_UID, 5, created, {
        answers: eleven,
        normalizedAnswers: eleven,
      })
    )
  );
});

// --- 6. R-06: topWinners inner schema & RoundHistory immutability ---

test("R-06: topWinners inner map shape, keys, types, and bounds enforced; rounds immutable", async () => {
  const created = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_AUTH).firestore();

  const tenWinners = Array.from({ length: 10 }, (_, i) => ({
    rank: i + 1,
    username: `user_${i}`,
    comment: i === 0 ? "الرياض" : "",
    deltaMs: i * 150,
  }));

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_ok`).set(
      makeValidRound(ALICE_UID, created, { topWinners: tenWinners })
    )
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_empty`).set(
      makeValidRound(ALICE_UID, created, { topWinners: [] })
    )
  );

  // Query matches repository
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/rounds`).orderBy("createdAt", "desc").limit(50).get()
  );

  // Round updates forbidden
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_ok`).update({ revealedAnswer: "تعديل" })
  );

  // Extra unexpected key inside topWinners rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_extra_key`).set(
      makeValidRound(ALICE_UID, created, {
        topWinners: [{ rank: 1, username: "a", comment: "", deltaMs: 10, avatarUrl: "https://x.com/a.png" }],
      })
    )
  );

  // Missing key inside topWinners rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_missing_key`).set(
      makeValidRound(ALICE_UID, created, {
        topWinners: [{ rank: 1, username: "a", deltaMs: 10 }],
      })
    )
  );

  // Non-map element inside topWinners rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_non_map`).set(
      makeValidRound(ALICE_UID, created, {
        topWinners: ["not_a_map"],
      })
    )
  );

  // Non-string comment / float rank / invalid rank / negative deltaMs / oversized username / oversized comment rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_non_string_comment`).set(
      makeValidRound(ALICE_UID, created, {
        topWinners: [{ rank: 1, username: "a", comment: 123, deltaMs: 10 }],
      })
    )
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_float_rank`).set(
      makeValidRound(ALICE_UID, created, {
        topWinners: [{ rank: 1.5, username: "a", comment: "", deltaMs: 10 }],
      })
    )
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_bad_rank`).set(
      makeValidRound(ALICE_UID, created, {
        topWinners: [{ rank: 11, username: "a", comment: "", deltaMs: 10 }],
      })
    )
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_bad_delta`).set(
      makeValidRound(ALICE_UID, created, {
        topWinners: [{ rank: 1, username: "a", comment: "", deltaMs: -1 }],
      })
    )
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_bad_user`).set(
      makeValidRound(ALICE_UID, created, {
        topWinners: [{ rank: 1, username: "u".repeat(41), comment: "", deltaMs: 10 }],
      })
    )
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_bad_comment`).set(
      makeValidRound(ALICE_UID, created, {
        topWinners: [{ rank: 1, username: "u", comment: "c".repeat(121), deltaMs: 10 }],
      })
    )
  );

  // Arabic + exact 40/120 code-point boundary (no newline) accepted
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_arabic_boundary`).set(
      makeValidRound(ALICE_UID, created, {
        topWinners: [{ rank: 1, username: "أ".repeat(40), comment: "ج".repeat(120), deltaMs: 86400000 }],
      })
    )
  );

  // 11 winners rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_11`).set(
      makeValidRound(ALICE_UID, created, {
        topWinners: [...tenWinners, { rank: 10, username: "extra", comment: "", deltaMs: 2000 }],
      })
    )
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_future`).set(
      makeValidRound(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Owner can delete own round
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/rounds/round_empty`).delete());
});

// --- 7. Phase 2A.1: Unified Unicode Code-Point, Newline & Whitespace Policy ---

test("Phase 2A.1: RE2 Unicode code-point bounds, emoji/ZWJ, diacritics, combining, newline, and blank rules", async () => {
  const created = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_AUTH).firestore();
  const family = "👨‍👩‍👧‍👦"; // 7 Unicode code points

  // answers (1..240 code points, trimmed, no \r/\n)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_10`).set(
      makeValidQueueItem(ALICE_UID, 10, created, { answers: ["ب".repeat(240)], normalizedAnswers: ["ب".repeat(240)] })
    )
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_11`).set(
      makeValidQueueItem(ALICE_UID, 11, created, { answers: ["بَ".repeat(120)], normalizedAnswers: ["e\u0301".repeat(120)] })
    )
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_12`).set(
      makeValidQueueItem(ALICE_UID, 12, created, { answers: ["🔥".repeat(240)], normalizedAnswers: ["🎯".repeat(240)] })
    )
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_13`).set(
      makeValidQueueItem(ALICE_UID, 13, created, { answers: [family.repeat(34)], normalizedAnswers: [family.repeat(34)] }) // 238 / 238 cp
    )
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_14`).set(
      makeValidQueueItem(ALICE_UID, 14, created, { answers: ["أ"], normalizedAnswers: ["ا"] }) // 1 cp edge
    )
  );
  for (const [idx, badAns] of [
    [15, "ب".repeat(241)],
    [16, "🔥".repeat(241)],
    [17, family.repeat(35)], // 245 cp > 240
    [18, "أ\nب"],
    [19, "أ\rب"],
    [20, "   "],
    [21, " بغداد"],
    [22, "بغداد "],
    [23, ""],
  ]) {
    await assertFails(
      aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_${idx}`).set(
        makeValidQueueItem(ALICE_UID, idx, created, { answers: [badAns], normalizedAnswers: ["ok"] })
      )
    );
  }
  // normalizedAnswers max+1 and newline rejected
  for (const [idx, badNorm] of [
    [24, "ن".repeat(241)],
    [25, "🎯".repeat(241)],
    [26, "ن\nن"],
    [27, "   "],
  ]) {
    await assertFails(
      aliceDb.doc(`users/${ALICE_UID}/answer_queue/slot_${idx}`).set(
        makeValidQueueItem(ALICE_UID, idx, created, { answers: ["ok"], normalizedAnswers: [badNorm] })
      )
    );
  }

  // topWinners: username MUST be non-empty (1..40 cp); comment MAY be empty (0..120 cp); no \r/\n, trimmed
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/rounds/round_u_ok`).set(
      makeValidRound(ALICE_UID, created, {
        topWinners: [
          { rank: 1, username: "😀".repeat(40), comment: "", deltaMs: 10 },
          { rank: 2, username: family.repeat(5), comment: "🎉".repeat(120), deltaMs: 20 },
          { rank: 3, username: "e\u0301".repeat(20), comment: family.repeat(17), deltaMs: 30 },
          { rank: 4, username: "بَ".repeat(20), comment: "س", deltaMs: 40 },
        ],
      })
    )
  );
  for (const [id, winner] of [
    ["u_empty", { rank: 1, username: "", comment: "", deltaMs: 10 }],
    ["u_spaces", { rank: 1, username: "   ", comment: "", deltaMs: 10 }],
    ["u_lead", { rank: 1, username: " ali", comment: "", deltaMs: 10 }],
    ["u_nl", { rank: 1, username: "a\nb", comment: "", deltaMs: 10 }],
    ["u_cr", { rank: 1, username: "a\rb", comment: "", deltaMs: 10 }],
    ["u_emoji_41", { rank: 1, username: "😀".repeat(41), comment: "", deltaMs: 10 }],
    ["u_zwj_42", { rank: 1, username: family.repeat(6), comment: "", deltaMs: 10 }],
    ["c_spaces", { rank: 1, username: "ali", comment: "   ", deltaMs: 10 }],
    ["c_trail", { rank: 1, username: "ali", comment: "ok ", deltaMs: 10 }],
    ["c_nl", { rank: 1, username: "ali", comment: "س\nج", deltaMs: 10 }],
    ["c_emoji_121", { rank: 1, username: "ali", comment: "🎉".repeat(121), deltaMs: 10 }],
    ["c_zwj_126", { rank: 1, username: "ali", comment: family.repeat(18), deltaMs: 10 }],
  ]) {
    await assertFails(
      aliceDb.doc(`users/${ALICE_UID}/rounds/round_${id}`).set(
        makeValidRound(ALICE_UID, created, { topWinners: [winner] })
      )
    );
  }
});


test("SEC-01: unverified owners cannot read profile, queue or rounds", async () => {
  const owner = testEnv.authenticatedContext(ALICE_UID, ALICE_AUTH).firestore();
  const unverified = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_AUTH.email, email_verified: false }).firestore();
  await assertSucceeds(owner.doc(`users/${ALICE_UID}`).get());
  await assertFails(unverified.doc(`users/${ALICE_UID}`).get());
  await assertFails(unverified.collection(`users/${ALICE_UID}/answer_queue`).get());
  await assertFails(unverified.collection(`users/${ALICE_UID}/rounds`).get());
});

test("TikTok identity requires server claim and isolates queue/optional email", async () => {
  const uid = "tt_" + "a".repeat(64);
  const profile = makeValidProfile(uid, "", new Date(Date.now()-10000));
  delete profile.email;
  const trusted = testEnv.authenticatedContext(uid, { taraqub_tiktok:true }).firestore();
  const untrusted = testEnv.authenticatedContext(uid, {}).firestore();
  await assertFails(untrusted.doc("users/"+uid).set(profile));
  await assertSucceeds(trusted.doc("users/"+uid).set(profile));
  const item = makeValidQueueItem(uid,0,new Date(Date.now()-1000),
    {answers:["؟","123","بغداد","كلمة طويلة"], normalizedAnswers:["؟","123","بغداد","كلمة طويلة"]});
  await assertSucceeds(trusted.doc("users/"+uid+"/answer_queue/slot_0").set(item));
  await assertFails(untrusted.doc("users/"+uid+"/answer_queue/slot_0").get());
  await assertFails(testEnv.authenticatedContext(BOB_UID,BOB_AUTH).firestore().doc("users/"+uid+"/answer_queue/slot_0").get());
  await assertFails(trusted.doc("users/"+uid).update({email:"forged@gmail.com",updatedAt:new Date()}));
});

test("Owner can read missing proof but cannot forge it; other users cannot read it", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID, ALICE_AUTH).firestore();
  const other = testEnv.authenticatedContext(BOB_UID, BOB_AUTH).firestore();
  const proof = db.doc("broadcast_ownership/" + ALICE_UID);
  await assertSucceeds(proof.get());
  await assertFails(proof.set({uid:ALICE_UID,handle:"live",method:"bio",expiresAt:new Date(Date.now()+60000)}));
  await assertFails(other.doc("broadcast_ownership/" + ALICE_UID).get());
});

test("Verified owner can save punctuation-only answers and independent comma setting", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID, ALICE_AUTH).firestore();
  const created = new Date(Date.now()-1000);
  const user = db.doc("users/" + ALICE_UID);
  await assertSucceeds(user.set(makeValidProfile(ALICE_UID, ALICE_AUTH.email, created)));
  await assertSucceeds(user.update({equivalentCommas:true,updatedAt:new Date()}));
  await assertSucceeds(user.collection("answer_queue").doc("slot_0").set(
    makeValidQueueItem(ALICE_UID, 0, created, {answers:[",","\u060c","?"],normalizedAnswers:[",",",","?"]})));
});

test("Each answer permits 20 words and rejects 21 words on create and update", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID, ALICE_AUTH).firestore();
  const created = new Date(Date.now() - 1000);
  const slot = db.doc(`users/${ALICE_UID}/answer_queue/slot_0`);
  const words20 = Array(20).fill("word").join(" ");
  const words21 = Array(21).fill("word").join(" ");
  const unicode21 = Array(21).fill("word").join("\u00a0");
  await assertSucceeds(slot.set(makeValidQueueItem(ALICE_UID, 0, created, {
    answers: [words20, "،", "😀"], normalizedAnswers: [words20, ",", "😀"],
  })));
  for (const [answers, normalizedAnswers] of [
    [[words21], ["ok"]], [["ok"], [words21]], [[unicode21], ["ok"]],
    [["a\u0000b"], ["ok"]], [["a\tb"], ["ok"]], [["a\u2028b"], ["ok"]],
  ]) {
    await assertFails(db.doc(`users/${ALICE_UID}/answer_queue/slot_1`).set(
      makeValidQueueItem(ALICE_UID, 1, created, {answers, normalizedAnswers})));
    await assertFails(slot.update({answers, normalizedAnswers, updatedAt: created}));
  }
});

test("Support reports: verified owner can create and read own report only; immutable and validated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_AUTH).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, BOB_AUTH).firestore();
  const unverifiedDb = testEnv.authenticatedContext("unv_1", { email: "u@gmail.com", email_verified: false }).firestore();
  const created = new Date(Date.now() - 1000);
  const reportRef = aliceDb.doc("support_reports/rep_valid_1");

  await assertSucceeds(reportRef.set({
    userId: ALICE_UID,
    category: "BUG",
    message: "مشكلة تجريبية في شاشة العرض تحتاج فحصاً.",
    status: "OPEN",
    appVersion: "1.0",
    createdAt: created,
  }));
  await assertSucceeds(reportRef.get());
  await assertFails(bobDb.doc("support_reports/rep_valid_1").get());
  await assertFails(reportRef.update({ status: "CLOSED" }));
  await assertFails(reportRef.delete());

  // Unverified, forged owner, invalid category, short message rejected
  await assertFails(unverifiedDb.doc("support_reports/rep_unv").set({
    userId: "unv_1", category: "BUG", message: "رسالة طويلة صالحة لكن الحساب غير موثق.", status: "OPEN", createdAt: created,
  }));
  await assertFails(bobDb.doc("support_reports/rep_forged").set({
    userId: ALICE_UID, category: "BUG", message: "محاولة انتحال معرف مستخدم آخر.", status: "OPEN", createdAt: created,
  }));
  await assertFails(aliceDb.doc("support_reports/rep_bad_cat").set({
    userId: ALICE_UID, category: "ADMIN", message: "فئة غير مسموحة لاختبار القواعد.", status: "OPEN", createdAt: created,
  }));
  await assertFails(aliceDb.doc("support_reports/rep_short").set({
    userId: ALICE_UID, category: "OTHER", message: "قصير", status: "OPEN", createdAt: created,
  }));
});

