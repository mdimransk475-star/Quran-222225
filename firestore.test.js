const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_listener_123";
const BOB_UID = "bob_listener_456";
const ADMIN_UID = "admin_jeet_001";
const ADMIN_EMAIL = "jeetmusic225@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedEmailContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("reciters").where("published", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("stories").doc("story_1").set({
      title: "Hack",
      speaker: "Anon",
      category: "Talk",
      mediaType: "AUDIO",
      mediaUrl: "https://example.com/a.mp3",
      description: "Desc",
      published: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile isolation and privilege escalation guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice can create her listener profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "listener",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot self-assign admin role on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      role: "admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot escalate role on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can update displayName
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice S.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("Email spoofing with unverified admin email is rejected", async () => {
  const spoofDb = spoofedEmailContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(
    spoofDb.collection("reciters").doc("reciter_spoof").set({
      name: "Spoof",
      arabicName: "زائف",
      country: "None",
      bio: "Bio",
      serverBaseUrl: "https://server8.mp3quran.net/afs/",
      availableSurahs: [1, 2],
      orderIndex: 1,
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(spoofDb.collection("admin_upload_logs").get());
});

test("User favorites and seen_broadcasts subcollections are strictly owner-scoped", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("reciter_alafasy").set({
      userId: ALICE_UID,
      favType: "reciter",
      targetId: "alafasy",
      reciterId: "alafasy",
      surahNumber: 0,
      title: "Mishary Rashid Alafasy",
      subtitle: "Kuwait",
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("story_ep_yunus_1").set({
      userId: ALICE_UID,
      favType: "story",
      targetId: "ep_yunus_1",
      reciterId: "series_yunus",
      surahNumber: 0,
      title: "Episode 1: The Call to Nineveh",
      subtitle: "Yunus (A.S.) • 7 min",
      createdAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favorites").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("seen_broadcasts").doc("b_1").set({
      broadcastId: "b_1",
      seenAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("seen_broadcasts").doc("b_1").get());

  // User listening insights are strictly owner-scoped
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("insights").doc("summary").set({
      userId: ALICE_UID,
      dailySecondsJson: "{\"2026-12-13\":420}",
      bestStreakDays: 3,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("insights").doc("summary").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("insights").doc("summary").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("insights").doc("summary").set({
      userId: BOB_UID,
      dailySecondsJson: "{}",
      bestStreakDays: 0,
      updatedAt: now,
    })
  );
});

test("Admin manages reciters, manual surahs, stories, videos, broadcasts, and upload logs; listeners only read published", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Admin creates published reciter
  await assertSucceeds(
    adminDb.collection("reciters").doc("alafasy").set({
      name: "Mishary Rashid Alafasy",
      arabicName: "مشاري راشد العفاسي",
      country: "Kuwait",
      bio: "Renowned Kuwaiti Qari.",
      serverBaseUrl: "https://server8.mp3quran.net/afs/",
      availableSurahs: [1, 2, 114],
      orderIndex: 0,
      published: true,
      reciterStatus: "NEW",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin creates upcoming reciter with optional upcomingNote and rejects invalid reciterStatus
  await assertSucceeds(
    adminDb.collection("reciters").doc("upcoming_qari").set({
      name: "Upcoming Qari",
      arabicName: "قارئ قادم",
      country: "Saudi Arabia",
      bio: "Arriving soon.",
      serverBaseUrl: "",
      availableSurahs: [],
      orderIndex: 1,
      published: true,
      reciterStatus: "UPCOMING",
      upcomingNote: "Arriving this Ramadan",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("reciters").doc("invalid_status").set({
      name: "Bad Status",
      arabicName: "قارئ",
      country: "Egypt",
      bio: "Bio",
      serverBaseUrl: "",
      availableSurahs: [],
      orderIndex: 2,
      published: true,
      reciterStatus: "PREMIUM",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin creates draft story (published: false) and published story (published: true)
  await assertSucceeds(
    adminDb.collection("stories").doc("story_draft").set({
      title: "Draft Story",
      speaker: "Scholar",
      category: "Prophet Stories",
      mediaType: "AUDIO",
      mediaUrl: "https://example.com/draft.mp3",
      description: "Draft description",
      published: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("stories").doc("story_pub").set({
      title: "Story of Prophet Musa",
      speaker: "Dr. Tariq",
      category: "Prophet Stories",
      mediaType: "VIDEO",
      mediaUrl: "https://example.com/musa.mp4",
      description: "Reflections on patience.",
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Listener filtered query succeeds; unfiltered query fails because draft exists / rule requires published == true
  await assertSucceeds(aliceDb.collection("reciters").where("published", "==", true).get());
  await assertSucceeds(aliceDb.collection("stories").where("published", "==", true).get());
  await assertFails(aliceDb.collection("stories").get());
  await assertFails(aliceDb.collection("stories").doc("story_draft").get());

  // Listener cannot write to reciters, manual_surahs, or admin_upload_logs
  await assertFails(
    aliceDb.collection("manual_surahs").doc("m_1").set({
      reciterId: "alafasy",
      surahNumber: 1,
      title: "Al-Fatihah",
      audioUrl: "https://example.com/001.mp3",
      published: true,
      uploadedBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin writes manual surah and upload log
  await assertSucceeds(
    adminDb.collection("manual_surahs").doc("m_1").set({
      reciterId: "alafasy",
      surahNumber: 1,
      title: "Al-Fatihah (Studio Master)",
      audioUrl: "https://example.com/001.mp3",
      durationLabel: "01:05",
      published: true,
      uploadedBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("admin_upload_logs").doc("log_1").set({
      action: "MANUAL_SURAH_PUBLISHED",
      targetName: "Alafasy - Surah 1",
      adminUid: ADMIN_UID,
      createdAt: now,
    })
  );

  // Listener cannot read admin_upload_logs
  await assertFails(aliceDb.collection("admin_upload_logs").get());

  // Reject Ghost Fields (Shadow Update test) and future timestamps
  await assertFails(
    adminDb.collection("broadcasts").doc("b_ghost").set({
      title: "Announcement",
      message: "Welcome to Sakinah",
      published: true,
      ghostField: "hack",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("broadcasts").doc("b_future").set({
      title: "Announcement",
      message: "Welcome to Sakinah",
      published: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );
});

test("Admin manages custom ambient_sounds with iconName; listeners read published only and cannot write or delete", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    adminDb.collection("ambient_sounds").doc("amb_1").set({
      title: "Night Rain",
      subtitle: "Calm rhythmic night rainfall",
      audioUrl: "https://example.com/night-rain.mp3",
      fileExtension: "mp3",
      iconName: "CloudRain",
      published: true,
      uploadedBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("ambient_sounds").doc("amb_1").update({
      title: "Gentle Storm",
      subtitle: "Soft distant thunder and rain",
      audioUrl: "https://example.com/night-rain.mp3",
      fileExtension: "mp3",
      iconName: "CloudLightning",
      published: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Listener filtered query succeeds
  await assertSucceeds(aliceDb.collection("ambient_sounds").where("published", "==", true).get());

  // Listener cannot create, update, or delete custom ambient sound
  await assertFails(
    aliceDb.collection("ambient_sounds").doc("amb_2").set({
      title: "Forest Birds",
      audioUrl: "https://example.com/birds.ogg",
      iconName: "Bird",
      published: true,
      uploadedBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(aliceDb.collection("ambient_sounds").doc("amb_1").delete());

  // Reject ghost fields
  await assertFails(
    adminDb.collection("ambient_sounds").doc("amb_ghost").set({
      title: "Soft Wind",
      audioUrl: "https://example.com/wind.wav",
      published: true,
      uploadedBy: ADMIN_UID,
      extraField: "hack",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin can delete custom ambient sound
  await assertSucceeds(adminDb.collection("ambient_sounds").doc("amb_1").delete());
});

test("Admin writes global app_config; listeners can read but cannot write", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  const payload = {
    contactEmail: "help@sakinah.app",
    whatsapp: "+8801700000000",
    telegram: "@sakinah_app",
    websiteUrl: "https://sakinah.app",
    socialLink: "https://instagram.com/sakinah",
    aboutText: "Peaceful Quran sanctuary",
    defaultThemeId: "smoked_glass",
    defaultLanguageCode: "bn",
    customAppTitle: "Sakinah",
    customAppSubtitle: "Quran & Focus",
    autoPlayBackgroundVideo: true,
    showStoriesSection: true,
    showAmbientMixerOnHome: true,
    updatedAt: now,
  };

  await assertSucceeds(adminDb.collection("app_config").doc("global").set(payload));
  await assertSucceeds(aliceDb.collection("app_config").doc("global").get());
  await assertFails(unauthDb.collection("app_config").doc("global").get());
  await assertFails(aliceDb.collection("app_config").doc("global").set(payload));
  await assertFails(
    adminDb.collection("app_config").doc("global").set({ ...payload, ghost: true })
  );
});

test("Admin manages multi-episode story_series and series_episodes; listeners read published only", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  // Admin creates a published Story Series
  await assertSucceeds(
    adminDb.collection("story_series").doc("series_yunus").set({
      title: "Yunus (A.S.)",
      seriesType: "Story",
      narrator: "Sakinah Reflections",
      coverUrl: "https://example.com/yunus-cover.jpg",
      description: "The story of Prophet Yunus (A.S.) and the supplication from the depths of darkness.",
      defaultBackgroundUrl: "https://example.com/yunus-bg.jpg",
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin creates a draft series
  await assertSucceeds(
    adminDb.collection("story_series").doc("series_draft").set({
      title: "Upcoming Podcast",
      seriesType: "Podcast",
      narrator: "Host",
      description: "Draft podcast series.",
      published: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin updates series preserving createdAt
  await assertSucceeds(
    adminDb.collection("story_series").doc("series_yunus").update({
      title: "Prophet Yunus (A.S.)",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin adds multiple episodes to the series
  await assertSucceeds(
    adminDb.collection("series_episodes").doc("ep_yunus_1").set({
      seriesId: "series_yunus",
      episodeNumber: 1,
      title: "Episode 1",
      coverUrl: "https://example.com/ep1.jpg",
      audioUrl: "https://example.com/ep1.mp3",
      durationLabel: "7 min",
      orderIndex: 0,
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("series_episodes").doc("ep_yunus_2").set({
      seriesId: "series_yunus",
      episodeNumber: 2,
      title: "Episode 2",
      audioUrl: "https://example.com/ep2.mp3",
      durationLabel: "9 min",
      orderIndex: 1,
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin reorders / updates episode preserving seriesId & createdAt
  await assertSucceeds(
    adminDb.collection("series_episodes").doc("ep_yunus_2").update({
      orderIndex: 0,
      title: "Episode 2: The Sea",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating seriesId on update
  await assertFails(
    adminDb.collection("series_episodes").doc("ep_yunus_2").update({
      seriesId: "series_draft",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid seriesType and ghost fields
  await assertFails(
    adminDb.collection("story_series").doc("series_bad").set({
      title: "Bad Type",
      seriesType: "Movie",
      narrator: "Host",
      description: "Desc",
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("series_episodes").doc("ep_ghost").set({
      seriesId: "series_yunus",
      episodeNumber: 3,
      title: "Ghost",
      audioUrl: "https://example.com/ep3.mp3",
      orderIndex: 2,
      published: true,
      ghostField: "bad",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Listeners can query published series and episodes, cannot read drafts or write
  await assertSucceeds(aliceDb.collection("story_series").where("published", "==", true).get());
  await assertSucceeds(aliceDb.collection("series_episodes").where("published", "==", true).get());
  await assertFails(aliceDb.collection("story_series").get());
  await assertFails(aliceDb.collection("story_series").doc("series_draft").get());
  await assertFails(unauthDb.collection("story_series").where("published", "==", true).get());
  await assertFails(unauthDb.collection("series_episodes").where("published", "==", true).get());
  await assertFails(aliceDb.collection("series_episodes").doc("ep_yunus_1").delete());

  // Admin can delete episode and series
  await assertSucceeds(adminDb.collection("series_episodes").doc("ep_yunus_2").delete());
  await assertSucceeds(adminDb.collection("story_series").doc("series_draft").delete());
});

test("Admin can promote and revoke another user's Admin role; non-admins cannot", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates her listener profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "listener",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-admin Bob cannot list users or promote himself
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("admins").doc(BOB_UID).set({
      uid: BOB_UID,
      email: "bob@example.com",
      createdAt: now,
    })
  );

  // Primary Admin promotes Alice
  await assertSucceeds(
    adminDb.collection("admins").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      createdAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Promoted Alice can now list users and read admins
  await assertSucceeds(aliceDb.collection("users").get());
  await assertSucceeds(aliceDb.collection("admins").get());

  // Primary Admin revokes Alice
  await assertSucceeds(adminDb.collection("admins").doc(ALICE_UID).delete());
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      role: "listener",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Revoked Alice can no longer list users
  await assertFails(aliceDb.collection("users").get());
});


