const assert = require('assert');
const {
  processLoginDriverWithIdentifier,
  processCreateDriverAccount,
  processUpdateDriverStaffProfile,
  normalizeDriverPhone,
} = require('./index');

// Minimal in-memory Firestore mock supporting where/limit/get/doc/set/update
function createMockDb(initialUsers = {}) {
  const users = new Map(Object.entries(initialUsers));
  return {
    _users: users,
    collection(name) {
      if (name !== 'users') {
        return {
          doc() {
            return { get: async () => ({ exists: false }), set: async () => {} };
          },
        };
      }
      const makeQuery = (filters = [], limitN = Infinity) => ({
        where(field, op, val) {
          assert.strictEqual(op, '==');
          return makeQuery([...filters, { field, val }], limitN);
        },
        limit(n) {
          return makeQuery(filters, n);
        },
        async get() {
          const matched = [];
          for (const [id, data] of users.entries()) {
            if (filters.every((f) => data[f.field] === f.val)) {
              matched.push({ id, data: () => ({ ...data }) });
              if (matched.length >= limitN) break;
            }
          }
          return {
            empty: matched.length === 0,
            size: matched.length,
            docs: matched,
          };
        },
      });
      return {
        where: (field, op, val) => makeQuery([{ field, val }]),
        doc(id) {
          return {
            async get() {
              if (!users.has(id)) return { exists: false };
              return { exists: true, id, data: () => ({ ...users.get(id) }) };
            },
            async set(payload) {
              users.set(id, { ...payload });
            },
            async update(patch) {
              users.set(id, { ...(users.get(id) || {}), ...patch });
            },
          };
        },
      };
    },
  };
}

async function runTests() {
  console.log('Running M1 Driver Login & Phone Uniqueness Unit Tests...');

  assert.strictEqual(normalizeDriverPhone('+91 98765-43210'), '9876543210');
  assert.strictEqual(normalizeDriverPhone('09876543210'), '9876543210');
  assert.strictEqual(normalizeDriverPhone('driver1', false), null);
  assert.strictEqual(normalizeDriverPhone('driver_9876543210', false), null);

  const db = createMockDb({
    uid_admin: { role: 'ADMIN', active: true, customId: 'admin01' },
    uid_drv1: {
      uid: 'uid_drv1',
      role: 'DRIVER',
      active: true,
      customId: 'driver1',
      permanentDriverId: 'DRIVER1',
      phoneNumber: '9876543210',
      email: 'driver1@collegebus.internal',
    },
    uid_drv_inactive: {
      uid: 'uid_drv_inactive',
      role: 'DRIVER',
      active: false,
      customId: 'driver2',
      permanentDriverId: 'DRIVER2',
      phoneNumber: '9876543211',
      email: 'driver2@collegebus.internal',
    },
    uid_dup_a: { uid: 'uid_dup_a', role: 'DRIVER', active: true, phoneNumber: '9999988888', customId: 'dupa', email: 'dupa@collegebus.internal' },
    uid_dup_b: { uid: 'uid_dup_b', role: 'DRIVER', active: true, phoneNumber: '9999988888', customId: 'dupb', email: 'dupb@collegebus.internal' },
  });

  const authMock = {
    async getUser(uid) {
      const u = db._users.get(uid);
      if (!u) throw new Error('not found');
      return { uid, email: u.email, disabled: !u.active };
    },
    async createCustomToken(uid, claims) {
      return `custom-token:${uid}:${claims.role}`;
    },
    async createUser({ email }) {
      return { uid: `new_${email.split('@')[0]}` };
    },
  };

  const deps = {
    db,
    auth: authMock,
    checkRateLimit: async () => ({ allowed: true }),
    verifyPassword: async (email, password) =>
      email === 'driver1@collegebus.internal' && password === 'Secret123',
  };

  // 1. Login with mobile number (+91 format)
  const phoneRes = await processLoginDriverWithIdentifier(
    { identifier: '+91 98765 43210', password: 'Secret123' },
    {},
    deps
  );
  assert.strictEqual(phoneRes.customToken, 'custom-token:uid_drv1:DRIVER');
  assert.strictEqual(phoneRes.email, undefined, 'Must never expose internal email');
  assert.strictEqual(phoneRes.uid, undefined, 'Must never expose UID');

  // 2. Login with customId
  const idRes = await processLoginDriverWithIdentifier(
    { identifier: 'driver1', password: 'Secret123' },
    {},
    deps
  );
  assert.strictEqual(idRes.customToken, 'custom-token:uid_drv1:DRIVER');

  // 3. Login with permanentDriverId
  const permIdRes = await processLoginDriverWithIdentifier(
    { identifier: 'DRIVER1', password: 'Secret123' },
    {},
    deps
  );
  assert.strictEqual(permIdRes.customToken, 'custom-token:uid_drv1:DRIVER');

  // 4. Wrong password rejected uniformly
  await assert.rejects(
    () => processLoginDriverWithIdentifier({ identifier: '9876543210', password: 'wrong' }, {}, deps),
    (err) => err.code === 'unauthenticated'
  );

  // 5. Inactive driver rejected uniformly
  await assert.rejects(
    () => processLoginDriverWithIdentifier({ identifier: '9876543211', password: 'Secret123' }, {}, deps),
    (err) => err.code === 'unauthenticated'
  );

  // 6. Ambiguous legacy duplicate phone rejected uniformly
  await assert.rejects(
    () => processLoginDriverWithIdentifier({ identifier: '9999988888', password: 'Secret123' }, {}, deps),
    (err) => err.code === 'unauthenticated'
  );

  const rtdbMock = { ref: () => ({ set: async () => {}, update: async () => {} }) };

  // 7. Phone uniqueness enforced on driver creation
  await assert.rejects(
    () =>
      processCreateDriverAccount(
        { name: 'New Driver', customId: 'driver_new', phoneNumber: '9876543210', password: 'Password1' },
        { auth: { uid: 'uid_admin' } },
        { db, auth: authMock, rtdb: rtdbMock }
      ),
    (err) => err.code === 'already-exists'
  );

  // 8. Phone uniqueness enforced on driver profile update
  await assert.rejects(
    () =>
      processUpdateDriverStaffProfile(
        { driverUid: 'uid_drv_inactive', customId: 'driver2', name: 'Driver Two', phoneNumber: '9876543210' },
        { auth: { uid: 'uid_admin' } },
        { db, auth: authMock, rtdb: rtdbMock }
      ),
    (err) => err.code === 'already-exists'
  );

  console.log('ALL 8 M1 DRIVER LOGIN & PHONE UNIQUENESS TESTS PASSED!');
}

runTests().catch((err) => {
  console.error(err);
  process.exit(1);
});
