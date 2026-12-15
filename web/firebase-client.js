import { initializeApp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  signOut,
  onAuthStateChanged
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js";
import {
  getFirestore,
  doc,
  collection,
  getDoc,
  getDocs,
  setDoc,
  addDoc,
  updateDoc,
  deleteDoc,
  deleteField,
  writeBatch,
  onSnapshot,
  serverTimestamp,
  arrayUnion
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-firestore.js";

// Public Firebase client config matching app/google-services.json & firebase_applet_config.xml
const firebaseConfig = {
  apiKey: "AIzaSyBauNY3T6YVOMLyYJt-FXIp0TT8tykT8g0",
  authDomain: "gen-lang-client-0835277685.firebaseapp.com",
  projectId: "gen-lang-client-0835277685",
  storageBucket: "gen-lang-client-0835277685.firebasestorage.app",
  messagingSenderId: "776414281407",
  appId: "1:776414281407:android:cd1ee194ae40278271100a"
};

export const FIRESTORE_DATABASE_ID = "ai-studio-android-labtrack-9f611d28-d81a-48ef-8b62-c28a713c8e3d";

const app = initializeApp(firebaseConfig);
export const auth = getAuth(app);
export const db = getFirestore(app, FIRESTORE_DATABASE_ID);

const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: "select_account" });

export async function signInWithGoogle() {
  try {
    return await signInWithPopup(auth, googleProvider);
  } catch (err) {
    if (err?.code === "auth/popup-blocked") {
      return signInWithRedirect(auth, googleProvider);
    }
    throw err;
  }
}

export function resolveRedirectSignIn() {
  return getRedirectResult(auth).catch(() => null);
}

export function signOutUser() {
  return signOut(auth);
}

export function watchAuth(cb) {
  return onAuthStateChanged(auth, cb);
}

function generateInviteCode() {
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  let out = "";
  for (let i = 0; i < 6; i++) out += chars[Math.floor(Math.random() * chars.length)];
  return out;
}

export async function bootstrapUserAndCenter(user) {
  const uid = user.uid;
  const userRef = doc(db, "users", uid);
  const userSnap = await getDoc(userRef);

  if (userSnap.exists()) {
    const activeCenterId = (userSnap.data().activeCenterId || "").trim() || uid;
    const centerSnap = await getDoc(doc(db, "centers", activeCenterId));
    if (centerSnap.exists()) return activeCenterId;
  }

  const joinCode = generateInviteCode();
  const centerRef = doc(db, "centers", uid);
  const inviteRef = doc(db, "center_invites", joinCode);

  const batch = writeBatch(db);
  batch.set(centerRef, {
    ownerId: uid,
    memberUids: [uid],
    joinCode,
    centerName: "LabTrack Diagnostic Center",
    centerAddress: "Main Road, Medical Chowk",
    centerPhone: "+91 98765 43210",
    defaultDeliveryWindow: "Same Day 6:00 PM",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  batch.set(inviteRef, {
    joinCode,
    centerId: uid,
    ownerId: uid,
    createdAt: serverTimestamp()
  });
  const profile = {
    userId: uid,
    activeCenterId: uid,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
  if (user.email) profile.email = user.email.slice(0, 200);
  if (user.displayName) profile.displayName = user.displayName.slice(0, 120);
  batch.set(userRef, profile);
  await batch.commit();

  // Seed Self/Direct doctor & In-House lab if fresh workspace
  const members = [uid];
  await addDoc(collection(db, "centers", uid, "doctors"), {
    centerId: uid,
    memberUids: members,
    name: "Self / Direct",
    clinicName: "Walk-in Patient",
    specialty: "Direct",
    phone: "",
    selfDirect: true,
    commissionType: "PERCENTAGE",
    commissionValue: 0,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  await addDoc(collection(db, "centers", uid, "partner_labs"), {
    centerId: uid,
    memberUids: members,
    name: "In-House Lab",
    contactPerson: "Main Desk",
    phone: "",
    inHouse: true,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  return uid;
}

export async function joinCenterByCode(user, rawCode) {
  const code = rawCode.trim().toUpperCase();
  if (!/^[A-Z0-9]{6}$/.test(code)) throw new Error("Enter a valid 6-character sync code.");

  const inviteSnap = await getDoc(doc(db, "center_invites", code));
  if (!inviteSnap.exists()) throw new Error(`Sync code '${code}' not found.`);

  const targetCenterId = inviteSnap.data().centerId;
  const uid = user.uid;

  await updateDoc(doc(db, "centers", targetCenterId), {
    memberUids: arrayUnion(uid),
    updatedAt: serverTimestamp()
  });
  await updateDoc(doc(db, "users", uid), {
    activeCenterId: targetCenterId,
    updatedAt: serverTimestamp()
  });
  return targetCenterId;
}

export async function switchBackToOwnCenter(user) {
  const uid = user.uid;
  const ownRef = doc(db, "centers", uid);
  const snap = await getDoc(ownRef);
  if (!snap.exists()) {
    const joinCode = generateInviteCode();
    const batch = writeBatch(db);
    batch.set(ownRef, {
      ownerId: uid,
      memberUids: [uid],
      joinCode,
      centerName: "LabTrack Diagnostic Center",
      centerAddress: "Main Road, Medical Chowk",
      centerPhone: "+91 98765 43210",
      defaultDeliveryWindow: "Same Day 6:00 PM",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    batch.set(doc(db, "center_invites", joinCode), {
      joinCode,
      centerId: uid,
      ownerId: uid,
      createdAt: serverTimestamp()
    });
    await batch.commit();
  }
  await updateDoc(doc(db, "users", uid), {
    activeCenterId: uid,
    updatedAt: serverTimestamp()
  });
  return uid;
}

export function subscribeWorkspace(uid, centerId, handlers) {
  const unsubs = [];

  unsubs.push(
    onSnapshot(doc(db, "users", uid), (snap) => {
      const nextId = snap.data()?.activeCenterId;
      if (nextId && nextId !== centerId) handlers.onCenterChanged(nextId);
    }, handlers.onError)
  );

  unsubs.push(
    onSnapshot(doc(db, "centers", centerId), (snap) => {
      if (snap.exists()) {
        const data = { id: snap.id, ...snap.data() };
        handlers.onCenter(data);
        if (Array.isArray(data.memberUids) && data.memberUids.length > 1) {
          syncMembersToSubcollections(centerId, data.memberUids).catch(() => {});
        }
      }
    }, handlers.onError)
  );

  const watchSub = (sub, onData, sortFn) => {
    const colRef = collection(db, "centers", centerId, sub);
    unsubs.push(
      onSnapshot(colRef, (snap) => {
        const list = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        if (sortFn) list.sort(sortFn);
        onData(list);
      }, handlers.onError)
    );
  };

  watchSub("samples", handlers.onSamples, (a, b) => (b.collectedAtMillis || 0) - (a.collectedAtMillis || 0));
  watchSub("tests", handlers.onTests, (a, b) => (a.name || "").localeCompare(b.name || ""));
  watchSub("doctors", handlers.onDoctors, (a, b) => {
    if (!!a.selfDirect !== !!b.selfDirect) return a.selfDirect ? -1 : 1;
    return (a.name || "").localeCompare(b.name || "");
  });
  watchSub("doctor_payments", handlers.onPayments, (a, b) => (b.paidAtMillis || 0) - (a.paidAtMillis || 0));
  watchSub("partner_labs", handlers.onLabs, (a, b) => {
    if (!!a.inHouse !== !!b.inHouse) return a.inHouse ? -1 : 1;
    return (a.name || "").localeCompare(b.name || "");
  });

  return () => unsubs.forEach((u) => { try { u(); } catch (_) {} });
}

async function syncMembersToSubcollections(centerId, memberUids) {
  const subs = ["tests", "doctors", "doctor_payments", "partner_labs", "samples"];
  for (const sub of subs) {
    const snap = await getDocs(collection(db, "centers", centerId, sub));
    let batch = writeBatch(db);
    let count = 0;
    for (const d of snap.docs) {
      const existing = Array.isArray(d.data().memberUids) ? d.data().memberUids : [];
      const needsSync = existing.length !== memberUids.length || !memberUids.every((m) => existing.includes(m));
      if (needsSync) {
        batch.update(d.ref, { memberUids, updatedAt: serverTimestamp() });
        count++;
        if (count >= 400) {
          await batch.commit();
          batch = writeBatch(db);
          count = 0;
        }
      }
    }
    if (count > 0) await batch.commit();
  }
}

function ensureMembers(memberUids, uid) {
  const arr = Array.isArray(memberUids) ? [...memberUids] : [];
  if (!arr.includes(uid)) arr.push(uid);
  return [...new Set(arr)];
}

export async function saveSampleRecord(centerId, memberUids, uid, record) {
  const members = ensureMembers(memberUids, uid);
  const tests = record.selectedTests.map((t) => ({
    testId: String(t.testId || ""),
    name: String(t.name || ""),
    mrpRate: Number(t.mrpRate || 0),
    b2bCost: Number(t.b2bCost || 0)
  }));

  if (!record.id) {
    const payload = {
      centerId,
      memberUids: members,
      sampleId: String(record.sampleId).slice(0, 60),
      collectedAtMillis: Math.round(Number(record.collectedAtMillis || Date.now())),
      patientName: String(record.patientName).slice(0, 120),
      age: Math.max(1, Math.min(150, Math.round(Number(record.age)))),
      gender: record.gender || "Male",
      mobile: String(record.mobile || "").slice(0, 20),
      address: String(record.address || "").slice(0, 200),
      doctorId: String(record.doctorId || "").slice(0, 128),
      doctorName: String(record.doctorName || "Self / Direct").slice(0, 120),
      doctorCommission: Number(record.doctorCommission || 0),
      commissionStatus: record.commissionStatus || "UNPAID",
      partnerLabId: String(record.partnerLabId || "").slice(0, 128),
      partnerLabName: String(record.partnerLabName || "In-House Lab").slice(0, 120),
      sampleTypes: (record.sampleTypes && record.sampleTypes.length ? record.sampleTypes : ["Serum"]).slice(0, 10),
      dispatchStatus: record.dispatchStatus || "Received at Center",
      selectedTests: tests,
      totalPrice: Number(record.totalPrice || 0),
      discount: Number(record.discount || 0),
      netPayable: Number(record.netPayable || 0),
      paidAmount: Number(record.paidAmount || 0),
      balanceDue: Number(record.balanceDue || 0),
      paymentMode: record.paymentMode || "Cash",
      reportStatus: record.reportStatus || "Undelivered",
      notes: String(record.notes || "").slice(0, 500),
      createdByUid: uid,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    };
    const ref = await addDoc(collection(db, "centers", centerId, "samples"), payload);
    return ref.id;
  }

  const updates = {
    sampleId: String(record.sampleId).slice(0, 60),
    collectedAtMillis: Math.round(Number(record.collectedAtMillis || Date.now())),
    patientName: String(record.patientName).slice(0, 120),
    age: Math.max(1, Math.min(150, Math.round(Number(record.age)))),
    gender: record.gender || "Male",
    mobile: String(record.mobile || "").slice(0, 20),
    address: String(record.address || "").slice(0, 200),
    doctorId: String(record.doctorId || "").slice(0, 128),
    doctorName: String(record.doctorName || "Self / Direct").slice(0, 120),
    doctorCommission: Number(record.doctorCommission || 0),
    commissionStatus: record.commissionStatus || "UNPAID",
    partnerLabId: String(record.partnerLabId || "").slice(0, 128),
    partnerLabName: String(record.partnerLabName || "In-House Lab").slice(0, 120),
    sampleTypes: (record.sampleTypes && record.sampleTypes.length ? record.sampleTypes : ["Serum"]).slice(0, 10),
    dispatchStatus: record.dispatchStatus || "Received at Center",
    selectedTests: tests,
    totalPrice: Number(record.totalPrice || 0),
    discount: Number(record.discount || 0),
    netPayable: Number(record.netPayable || 0),
    paidAmount: Number(record.paidAmount || 0),
    balanceDue: Number(record.balanceDue || 0),
    paymentMode: record.paymentMode || "Cash",
    reportStatus: record.reportStatus || "Undelivered",
    notes: String(record.notes || "").slice(0, 500),
    memberUids: members,
    updatedAt: serverTimestamp()
  };
  await updateDoc(doc(db, "centers", centerId, "samples", record.id), updates);
  return record.id;
}

export const deleteSampleRecord = (centerId, id) =>
  deleteDoc(doc(db, "centers", centerId, "samples", id));

export const renameSampleId = (centerId, id, newSampleId) =>
  updateDoc(doc(db, "centers", centerId, "samples", id), {
    sampleId: String(newSampleId).trim().slice(0, 60),
    updatedAt: serverTimestamp()
  });

export const toggleReportDeliveryStatus = (centerId, sample) => {
  const nowDelivered = sample.reportStatus !== "Delivered";
  return updateDoc(doc(db, "centers", centerId, "samples", sample.id), {
    reportStatus: nowDelivered ? "Delivered" : "Undelivered",
    dispatchStatus: nowDelivered ? "Report Received from Lab" : (sample.dispatchStatus || "Received at Center"),
    reportDeliveredAtMillis: nowDelivered ? Date.now() : deleteField(),
    updatedAt: serverTimestamp()
  });
};

export const updateSampleDispatch = (centerId, id, dispatchStatus) =>
  updateDoc(doc(db, "centers", centerId, "samples", id), {
    dispatchStatus,
    updatedAt: serverTimestamp()
  });

export const collectSampleDue = (centerId, sample, paymentMode) =>
  updateDoc(doc(db, "centers", centerId, "samples", sample.id), {
    paidAmount: Number(sample.netPayable || 0),
    balanceDue: 0,
    paymentMode,
    updatedAt: serverTimestamp()
  });

export const toggleCaseCommissionPaid = (centerId, sample) => {
  const nowPaid = sample.commissionStatus !== "PAID";
  return updateDoc(doc(db, "centers", centerId, "samples", sample.id), {
    commissionStatus: nowPaid ? "PAID" : "UNPAID",
    commissionPaidAtMillis: nowPaid ? Date.now() : deleteField(),
    updatedAt: serverTimestamp()
  });
};

export async function settleDoctorCases(centerId, unpaidSamples) {
  if (!unpaidSamples.length) return;
  const batch = writeBatch(db);
  const now = Date.now();
  unpaidSamples.forEach((s) => {
    batch.update(doc(db, "centers", centerId, "samples", s.id), {
      commissionStatus: "PAID",
      commissionPaidAtMillis: now,
      updatedAt: serverTimestamp()
    });
  });
  await batch.commit();
}

export async function saveDoctorItem(centerId, memberUids, uid, doctor) {
  const members = ensureMembers(memberUids, uid);
  if (!doctor.id) {
    const ref = await addDoc(collection(db, "centers", centerId, "doctors"), {
      centerId,
      memberUids: members,
      name: doctor.name.trim().slice(0, 120),
      clinicName: (doctor.clinicName || "Private Practice").trim().slice(0, 150),
      specialty: (doctor.specialty || "Consultant Physician").trim().slice(0, 120),
      phone: (doctor.phone || "").trim().slice(0, 20),
      selfDirect: false,
      commissionType: doctor.commissionType || "PERCENTAGE",
      commissionValue: Number(doctor.commissionValue || 0),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    return ref.id;
  }
  await updateDoc(doc(db, "centers", centerId, "doctors", doctor.id), {
    name: doctor.name.trim().slice(0, 120),
    clinicName: (doctor.clinicName || "Private Practice").trim().slice(0, 150),
    specialty: (doctor.specialty || "Consultant Physician").trim().slice(0, 120),
    phone: (doctor.phone || "").trim().slice(0, 20),
    commissionType: doctor.commissionType || "PERCENTAGE",
    commissionValue: Number(doctor.commissionValue || 0),
    memberUids: members,
    updatedAt: serverTimestamp()
  });
  return doctor.id;
}

export const deleteDoctorItem = (centerId, id) =>
  deleteDoc(doc(db, "centers", centerId, "doctors", id));

export async function recordManualDoctorPayment(centerId, memberUids, uid, doctor, amount, paymentMode, notes) {
  const members = ensureMembers(memberUids, uid);
  await addDoc(collection(db, "centers", centerId, "doctor_payments"), {
    centerId,
    memberUids: members,
    doctorId: String(doctor.id || "").slice(0, 128),
    doctorName: String(doctor.name || "").slice(0, 120),
    amount: Math.round(Number(amount) * 100) / 100,
    paymentMode: ["Cash", "UPI", "Card"].includes(paymentMode) ? paymentMode : "Cash",
    paidAtMillis: Date.now(),
    notes: String(notes || "").trim().slice(0, 300),
    createdByUid: uid,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
}

export const deleteManualDoctorPayment = (centerId, id) =>
  deleteDoc(doc(db, "centers", centerId, "doctor_payments", id));

export async function saveTestItem(centerId, memberUids, uid, test) {
  const members = ensureMembers(memberUids, uid);
  if (!test.id) {
    const ref = await addDoc(collection(db, "centers", centerId, "tests"), {
      centerId,
      memberUids: members,
      name: test.name.trim().slice(0, 120),
      category: (test.category || "General").trim().slice(0, 80),
      mrpRate: Number(test.mrpRate || 0),
      b2bCost: Number(test.b2bCost || 0),
      defaultSampleType: (test.defaultSampleType || "Serum").slice(0, 50),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    return ref.id;
  }
  await updateDoc(doc(db, "centers", centerId, "tests", test.id), {
    name: test.name.trim().slice(0, 120),
    category: (test.category || "General").trim().slice(0, 80),
    mrpRate: Number(test.mrpRate || 0),
    b2bCost: Number(test.b2bCost || 0),
    defaultSampleType: (test.defaultSampleType || "Serum").slice(0, 50),
    memberUids: members,
    updatedAt: serverTimestamp()
  });
  return test.id;
}

export const deleteTestItem = (centerId, id) =>
  deleteDoc(doc(db, "centers", centerId, "tests", id));

export async function saveLabItem(centerId, memberUids, uid, lab) {
  const members = ensureMembers(memberUids, uid);
  if (!lab.id) {
    const ref = await addDoc(collection(db, "centers", centerId, "partner_labs"), {
      centerId,
      memberUids: members,
      name: lab.name.trim().slice(0, 120),
      contactPerson: (lab.contactPerson || "").trim().slice(0, 120),
      phone: (lab.phone || "").trim().slice(0, 20),
      inHouse: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    return ref.id;
  }
  await updateDoc(doc(db, "centers", centerId, "partner_labs", lab.id), {
    name: lab.name.trim().slice(0, 120),
    contactPerson: (lab.contactPerson || "").trim().slice(0, 120),
    phone: (lab.phone || "").trim().slice(0, 20),
    memberUids: members,
    updatedAt: serverTimestamp()
  });
  return lab.id;
}

export const deleteLabItem = (centerId, id) =>
  deleteDoc(doc(db, "centers", centerId, "partner_labs", id));

export const updateCenterProfile = (centerId, centerName, centerAddress, centerPhone) =>
  updateDoc(doc(db, "centers", centerId), {
    centerName: centerName.trim().slice(0, 120),
    centerAddress: centerAddress.trim().slice(0, 250),
    centerPhone: centerPhone.trim().slice(0, 30),
    updatedAt: serverTimestamp()
  });
