const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

const resolvePaths = [
  "/usr/local/lib/node_modules",
  "/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules",
  process.cwd(),
];
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require(require.resolve("@firebase/rules-unit-testing", { paths: resolvePaths }));
const {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  getDocs,
  query,
  where,
  writeBatch,
  serverTimestamp,
} = require(require.resolve("firebase/firestore", { paths: resolvePaths }));

const PROJECT_ID = "gen-lang-client-0909476762";
const DATABASE_ID = "ai-studio-android-3d-0d89dc16-feb8-4abf-a41a-38a1874dbc17";

let testEnv;

function makeMemberPayload(uid, roomCode, nickname, assignedHeroId, isHost) {
  return {
    uid,
    roomCode,
    nickname,
    assignedHeroId,
    isHost,
    x: 0,
    y: 0,
    z: 0,
    yaw: 0,
    activity: "У лобі",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

test("Unauthenticated users are denied all access", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  await assertFails(getDoc(doc(unauth, "rooms", "1234")));
  await assertFails(getDoc(doc(unauth, "users", "u1")));
  await assertFails(
    setDoc(doc(unauth, "rooms", "1234"), {
      hostUid: "u1",
      status: "waiting",
      memberUids: ["u1"],
      maxPlayers: 3,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDocs(collection(unauth, "rooms")));
});

test("User profile enforces strict owner isolation and field immutability", async () => {
  const u1 = testEnv.authenticatedContext("u1").firestore(DATABASE_ID);
  const u2 = testEnv.authenticatedContext("u2").firestore(DATABASE_ID);

  await assertSucceeds(
    setDoc(doc(u1, "users", "u1"), {
      userId: "u1",
      nickname: "DimaUA",
      lastRoomCode: "",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(getDoc(doc(u1, "users", "u1")));
  await assertFails(getDoc(doc(u2, "users", "u1")));
  await assertFails(getDocs(collection(u1, "users")));

  await assertSucceeds(
    updateDoc(doc(u1, "users", "u1"), {
      nickname: "KozakDima",
      lastRoomCode: "4821",
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(
    updateDoc(doc(u1, "users", "u1"), {
      userId: "u2",
      updatedAt: serverTimestamp(),
    })
  );
});

test("Atomic create room (max 3), join, role assign, transform update, and leave", async () => {
  const host = testEnv.authenticatedContext("host_1").firestore(DATABASE_ID);
  const guest1 = testEnv.authenticatedContext("guest_2").firestore(DATABASE_ID);
  const guest2 = testEnv.authenticatedContext("guest_3").firestore(DATABASE_ID);
  const guest3 = testEnv.authenticatedContext("guest_4").firestore(DATABASE_ID);

  // Host creates room 4821 atomically with self member doc
  const createBatch = writeBatch(host);
  createBatch.set(doc(host, "rooms", "4821"), {
    hostUid: "host_1",
    status: "waiting",
    memberUids: ["host_1"],
    maxPlayers: 3,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  createBatch.set(
    doc(host, "rooms", "4821", "members", "host_1"),
    makeMemberPayload("host_1", "4821", "Dima", 0, true)
  );
  await assertSucceeds(createBatch.commit());

  // Stranger cannot list members of room 4821 before joining
  await assertFails(getDocs(collection(guest1, "rooms", "4821", "members")));

  // Guest 1 joins atomically
  const join1 = writeBatch(guest1);
  join1.update(doc(guest1, "rooms", "4821"), {
    memberUids: ["host_1", "guest_2"],
    updatedAt: serverTimestamp(),
  });
  join1.set(
    doc(guest1, "rooms", "4821", "members", "guest_2"),
    makeMemberPayload("guest_2", "4821", "Artem", 1, false)
  );
  await assertSucceeds(join1.commit());

  // Now guest1 can list members
  const snap = await assertSucceeds(getDocs(collection(guest1, "rooms", "4821", "members")));
  assert.equal(snap.size, 2);

  // Host can list only rooms containing host_1
  const myRooms = await assertSucceeds(
    getDocs(query(collection(host, "rooms"), where("memberUids", "array-contains", "host_1")))
  );
  assert.equal(myRooms.size, 1);

  // Guest cannot assign roles
  await assertFails(
    updateDoc(doc(guest1, "rooms", "4821", "members", "host_1"), {
      assignedHeroId: 2,
      updatedAt: serverTimestamp(),
    })
  );

  // Host assigns role 2 to guest_2
  await assertSucceeds(
    updateDoc(doc(host, "rooms", "4821", "members", "guest_2"), {
      assignedHeroId: 2,
      updatedAt: serverTimestamp(),
    })
  );

  // Guest updates own live transform
  await assertSucceeds(
    updateDoc(doc(guest1, "rooms", "4821", "members", "guest_2"), {
      x: 120.5,
      y: 0,
      z: -45.2,
      yaw: 90,
      activity: "Їде по Димерці",
      updatedAt: serverTimestamp(),
    })
  );

  // Guest cannot hijack another player's transform
  await assertFails(
    updateDoc(doc(guest1, "rooms", "4821", "members", "host_1"), {
      x: 10,
      updatedAt: serverTimestamp(),
    })
  );

  // Guest 2 joins (3rd player — allowed)
  const join2 = writeBatch(guest2);
  join2.update(doc(guest2, "rooms", "4821"), {
    memberUids: ["host_1", "guest_2", "guest_3"],
    updatedAt: serverTimestamp(),
  });
  join2.set(
    doc(guest2, "rooms", "4821", "members", "guest_3"),
    makeMemberPayload("guest_3", "4821", "Karina", 1, false)
  );
  await assertSucceeds(join2.commit());

  // 4th player MUST be denied (max 3 players)
  const join3 = writeBatch(guest3);
  join3.update(doc(guest3, "rooms", "4821"), {
    memberUids: ["host_1", "guest_2", "guest_3", "guest_4"],
    updatedAt: serverTimestamp(),
  });
  join3.set(
    doc(guest3, "rooms", "4821", "members", "guest_4"),
    makeMemberPayload("guest_4", "4821", "Extra", 0, false)
  );
  await assertFails(join3.commit());

  // Host starts game
  await assertSucceeds(
    updateDoc(doc(host, "rooms", "4821"), {
      status: "playing",
      updatedAt: serverTimestamp(),
    })
  );

  // Guest cannot change room status
  await assertFails(
    updateDoc(doc(guest1, "rooms", "4821"), {
      status: "closed",
      updatedAt: serverTimestamp(),
    })
  );

  // Guest leaves room cleanly
  const leaveBatch = writeBatch(guest2);
  leaveBatch.update(doc(guest2, "rooms", "4821"), {
    memberUids: ["host_1", "guest_2"],
    updatedAt: serverTimestamp(),
  });
  leaveBatch.delete(doc(guest2, "rooms", "4821", "members", "guest_3"));
  await assertSucceeds(leaveBatch.commit());

  // Only host can delete the room
  await assertFails(deleteDoc(doc(guest1, "rooms", "4821")));
  await assertSucceeds(deleteDoc(doc(host, "rooms", "4821")));
});

test("Rejects invalid room codes, spoofed hostUid, and out-of-bounds heroId", async () => {
  const u1 = testEnv.authenticatedContext("u1").firestore(DATABASE_ID);

  // Non-4-digit room code
  await assertFails(
    setDoc(doc(u1, "rooms", "ABCD"), {
      hostUid: "u1",
      status: "waiting",
      memberUids: ["u1"],
      maxPlayers: 3,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Spoofed hostUid
  await assertFails(
    setDoc(doc(u1, "rooms", "9999"), {
      hostUid: "someone_else",
      status: "waiting",
      memberUids: ["someone_else"],
      maxPlayers: 3,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Invalid assignedHeroId
  const b = writeBatch(u1);
  b.set(doc(u1, "rooms", "7777"), {
    hostUid: "u1",
    status: "waiting",
    memberUids: ["u1"],
    maxPlayers: 3,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  b.set(
    doc(u1, "rooms", "7777", "members", "u1"),
    makeMemberPayload("u1", "7777", "Dima", 5, true)
  );
  await assertFails(b.commit());
});
