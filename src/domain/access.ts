import type {
  AccessLevel,
  AppModule,
  ModulePermissionMap,
  OrgMember,
  PermissionSection,
  TeacherScope,
} from './types';

export interface ModuleMetadata {
  key: AppModule;
  label: string;
  hindiLabel: string;
  section: PermissionSection;
  ownerOnlyHint?: string;
}

export const ALL_MODULES: readonly ModuleMetadata[] = [
  // Students section
  { key: 'students', label: 'Students & Admission', hindiLabel: 'छात्र और प्रवेश', section: 'STUDENTS' },
  { key: 'studentRegister', label: 'Student Register & Profile', hindiLabel: 'छात्र रजिस्टर व प्रोफ़ाइल', section: 'STUDENTS' },
  { key: 'enquiry', label: 'Admission Enquiry', hindiLabel: 'प्रवेश पूछताछ', section: 'STUDENTS' },
  { key: 'certificates', label: 'Certificates (TC / Bonafide)', hindiLabel: 'प्रमाण पत्र (टीसी / बोनाफाइड)', section: 'STUDENTS' },
  { key: 'studentRemarks', label: 'Student Remarks & PTM', hindiLabel: 'छात्र टिप्पणी व पीटीएम', section: 'STUDENTS' },
  { key: 'gate', label: 'Gate Pass & Visitors', hindiLabel: 'गेट पास व आगंतुक', section: 'STUDENTS' },
  { key: 'sessionPromotion', label: 'Session & Class Promotion', hindiLabel: 'सत्र और कक्षा पदोन्नति', section: 'STUDENTS' },

  // Academics section
  { key: 'marks', label: 'Marks Entry & Edit History', hindiLabel: 'अंक प्रविष्टि व इतिहास', section: 'ACADEMICS' },
  { key: 'coScholastic', label: 'Co-Scholastic & Term Info', hindiLabel: 'सह-शैक्षिक व सत्र जानकारी', section: 'ACADEMICS' },
  { key: 'reports', label: 'Report Cards & PDF', hindiLabel: 'रिपोर्ट कार्ड व पीडीएफ', section: 'ACADEMICS' },
  { key: 'resultAnalysis', label: 'Result Analysis', hindiLabel: 'परिणाम विश्लेषण', section: 'ACADEMICS' },
  { key: 'exams', label: 'Exams, Seating & Admit Cards', hindiLabel: 'परीक्षा व प्रवेश पत्र', section: 'ACADEMICS' },
  { key: 'attendance', label: 'Student Attendance', hindiLabel: 'छात्र उपस्थिति', section: 'ACADEMICS' },
  { key: 'timetable', label: 'Timetable, Leaves & Subs', hindiLabel: 'समय सारणी व अवकाश', section: 'ACADEMICS' },
  { key: 'teachers', label: 'Teachers & Period Setup', hindiLabel: 'शिक्षक व पीरियड सेटअप', section: 'ACADEMICS' },
  { key: 'classDiary', label: 'Class Diary & Homework', hindiLabel: 'कक्षा डायरी व गृहकार्य', section: 'ACADEMICS' },

  // Finance & Ops section
  { key: 'fees', label: 'Fee Management & Receipts', hindiLabel: 'शुल्क प्रबंधन व रसीदें', section: 'FINANCE' },
  { key: 'cashBook', label: 'Cash Book & Day Closing', hindiLabel: 'रोकड़ बही व दिन बंद', section: 'FINANCE' },
  { key: 'salary', label: 'Staff Salary & Payroll', hindiLabel: 'स्टाफ वेतन व पेरोल', section: 'FINANCE', ownerOnlyHint: 'Owner-only unless granted' },
  { key: 'transport', label: 'Transport Routes & Vehicles', hindiLabel: 'परिवहन रूट व वाहन', section: 'FINANCE' },
  { key: 'stock', label: 'Stock & Inventory', hindiLabel: 'स्टॉक व इन्वेंटरी', section: 'FINANCE' },

  // Manage section
  { key: 'members', label: 'Members, Roles & Audit Log', hindiLabel: 'सदस्य, भूमिकाएँ व ऑडिट', section: 'MANAGE' },
  { key: 'settings', label: 'Schools, Sessions & Settings', hindiLabel: 'स्कूल, सत्र व सेटिंग्स', section: 'MANAGE' },
] as const;

export const SECTION_LABELS: Record<PermissionSection, { en: string; hi: string }> = {
  HOME: { en: 'Home', hi: 'होम' },
  STUDENTS: { en: 'Students', hi: 'छात्र' },
  ACADEMICS: { en: 'Academics', hi: 'शैक्षणिक' },
  FINANCE: { en: 'Finance & Ops', hi: 'वित्त व संचालन' },
  MANAGE: { en: 'Manage', hi: 'प्रबंधन' },
};

export function createEmptyPermissions(): ModulePermissionMap {
  return {
    students: 'none',
    marks: 'none',
    coScholastic: 'none',
    reports: 'none',
    timetable: 'none',
    teachers: 'none',
    attendance: 'none',
    fees: 'none',
    studentRegister: 'none',
    certificates: 'none',
    cashBook: 'none',
    enquiry: 'none',
    exams: 'none',
    stock: 'none',
    transport: 'none',
    salary: 'none',
    sessionPromotion: 'none',
    resultAnalysis: 'none',
    classDiary: 'none',
    studentRemarks: 'none',
    gate: 'none',
    settings: 'none',
    members: 'none',
  };
}

export function createFullOwnerPermissions(): ModulePermissionMap {
  const perms = createEmptyPermissions();
  for (const mod of ALL_MODULES) {
    perms[mod.key] = 'edit';
  }
  return perms;
}

export interface RolePresetOption {
  role: 'OFFICE_OPERATOR' | 'TEACHER' | 'OTHER';
  label: string;
  hindiLabel: string;
  description: string;
  permissions: ModulePermissionMap;
}

export const ROLE_PRESETS: readonly RolePresetOption[] = [
  {
    role: 'OFFICE_OPERATOR',
    label: 'Office Operator / Clerk',
    hindiLabel: 'कार्यालय ऑपरेटर / क्लर्क',
    description: 'Students, Register, Fees, Cash Book, Enquiry, Certificates, Gate & Reports',
    permissions: {
      ...createEmptyPermissions(),
      students: 'edit',
      studentRegister: 'edit',
      enquiry: 'edit',
      certificates: 'edit',
      fees: 'edit',
      cashBook: 'edit',
      stock: 'edit',
      transport: 'edit',
      gate: 'edit',
      attendance: 'view',
      marks: 'view',
      coScholastic: 'view',
      reports: 'edit',
      exams: 'edit',
      resultAnalysis: 'view',
    },
  },
  {
    role: 'TEACHER',
    label: 'Teacher',
    hindiLabel: 'शिक्षक',
    description: 'Scoped Marks, Class Teacher Co-Scholastic & Attendance, Class Diary, Remarks & Timetable',
    permissions: {
      ...createEmptyPermissions(),
      students: 'view',
      marks: 'edit',
      coScholastic: 'edit',
      attendance: 'edit',
      reports: 'view',
      resultAnalysis: 'view',
      timetable: 'view',
      exams: 'view',
      classDiary: 'edit',
      studentRemarks: 'edit',
    },
  },
  {
    role: 'OTHER',
    label: 'Coordinator / View Staff',
    hindiLabel: 'समन्वयक / दृश्य स्टाफ',
    description: 'Read-only overview across academics & students; customise per module',
    permissions: {
      ...createEmptyPermissions(),
      students: 'view',
      studentRegister: 'view',
      marks: 'view',
      coScholastic: 'view',
      reports: 'view',
      resultAnalysis: 'view',
      attendance: 'view',
      timetable: 'view',
      teachers: 'view',
      classDiary: 'view',
      studentRemarks: 'view',
    },
  },
];

export function normalizePermissions(
  raw?: Partial<Record<AppModule, AccessLevel>>
): ModulePermissionMap {
  const base = createEmptyPermissions();
  if (!raw) return base;
  for (const mod of ALL_MODULES) {
    const val = raw[mod.key];
    if (val === 'none' || val === 'view' || val === 'edit') {
      base[mod.key] = val;
    }
  }
  return base;
}

export function canMemberViewModule(member: OrgMember | null, mod: AppModule): boolean {
  if (!member || member.status !== 'active') return false;
  if (member.role === 'OWNER') return true;
  const level = member.permissions?.[mod] ?? 'none';
  return level === 'view' || level === 'edit';
}

export function canMemberEditModule(member: OrgMember | null, mod: AppModule): boolean {
  if (!member || member.status !== 'active') return false;
  if (member.role === 'OWNER') return true;
  return member.permissions?.[mod] === 'edit';
}

export function canMemberAccessSchool(member: OrgMember | null, schoolId: string): boolean {
  if (!member || member.status !== 'active') return false;
  if (member.role === 'OWNER' || member.allSchools) return true;
  return (member.schools ?? []).includes(schoolId);
}

export function isClassTeacherFor(
  scope: TeacherScope | null,
  schoolId: string,
  className: string,
  section: string
): boolean {
  if (!scope) return false;
  return scope.classTeacherSections.includes(`${schoolId}|${className}|${section}`);
}

export function isTeacherAssignedSubject(
  member: OrgMember | null,
  scope: TeacherScope | null,
  schoolId: string,
  className: string,
  section: string,
  subjectName: string
): boolean {
  if (!member || member.status !== 'active') return false;
  if (member.role === 'OWNER' || member.role !== 'TEACHER') return true;
  if (scope) {
    return scope.assignedClassSectionSubjects.includes(
      `${schoolId}|${className}|${section}|${subjectName}`
    );
  }
  if ((member.assignedClassSubjects ?? []).length > 0) {
    return (
      member.assignedClassSubjects!.includes(`${schoolId}|${className}|${subjectName}`) ||
      member.assignedClassSubjects!.includes(`${schoolId}|${className}|${section}|${subjectName}`)
    );
  }
  return false;
}

export function canTeacherEditExamComponent(
  openExams: string[] | undefined,
  componentKey: string
): boolean {
  if (!openExams || openExams.length === 0) return true;
  if (componentKey === 'T1_UT') {
    return openExams.includes('UT1') || openExams.includes('HALF_YEARLY');
  }
  if (componentKey === 'T2_UT') {
    return openExams.includes('UT2') || openExams.includes('ANNUAL');
  }
  if (componentKey === 'T1_IA' || componentKey === 'T1_EXAM') {
    return openExams.includes('HALF_YEARLY');
  }
  if (componentKey === 'T2_IA' || componentKey === 'T2_EXAM') {
    return openExams.includes('ANNUAL');
  }
  return false;
}

export function getEffectiveRoleDisplay(member: OrgMember): string {
  if (member.customRoleName && member.customRoleName.trim().length > 0) {
    return member.customRoleName.trim();
  }
  switch (member.role) {
    case 'OWNER':
      return 'Owner';
    case 'OFFICE_OPERATOR':
      return 'Office Operator';
    case 'TEACHER':
      return 'Teacher';
    case 'ADMIN':
      return 'Admin (Legacy)';
    default:
      return 'Staff';
  }
}

export function isValidOrgCodeFormat(code: string): boolean {
  return /^[a-z0-9][a-z0-9-]{2,28}[a-z0-9]$/.test(code);
}

export function sanitizeOrgCode(raw: string): string {
  return raw
    .toLowerCase()
    .replace(/[^a-z0-9-]/g, '')
    .replace(/-+/g, '-')
    .replace(/^-+/, '')
    .slice(0, 30);
}

export function diffMemberPermissions(
  before: ModulePermissionMap,
  after: ModulePermissionMap
): Array<{ module: AppModule; label: string; from: AccessLevel; to: AccessLevel }> {
  return ALL_MODULES.filter((m) => before[m.key] !== after[m.key]).map((m) => ({
    module: m.key,
    label: m.label,
    from: before[m.key],
    to: after[m.key],
  }));
}
