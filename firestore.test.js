const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_001";
const OWNER_EMAIL = "dnzl0037@gmail.com";
const ALICE_UID = "alice_123";
const ALICE_EMAIL = "alice@example.com";
const BOB_UID = "bob_456";
const BOB_EMAIL = "bob@example.com";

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

function sampleConfig(uid, status = "PENDING") {
  const now = new Date(Date.now() - 1000);
  return {
    uploaderId: uid,
    uploaderName: "Alice",
    title: "Econet Zim VLESS Fast",
    description: "SNI configuration for Econet Zimbabwe",
    country: "Zimbabwe",
    networkProvider: "Econet",
    vpnApp: "V2Box",
    protocol: "VLESS",
    deviceCompatibility: "Android",
    submissionMode: "TEXT",
    formatType: "URI_SCHEME",
    formatIdentifier: "vless://",
    fileSizeBytes: 120,
    sha256Hash: "a".repeat(64),
    status,
    verified: false,
    downloadCount: 0,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users are denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("configurations").where("status", "==", "APPROVED").get());
  await assertFails(unauthDb.collection("configurations").doc("cfg_1").set(sampleConfig(ALICE_UID)));
});

test("One-time Super Admin bootstrap succeeds only for verified owner email and cannot be repeated", async () => {
  // Non-owner cannot bootstrap
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  const nonOwnerBatch = aliceDb.batch();
  nonOwnerBatch.set(aliceDb.collection("system_config").doc("admin_bootstrap"), {
    initialized: true,
    superAdminUid: ALICE_UID,
    ownerEmail: OWNER_EMAIL,
    initializedAt: now,
  });
  nonOwnerBatch.set(aliceDb.collection("admin_roles").doc(ALICE_UID), {
    userId: ALICE_UID,
    email: ALICE_EMAIL,
    displayName: "Alice",
    role: "SUPER_ADMIN",
    grantedBy: ALICE_UID,
    createdAt: now,
    updatedAt: now,
  });
  await assertFails(nonOwnerBatch.commit());

  // Unverified owner email cannot bootstrap
  const unverifiedOwnerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();
  const unverifiedBatch = unverifiedOwnerDb.batch();
  unverifiedBatch.set(unverifiedOwnerDb.collection("system_config").doc("admin_bootstrap"), {
    initialized: true,
    superAdminUid: OWNER_UID,
    ownerEmail: OWNER_EMAIL,
    initializedAt: now,
  });
  unverifiedBatch.set(unverifiedOwnerDb.collection("admin_roles").doc(OWNER_UID), {
    userId: OWNER_UID,
    email: OWNER_EMAIL,
    displayName: "Owner",
    role: "SUPER_ADMIN",
    grantedBy: OWNER_UID,
    createdAt: now,
    updatedAt: now,
  });
  await assertFails(unverifiedBatch.commit());

  // Verified owner succeeds atomically
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const validBatch = ownerDb.batch();
  validBatch.set(ownerDb.collection("system_config").doc("admin_bootstrap"), {
    initialized: true,
    superAdminUid: OWNER_UID,
    ownerEmail: OWNER_EMAIL,
    initializedAt: now,
  });
  validBatch.set(ownerDb.collection("admin_roles").doc(OWNER_UID), {
    userId: OWNER_UID,
    email: OWNER_EMAIL,
    displayName: "Owner",
    role: "SUPER_ADMIN",
    grantedBy: OWNER_UID,
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(validBatch.commit());

  // Cannot repeat bootstrap
  await assertFails(
    ownerDb.collection("system_config").doc("admin_bootstrap").set({
      initialized: true,
      superAdminUid: OWNER_UID,
      ownerEmail: OWNER_EMAIL,
      initializedAt: now,
    })
  );
});

test("Users cannot approve their own uploads or read other users pending payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: BOB_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // Direct APPROVED creation must fail
  await assertFails(aliceDb.collection("configurations").doc("cfg_bad").set(sampleConfig(ALICE_UID, "APPROVED")));

  // Valid PENDING creation succeeds
  await assertSucceeds(aliceDb.collection("configurations").doc("cfg_1").set(sampleConfig(ALICE_UID, "PENDING")));
  await assertSucceeds(
    aliceDb.collection("configuration_payloads").doc("cfg_1").set({
      uploaderId: ALICE_UID,
      submissionMode: "TEXT",
      rawText: "vless://secret-uuid@example.com:443#Zim",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot self-approve
  await assertFails(
    aliceDb.collection("configurations").doc("cfg_1").update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot read Alice's pending configuration or payload
  await assertFails(bobDb.collection("configurations").doc("cfg_1").get());
  await assertFails(bobDb.collection("configuration_payloads").doc("cfg_1").get());

  // Unfiltered configurations list fails for regular user
  await assertFails(bobDb.collection("configurations").get());

  // Filtered APPROVED query succeeds for Bob (returns empty)
  await assertSucceeds(bobDb.collection("configurations").where("status", "==", "APPROVED").get());
});

test("Moderator/Admin approval unlocks public download and downloadCount increment", async () => {
  const now = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admin_roles").doc(OWNER_UID).set({
      userId: OWNER_UID,
      email: OWNER_EMAIL,
      displayName: "Owner",
      role: "SUPER_ADMIN",
      grantedBy: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("configurations").doc("cfg_pub").set(sampleConfig(ALICE_UID, "PENDING"));
    await db.collection("configuration_payloads").doc("cfg_pub").set({
      uploaderId: ALICE_UID,
      submissionMode: "TEXT",
      rawText: "vless://uuid@host:443#Zim",
      createdAt: now,
      updatedAt: now,
    });
  });

  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: BOB_EMAIL,
    email_verified: true,
  }).firestore();

  // Admin approves
  await assertSucceeds(
    ownerDb.collection("configurations").doc("cfg_pub").update({
      status: "APPROVED",
      verified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob can now read configuration and payload and increment downloadCount by 1
  await assertSucceeds(bobDb.collection("configurations").doc("cfg_pub").get());
  await assertSucceeds(bobDb.collection("configuration_payloads").doc("cfg_pub").get());
  await assertSucceeds(
    bobDb.collection("configurations").doc("cfg_pub").update({
      downloadCount: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Cannot jump downloadCount by 10 or edit title
  await assertFails(
    bobDb.collection("configurations").doc("cfg_pub").update({
      downloadCount: 10,
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("PII isolation: users cannot read other users' profiles", async () => {
  const now = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: BOB_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: ALICE_EMAIL,
      suspended: false,
      uploadRestricted: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Admin format_registry, platform_settings, and invitation acceptance batch work under zero-trust rules", async () => {
  const now = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admin_roles").doc(OWNER_UID).set({
      userId: OWNER_UID,
      email: OWNER_EMAIL,
      displayName: "Owner",
      role: "SUPER_ADMIN",
      grantedBy: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();

  // Regular user cannot create custom format or edit platform_settings
  await assertFails(
    aliceDb.collection("format_registry").doc("uri_custom").set({
      formatType: "URI_SCHEME",
      identifier: "custom://",
      displayName: "Custom Scheme",
      family: "Custom",
      protocol: "VLESS",
      description: "Test custom scheme",
      acceptsFile: false,
      acceptsText: true,
      enabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin can create custom format and platform settings
  await assertSucceeds(
    ownerDb.collection("format_registry").doc("uri_custom").set({
      formatType: "URI_SCHEME",
      identifier: "custom://",
      displayName: "Custom Scheme",
      family: "Custom",
      protocol: "VLESS",
      description: "Test custom scheme",
      acceptsFile: false,
      acceptsText: true,
      enabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb.collection("platform_settings").doc("global").set({
      siteName: "KING AMIGO VPNS",
      siteDescription: "VPN config directory",
      maxUploadKb: 512,
      publicDownloadsEnabled: true,
      requireApproval: true,
      maintenanceMode: false,
      countries: ["Zimbabwe", "South Africa"],
      networkProviders: ["Zimbabwe|Econet", "South Africa|Vodacom"],
      vpnApplications: ["HTTP Injector", "V2Box"],
      protocols: ["VLESS", "VMess"],
      supportedDevices: ["Android"],
      supportEmail: OWNER_EMAIL,
      telegramUrl: "https://t.me/kingamigovpns",
      whatsappUrl: "https://whatsapp.com/channel/kingamigovpns",
      updatedAt: now,
    })
  );

  // Admin invites Alice as MODERATOR
  await assertSucceeds(
    ownerDb.collection("admin_invitations").doc("inv_alice").set({
      targetEmail: ALICE_EMAIL,
      role: "MODERATOR",
      invitedBy: OWNER_UID,
      invitedByName: "Owner",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice accepts invitation atomically via batch
  const acceptBatch = aliceDb.batch();
  acceptBatch.update(aliceDb.collection("admin_invitations").doc("inv_alice"), {
    status: "ACCEPTED",
    acceptedByUid: ALICE_UID,
    updatedAt: new Date(Date.now() - 500),
  });
  acceptBatch.set(aliceDb.collection("admin_roles").doc(ALICE_UID), {
    userId: ALICE_UID,
    email: ALICE_EMAIL,
    displayName: "Alice",
    role: "MODERATOR",
    grantedBy: OWNER_UID,
    inviteId: "inv_alice",
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(acceptBatch.commit());
});

