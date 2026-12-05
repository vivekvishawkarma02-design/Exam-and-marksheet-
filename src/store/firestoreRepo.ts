import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';
import { db, handleFirestoreError, OperationType } from '../lib/firebase';
import { createEmptyPermissions, createFullOwnerPermissions } from '../domain/access';
import {
  createDefaultClasses,
  createDefaultClassGroups,
  DEFAULT_SESSION,
  DEFAULT_SESSIONS,
  todayIsoDate,
} from '../domain/defaults';
import type {
  AdmissionEnquiry,
  AuthorizedPickup,
  BirthdayWish,
  CashBookDayClosing,
  CashBookEntry,
  CashBookSettings,
  ClassAssignment,
  ClassDiaryEntry,
  CoScholasticEntry,
  ExamInvigilatorDuty,
  ExamRoom,
  ExamSchedule,
  ExamSeating,
  FeeReceipt,
  FeeStructure,
  GatePass,
  InviteCodeDoc,
  JoinRequest,
  MarkComponentKey,
  MarkEditLog,
  MarkEntryDoc,
  ModulePermissionMap,
  OrgMember,
  ParentMeeting,
  PeriodStructure,
  PromotionRecord,
  SalaryMonthLock,
  SalaryMonthlyRecord,
  SalaryRuleConfig,
  SavedRole,
  School,
  SchoolBirthdayConfig,
  SchoolCalendar,
  SchoolCertificate,
  SchoolNotice,
  SchoolSignature,
  SessionTransition,
  StaffSalaryAdvance,
  StaffSalaryProfile,
  StockTransaction,
  Student,
  StudentAttendance,
  StudentFeeOverride,
  StudentRemark,
  SubjectRule,
  Substitution,
  Teacher,
  TeacherAttendanceDoc,
  TeacherLeave,
  TeacherScope,
  TermInfo,
  TimetableCell,
  TransportRoute,
  TransportVehicleDocument,
  UserAccount,
  VisitorEntry,
} from '../domain/types';

export function makeSafeId(prefix = 'id'): string {
  const rand = Math.random().toString(36).slice(2, 8);
  return `${prefix}_${Date.now().toString(36)}_${rand}`.replace(/[^a-zA-Z0-9_-]/g, '_');
}

export async function ensureUserAccount(params: {
  uid: string;
  name: string;
  email: string;
}): Promise<UserAccount> {
  const ref = doc(db, 'users', params.uid);
  const snap = await getDoc(ref);
  if (snap.exists()) {
    const data = snap.data() as UserAccount;
    return data;
  }
  const newUser: UserAccount = {
    uid: params.uid,
    name: (params.name || 'User').slice(0, 120),
    email: (params.email || '').slice(0, 160),
    memberships: [],
    pendingRequests: [],
  };
  await setDoc(ref, {
    ...newUser,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  return newUser;
}

export async function lookupOrgByCode(codeRaw: string): Promise<{
  available: boolean;
  reservation?: { orgId: string; name: string; ownerUid: string };
}> {
  const code = codeRaw.trim().toLowerCase();
  const ref = doc(db, 'orgCodes', code);
  const snap = await getDoc(ref);
  if (!snap.exists()) {
    return { available: true };
  }
  return {
    available: false,
    reservation: snap.data() as { orgId: string; name: string; ownerUid: string },
  };
}

export async function createOrganisationAtomic(params: {
  uid: string;
  userName: string;
  userEmail: string;
  orgName: string;
  orgCode: string;
  contactMobile: string;
  contactEmail: string;
  schoolName: string;
  schoolAddress: string;
  schoolMobile: string;
  schoolEmail: string;
  schoolLogoBase64?: string;
  currentUserAccount: UserAccount;
}): Promise<{ orgId: string; schoolId: string }> {
  const orgId = makeSafeId('org');
  const schoolId = makeSafeId('sch');
  const code = params.orgCode.trim().toLowerCase();
  const batch = writeBatch(db);

  batch.set(doc(db, 'orgCodes', code), {
    orgId,
    name: params.orgName.trim().slice(0, 120),
    ownerUid: params.uid,
    createdAt: serverTimestamp(),
  });

  batch.set(doc(db, 'organisations', orgId), {
    name: params.orgName.trim().slice(0, 120),
    code,
    ownerUid: params.uid,
    contactMobile: params.contactMobile.trim().slice(0, 40),
    contactEmail: params.contactEmail.trim().slice(0, 160),
    settings: {
      currentSession: DEFAULT_SESSION,
      sessionsCsv: DEFAULT_SESSIONS.join(','),
      passPercent: 33,
      showPhotoAndAdmOnAnnual: true,
      showClassRank: true,
      lastBackupEpochMs: 0,
    },
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  batch.set(doc(db, 'organisations', orgId, 'members', params.uid), {
    uid: params.uid,
    name: (params.userName || 'Owner').slice(0, 120),
    email: (params.userEmail || '').slice(0, 160),
    mobile: params.contactMobile.trim().slice(0, 40),
    role: 'OWNER',
    status: 'active',
    allSchools: true,
    schools: [],
    permissions: createFullOwnerPermissions(),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  batch.set(doc(db, 'organisations', orgId, 'schools', schoolId), {
    schoolKey: schoolId,
    name: params.schoolName.trim().slice(0, 120),
    address: params.schoolAddress.trim().slice(0, 300),
    mobile: params.schoolMobile.trim().slice(0, 40),
    email: params.schoolEmail.trim().slice(0, 160),
    logoBase64: (params.schoolLogoBase64 ?? '').slice(0, 220000),
    active: true,
    classGroups: createDefaultClassGroups(),
    classes: createDefaultClasses(),
    printClassTeacherNameOnReports: true,
    checkReportCardsReadyBeforeBatch: false,
    openExamsForTeachers: ['UT1', 'HALF_YEARLY', 'UT2', 'ANNUAL'],
    classTeacherNamesBySection: {},
    autoFillReportAttendance: true,
    classTeacherAttendanceEditDaysBack: 7,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  const nextMemberships = [
    ...params.currentUserAccount.memberships.filter((m) => m.orgId !== orgId),
    {
      orgId,
      orgName: params.orgName.trim().slice(0, 120),
      orgCode: code,
      role: 'OWNER' as const,
      status: 'active' as const,
    },
  ];

  batch.update(doc(db, 'users', params.uid), {
    memberships: nextMemberships,
    updatedAt: serverTimestamp(),
  });

  batch.set(doc(db, 'organisations', orgId, 'auditLog', makeSafeId('aud')), {
    actorUid: params.uid,
    actorName: (params.userName || 'Owner').slice(0, 120),
    action: 'CREATE_ORG',
    targetType: 'organisation',
    targetId: orgId,
    summary: `Created organisation ${params.orgName.trim()} (${code})`,
    schoolId,
    createdAt: serverTimestamp(),
  });

  await batch.commit();
  return { orgId, schoolId };
}

export async function submitJoinRequest(params: {
  orgId: string;
  orgName: string;
  orgCode: string;
  uid: string;
  name: string;
  email: string;
  phone: string;
  requestedRole: 'TEACHER' | 'OFFICE_OPERATOR' | 'OTHER';
  message: string;
  currentUserAccount: UserAccount;
}) {
  const batch = writeBatch(db);
  const reqRef = doc(db, 'organisations', params.orgId, 'joinRequests', params.uid);
  const existing = await getDoc(reqRef);

  if (existing.exists()) {
    batch.update(reqRef, {
      name: params.name.trim().slice(0, 120),
      phone: params.phone.trim().slice(0, 40),
      message: params.message.trim().slice(0, 400),
      requestedRole: params.requestedRole,
      status: 'pending',
      rejectionReason: '',
      reviewedByUid: '',
      updatedAt: serverTimestamp(),
    });
  } else {
    batch.set(reqRef, {
      uid: params.uid,
      name: params.name.trim().slice(0, 120),
      email: params.email.trim().slice(0, 160),
      phone: params.phone.trim().slice(0, 40),
      message: params.message.trim().slice(0, 400),
      requestedRole: params.requestedRole,
      status: 'pending',
      reviewedByUid: '',
      rejectionReason: '',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  }

  const nextPending = [
    ...params.currentUserAccount.pendingRequests.filter((p) => p.orgId !== params.orgId),
    {
      orgId: params.orgId,
      orgName: params.orgName,
      orgCode: params.orgCode,
      status: 'pending' as const,
    },
  ];
  batch.update(doc(db, 'users', params.uid), {
    pendingRequests: nextPending,
    updatedAt: serverTimestamp(),
  });

  await batch.commit();
}

export async function redeemInviteCodeAtomic(params: {
  orgId: string;
  inviteCode: string;
  uid: string;
  name: string;
  email: string;
  mobile: string;
  currentUserAccount: UserAccount;
}) {
  const codeId = params.inviteCode.trim();
  const invRef = doc(db, 'organisations', params.orgId, 'inviteCodes', codeId);
  const invSnap = await getDoc(invRef);
  if (!invSnap.exists()) {
    throw new Error('Invite code not found for this organisation.');
  }
  const inv = invSnap.data() as InviteCodeDoc;
  if (inv.usedByUid) {
    throw new Error('This invite code has already been redeemed.');
  }

  const batch = writeBatch(db);
  batch.update(invRef, {
    usedByUid: params.uid,
    usedAt: serverTimestamp(),
  });

  batch.set(doc(db, 'organisations', params.orgId, 'members', params.uid), {
    uid: params.uid,
    name: (params.name || 'Staff').slice(0, 120),
    email: (params.email || '').slice(0, 160),
    mobile: (params.mobile || '').slice(0, 40),
    role: inv.presetRole,
    status: 'active',
    allSchools: inv.allSchools,
    schools: inv.schools ?? [],
    permissions: inv.permissions ?? createEmptyPermissions(),
    inviteCodeUsed: codeId,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  const nextMemberships = [
    ...params.currentUserAccount.memberships.filter((m) => m.orgId !== params.orgId),
    {
      orgId: params.orgId,
      orgName: inv.orgName,
      orgCode: params.orgId,
      role: inv.presetRole,
      status: 'active' as const,
    },
  ];
  const nextPending = params.currentUserAccount.pendingRequests.filter(
    (p) => p.orgId !== params.orgId
  );

  batch.update(doc(db, 'users', params.uid), {
    memberships: nextMemberships,
    pendingRequests: nextPending,
    updatedAt: serverTimestamp(),
  });

  await batch.commit();
}

export async function approveJoinRequestAtomic(params: {
  orgId: string;
  req: JoinRequest;
  role: 'OFFICE_OPERATOR' | 'TEACHER' | 'OTHER';
  allSchools: boolean;
  schools: string[];
  permissions: ModulePermissionMap;
  actorUid: string;
  actorName: string;
  customRoleName?: string;
}) {
  const batch = writeBatch(db);
  batch.update(doc(db, 'organisations', params.orgId, 'joinRequests', params.req.uid), {
    status: 'approved',
    reviewedByUid: params.actorUid,
    rejectionReason: '',
    updatedAt: serverTimestamp(),
  });
  batch.set(doc(db, 'organisations', params.orgId, 'members', params.req.uid), {
    uid: params.req.uid,
    name: params.req.name.slice(0, 120),
    email: params.req.email.slice(0, 160),
    mobile: (params.req.phone ?? '').slice(0, 40),
    role: params.role,
    status: 'active',
    allSchools: params.allSchools,
    schools: params.schools,
    permissions: params.permissions,
    customRoleName: (params.customRoleName ?? '').slice(0, 60),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  batch.set(doc(db, 'organisations', params.orgId, 'auditLog', makeSafeId('aud')), {
    actorUid: params.actorUid,
    actorName: params.actorName.slice(0, 120),
    action: 'APPROVE_MEMBER',
    targetType: 'member',
    targetId: params.req.uid,
    summary: `Approved ${params.req.name} as ${params.role}`,
    createdAt: serverTimestamp(),
  });
  await batch.commit();
}

export async function rejectJoinRequest(params: {
  orgId: string;
  reqUid: string;
  actorUid: string;
  reason: string;
}) {
  await updateDoc(doc(db, 'organisations', params.orgId, 'joinRequests', params.reqUid), {
    status: 'rejected',
    reviewedByUid: params.actorUid,
    rejectionReason: params.reason.slice(0, 300),
    updatedAt: serverTimestamp(),
  });
}

export async function fetchAccessibleSchools(
  orgId: string,
  member: OrgMember
): Promise<School[]> {
  try {
    if (member.role === 'OWNER' || member.allSchools) {
      const snap = await getDocs(collection(db, 'organisations', orgId, 'schools'));
      return snap.docs.map((d) => ({ ...(d.data() as School), id: d.id }));
    }
    const ids = member.schools ?? [];
    const results: School[] = [];
    for (const sid of ids) {
      const s = await getDoc(doc(db, 'organisations', orgId, 'schools', sid));
      if (s.exists()) {
        results.push({ ...(s.data() as School), id: s.id });
      }
    }
    return results;
  } catch (err) {
    handleFirestoreError(err, OperationType.LIST, `organisations/${orgId}/schools`);
    return [];
  }
}

export async function saveStudentDoc(
  orgId: string,
  schoolId: string,
  student: Omit<Student, 'id' | 'createdAt' | 'updatedAt'> & { id?: string; isNew?: boolean }
): Promise<string> {
  const id = student.id || makeSafeId('stu');
  const ref = doc(db, 'organisations', orgId, 'schools', schoolId, 'students', id);
  const { id: _ignoreId, isNew, ...rest } = student;
  void _ignoreId;
  try {
    if (isNew || !student.id) {
      await setDoc(ref, {
        ...rest,
        schoolId,
        status: rest.status ?? 'ACTIVE',
        sample: Boolean(rest.sample),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    } else {
      await updateDoc(ref, {
        ...rest,
        schoolId,
        updatedAt: serverTimestamp(),
      });
    }
    return id;
  } catch (err) {
    handleFirestoreError(
      err,
      isNew ? OperationType.CREATE : OperationType.UPDATE,
      ref.path
    );
    throw err;
  }
}

export async function deleteStudentDoc(orgId: string, schoolId: string, studentId: string) {
  const ref = doc(db, 'organisations', orgId, 'schools', schoolId, 'students', studentId);
  await deleteDoc(ref);
}

export async function saveMarkEntry(params: {
  orgId: string;
  schoolId: string;
  studentId: string;
  studentName: string;
  className: string;
  subjectName: string;
  componentKey: MarkComponentKey;
  rawValue: string;
  oldValue: string;
  actorUid: string;
  actorName: string;
  existingDocId?: string;
}): Promise<string> {
  const docId =
    params.existingDocId ||
    `mk_${params.studentId}_${params.subjectName}_${params.componentKey}`.replace(
      /[^a-zA-Z0-9_-]/g,
      '_'
    );
  const ref = doc(db, 'organisations', params.orgId, 'schools', params.schoolId, 'marks', docId);
  const nowMs = Date.now();
  const batch = writeBatch(db);

  if (params.existingDocId) {
    batch.update(ref, {
      className: params.className,
      rawValue: params.rawValue,
      updatedByUid: params.actorUid,
      updatedByName: params.actorName.slice(0, 120),
      clientEditedAtMs: nowMs,
      updatedAt: serverTimestamp(),
    });
  } else {
    batch.set(ref, {
      studentId: params.studentId,
      schoolId: params.schoolId,
      className: params.className,
      subjectName: params.subjectName,
      componentKey: params.componentKey,
      rawValue: params.rawValue,
      updatedByUid: params.actorUid,
      updatedByName: params.actorName.slice(0, 120),
      clientEditedAtMs: nowMs,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  }

  batch.set(
    doc(db, 'organisations', params.orgId, 'schools', params.schoolId, 'markEditLogs', makeSafeId('mlog')),
    {
      markDocId: docId,
      studentId: params.studentId,
      studentName: params.studentName.slice(0, 120),
      schoolId: params.schoolId,
      className: params.className,
      subjectName: params.subjectName,
      componentKey: params.componentKey,
      oldValue: params.oldValue,
      newValue: params.rawValue,
      editorUid: params.actorUid,
      editorName: params.actorName.slice(0, 120),
      clientEditedAtMs: nowMs,
      createdAt: serverTimestamp(),
    }
  );

  await batch.commit();
  return docId;
}

export async function saveCoScholasticEntry(params: {
  orgId: string;
  schoolId: string;
  studentId: string;
  termNo: 1 | 2;
  areaCode: string;
  grade: string;
  actorUid: string;
  existsAlready: boolean;
}) {
  const id = `cs_${params.studentId}_t${params.termNo}_${params.areaCode}`.replace(
    /[^a-zA-Z0-9_-]/g,
    '_'
  );
  const ref = doc(db, 'organisations', params.orgId, 'schools', params.schoolId, 'coScholastic', id);
  if (params.existsAlready) {
    await updateDoc(ref, {
      grade: params.grade,
      updatedByUid: params.actorUid,
      updatedAt: serverTimestamp(),
    });
  } else {
    await setDoc(ref, {
      studentId: params.studentId,
      schoolId: params.schoolId,
      termNo: params.termNo,
      areaCode: params.areaCode,
      grade: params.grade,
      updatedByUid: params.actorUid,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  }
}

export async function saveTermInfoEntry(params: {
  orgId: string;
  schoolId: string;
  studentId: string;
  termNo: 1 | 2;
  daysPresent: number;
  workingDays: number;
  remarks: string;
  promotedTo: string;
  reportDate: string;
  attendanceManualOverride: boolean;
  actorUid: string;
  existsAlready: boolean;
}) {
  const id = `ti_${params.studentId}_t${params.termNo}`.replace(/[^a-zA-Z0-9_-]/g, '_');
  const ref = doc(db, 'organisations', params.orgId, 'schools', params.schoolId, 'termInfo', id);
  if (params.existsAlready) {
    await updateDoc(ref, {
      daysPresent: params.daysPresent,
      workingDays: params.workingDays,
      remarks: params.remarks.slice(0, 400),
      promotedTo: params.promotedTo.slice(0, 60),
      reportDate: params.reportDate.slice(0, 40),
      attendanceManualOverride: params.attendanceManualOverride,
      updatedByUid: params.actorUid,
      updatedAt: serverTimestamp(),
    });
  } else {
    await setDoc(ref, {
      studentId: params.studentId,
      schoolId: params.schoolId,
      termNo: params.termNo,
      daysPresent: params.daysPresent,
      workingDays: params.workingDays,
      remarks: params.remarks.slice(0, 400),
      promotedTo: params.promotedTo.slice(0, 60),
      reportDate: params.reportDate.slice(0, 40),
      attendanceManualOverride: params.attendanceManualOverride,
      updatedByUid: params.actorUid,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  }
}

export async function seedSampleSchoolData(params: {
  orgId: string;
  school: School;
  session: string;
  actorUid: string;
  actorName: string;
}) {
  const { orgId, school, session, actorUid, actorName } = params;
  const batch = writeBatch(db);
  const sampleStudents: Array<{
    id: string;
    admNo: string;
    name: string;
    fatherName: string;
    motherName: string;
    className: string;
    section: string;
    rollNo: number;
    dob: string;
    mobile: string;
  }> = [
    { id: 'sample_st_1', admNo: 'S-101', name: 'Aarav Sharma', fatherName: 'Rajesh Sharma', motherName: 'Sunita Sharma', className: '1ST', section: 'A', rollNo: 1, dob: '2019-04-12', mobile: '9876501001' },
    { id: 'sample_st_2', admNo: 'S-102', name: 'Ananya Verma', fatherName: 'Dinesh Verma', motherName: 'Pooja Verma', className: '1ST', section: 'A', rollNo: 2, dob: '2019-08-21', mobile: '9876501002' },
    { id: 'sample_st_3', admNo: 'S-103', name: 'Kabir Patel', fatherName: 'Suresh Patel', motherName: 'Meena Patel', className: '1ST', section: 'A', rollNo: 3, dob: '2019-11-05', mobile: '9876501003' },
    { id: 'sample_st_4', admNo: 'S-104', name: 'Riya Gupta', fatherName: 'Alok Gupta', motherName: 'Neha Gupta', className: '6TH', section: 'A', rollNo: 1, dob: '2014-07-18', mobile: '9876501004' },
    { id: 'sample_st_5', admNo: 'S-105', name: 'Vivaan Singh', fatherName: 'Pratap Singh', motherName: 'Kavita Singh', className: '6TH', section: 'A', rollNo: 2, dob: '2014-12-03', mobile: '9876501005' },
  ];

  for (const s of sampleStudents) {
    const cls = school.classes.find((c) => c.name === s.className) ?? school.classes[0];
    const grp = school.classGroups.find((g) => g.id === cls?.groupId);
    const stRef = doc(db, 'organisations', orgId, 'schools', school.id, 'students', s.id);
    batch.set(stRef, {
      schoolId: school.id,
      classId: cls?.id ?? 'cls_1',
      session,
      admNo: s.admNo,
      name: s.name,
      fatherName: s.fatherName,
      motherName: s.motherName,
      dob: s.dob,
      mobile: s.mobile,
      address: 'Sample Colony, Main Road',
      photoBase64: '',
      className: s.className,
      section: s.section,
      rollNo: s.rollNo,
      status: 'ACTIVE',
      sample: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });

    const subjects = grp?.subjects ?? ['ENGLISH', 'HINDI', 'MATH'];
    const compScores: Record<MarkComponentKey, string[]> = {
      T1_IA: ['9', '8', '7', '10', '8'],
      T1_UT: ['26', '22', '18', '28', '24'],
      T1_EXAM: ['54', '48', '35', '56', '42'],
      T2_IA: ['9', '9', '7', '10', '8'],
      T2_UT: ['27', '24', '19', '27', '25'],
      T2_EXAM: ['55', '50', '36', '57', '44'],
    };
    const idx = sampleStudents.indexOf(s);
    for (const subjectName of subjects) {
      (['T1_IA', 'T1_UT', 'T1_EXAM', 'T2_IA', 'T2_UT', 'T2_EXAM'] as MarkComponentKey[]).forEach(
        (comp) => {
          const mkId = `sample_mk_${s.id}_${subjectName}_${comp}`.replace(/[^a-zA-Z0-9_-]/g, '_');
          batch.set(
            doc(db, 'organisations', orgId, 'schools', school.id, 'marks', mkId),
            {
              studentId: s.id,
              schoolId: school.id,
              className: s.className,
              subjectName,
              componentKey: comp,
              rawValue: compScores[comp][idx] ?? '40',
              updatedByUid: actorUid,
              updatedByName: actorName.slice(0, 120),
              clientEditedAtMs: Date.now(),
              createdAt: serverTimestamp(),
              updatedAt: serverTimestamp(),
            }
          );
        }
      );
    }
  }

  batch.set(doc(db, 'organisations', orgId, 'auditLog', makeSafeId('aud')), {
    actorUid,
    actorName: actorName.slice(0, 120),
    action: 'SEED_SAMPLE_DATA',
    targetType: 'school',
    targetId: school.id,
    schoolId: school.id,
    summary: `Loaded 5 sample students and marks in ${school.name}`,
    createdAt: serverTimestamp(),
  });

  await batch.commit();
}

export async function clearSampleStudents(orgId: string, schoolId: string) {
  const snap = await getDocs(
    query(
      collection(db, 'organisations', orgId, 'schools', schoolId, 'students'),
      where('sample', '==', true)
    )
  );
  const batch = writeBatch(db);
  for (const d of snap.docs) {
    batch.delete(d.ref);
  }
  await batch.commit();
}

export async function fetchCollectionList<T>(
  pathSegments: [string, ...string[]],
  schoolIdFilter?: string
): Promise<T[]> {
  try {
    const colRef = collection(db, ...pathSegments);
    const q = schoolIdFilter ? query(colRef, where('schoolId', '==', schoolIdFilter)) : colRef;
    const snap = await getDocs(q);
    return snap.docs.map((d) => ({ ...(d.data() as T), id: d.id }));
  } catch (err) {
    handleFirestoreError(err, OperationType.LIST, pathSegments.join('/'));
    return [];
  }
}

export async function writeGenericDoc(
  pathSegments: [string, ...string[]],
  data: Record<string, unknown>,
  isNew: boolean
) {
  const ref = doc(db, ...pathSegments);
  try {
    if (isNew) {
      await setDoc(ref, {
        ...data,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    } else {
      await updateDoc(ref, {
        ...data,
        updatedAt: serverTimestamp(),
      });
    }
  } catch (err) {
    handleFirestoreError(err, isNew ? OperationType.CREATE : OperationType.UPDATE, ref.path);
    throw err;
  }
}

export async function upsertDocNoCreatedAt(
  pathSegments: [string, ...string[]],
  data: Record<string, unknown>
) {
  const ref = doc(db, ...pathSegments);
  try {
    await setDoc(
      ref,
      {
        ...data,
        updatedAt: serverTimestamp(),
      },
      { merge: true }
    );
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, ref.path);
    throw err;
  }
}

export async function deleteGenericDoc(pathSegments: [string, ...string[]]) {
  const ref = doc(db, ...pathSegments);
  try {
    await deleteDoc(ref);
  } catch (err) {
    handleFirestoreError(err, OperationType.DELETE, ref.path);
    throw err;
  }
}

export async function addAuditLogEntry(params: {
  orgId: string;
  actorUid: string;
  actorName: string;
  action: string;
  targetType: string;
  targetId: string;
  summary: string;
  schoolId?: string;
}) {
  try {
    const id = makeSafeId('aud');
    await setDoc(doc(db, 'organisations', params.orgId, 'auditLog', id), {
      actorUid: params.actorUid,
      actorName: params.actorName.slice(0, 120),
      action: params.action.slice(0, 80),
      targetType: params.targetType,
      targetId: params.targetId.slice(0, 128),
      summary: params.summary.slice(0, 300),
      ...(params.schoolId ? { schoolId: params.schoolId } : {}),
      createdAt: serverTimestamp(),
    });
  } catch {
    // Non-blocking audit log write
  }
}

export function getNextSequenceReceiptNumber(
  existingReceipts: FeeReceipt[],
  prefix = 'RCP'
): { receiptNumber: string; sequenceNo: number; deviceNodeCode: string } {
  const seq = existingReceipts.reduce((max, r) => Math.max(max, r.sequenceNo || 0), 0) + 1;
  const node = 'WEB1';
  const y = todayIsoDate().slice(2, 4);
  return {
    receiptNumber: `${prefix}-${y}-${node}-${String(seq).padStart(4, '0')}`,
    sequenceNo: seq,
    deviceNodeCode: node,
  };
}

export function getNextCertificateNumber(
  existingCerts: SchoolCertificate[],
  type: 'TC' | 'BONAFIDE' | 'CHARACTER'
): { certificateNumber: string; sequenceNo: number; deviceNodeCode: string } {
  const seq = existingCerts.reduce((max, c) => Math.max(max, c.sequenceNo || 0), 0) + 1;
  const node = 'WEB1';
  const y = todayIsoDate().slice(2, 4);
  const tag = type === 'TC' ? 'TC' : type === 'BONAFIDE' ? 'BON' : 'CHR';
  return {
    certificateNumber: `${tag}-${y}-${node}-${String(seq).padStart(4, '0')}`,
    sequenceNo: seq,
    deviceNodeCode: node,
  };
}

// Re-export commonly used types for convenience
export type {
  AdmissionEnquiry,
  AuthorizedPickup,
  BirthdayWish,
  CashBookDayClosing,
  CashBookEntry,
  CashBookSettings,
  ClassAssignment,
  ClassDiaryEntry,
  CoScholasticEntry,
  ExamInvigilatorDuty,
  ExamRoom,
  ExamSchedule,
  ExamSeating,
  FeeReceipt,
  FeeStructure,
  GatePass,
  InviteCodeDoc,
  JoinRequest,
  MarkEditLog,
  MarkEntryDoc,
  ParentMeeting,
  PeriodStructure,
  PromotionRecord,
  SalaryMonthLock,
  SalaryMonthlyRecord,
  SalaryRuleConfig,
  SavedRole,
  SchoolBirthdayConfig,
  SchoolCalendar,
  SchoolCertificate,
  SchoolNotice,
  SchoolSignature,
  SessionTransition,
  StaffSalaryAdvance,
  StaffSalaryProfile,
  StockTransaction,
  StudentAttendance,
  StudentFeeOverride,
  StudentRemark,
  SubjectRule,
  Substitution,
  Teacher,
  TeacherAttendanceDoc,
  TeacherLeave,
  TeacherScope,
  TermInfo,
  TimetableCell,
  TransportRoute,
  TransportVehicleDocument,
  VisitorEntry,
};
