const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";

const SUPER_ADMIN_UID = "super_wilfredo_001";
const SUPER_ADMIN_EMAIL = "wilfredorb@gmail.com";

const ADMIN_UID = "admin_carlos_002";
const ADMIN_EMAIL = "carlos.admin@gmail.com";

const MEMBER_A_UID = "member_ana_003";
const MEMBER_A_EMAIL = "ana.colab@gmail.com";

const OUTSIDER_UID = "outsider_999";
const OUTSIDER_EMAIL = "intruso@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

async function seedTeam() {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const past = new Date(Date.now() - 20000);

    await db.collection("users").doc(SUPER_ADMIN_UID).set({
      name: "Wilfredo RB",
      email: SUPER_ADMIN_EMAIL,
      role: "super_admin",
      active: true,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("authorized_emails").doc(ADMIN_EMAIL).set({
      email: ADMIN_EMAIL,
      name: "Carlos Admin",
      role: "leader",
      active: true,
      invitedByUid: SUPER_ADMIN_UID,
      invitedByName: "Wilfredo RB",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(ADMIN_UID).set({
      name: "Carlos Admin",
      email: ADMIN_EMAIL,
      role: "leader",
      active: true,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("authorized_emails").doc(MEMBER_A_EMAIL).set({
      email: MEMBER_A_EMAIL,
      name: "Ana Colaboradora",
      role: "member",
      active: true,
      invitedByUid: SUPER_ADMIN_UID,
      invitedByName: "Wilfredo RB",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(MEMBER_A_UID).set({
      name: "Ana Colaboradora",
      email: MEMBER_A_EMAIL,
      role: "member",
      active: true,
      createdAt: past,
      updatedAt: past,
    });
  });
}

test("Super Administrador wilfredorb@gmail.com se registra e invita a Administrador y Colaborador", async () => {
  const superDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    superDb.collection("users").doc(SUPER_ADMIN_UID).set({
      name: "Wilfredo RB",
      email: SUPER_ADMIN_EMAIL,
      role: "super_admin",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Super Admin crea cuentas Gmail autorizadas en el equipo
  await assertSucceeds(
    superDb.collection("authorized_emails").doc(ADMIN_EMAIL).set({
      email: ADMIN_EMAIL,
      name: "Carlos Admin",
      role: "leader",
      active: true,
      invitedByUid: SUPER_ADMIN_UID,
      invitedByName: "Wilfredo RB",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    superDb.collection("authorized_emails").doc(MEMBER_A_EMAIL).set({
      email: MEMBER_A_EMAIL,
      name: "Ana Colaboradora",
      role: "member",
      active: true,
      invitedByUid: SUPER_ADMIN_UID,
      invitedByName: "Wilfredo RB",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Cuenta Gmail NO invitada (ej. ahuachago@gmail.com) no puede entrar, crear perfil ni agregar o leer decisiones", async () => {
  await seedTeam();
  const outsiderEmail = "ahuachago@gmail.com";
  const outsiderUid = "uid_ahuachago_001";
  const outsiderDb = testEnv
    .authenticatedContext(outsiderUid, {
      email: outsiderEmail,
      email_verified: true,
    })
    .firestore();
  const now = new Date(Date.now() - 1000);

  // ensureUserProfile consulta su propio doc en authorized_emails -> no existe -> AccessStatus.Unauthorized
  const ownInviteSnap = await assertSucceeds(
    outsiderDb.collection("authorized_emails").doc(outsiderEmail).get()
  );
  assert.equal(ownInviteSnap.exists, false);

  // No puede listar ni consultar otros correos autorizados (ni al Super Admin)
  await assertFails(outsiderDb.collection("authorized_emails").get());
  await assertFails(outsiderDb.collection("authorized_emails").doc(MEMBER_A_EMAIL).get());
  await assertFails(outsiderDb.collection("authorized_emails").doc(SUPER_ADMIN_EMAIL).get());

  // No puede crear su perfil /users/{uid} ni auto-invitarse
  await assertFails(
    outsiderDb.collection("users").doc(outsiderUid).set({
      name: "Usuario No Autorizado",
      email: outsiderEmail,
      role: "member",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    outsiderDb.collection("authorized_emails").doc(outsiderEmail).set({
      email: outsiderEmail,
      name: "Usuario No Autorizado",
      role: "member",
      active: true,
      invitedByUid: outsiderUid,
      invitedByName: "Auto",
      createdAt: now,
      updatedAt: now,
    })
  );

  // No puede consultar ni registrar decisiones
  await assertFails(
    outsiderDb.collection("decisions").where("registeredByUid", "==", outsiderUid).get()
  );
  await assertFails(
    outsiderDb.collection("decisions").where("assignedToUid", "==", outsiderUid).get()
  );
  await assertFails(
    outsiderDb.collection("decisions").doc("dec_evil").set({
      fullName: "Intruso",
      phone: "5512345678",
      decisionType: "ACCEPTANCE",
      eventOrService: "Culto",
      registeredByUid: outsiderUid,
      registeredByName: "Intruso",
      followUpStatus: "NEW",
      followUpNotes: [],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Email Spoofing Test: sin email_verified=true no puede suplantar a wilfredorb@gmail.com", async () => {
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: SUPER_ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(
    spoofDb.collection("users").doc("spoof_uid").set({
      name: "Spoof",
      email: SUPER_ADMIN_EMAIL,
      role: "super_admin",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Colaborador invitado no puede auto-promoverse a Administrador ni borrar registros", async () => {
  await seedTeam();
  const memberDb = testEnv
    .authenticatedContext(MEMBER_A_UID, {
      email: MEMBER_A_EMAIL,
      email_verified: true,
    })
    .firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(
    memberDb.collection("users").doc(MEMBER_A_UID).update({
      role: "leader",
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("authorized_emails").doc("nuevo@gmail.com").set({
      email: "nuevo@gmail.com",
      name: "Nuevo",
      role: "member",
      active: true,
      invitedByUid: MEMBER_A_UID,
      invitedByName: "Ana",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Colaborador autorizado SÍ puede registrar decisión (con fecha, hora y dirección) y consultar sus listas
  await assertSucceeds(
    memberDb.collection("decisions").doc("dec_001").set({
      fullName: "Mateo Morales",
      phone: "5512345678",
      address: "Col. Centro #12",
      decisionType: "ACCEPTANCE",
      eventOrService: "Culto Domingo AM",
      registeredByUid: MEMBER_A_UID,
      registeredByName: "Ana Colaboradora",
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("decisions").doc("dec_001").update({
      registeredAtMillis: Date.now() + 10000,
      updatedAt: now,
    })
  );
  // Puede editar datos de la ficha que registró (incluyendo dirección), pero NO reasignar ni eliminar el documento
  await assertSucceeds(
    memberDb.collection("decisions").doc("dec_001").update({
      phone: "5599887766",
      address: "Av. Reforma #45",
      prayerRequest: "Orar por trabajo",
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("decisions").doc("dec_001").update({
      assignedToUid: ADMIN_UID,
      assignedToName: "Carlos Admin",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    memberDb.collection("decisions").where("assignedToUid", "==", MEMBER_A_UID).get()
  );
  await assertFails(memberDb.collection("decisions").doc("dec_001").delete());
});

test("Administrador gestiona decisiones, revoca acceso de colaborador y protege al Super Admin", async () => {
  await seedTeam();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const memberDb = testEnv
    .authenticatedContext(MEMBER_A_UID, {
      email: MEMBER_A_EMAIL,
      email_verified: true,
    })
    .firestore();

  // Admin NO puede ver, listar ni modificar al Super Admin en users ni authorized_emails
  await assertFails(adminDb.collection("users").doc(SUPER_ADMIN_UID).get());
  await assertFails(adminDb.collection("users").get());
  await assertFails(adminDb.collection("authorized_emails").get());
  await assertFails(adminDb.collection("authorized_emails").doc(SUPER_ADMIN_EMAIL).get());
  await assertFails(
    adminDb.collection("users").doc(SUPER_ADMIN_UID).update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin SÍ puede listar únicamente roles leader y member
  await assertSucceeds(
    adminDb.collection("users").where("role", "in", ["leader", "member"]).get()
  );
  await assertSucceeds(
    adminDb.collection("authorized_emails").where("role", "in", ["leader", "member"]).get()
  );

  // Administrador NO puede cambiar su propio rol, pero SÍ puede cambiar el rol de sus colaboradores
  await assertFails(
    adminDb.collection("authorized_emails").doc(ADMIN_EMAIL).update({
      role: "member",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    adminDb.collection("users").doc(ADMIN_UID).update({
      role: "member",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("authorized_emails").doc(MEMBER_A_EMAIL).update({
      role: "leader",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(MEMBER_A_UID).update({
      role: "leader",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin desactiva al colaborador -> pierde acceso inmediato
  await assertSucceeds(
    adminDb.collection("authorized_emails").doc(MEMBER_A_EMAIL).update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    memberDb.collection("decisions").where("registeredByUid", "==", MEMBER_A_UID).get()
  );

  // Colaborador puede eliminar su propia cuenta/perfil (Google Play Data Deletion), pero nunca la de otro usuario
  await assertSucceeds(memberDb.collection("users").doc(MEMBER_A_UID).delete());
  await assertSucceeds(memberDb.collection("authorized_emails").doc(MEMBER_A_EMAIL).delete());
  await assertFails(memberDb.collection("users").doc(ADMIN_UID).delete());
  await assertFails(memberDb.collection("users").doc(SUPER_ADMIN_UID).delete());
});

test("Administradores pueden guardar foto, teléfono y WhatsApp en equipo y rechazan tamaños inválidos", async () => {
  await seedTeam();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const superDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const now = new Date(Date.now() - 1000);
  const samplePhoto = "dGVzdF9waG90b19iYXNlNjQ=";

  // Admin crea otro administrador con teléfono, WhatsApp y foto
  const secondAdminEmail = "maria.admin@gmail.com";
  await assertSucceeds(
    adminDb.collection("authorized_emails").doc(secondAdminEmail).set({
      email: secondAdminEmail,
      name: "María Admin",
      role: "leader",
      active: true,
      phone: "+52 55 1122 3344",
      whatsapp: "525511223344",
      photoBase64: samplePhoto,
      invitedByUid: ADMIN_UID,
      invitedByName: "Carlos Admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin actualiza su propio teléfono, WhatsApp y foto en authorized_emails y users
  await assertSucceeds(
    adminDb.collection("authorized_emails").doc(ADMIN_EMAIL).update({
      name: "Carlos Admin",
      phone: "+52 55 8899 0011",
      whatsapp: "525588990011",
      photoBase64: samplePhoto,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).update({
      name: "Carlos Admin",
      phone: "+52 55 8899 0011",
      whatsapp: "525588990011",
      photoBase64: samplePhoto,
      updatedAt: now,
    })
  );

  // Super Admin actualiza su propio contacto y foto en /users/{superAdminUid}
  await assertSucceeds(
    superDb.collection("users").doc(SUPER_ADMIN_UID).update({
      name: "Wilfredo RB",
      phone: "+52 55 7777 8888",
      whatsapp: "525577778888",
      photoBase64: samplePhoto,
      updatedAt: now,
    })
  );

  // Admin NO puede modificar al Super Admin ni usar teléfonos inválidos o fotos > 100KB
  await assertFails(
    adminDb.collection("users").doc(SUPER_ADMIN_UID).update({
      phone: "5512345678",
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("authorized_emails").doc(ADMIN_EMAIL).update({
      phone: "123",
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("authorized_emails").doc(ADMIN_EMAIL).update({
      photoBase64: "A".repeat(100001),
      updatedAt: now,
    })
  );
});
