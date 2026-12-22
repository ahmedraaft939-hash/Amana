const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_123";
const AGENT_UID = "agent_uid_456";
const OUTSIDER_UID = "outsider_uid_789";
const WS_ID = "ws_main_001";
const INVITE_CODE = "WK4829";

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

function sampleUserProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "أحمد رأفت",
    roleLabel: "AGENT",
    activeWorkspaceId: WS_ID,
    cityName: "القاهرة",
    cityLat: 30.0444,
    cityLon: 31.2357,
    preferredCurrency: "EGP",
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleWorkspace(ownerUid, members, ts) {
  return {
    name: "مشاريع التجمع",
    ownerId: ownerUid,
    ownerName: "أحمد رأفت",
    inviteCode: INVITE_CODE,
    memberUids: members,
    defaultCurrency: "EGP",
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleExpense(authorUid, ownerUid, members, ts) {
  return {
    userId: authorUid,
    authorName: "أحمد رأفت",
    workspaceId: WS_ID,
    workspaceOwnerId: ownerUid,
    memberUids: members,
    title: "شراء أسمنت بورتلاندي",
    amount: 15000.5,
    currency: "EGP",
    category: "CONSTRUCTION",
    projectName: "عمارة 14",
    beneficiary: "شركة النيل لمواد البناء",
    notes: "دفعة أولى لصب السقف",
    paymentMethod: "BANK_TRANSFER",
    executionDateMillis: 1766304000000,
    executionDateKey: "2025-12-21",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauth.collection("users").doc(OWNER_UID).get());
  await assertFails(unauth.collection("users").doc(OWNER_UID).set(sampleUserProfile(OWNER_UID, ts)));
  await assertFails(unauth.collection("workspaces").where("memberUids", "array-contains", OWNER_UID).get());
  await assertFails(unauth.collection("workspaceInvites").doc(INVITE_CODE).get());
});

test("User profile: owner CRUD works, cross-user blocked, list blocked, ghost field blocked", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(ownerDb.collection("users").doc(OWNER_UID).set(sampleUserProfile(OWNER_UID, ts)));
  await assertSucceeds(ownerDb.collection("users").doc(OWNER_UID).get());
  await assertSucceeds(ownerDb.collection("users").doc(OWNER_UID).update({
    displayName: "أحمد علي",
    updatedAt: new Date(Date.now() - 1000),
  }));

  await assertFails(outsiderDb.collection("users").doc(OWNER_UID).get());
  await assertFails(ownerDb.collection("users").get());
  await assertFails(ownerDb.collection("users").doc(OWNER_UID).update({
    userId: OUTSIDER_UID,
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertFails(ownerDb.collection("users").doc(OWNER_UID).set({
    ...sampleUserProfile(OWNER_UID, ts),
    isAdmin: true,
  }));
  await assertFails(ownerDb.collection("users").doc("new_uid").set({
    ...sampleUserProfile("new_uid", new Date(Date.now() + 60000)),
  }));
});

test("Workspace create, invite code lookup, join, and outsider isolation", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const agentDb = testEnv.authenticatedContext(AGENT_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    ownerDb.collection("workspaces").doc(WS_ID).set(sampleWorkspace(OWNER_UID, [OWNER_UID], ts))
  );
  await assertSucceeds(
    ownerDb.collection("workspaceInvites").doc(INVITE_CODE).set({
      workspaceId: WS_ID,
      workspaceName: "مشاريع التجمع",
      ownerId: OWNER_UID,
      createdAt: ts,
    })
  );

  // Invite list must fail to stop code enumeration
  await assertFails(agentDb.collection("workspaceInvites").get());

  // Agent gets specific invite doc
  await assertSucceeds(agentDb.collection("workspaceInvites").doc(INVITE_CODE).get());

  // Unfiltered workspace query must fail
  await assertFails(ownerDb.collection("workspaces").get());

  // Filtered workspace query succeeds for owner
  await assertSucceeds(ownerDb.collection("workspaces").where("memberUids", "array-contains", OWNER_UID).get());

  // Outsider cannot read workspace
  await assertFails(outsiderDb.collection("workspaces").doc(WS_ID).get());

  // Agent self-joins via valid invite
  await assertSucceeds(
    agentDb.collection("workspaces").doc(WS_ID).update({
      memberUids: [OWNER_UID, AGENT_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Now agent can read and list workspace
  await assertSucceeds(agentDb.collection("workspaces").doc(WS_ID).get());
  await assertSucceeds(agentDb.collection("workspaces").where("memberUids", "array-contains", AGENT_UID).get());

  // Agent cannot hijack ownership or change name
  await assertFails(agentDb.collection("workspaces").doc(WS_ID).update({
    name: "مخترق",
    updatedAt: new Date(Date.now() - 500),
  }));
});

test("Expenses: owner & member CRUD, memberUids query alignment, negative & ghost checks", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const agentDb = testEnv.authenticatedContext(AGENT_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("workspaces").doc(WS_ID).set(sampleWorkspace(OWNER_UID, [OWNER_UID, AGENT_UID], ts));
  });

  const expRef = ownerDb.collection("workspaces").doc(WS_ID).collection("expenses").doc("exp_1");
  await assertSucceeds(expRef.set(sampleExpense(OWNER_UID, OWNER_UID, [OWNER_UID, AGENT_UID], ts)));

  // Reject @DocumentId "id" key in write payload
  await assertFails(
    ownerDb.collection("workspaces").doc(WS_ID).collection("expenses").doc("exp_bad_id").set({
      id: "exp_bad_id",
      ...sampleExpense(OWNER_UID, OWNER_UID, [OWNER_UID, AGENT_UID], ts),
    })
  );

  // Reject negative amount
  await assertFails(
    ownerDb.collection("workspaces").doc(WS_ID).collection("expenses").doc("exp_neg").set({
      ...sampleExpense(OWNER_UID, OWNER_UID, [OWNER_UID, AGENT_UID], ts),
      amount: -50,
    })
  );

  // Reject invalid date key
  await assertFails(
    ownerDb.collection("workspaces").doc(WS_ID).collection("expenses").doc("exp_date").set({
      ...sampleExpense(OWNER_UID, OWNER_UID, [OWNER_UID, AGENT_UID], ts),
      executionDateKey: "21-12-2025",
    })
  );

  // Filtered Kotlin query succeeds for member & owner
  await assertSucceeds(
    agentDb.collection("workspaces").doc(WS_ID).collection("expenses")
      .where("memberUids", "array-contains", AGENT_UID).get()
  );

  // Unfiltered list fails
  await assertFails(agentDb.collection("workspaces").doc(WS_ID).collection("expenses").get());

  // Outsider cannot read or create expense
  await assertFails(outsiderDb.collection("workspaces").doc(WS_ID).collection("expenses").doc("exp_1").get());
  await assertFails(
    outsiderDb.collection("workspaces").doc(WS_ID).collection("expenses").doc("exp_out").set(
      sampleExpense(OUTSIDER_UID, OWNER_UID, [OWNER_UID, OUTSIDER_UID], ts)
    )
  );

  // Partial update by author succeeds
  await assertSucceeds(expRef.update({
    amount: 16200.0,
    notes: "تعديل بعد إضافة النقل",
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Immutable createdAt mutation fails
  await assertFails(expRef.update({
    createdAt: new Date(Date.now() - 500),
    updatedAt: new Date(Date.now() - 500),
  }));

  // Agent cannot edit owner's expense
  await assertFails(
    agentDb.collection("workspaces").doc(WS_ID).collection("expenses").doc("exp_1").update({
      title: "محاولة تعديل",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner can delete
  await assertSucceeds(expRef.delete());
});
