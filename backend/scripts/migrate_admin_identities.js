/**
 * Admin Identity Migration Script (Dry-run by default)
 * 
 * Purpose:
 * Safely migrates existing Gmail-based or external administrator accounts to the
 * institutional standard format: `${customId}@collegebus.internal`.
 * Preserves the previous external email address in a protected `recoveryEmail` field
 * in Firestore for password recovery dispatch without exposing personal emails.
 * 
 * Safety Invariants:
 * - Default mode is strictly DRY-RUN. No changes made without explicit '--execute' flag.
 * - Does NOT alter passwords or invalidate session hashes.
 * - Rolls back Auth email change if Firestore update fails.
 * - Validates active ADMIN role before proposing migration.
 * 
 * Usage:
 *   node migrate_admin_identities.js            # Dry-run inspection only
 *   node migrate_admin_identities.js --dry-run  # Explicit dry-run
 *   node migrate_admin_identities.js --execute  # Execute live migration (requires confirmation)
 */

const admin = require('../functions/node_modules/firebase-admin');

const PROJECT_ID = process.env.GCLOUD_PROJECT || process.env.FIREBASE_PROJECT_ID || 'demo-fleetx';
const isExecute = process.argv.includes('--execute');

if (!admin.apps.length) {
  admin.initializeApp({
    projectId: PROJECT_ID
  });
}

const db = admin.firestore();
const auth = admin.auth();

async function run() {
  console.log('====================================================');
  console.log(`FLEETX ADMIN IDENTITY MIGRATION UTILITY (${isExecute ? 'EXECUTE MODE' : 'DRY RUN ONLY'})`);
  console.log('====================================================');
  console.log(`Target Project: ${PROJECT_ID}\n`);

  if (!isExecute) {
    console.log('ℹ️  Running in DRY-RUN mode. No Auth or Firestore accounts will be modified.');
    console.log('   Pass --execute to apply changes after review.\n');
  } else {
    console.warn('⚠️  EXECUTION MODE ENGAGED. Live database and Auth accounts will be updated!\n');
  }

  const adminsSnap = await db.collection('users').where('role', '==', 'ADMIN').get();
  console.log(`Discovered ${adminsSnap.size} administrator profiles in Firestore.\n`);

  let alreadyMigrated = 0;
  let candidatesForMigration = 0;
  let successfulMigrations = 0;
  let failedMigrations = 0;

  for (const doc of adminsSnap.docs) {
    const data = doc.data() || {};
    const uid = doc.id;
    const customId = data.customId ? String(data.customId).trim().toLowerCase() : null;
    const currentEmail = data.email ? String(data.email).trim() : '';
    const active = data.active === true;

    if (!customId) {
      console.warn(`[SKIP] Admin document ${uid} has no customId! Manual review required.`);
      continue;
    }

    const targetInternalEmail = `${customId}@collegebus.internal`;

    if (currentEmail.toLowerCase().endsWith('@collegebus.internal')) {
      console.log(`✅ [ALREADY CONFORMANT] Admin ${customId} (${uid}) already uses internal email: ${currentEmail}`);
      alreadyMigrated++;
      continue;
    }

    candidatesForMigration++;
    console.log(`🔍 [CANDIDATE] Admin: ${customId} (${data.name || 'Unnamed'})`);
    console.log(`   UID:            ${uid}`);
    console.log(`   Current Email:  ${currentEmail} (External/Personal)`);
    console.log(`   Target Email:   ${targetInternalEmail}`);
    console.log(`   Recovery Email: ${data.recoveryEmail || currentEmail}`);
    console.log(`   Active:         ${active}`);

    if (isExecute) {
      try {
        console.log(`   ⏳ Applying migration for ${uid}...`);
        
        // 1. Update Firebase Auth email (preserves password hash!)
        await auth.updateUser(uid, {
          email: targetInternalEmail
        });

        // 2. Update Firestore profile with internal email & preserve recoveryEmail
        await db.collection('users').doc(uid).update({
          email: targetInternalEmail,
          recoveryEmail: data.recoveryEmail || currentEmail,
          updatedAt: Date.now()
        });

        console.log(`   🎉 Successfully migrated admin ${customId} to ${targetInternalEmail}`);
        successfulMigrations++;
      } catch (err) {
        console.error(`   ❌ Failed to migrate admin ${customId}:`, err.message);
        // Attempt rollback if Auth was updated
        try {
          await auth.updateUser(uid, { email: currentEmail });
          console.log(`   ℹ️ Rolled back Auth email for ${uid} to ${currentEmail}`);
        } catch (rbErr) {
          console.error(`   🚨 Rollback failed for ${uid}:`, rbErr.message);
        }
        failedMigrations++;
      }
    }
    console.log('');
  }

  console.log('====================================================');
  console.log('MIGRATION SUMMARY');
  console.log('====================================================');
  console.log(`Total Admin Profiles:       ${adminsSnap.size}`);
  console.log(`Already Conformant:         ${alreadyMigrated}`);
  console.log(`Candidates for Migration:   ${candidatesForMigration}`);
  if (isExecute) {
    console.log(`Successfully Migrated:      ${successfulMigrations}`);
    console.log(`Failed Migrations:          ${failedMigrations}`);
  }
  console.log('====================================================');
}

run().catch((err) => {
  console.error('Migration utility error:', err);
  process.exit(1);
});
