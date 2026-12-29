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

  // Admin SÍ puede listar únicamente roles leader, semilla_leader y member
  await assertSucceeds(
    adminDb.collection("users").where("role", "in", ["leader", "semilla_leader", "member"]).get()
  );
  await assertSucceeds(
    adminDb.collection("authorized_emails").where("role", "in", ["leader", "semilla_leader", "member"]).get()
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

test("Semillas: admin gestiona mapa/coordenadas, líder y colaboradores ven ranking y suman conversiones/reconciliaciones", async () => {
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
  const outsiderDb = testEnv
    .authenticatedContext(OUTSIDER_UID, {
      email: OUTSIDER_EMAIL,
      email_verified: true,
    })
    .firestore();
  const now = new Date(Date.now() - 1000);

  // Admin crea una semilla en Atiquizaya asignando a Ana como líder de semilla
  await assertSucceeds(
    adminDb.collection("semillas").doc("sem_atiq_01").set({
      name: "Semilla Betel",
      zone: "Atiquizaya",
      address: "Barrio El Calvario #12",
      meetingSchedule: "Miércoles 6:30 PM",
      latitude: 13.9769,
      longitude: -89.7525,
      leaderUid: MEMBER_A_UID,
      leaderName: "Ana Colaboradora",
      active: true,
      acceptancesCount: 0,
      reconciliationsCount: 0,
      totalDecisionsCount: 0,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Coordenadas inválidas rechazadas
  await assertFails(
    adminDb.collection("semillas").doc("sem_bad").set({
      name: "Semilla Inválida",
      zone: "Turín",
      latitude: 120.0,
      longitude: -89.7825,
      active: true,
      acceptancesCount: 0,
      reconciliationsCount: 0,
      totalDecisionsCount: 0,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Intruso no puede leer semillas ni estadisticas
  await assertFails(outsiderDb.collection("semillas").get());

  // Colaborador autorizado SÍ puede listar todas las semillas para ver crecimiento
  await assertSucceeds(memberDb.collection("semillas").get());

  // Líder de semilla (Ana) puede actualizar ubicación/horario de su semilla, pero NO borrarla ni crear otra
  await assertSucceeds(
    memberDb.collection("semillas").doc("sem_atiq_01").update({
      latitude: 13.9772,
      longitude: -89.7528,
      meetingSchedule: "Jueves 6:30 PM",
      updatedAt: now,
    })
  );
  await assertFails(memberDb.collection("semillas").doc("sem_atiq_01").delete());
  await assertFails(
    memberDb.collection("semillas").doc("sem_no").set({
      name: "No permitida",
      zone: "Turín",
      latitude: 13.9619,
      longitude: -89.7825,
      active: true,
      acceptancesCount: 0,
      reconciliationsCount: 0,
      totalDecisionsCount: 0,
      createdByUid: MEMBER_A_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Sin permiso del Administrador, un Colaborador NO puede registrar en Semilla / Hogar aunque aparezca asignado
  await assertFails(
    memberDb.collection("decisions").doc("dec_sem_01").set({
      fullName: "Juan Pérez",
      phone: "77112233",
      decisionType: "ACCEPTANCE",
      eventOrService: "Semilla / Hogar",
      registeredByUid: MEMBER_A_UID,
      registeredByName: "Ana Colaboradora",
      assignedToUid: MEMBER_A_UID,
      assignedToName: "Ana Colaboradora",
      semillaId: "sem_atiq_01",
      semillaName: "Semilla Betel",
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin otorga permiso canRegisterInSemilla a Ana -> ahora sí puede registrar en Semilla / Hogar e incrementar +1
  await assertSucceeds(
    adminDb.collection("authorized_emails").doc(MEMBER_A_EMAIL).update({
      canRegisterInSemilla: true,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(MEMBER_A_UID).update({
      canRegisterInSemilla: true,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    memberDb.collection("decisions").doc("dec_sem_01").set({
      fullName: "Juan Pérez",
      phone: "77112233",
      decisionType: "ACCEPTANCE",
      eventOrService: "Semilla / Hogar",
      registeredByUid: MEMBER_A_UID,
      registeredByName: "Ana Colaboradora",
      assignedToUid: MEMBER_A_UID,
      assignedToName: "Ana Colaboradora",
      semillaId: "sem_atiq_01",
      semillaName: "Semilla Betel",
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    memberDb.collection("semillas").doc("sem_atiq_01").update({
      acceptancesCount: 1,
      reconciliationsCount: 0,
      totalDecisionsCount: 1,
      lastDecisionAtMillis: Date.now(),
      updatedAt: now,
    })
  );

  // Salto ilegal de contador (+5) es rechazado para no-admin
  await assertFails(
    memberDb.collection("semillas").doc("sem_atiq_01").update({
      acceptancesCount: 6,
      reconciliationsCount: 0,
      totalDecisionsCount: 6,
      updatedAt: now,
    })
  );
});

test("Líder de Semilla gestiona solo sus propios registros y su semilla; no modifica otras semillas", async () => {
  await seedTeam();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const leaderUid = "semilla_leader_004";
  const leaderEmail = "lider.semilla@gmail.com";
  const leaderDb = testEnv
    .authenticatedContext(leaderUid, {
      email: leaderEmail,
      email_verified: true,
    })
    .firestore();
  const now = new Date(Date.now() - 1000);

  // Admin invita al Líder de Semilla y éste crea su perfil
  await assertSucceeds(
    adminDb.collection("authorized_emails").doc(leaderEmail).set({
      email: leaderEmail,
      name: "Pedro Semilla",
      role: "semilla_leader",
      active: true,
      invitedByUid: ADMIN_UID,
      invitedByName: "Carlos Admin",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    leaderDb.collection("users").doc(leaderUid).set({
      name: "Pedro Semilla",
      email: leaderEmail,
      role: "semilla_leader",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin crea dos semillas: una de Pedro y otra de Ana
  await assertSucceeds(
    adminDb.collection("semillas").doc("sem_own").set({
      name: "Semilla Eben-Ezer",
      zone: "Atiquizaya",
      latitude: 13.9765,
      longitude: -89.7521,
      leaderUid: leaderUid,
      leaderName: "Pedro Semilla",
      active: true,
      acceptancesCount: 0,
      reconciliationsCount: 0,
      totalDecisionsCount: 0,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("semillas").doc("sem_other").set({
      name: "Semilla Shalom",
      zone: "Turín",
      latitude: 13.9619,
      longitude: -89.7825,
      leaderUid: MEMBER_A_UID,
      leaderName: "Ana Colaboradora",
      active: true,
      acceptancesCount: 0,
      reconciliationsCount: 0,
      totalDecisionsCount: 0,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Líder NO puede vincular registros nuevos ni modificar contadores/datos de otra semilla
  await assertFails(
    leaderDb.collection("decisions").doc("dec_wrong_sem").set({
      fullName: "No Permitido",
      phone: "77001122",
      decisionType: "ACCEPTANCE",
      eventOrService: "Semilla / Hogar",
      registeredByUid: leaderUid,
      registeredByName: "Pedro Semilla",
      semillaId: "sem_other",
      semillaName: "Semilla Shalom",
      semillaLatitude: 13.9619,
      semillaLongitude: -89.7825,
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    leaderDb.collection("semillas").doc("sem_other").update({
      acceptancesCount: 1,
      totalDecisionsCount: 1,
      updatedAt: now,
    })
  );
  await assertFails(
    leaderDb.collection("semillas").doc("sem_other").update({
      meetingSchedule: "Viernes 7:00 PM",
      updatedAt: now,
    })
  );

  // Líder NO puede renombrar ni reasignar su propia semilla (solo Admin / Super Admin)
  await assertFails(
    leaderDb.collection("semillas").doc("sem_own").update({
      name: "Otro Nombre",
      updatedAt: now,
    })
  );
  await assertFails(
    leaderDb.collection("semillas").doc("sem_own").update({
      zone: "Ahuachapán",
      updatedAt: now,
    })
  );

  // Admin crea una decisión en la semilla de Pedro (registrada por Admin, no por Pedro)
  await assertSucceeds(
    adminDb.collection("decisions").doc("dec_by_admin").set({
      fullName: "Rosa Admin",
      phone: "77119988",
      decisionType: "ACCEPTANCE",
      eventOrService: "Culto Domingo",
      registeredByUid: ADMIN_UID,
      registeredByName: "Carlos Admin",
      assignedToUid: leaderUid,
      assignedToName: "Pedro Semilla",
      semillaId: "sem_own",
      semillaName: "Semilla Eben-Ezer",
      semillaLatitude: 13.9765,
      semillaLongitude: -89.7521,
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Pedro NO puede editar ni eliminar registros creados por otra persona (incluso asignados a él)
  await assertFails(
    leaderDb.collection("decisions").doc("dec_by_admin").update({
      phone: "77999999",
      updatedAt: now,
    })
  );
  await assertFails(leaderDb.collection("decisions").doc("dec_by_admin").delete());

  // Pedro SÍ puede crear, editar y eliminar un registro que él mismo agregó en su propia semilla
  await assertSucceeds(
    leaderDb.collection("decisions").doc("dec_by_leader").set({
      fullName: "Luis Propio",
      phone: "77223344",
      decisionType: "ACCEPTANCE",
      eventOrService: "Semilla / Hogar",
      registeredByUid: leaderUid,
      registeredByName: "Pedro Semilla",
      semillaId: "sem_own",
      semillaName: "Semilla Eben-Ezer",
      semillaLatitude: 13.9765,
      semillaLongitude: -89.7521,
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    leaderDb.collection("semillas").doc("sem_own").update({
      acceptancesCount: 1,
      reconciliationsCount: 0,
      totalDecisionsCount: 1,
      lastDecisionAtMillis: Date.now(),
      updatedAt: now,
    })
  );
  await assertSucceeds(
    leaderDb.collection("decisions").doc("dec_by_leader").update({
      phone: "77223355",
      updatedAt: now,
    })
  );
  await assertSucceeds(leaderDb.collection("decisions").doc("dec_by_leader").delete());
});

test("Histórico inmutable: al renombrar o mover una semilla los registros conservan nombre y coordenadas originales", async () => {
  await seedTeam();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    adminDb.collection("semillas").doc("sem_hist").set({
      name: "Semilla Antigua",
      zone: "Atiquizaya",
      latitude: 13.9765,
      longitude: -89.7521,
      active: true,
      acceptancesCount: 1,
      reconciliationsCount: 0,
      totalDecisionsCount: 1,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("decisions").doc("dec_hist_01").set({
      fullName: "Elena Historia",
      phone: "77445566",
      decisionType: "ACCEPTANCE",
      eventOrService: "Semilla / Hogar",
      registeredByUid: ADMIN_UID,
      registeredByName: "Carlos Admin",
      semillaId: "sem_hist",
      semillaName: "Semilla Antigua",
      semillaLatitude: 13.9765,
      semillaLongitude: -89.7521,
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin renombra la semilla y mueve sus coordenadas
  await assertSucceeds(
    adminDb.collection("semillas").doc("sem_hist").update({
      name: "Semilla Renovada",
      latitude: 13.9822,
      longitude: -89.7411,
      updatedAt: now,
    })
  );

  // Editar la ficha conservando el nombre/coordenadas originales SÍ se permite
  await assertSucceeds(
    adminDb.collection("decisions").doc("dec_hist_01").update({
      phone: "77445577",
      semillaName: "Semilla Antigua",
      semillaLatitude: 13.9765,
      semillaLongitude: -89.7521,
      updatedAt: now,
    })
  );

  // Sobrescribir el nombre histórico sin cambiar de semilla se RECHAZA
  await assertFails(
    adminDb.collection("decisions").doc("dec_hist_01").update({
      semillaName: "Semilla Renovada",
      updatedAt: now,
    })
  );

  // Sobrescribir las coordenadas históricas sin cambiar de semilla se RECHAZA
  await assertFails(
    adminDb.collection("decisions").doc("dec_hist_01").update({
      semillaLatitude: 13.9822,
      semillaLongitude: -89.7411,
      updatedAt: now,
    })
  );
});

test("Configuración global de logo: solo el Super Administrador puede elegir entre Logo de Semilla o Iglesia", async () => {
  await seedTeam();
  const superDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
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
  const outsiderDb = testEnv
    .authenticatedContext(OUTSIDER_UID, {
      email: OUTSIDER_EMAIL,
      email_verified: true,
    })
    .firestore();
  const now = new Date(Date.now() - 1000);

  // Super Admin puede escoger el logo de la iglesia
  await assertSucceeds(
    superDb.collection("app_settings").doc("map_style").set({
      semillaLogo: "church",
      updatedByUid: SUPER_ADMIN_UID,
      updatedAt: now,
    })
  );

  // Valor no permitido es rechazado
  await assertFails(
    superDb.collection("app_settings").doc("map_style").set({
      semillaLogo: "otro_logo",
      updatedByUid: SUPER_ADMIN_UID,
      updatedAt: now,
    })
  );

  // Equipo autorizado SÍ puede leer la configuración; intrusos NO
  await assertSucceeds(adminDb.collection("app_settings").doc("map_style").get());
  await assertSucceeds(memberDb.collection("app_settings").doc("map_style").get());
  await assertFails(outsiderDb.collection("app_settings").doc("map_style").get());

  // Administrador normal y colaborador NO pueden modificar el logo global
  await assertFails(
    adminDb.collection("app_settings").doc("map_style").set({
      semillaLogo: "semilla",
      updatedByUid: ADMIN_UID,
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("app_settings").doc("map_style").update({
      semillaLogo: "semilla",
      updatedByUid: MEMBER_A_UID,
      updatedAt: now,
    })
  );
  await assertFails(superDb.collection("app_settings").doc("map_style").delete());
});

test("Colaborador y Líder de Semilla pueden ver y editar su propio perfil sin escalar rol ni modificar otros usuarios", async () => {
  await seedTeam();
  const SEMILLA_LEADER_UID = "semilla_leader_004";
  const SEMILLA_LEADER_EMAIL = "lider.semilla@gmail.com";
  const INACTIVE_UID = "inactive_member_005";
  const INACTIVE_EMAIL = "inactivo@gmail.com";
  const past = new Date(Date.now() - 20000);
  const now = new Date(Date.now() - 1000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("authorized_emails").doc(SEMILLA_LEADER_EMAIL).set({
      email: SEMILLA_LEADER_EMAIL,
      name: "Marta Semilla",
      role: "semilla_leader",
      active: true,
      invitedByUid: SUPER_ADMIN_UID,
      invitedByName: "Wilfredo RB",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(SEMILLA_LEADER_UID).set({
      name: "Marta Semilla",
      email: SEMILLA_LEADER_EMAIL,
      role: "semilla_leader",
      active: true,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("authorized_emails").doc(INACTIVE_EMAIL).set({
      email: INACTIVE_EMAIL,
      name: "Usuario Inactivo",
      role: "member",
      active: false,
      invitedByUid: SUPER_ADMIN_UID,
      invitedByName: "Wilfredo RB",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(INACTIVE_UID).set({
      name: "Usuario Inactivo",
      email: INACTIVE_EMAIL,
      role: "member",
      active: false,
      createdAt: past,
      updatedAt: past,
    });
  });

  const memberDb = testEnv
    .authenticatedContext(MEMBER_A_UID, {
      email: MEMBER_A_EMAIL,
      email_verified: true,
    })
    .firestore();
  const leaderDb = testEnv
    .authenticatedContext(SEMILLA_LEADER_UID, {
      email: SEMILLA_LEADER_EMAIL,
      email_verified: true,
    })
    .firestore();
  const inactiveDb = testEnv
    .authenticatedContext(INACTIVE_UID, {
      email: INACTIVE_EMAIL,
      email_verified: true,
    })
    .firestore();

  // Colaborador lee y actualiza su propio perfil + contacto en batch
  await assertSucceeds(memberDb.collection("users").doc(MEMBER_A_UID).get());
  const memberBatch = memberDb.batch();
  memberBatch.update(memberDb.collection("authorized_emails").doc(MEMBER_A_EMAIL), {
    name: "Ana María Colab",
    phone: "+503 7000-1111",
    whatsapp: "+503 7000-1111",
    photoBase64: "abc123base64",
    updatedAt: now,
  });
  memberBatch.update(memberDb.collection("users").doc(MEMBER_A_UID), {
    name: "Ana María Colab",
    phone: "+503 7000-1111",
    whatsapp: "+503 7000-1111",
    photoBase64: "abc123base64",
    updatedAt: now,
  });
  await assertSucceeds(memberBatch.commit());

  // Líder de Semilla lee y actualiza su propio perfil + contacto en batch
  await assertSucceeds(leaderDb.collection("users").doc(SEMILLA_LEADER_UID).get());
  const leaderBatch = leaderDb.batch();
  leaderBatch.update(leaderDb.collection("authorized_emails").doc(SEMILLA_LEADER_EMAIL), {
    name: "Marta de López",
    phone: "+503 7222-3333",
    whatsapp: "+503 7222-4444",
    photoBase64: "xyz987base64",
    updatedAt: now,
  });
  leaderBatch.update(leaderDb.collection("users").doc(SEMILLA_LEADER_UID), {
    name: "Marta de López",
    phone: "+503 7222-3333",
    whatsapp: "+503 7222-4444",
    photoBase64: "xyz987base64",
    updatedAt: now,
  });
  await assertSucceeds(leaderBatch.commit());

  // Prohibido cambiar su propio rol o estado active en authorized_emails
  await assertFails(
    memberDb.collection("authorized_emails").doc(MEMBER_A_EMAIL).update({
      role: "leader",
      updatedAt: now,
    })
  );
  await assertFails(
    leaderDb.collection("authorized_emails").doc(SEMILLA_LEADER_EMAIL).update({
      role: "leader",
      updatedAt: now,
    })
  );
  await assertFails(
    leaderDb.collection("authorized_emails").doc(SEMILLA_LEADER_EMAIL).update({
      active: false,
      updatedAt: now,
    })
  );

  // Prohibido modificar el perfil de otro integrante
  await assertFails(
    leaderDb.collection("authorized_emails").doc(MEMBER_A_EMAIL).update({
      name: "Intrusión",
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("users").doc(SEMILLA_LEADER_UID).update({
      name: "Intrusión",
      updatedAt: now,
    })
  );

  // Cuenta desactivada NO puede auto-editarse ni reactivarse
  await assertFails(
    inactiveDb.collection("authorized_emails").doc(INACTIVE_EMAIL).update({
      name: "Reactivar",
      updatedAt: now,
    })
  );
  await assertFails(
    inactiveDb.collection("authorized_emails").doc(INACTIVE_EMAIL).update({
      active: true,
      updatedAt: now,
    })
  );
});

test("Restricciones Semilla / Hogar: líder solo en su semilla u otros cultos; colaborador requiere permiso de Admin", async () => {
  await seedTeam();
  const leaderUid = "semilla_leader_perm_001";
  const leaderEmail = "lider.perm@gmail.com";
  const otherLeaderUid = "semilla_leader_perm_002";
  const otherLeaderEmail = "lider.otro@gmail.com";
  const past = new Date(Date.now() - 20000);
  const now = new Date(Date.now() - 1000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("authorized_emails").doc(leaderEmail).set({
      email: leaderEmail,
      name: "Pedro Líder",
      role: "semilla_leader",
      active: true,
      invitedByUid: SUPER_ADMIN_UID,
      invitedByName: "Wilfredo RB",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(leaderUid).set({
      name: "Pedro Líder",
      email: leaderEmail,
      role: "semilla_leader",
      active: true,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("authorized_emails").doc(otherLeaderEmail).set({
      email: otherLeaderEmail,
      name: "Sofía Líder",
      role: "semilla_leader",
      active: true,
      invitedByUid: SUPER_ADMIN_UID,
      invitedByName: "Wilfredo RB",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(otherLeaderUid).set({
      name: "Sofía Líder",
      email: otherLeaderEmail,
      role: "semilla_leader",
      active: true,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("semillas").doc("sem_pedro").set({
      name: "Semilla Pedro",
      zone: "Atiquizaya",
      latitude: 13.9765,
      longitude: -89.7521,
      leaderUid: leaderUid,
      leaderName: "Pedro Líder",
      active: true,
      acceptancesCount: 0,
      reconciliationsCount: 0,
      totalDecisionsCount: 0,
      createdByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("semillas").doc("sem_sofia").set({
      name: "Semilla Sofía",
      zone: "Turín",
      latitude: 13.9619,
      longitude: -89.7825,
      leaderUid: otherLeaderUid,
      leaderName: "Sofía Líder",
      active: true,
      acceptancesCount: 0,
      reconciliationsCount: 0,
      totalDecisionsCount: 0,
      createdByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    });
  });

  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const leaderDb = testEnv
    .authenticatedContext(leaderUid, { email: leaderEmail, email_verified: true })
    .firestore();
  const memberDb = testEnv
    .authenticatedContext(MEMBER_A_UID, { email: MEMBER_A_EMAIL, email_verified: true })
    .firestore();

  // 1) Líder de Semilla SÍ puede registrar en otro culto (sin semilla)
  await assertSucceeds(
    leaderDb.collection("decisions").doc("dec_l_culto").set({
      fullName: "Carlos Culto",
      phone: "70011223",
      decisionType: "ACCEPTANCE",
      eventOrService: "Culto Domingo",
      registeredByUid: leaderUid,
      registeredByName: "Pedro Líder",
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2) Líder de Semilla SÍ puede registrar en Semilla / Hogar con SU propia semilla
  await assertSucceeds(
    leaderDb.collection("decisions").doc("dec_l_own").set({
      fullName: "Lucía Propia",
      phone: "70011224",
      decisionType: "ACCEPTANCE",
      eventOrService: "Semilla / Hogar",
      registeredByUid: leaderUid,
      registeredByName: "Pedro Líder",
      semillaId: "sem_pedro",
      semillaName: "Semilla Pedro",
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3) Líder de Semilla NO puede registrar en otra semilla ni en Semilla / Hogar sin semilla
  await assertFails(
    leaderDb.collection("decisions").doc("dec_l_other").set({
      fullName: "Intruso Otra",
      phone: "70011225",
      decisionType: "ACCEPTANCE",
      eventOrService: "Semilla / Hogar",
      registeredByUid: leaderUid,
      registeredByName: "Pedro Líder",
      semillaId: "sem_sofia",
      semillaName: "Semilla Sofía",
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    leaderDb.collection("decisions").doc("dec_l_other_culto").set({
      fullName: "Intruso Culto Con Semilla",
      phone: "70011226",
      decisionType: "ACCEPTANCE",
      eventOrService: "Culto Domingo",
      registeredByUid: leaderUid,
      registeredByName: "Pedro Líder",
      semillaId: "sem_sofia",
      semillaName: "Semilla Sofía",
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    leaderDb.collection("decisions").doc("dec_l_nosem").set({
      fullName: "Sin Semilla",
      phone: "70011227",
      decisionType: "ACCEPTANCE",
      eventOrService: "Semilla / Hogar",
      registeredByUid: leaderUid,
      registeredByName: "Pedro Líder",
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
  // Líder tampoco puede cambiar su registro de culto a Semilla / Hogar sin semilla
  await assertFails(
    leaderDb.collection("decisions").doc("dec_l_culto").update({
      eventOrService: "Semilla / Hogar",
      updatedAt: now,
    })
  );

  // 4) Colaborador estándar SÍ puede registrar en otro culto (sin semilla)
  await assertSucceeds(
    memberDb.collection("decisions").doc("dec_m_culto").set({
      fullName: "Marta Culto",
      phone: "71112233",
      decisionType: "ACCEPTANCE",
      eventOrService: "Culto Domingo",
      registeredByUid: MEMBER_A_UID,
      registeredByName: "Ana Colaboradora",
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // 5) Colaborador estándar NO puede registrar en Semilla / Hogar, vincular semilla ni tocar contadores
  await assertFails(
    memberDb.collection("decisions").doc("dec_m_sem").set({
      fullName: "No Permitido Semilla",
      phone: "71112234",
      decisionType: "ACCEPTANCE",
      eventOrService: "Semilla / Hogar",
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
    memberDb.collection("decisions").doc("dec_m_sem_id").set({
      fullName: "No Permitido Con ID",
      phone: "71112235",
      decisionType: "ACCEPTANCE",
      eventOrService: "Culto Domingo",
      registeredByUid: MEMBER_A_UID,
      registeredByName: "Ana Colaboradora",
      semillaId: "sem_pedro",
      semillaName: "Semilla Pedro",
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("decisions").doc("dec_m_culto").update({
      eventOrService: "Semilla / Hogar",
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("semillas").doc("sem_pedro").update({
      acceptancesCount: 1,
      reconciliationsCount: 0,
      totalDecisionsCount: 1,
      updatedAt: now,
    })
  );

  // 6) Colaborador NO puede auto-otorgarse canRegisterInSemilla
  await assertFails(
    memberDb.collection("users").doc(MEMBER_A_UID).update({
      canRegisterInSemilla: true,
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("authorized_emails").doc(MEMBER_A_EMAIL).update({
      canRegisterInSemilla: true,
      updatedAt: now,
    })
  );

  // 7) Administrador otorga permiso en batch (authorized_emails + users) -> Colaborador ahora SÍ puede
  const grantBatch = adminDb.batch();
  grantBatch.update(adminDb.collection("authorized_emails").doc(MEMBER_A_EMAIL), {
    canRegisterInSemilla: true,
    updatedAt: now,
  });
  grantBatch.update(adminDb.collection("users").doc(MEMBER_A_UID), {
    canRegisterInSemilla: true,
    updatedAt: now,
  });
  await assertSucceeds(grantBatch.commit());

  await assertSucceeds(
    memberDb.collection("decisions").doc("dec_m_sem_ok").set({
      fullName: "Permitido Por Admin",
      phone: "71112236",
      decisionType: "RECONCILIATION",
      eventOrService: "Semilla / Hogar",
      registeredByUid: MEMBER_A_UID,
      registeredByName: "Ana Colaboradora",
      semillaId: "sem_sofia",
      semillaName: "Semilla Sofía",
      followUpStatus: "NEW",
      followUpNotes: [],
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    memberDb.collection("semillas").doc("sem_sofia").update({
      acceptancesCount: 0,
      reconciliationsCount: 1,
      totalDecisionsCount: 1,
      lastDecisionAtMillis: Date.now(),
      updatedAt: now,
    })
  );
});

test("Chat de Anuncios: exclusivo para Administradores y Líderes de Semilla; solo Administradores pueden borrar y cada usuario actualiza su lectura", async () => {
  await seedTeam();
  const leaderUid = "semilla_leader_chat_001";
  const leaderEmail = "lider.chat@gmail.com";
  const past = new Date(Date.now() - 20000);
  const now = new Date(Date.now() - 1000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("authorized_emails").doc(leaderEmail).set({
      email: leaderEmail,
      name: "Marcos Semilla",
      role: "semilla_leader",
      active: true,
      invitedByUid: SUPER_ADMIN_UID,
      invitedByName: "Wilfredo RB",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(leaderUid).set({
      name: "Marcos Semilla",
      email: leaderEmail,
      role: "semilla_leader",
      active: true,
      createdAt: past,
      updatedAt: past,
    });
  });

  const superDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, { email: SUPER_ADMIN_EMAIL, email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const leaderDb = testEnv
    .authenticatedContext(leaderUid, { email: leaderEmail, email_verified: true })
    .firestore();
  const memberDb = testEnv
    .authenticatedContext(MEMBER_A_UID, { email: MEMBER_A_EMAIL, email_verified: true })
    .firestore();
  const outsiderDb = testEnv
    .authenticatedContext(OUTSIDER_UID, { email: OUTSIDER_EMAIL, email_verified: true })
    .firestore();

  // Super Admin, Admin y Líder de Semilla SÍ pueden publicar anuncios/mensajes
  await assertSucceeds(
    superDb.collection("announcements").doc("msg_super").set({
      text: "Reunión general este sábado a las 5:00 PM.",
      important: true,
      senderUid: SUPER_ADMIN_UID,
      senderName: "Wilfredo RB",
      senderRole: "super_admin",
      createdAtMillis: Date.now() - 5000,
      createdAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("announcements").doc("msg_admin").set({
      text: "Favor traer reportes de semillas.",
      important: false,
      senderUid: ADMIN_UID,
      senderName: "Carlos Admin",
      senderRole: "leader",
      createdAtMillis: Date.now() - 3000,
      createdAt: now,
    })
  );
  await assertSucceeds(
    leaderDb.collection("announcements").doc("msg_leader").set({
      text: "Confirmado, allí estaremos.",
      important: false,
      senderUid: leaderUid,
      senderName: "Marcos Semilla",
      senderRole: "semilla_leader",
      createdAtMillis: Date.now() - 1000,
      createdAt: now,
    })
  );

  // Líder de Semilla SÍ puede leer el chat; NO puede falsificar rol ni editar ni borrar mensajes
  await assertSucceeds(leaderDb.collection("announcements").get());
  await assertFails(
    leaderDb.collection("announcements").doc("msg_spoof").set({
      text: "Soy admin",
      important: true,
      senderUid: leaderUid,
      senderName: "Marcos Semilla",
      senderRole: "leader",
      createdAtMillis: Date.now(),
      createdAt: now,
    })
  );
  await assertFails(
    leaderDb.collection("announcements").doc("msg_leader").update({
      text: "Editado",
    })
  );
  await assertFails(leaderDb.collection("announcements").doc("msg_leader").delete());
  await assertFails(leaderDb.collection("announcements").doc("msg_admin").delete());

  // Colaborador (member) e intruso NO pueden leer ni escribir ni borrar en el chat
  await assertFails(memberDb.collection("announcements").get());
  await assertFails(
    memberDb.collection("announcements").doc("msg_member").set({
      text: "No permitido",
      important: false,
      senderUid: MEMBER_A_UID,
      senderName: "Ana Colaboradora",
      senderRole: "semilla_leader",
      createdAtMillis: Date.now(),
      createdAt: now,
    })
  );
  await assertFails(outsiderDb.collection("announcements").get());

  // Mensaje vacío o demasiado largo es rechazado
  await assertFails(
    adminDb.collection("announcements").doc("msg_empty").set({
      text: "",
      important: false,
      senderUid: ADMIN_UID,
      senderName: "Carlos Admin",
      senderRole: "leader",
      createdAtMillis: Date.now(),
      createdAt: now,
    })
  );

  // Cada usuario actualiza su propia marca lastChatReadAtMillis, nunca la de otro
  await assertSucceeds(
    leaderDb.collection("users").doc(leaderUid).update({
      lastChatReadAtMillis: Date.now(),
      updatedAt: now,
    })
  );
  await assertSucceeds(
    superDb.collection("users").doc(SUPER_ADMIN_UID).update({
      lastChatReadAtMillis: Date.now(),
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("users").doc(leaderUid).update({
      lastChatReadAtMillis: Date.now(),
      updatedAt: now,
    })
  );

  // Administrador SÍ puede borrar cualquier mensaje para no cargar demasiado el chat
  await assertSucceeds(adminDb.collection("announcements").doc("msg_leader").delete());
  await assertSucceeds(adminDb.collection("announcements").doc("msg_super").delete());
});

test("Mapa de Sillas Auditorio: todos leen; solo Administradores o autorizados (Líder/Colaborador) editan; nadie elimina", async () => {
  await seedTeam();
  const leaderUid = "semilla_leader_aud_001";
  const leaderEmail = "lider.auditorio@gmail.com";
  const past = new Date(Date.now() - 20000);
  const now = new Date(Date.now() - 1000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("authorized_emails").doc(leaderEmail).set({
      email: leaderEmail,
      name: "Daniel Semilla",
      role: "semilla_leader",
      active: true,
      invitedByUid: SUPER_ADMIN_UID,
      invitedByName: "Wilfredo RB",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(leaderUid).set({
      name: "Daniel Semilla",
      email: leaderEmail,
      role: "semilla_leader",
      active: true,
      createdAt: past,
      updatedAt: past,
    });
  });

  const superDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, { email: SUPER_ADMIN_EMAIL, email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const leaderDb = testEnv
    .authenticatedContext(leaderUid, { email: leaderEmail, email_verified: true })
    .firestore();
  const memberDb = testEnv
    .authenticatedContext(MEMBER_A_UID, { email: MEMBER_A_EMAIL, email_verified: true })
    .firestore();
  const outsiderDb = testEnv
    .authenticatedContext(OUTSIDER_UID, { email: OUTSIDER_EMAIL, email_verified: true })
    .firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();

  // Admin y Super Admin pueden escribir el mapa principal
  await assertSucceeds(
    adminDb.collection("auditorium_maps").doc("main").set({
      seatsJson: JSON.stringify({ A1_1: "OCCUPIED" }),
      updatedByUid: ADMIN_UID,
      updatedByName: "Carlos Admin",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    superDb.collection("auditorium_maps").doc("main").set({
      seatsJson: JSON.stringify({ A1_1: "VISIT" }),
      updatedByUid: SUPER_ADMIN_UID,
      updatedByName: "Wilfredo RB",
      updatedAt: now,
    })
  );

  // Todos los roles autorizados pueden leer; intrusos y no autenticados no; list denegado
  await assertSucceeds(superDb.collection("auditorium_maps").doc("main").get());
  await assertSucceeds(adminDb.collection("auditorium_maps").doc("main").get());
  await assertSucceeds(leaderDb.collection("auditorium_maps").doc("main").get());
  await assertSucceeds(memberDb.collection("auditorium_maps").doc("main").get());
  await assertFails(outsiderDb.collection("auditorium_maps").doc("main").get());
  await assertFails(anonDb.collection("auditorium_maps").doc("main").get());
  await assertFails(adminDb.collection("auditorium_maps").get());

  // Por defecto, Líder de Semilla y Colaborador NO pueden modificar ni eliminar el mapa
  await assertFails(
    leaderDb.collection("auditorium_maps").doc("main").set({
      seatsJson: JSON.stringify({ B1_1: "FRIENDS" }),
      updatedByUid: leaderUid,
      updatedByName: "Daniel Semilla",
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("auditorium_maps").doc("main").set({
      seatsJson: JSON.stringify({ B1_2: "OCCUPIED" }),
      updatedByUid: MEMBER_A_UID,
      updatedByName: "Ana Colaboradora",
      updatedAt: now,
    })
  );

  // Tampoco pueden auto-otorgarse canEditAuditorium en /users ni /authorized_emails
  await assertFails(
    leaderDb.collection("users").doc(leaderUid).update({
      canEditAuditorium: true,
      updatedAt: now,
    })
  );
  await assertFails(
    leaderDb.collection("authorized_emails").doc(leaderEmail).update({
      canEditAuditorium: true,
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("users").doc(MEMBER_A_UID).update({
      canEditAuditorium: true,
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("authorized_emails").doc(MEMBER_A_EMAIL).update({
      canEditAuditorium: true,
      updatedAt: now,
    })
  );

  // Admin otorga permiso en batch a Líder de Semilla y Colaborador -> ambos pueden editar
  const grantLeader = adminDb.batch();
  grantLeader.update(adminDb.collection("authorized_emails").doc(leaderEmail), {
    canEditAuditorium: true,
    updatedAt: now,
  });
  grantLeader.update(adminDb.collection("users").doc(leaderUid), {
    canEditAuditorium: true,
    updatedAt: now,
  });
  await assertSucceeds(grantLeader.commit());

  const grantMember = adminDb.batch();
  grantMember.update(adminDb.collection("authorized_emails").doc(MEMBER_A_EMAIL), {
    canEditAuditorium: true,
    updatedAt: now,
  });
  grantMember.update(adminDb.collection("users").doc(MEMBER_A_UID), {
    canEditAuditorium: true,
    updatedAt: now,
  });
  await assertSucceeds(grantMember.commit());

  await assertSucceeds(
    leaderDb.collection("auditorium_maps").doc("main").set({
      seatsJson: JSON.stringify({ A2_1: "FRIENDS" }),
      updatedByUid: leaderUid,
      updatedByName: "Daniel Semilla",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    memberDb.collection("auditorium_maps").doc("main").set({
      seatsJson: JSON.stringify({ B3_5: "VISIT" }),
      updatedByUid: MEMBER_A_UID,
      updatedByName: "Ana Colaboradora",
      updatedAt: now,
    })
  );

  // Admin revoca permiso -> vuelven a perder edición inmediatamente
  const revokeMember = adminDb.batch();
  revokeMember.update(adminDb.collection("authorized_emails").doc(MEMBER_A_EMAIL), {
    canEditAuditorium: false,
    updatedAt: now,
  });
  revokeMember.update(adminDb.collection("users").doc(MEMBER_A_UID), {
    canEditAuditorium: false,
    updatedAt: now,
  });
  await assertSucceeds(revokeMember.commit());

  await assertFails(
    memberDb.collection("auditorium_maps").doc("main").set({
      seatsJson: JSON.stringify({ B3_5: "OCCUPIED" }),
      updatedByUid: MEMBER_A_UID,
      updatedByName: "Ana Colaboradora",
      updatedAt: now,
    })
  );

  // Nadie puede eliminar el documento del mapa (ni Super Admin)
  await assertFails(superDb.collection("auditorium_maps").doc("main").delete());
});

test("door_server role and canAccessDoorMode permission rules", async () => {
  await seedTeam();
  const now = new Date(Date.now() - 1000);
  const doorEmail = "puerta@gmail.com";
  const doorUid = "door_server_001";

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_A_UID, { email: MEMBER_A_EMAIL, email_verified: true }).firestore();
  const doorDb = testEnv.authenticatedContext(doorUid, { email: doorEmail, email_verified: true }).firestore();

  // Admin crea invitación door_server sin permiso de editar sillas del auditorio
  await assertSucceeds(
    adminDb.collection("authorized_emails").doc(doorEmail).set({
      email: doorEmail,
      name: "Servidor Puerta",
      role: "door_server",
      active: true,
      canEditAuditorium: false,
      invitedByUid: ADMIN_UID,
      invitedByName: "Carlos Admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Servidor en puerta crea su perfil coincidiendo con su invitación
  await assertSucceeds(
    doorDb.collection("users").doc(doorUid).set({
      name: "Servidor Puerta",
      email: doorEmail,
      role: "door_server",
      active: true,
      canRegisterInSemilla: false,
      canEditAuditorium: false,
      canAccessDoorMode: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Servidor en puerta SIEMPRE puede registrar amigos/visitas en auditorium_maps/door_queue y leer main
  await assertSucceeds(
    doorDb.collection("auditorium_maps").doc("door_queue").set({
      queueJson: JSON.stringify([{ id: "g1", name: "Pedro Visita", status: "VISIT", createdAtMillis: 1000 }]),
      updatedByUid: doorUid,
      updatedByName: "Servidor Puerta",
      updatedAt: now,
    })
  );
  await assertSucceeds(doorDb.collection("auditorium_maps").doc("door_queue").get());
  await assertSucceeds(doorDb.collection("auditorium_maps").doc("main").get());

  // Servidor en puerta NO puede modificar auditorium_maps/main sin canEditAuditorium
  await assertFails(
    doorDb.collection("auditorium_maps").doc("main").set({
      seatsJson: JSON.stringify({ A1_1: "FRIENDS" }),
      updatedByUid: doorUid,
      updatedByName: "Servidor Puerta",
      updatedAt: now,
    })
  );

  // Servidor en puerta NO puede auto-otorgarse canEditAuditorium
  await assertFails(
    doorDb.collection("users").doc(doorUid).update({
      canEditAuditorium: true,
      updatedAt: now,
    })
  );

  // Servidor en puerta NO puede acceder al chat de anuncios ni crear decisiones
  await assertFails(doorDb.collection("announcements").get());
  await assertFails(
    doorDb.collection("decisions").doc("dec_door_blocked").set({
      fullName: "Intento Bloqueado",
      phone: "5551234567",
      decisionType: "ACCEPTANCE",
      eventOrService: "Culto",
      registeredByUid: doorUid,
      registeredByName: "Servidor Puerta",
      followUpStatus: "NEW",
      followUpNotes: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin otorga canEditAuditorium en batch -> Servidor en puerta ahora SÍ puede modificar auditorium_maps/main
  const grantDoorAuditorium = adminDb.batch();
  grantDoorAuditorium.update(adminDb.collection("authorized_emails").doc(doorEmail), {
    canEditAuditorium: true,
    updatedAt: now,
  });
  grantDoorAuditorium.update(adminDb.collection("users").doc(doorUid), {
    canEditAuditorium: true,
    updatedAt: now,
  });
  await assertSucceeds(grantDoorAuditorium.commit());

  await assertSucceeds(
    doorDb.collection("auditorium_maps").doc("main").set({
      seatsJson: JSON.stringify({ A1_1: "FRIENDS" }),
      updatedByUid: doorUid,
      updatedByName: "Servidor Puerta",
      updatedAt: now,
    })
  );

  // Colaborador NO puede auto-otorgarse canAccessDoorMode
  await assertFails(
    memberDb.collection("users").doc(MEMBER_A_UID).update({
      canAccessDoorMode: true,
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("authorized_emails").doc(MEMBER_A_EMAIL).update({
      canAccessDoorMode: true,
      updatedAt: now,
    })
  );

  // Admin otorga solo canAccessDoorMode en batch -> Colaborador puede registrar en door_queue, pero NO modificar main
  const grantDoor = adminDb.batch();
  grantDoor.update(adminDb.collection("authorized_emails").doc(MEMBER_A_EMAIL), {
    canAccessDoorMode: true,
    updatedAt: now,
  });
  grantDoor.update(adminDb.collection("users").doc(MEMBER_A_UID), {
    canAccessDoorMode: true,
    updatedAt: now,
  });
  await assertSucceeds(grantDoor.commit());

  await assertSucceeds(
    memberDb.collection("auditorium_maps").doc("door_queue").set({
      queueJson: JSON.stringify([{ id: "g2", name: "Marta Amiga", status: "FRIENDS", createdAtMillis: 2000 }]),
      updatedByUid: MEMBER_A_UID,
      updatedByName: "Ana Colaboradora",
      updatedAt: now,
    })
  );

  await assertFails(
    memberDb.collection("auditorium_maps").doc("main").set({
      seatsJson: JSON.stringify({ B1_2: "VISIT" }),
      updatedByUid: MEMBER_A_UID,
      updatedByName: "Ana Colaboradora",
      updatedAt: now,
    })
  );
});


