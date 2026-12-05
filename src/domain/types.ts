import type { MarkComponentKey } from '@lib/calc';
export type { MarkComponentKey };

export type AccessLevel = 'none' | 'view' | 'edit';

export type OrgRole = 'OWNER' | 'OFFICE_OPERATOR' | 'TEACHER' | 'OTHER' | 'ADMIN';

export type AppModule =
  | 'students'
  | 'marks'
  | 'coScholastic'
  | 'reports'
  | 'timetable'
  | 'teachers'
  | 'attendance'
  | 'fees'
  | 'studentRegister'
  | 'certificates'
  | 'cashBook'
  | 'enquiry'
  | 'exams'
  | 'stock'
  | 'transport'
  | 'salary'
  | 'sessionPromotion'
  | 'resultAnalysis'
  | 'classDiary'
  | 'studentRemarks'
  | 'gate'
  | 'settings'
  | 'members';

export type PermissionSection =
  | 'HOME'
  | 'STUDENTS'
  | 'ACADEMICS'
  | 'FINANCE'
  | 'MANAGE';

export type ModulePermissionMap = Record<AppModule, AccessLevel>;

export interface UserMembershipSummary {
  orgId: string;
  orgName: string;
  orgCode: string;
  role: OrgRole;
  status: 'active' | 'removed';
}

export interface UserPendingRequestSummary {
  orgId: string;
  orgName: string;
  orgCode: string;
  status: 'pending' | 'approved' | 'rejected';
  rejectionReason?: string;
}

export interface UserAccount {
  uid: string;
  name: string;
  email: string;
  memberships: UserMembershipSummary[];
  pendingRequests: UserPendingRequestSummary[];
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface OrgSettings {
  currentSession: string;
  sessionsCsv: string;
  passPercent: number;
  showPhotoAndAdmOnAnnual: boolean;
  showClassRank: boolean;
  lastBackupEpochMs: number;
}

export interface Organisation {
  id: string;
  name: string;
  code: string;
  ownerUid: string;
  contactMobile: string;
  contactEmail: string;
  settings: OrgSettings;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface OrgMember {
  uid: string;
  name: string;
  email: string;
  mobile: string;
  role: OrgRole;
  status: 'active' | 'removed';
  allSchools: boolean;
  schools: string[];
  permissions: ModulePermissionMap;
  teacherProfileCompleted?: boolean;
  teacherPhotoBase64?: string;
  requestedSubjects?: string[];
  requestedClasses?: string[];
  assignedClassSubjects?: string[];
  customRoleName?: string;
  savedRoleId?: string;
  inviteCodeUsed?: string;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface JoinRequest {
  uid: string;
  name: string;
  email: string;
  phone?: string;
  message: string;
  requestedRole: 'TEACHER' | 'OFFICE_OPERATOR' | 'OTHER';
  status: 'pending' | 'approved' | 'rejected';
  reviewedByUid?: string;
  rejectionReason?: string;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface InviteCodeDoc {
  code: string;
  orgId: string;
  orgName: string;
  presetRole: 'OFFICE_OPERATOR' | 'TEACHER' | 'OTHER';
  allSchools: boolean;
  schools: string[];
  permissions: ModulePermissionMap;
  createdByUid: string;
  expiresAt?: { seconds: number; nanoseconds: number } | Date;
  usedByUid: string;
  usedAt?: unknown;
  createdAt?: unknown;
}

export interface SavedRole {
  id: string;
  name: string;
  permissions: ModulePermissionMap;
  createdByUid: string;
  updatedByUid: string;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface ClassGroup {
  id: string;
  name: string;
  subjects: string[];
}

export interface SchoolClass {
  id: string;
  name: string;
  groupId: string;
  sections: string[];
}

export type OpenExamKey = 'UT1' | 'HALF_YEARLY' | 'UT2' | 'ANNUAL';

export interface School {
  id: string;
  schoolKey: string;
  name: string;
  address: string;
  mobile: string;
  email: string;
  logoBase64: string;
  active: boolean;
  classGroups: ClassGroup[];
  classes: SchoolClass[];
  printClassTeacherNameOnReports?: boolean;
  checkReportCardsReadyBeforeBatch?: boolean;
  openExamsForTeachers?: OpenExamKey[];
  classTeacherNamesBySection?: Record<string, string>;
  autoFillReportAttendance?: boolean;
  classTeacherAttendanceEditDaysBack?: number;
  renameAliases?: Array<{ type: string; from: string; to: string; atMs: number }>;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export type TransportTripType = 'BOTH_WAYS' | 'PICKUP_ONLY' | 'DROP_ONLY';
export type StudentStatus = 'ACTIVE' | 'LEFT' | 'ARCHIVED';

export interface Student {
  id: string;
  schoolId: string;
  classId: string;
  session: string;
  admNo: string;
  name: string;
  fatherName: string;
  motherName: string;
  dob: string;
  mobile: string;
  secondMobile?: string;
  address: string;
  photoBase64: string;
  className: string;
  section: string;
  rollNo: number;
  admissionDate?: string;
  previousSchool?: string;
  siblingGroupId?: string;
  usesTransport?: boolean;
  transportRouteId?: string;
  transportRouteName?: string;
  transportStopId?: string;
  transportStopName?: string;
  transportTripType?: TransportTripType;
  transportMonthlyAmount?: number;
  transportStartMonth?: string;
  transportEndMonth?: string;
  transportFeeOverridden?: boolean;
  transportOverrideRemark?: string;
  transportPriorMonthlyAmount?: number;
  transportFeeEffectiveFromMonth?: string;
  status?: StudentStatus;
  leftDate?: string;
  leftReason?: string;
  sample: boolean;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface MarkEntryDoc {
  id: string;
  studentId: string;
  schoolId: string;
  className: string;
  subjectName: string;
  componentKey: MarkComponentKey;
  rawValue: string;
  updatedByUid: string;
  updatedByName?: string;
  clientEditedAtMs?: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface MarkEditLog {
  id: string;
  markDocId: string;
  studentId: string;
  studentName: string;
  schoolId: string;
  className: string;
  subjectName: string;
  componentKey: MarkComponentKey;
  oldValue: string;
  newValue: string;
  editorUid: string;
  editorName: string;
  clientEditedAtMs: number;
  createdAt?: unknown;
}

export type CoScholasticAreaCode =
  | 'SKILL'
  | 'WORK_EDU'
  | 'ART_EDU'
  | 'HEALTH_PE'
  | 'DISCIPLINE';

export interface CoScholasticEntry {
  id: string;
  studentId: string;
  schoolId: string;
  termNo: 1 | 2;
  areaCode: CoScholasticAreaCode | string;
  grade: string;
  updatedByUid: string;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface TermInfo {
  id: string;
  studentId: string;
  schoolId: string;
  termNo: 1 | 2;
  daysPresent: number;
  workingDays: number;
  remarks: string;
  promotedTo: string;
  reportDate: string;
  attendanceManualOverride?: boolean;
  updatedByUid: string;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export type DayCode = 'MON' | 'TUE' | 'WED' | 'THU' | 'FRI' | 'SAT' | 'SUN';

export interface Teacher {
  id: string;
  name: string;
  mobile: string;
  email: string;
  photoBase64: string;
  subjects: string[];
  schoolIds: string[];
  maxPeriodsPerDay: number;
  maxConsecutivePeriods: number;
  weeklyOffDays: DayCode[];
  active: boolean;
  linkedMemberUid: string;
  dob?: string;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface PeriodSlot {
  slotId: string;
  label: string;
  startTime: string; // HH:mm
  endTime: string; // HH:mm
  startMinutes: number;
  endMinutes: number;
  isBreak: boolean;
  periodNumber: number;
}

export interface PeriodStructure {
  schoolId: string;
  workingDays: DayCode[];
  slotsByDay: Record<string, PeriodSlot[]>;
  updatedByUid: string;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface SubjectTeacherAssignment {
  subjectName: string;
  teacherId: string;
  periodsPerWeek: number;
}

export interface ClassAssignment {
  id: string;
  schoolId: string;
  className: string;
  section: string;
  classTeacherId: string;
  subjectAssignments: SubjectTeacherAssignment[];
  updatedByUid: string;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface SubjectRule {
  id: string;
  schoolId: string;
  subjectName: string;
  preferredTimeOfDay: 'NO_PREFERENCE' | 'MORNING' | 'AFTERNOON';
  allowDoublePeriod: boolean;
  maxOncePerDay: boolean;
  updatedByUid: string;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface TimetableCell {
  id: string;
  schoolId: string;
  session: string;
  className: string;
  section: string;
  day: DayCode;
  slotId: string;
  subjectName: string;
  teacherId: string;
  teacherName: string;
  locked: boolean;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface TeacherLeave {
  id: string;
  teacherId: string;
  teacherName: string;
  startDate: string;
  endDate: string;
  reasonType: 'CASUAL_LEAVE' | 'SICK' | 'DUTY' | 'OTHER';
  reasonNote: string;
  halfDay: boolean;
  halfDaySlotIds: string[];
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED';
  requestedByUid: string;
  requestedByName: string;
  approvedByUid: string;
  approvedByName: string;
  approvedAtMs: number;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface Substitution {
  id: string;
  date: string;
  day: DayCode;
  schoolId: string;
  session: string;
  className: string;
  section: string;
  slotId: string;
  slotLabel: string;
  startMinutes: number;
  endMinutes: number;
  subjectName: string;
  absentTeacherId: string;
  absentTeacherName: string;
  leaveId: string;
  substituteTeacherId: string;
  substituteTeacherName: string;
  overrideUsed: boolean;
  overrideReason: string;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface TeacherScope {
  uid: string;
  teacherId: string;
  teacherName: string;
  assignedClassSectionSubjects: string[]; // "schoolId|className|section|subjectName"
  classTeacherSections: string[]; // "schoolId|className|section"
  updatedByUid: string;
  updatedAt?: unknown;
}

export type TeacherAttendanceStatus = 'PRESENT' | 'ABSENT' | 'ON_LEAVE' | 'HALF_DAY';

export interface TeacherAttendanceDoc {
  id: string;
  date: string;
  schoolId: string;
  teacherId: string;
  teacherName: string;
  status: TeacherAttendanceStatus;
  note: string;
  linkedLeaveId: string;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export type StudentAttendanceCode = 'P' | 'A' | 'L' | 'LT' | 'H';

export interface CalendarHoliday {
  dateIso: string;
  name: string;
  type: 'HOLIDAY' | 'VACATION';
}

export interface SchoolCalendar {
  id: string;
  schoolId: string;
  session: string;
  workingDays: DayCode[];
  holidays: CalendarHoliday[];
  halfWorkingDays: Array<{ dateIso: string; note: string }>;
  workingDayExceptions: Array<{ dateIso: string; note: string }>;
  term1StartDate: string;
  term1EndDate: string;
  term2StartDate: string;
  term2EndDate: string;
  updatedByUid: string;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface StudentAttendance {
  id: string;
  schoolId: string;
  session: string;
  className: string;
  section: string;
  date: string;
  dateEpochDay: number;
  entries: Record<string, StudentAttendanceCode>;
  presentCount: number;
  absentCount: number;
  leaveCount: number;
  lateCount: number;
  halfDayCount: number;
  totalStudents: number;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface OptionalFeeItem {
  id: string;
  name: string;
  amountRs: number;
  stockQty?: number;
  lowStockThreshold?: number;
  trackStock?: boolean;
}

export interface ExamFeeHead {
  id: string;
  name: string;
  amountRs: number;
  dueMonth: string;
}

export interface FeeStructure {
  id: string;
  schoolId: string;
  session: string;
  monthOrder: string[];
  chargedTuitionMonths: string[];
  chargedTransportMonths: string[];
  tuitionByClassAndMonth: Record<string, number>; // `${className}|${month}` -> Rs
  examFees: ExamFeeHead[];
  optionalCatalogue: OptionalFeeItem[];
  frozenPastCellAmountsByClass: Record<string, number>;
  maxConcessionPercentWithoutAdminApproval: number;
  messageTemplates: Record<string, string>;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface StudentFeeOverride {
  id: string;
  schoolId: string;
  session: string;
  studentId: string;
  studentName: string;
  cellOverrides: Record<string, number>; // cellKey -> Rs
  remark: string;
  previousSessionDueAmount?: number;
  previousSessionDueLabel?: string;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export type PaymentMode = 'CASH' | 'UPI' | 'CHEQUE' | 'OTHER';

export interface FeeReceiptLineItem {
  lineId: string;
  cellKey: string;
  headType: 'TUITION' | 'TRANSPORT' | 'EXAM' | 'OPTIONAL' | 'PREV_DUE';
  label: string;
  amountRs: number;
  monthCode?: string;
  optionalItemId?: string;
  quantity?: number;
}

export interface FeeReceipt {
  id: string;
  schoolId: string;
  session: string;
  receiptNumber: string;
  deviceNodeCode: string;
  sequenceNo: number;
  receiptDateIso: string;
  studentId: string;
  studentName: string;
  studentAdmNo: string;
  fatherName: string;
  className: string;
  section: string;
  rollNo: number;
  lineItems: FeeReceiptLineItem[];
  totalBeforeConcession: number;
  concessionMode: 'NONE' | 'RUPEES' | 'PERCENTAGE';
  concessionScope: 'WHOLE_RECEIPT' | 'SINGLE_LINE';
  concessionTargetLineId: string;
  concessionInputValue: number;
  concessionAmount: number;
  concessionRemark: string;
  concessionGivenByUid: string;
  concessionGivenByName: string;
  concessionApprovedByAdminUid: string;
  concessionApprovedByAdminName: string;
  netPayableAmount: number;
  amountPaid: number;
  balanceDueOnReceipt: number;
  paymentMode: PaymentMode;
  paymentNote: string;
  status: 'ISSUED' | 'CANCELLED';
  receivedByUid: string;
  receivedByName: string;
  issuedAtMs: number;
  cancelledAtMs: number;
  cancelledByUid: string;
  cancelledByName: string;
  cancelReason: string;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface SchoolNotice {
  id: string;
  schoolId: string;
  title: string;
  bodyText: string;
  noticeDateIso: string;
  createdByUid: string;
  createdByName: string;
  createdAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface SchoolCertificate {
  id: string;
  schoolId: string;
  session: string;
  certificateType: 'TC' | 'BONAFIDE' | 'CHARACTER';
  certificateNumber: string;
  deviceNodeCode: string;
  sequenceNo: number;
  issueDateIso: string;
  studentId: string;
  studentName: string;
  studentAdmNo: string;
  fatherName: string;
  motherName: string;
  dob: string;
  className: string;
  section: string;
  rollNo: number;
  admissionDate: string;
  address: string;
  reasonForLeaving: string;
  lastAttendanceDateIso: string;
  conduct: string;
  promotionStatus: string;
  feeDuesStatus: string;
  remarks: string;
  status: 'ISSUED' | 'CANCELLED';
  issuedByUid: string;
  issuedByName: string;
  issuedAtMs: number;
  cancelledAtMs: number;
  cancelledByUid: string;
  cancelledByName: string;
  cancelReason: string;
  reissuedFromCertId: string;
  reissuedFromCertNumber: string;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface CashBookSettings {
  schoolId: string;
  expenseCategories: string[];
  otherIncomeCategories: string[];
  expenseApprovalLimitRs: number;
  defaultOpeningBalanceRs: number;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface CashBookEntry {
  id: string;
  schoolId: string;
  dateIso: string;
  entryType: 'EXPENSE' | 'OTHER_INCOME';
  category: string;
  amount: number;
  paymentMode: PaymentMode;
  note: string;
  billPhotoBase64: string;
  status: 'ACTIVE' | 'CANCELLED';
  approvedByAdminUid: string;
  approvedByAdminName: string;
  approvalNote: string;
  sourceModule?: '' | 'TRANSPORT';
  transportRouteId?: string;
  vehicleNumber?: string;
  transportCategory?: string;
  createdByUid: string;
  createdByName: string;
  createdAtMs: number;
  updatedByUid: string;
  updatedByName: string;
  lastEditReason: string;
  clientEditedAtMs: number;
  cancelledAtMs: number;
  cancelledByUid: string;
  cancelledByName: string;
  cancelReason: string;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface CashBookDayClosing {
  id: string;
  schoolId: string;
  dateIso: string;
  openingCashBalance: number;
  cashInTotal: number;
  cashOutTotal: number;
  expectedClosingCash: number;
  countedCash: number;
  cashDifference: number;
  nonCashInTotal: number;
  nonCashOutTotal: number;
  note: string;
  closedByUid: string;
  closedByName: string;
  closedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface AdmissionEnquiry {
  id: string;
  schoolId: string;
  session: string;
  childName: string;
  classWanted: string;
  guardianName: string;
  mobile: string;
  source: string;
  notes: string;
  enquiryDateIso: string;
  nextFollowUpDateIso: string;
  status: 'NEW' | 'CONTACTED' | 'VISIT_PLANNED' | 'ADMITTED' | 'LOST';
  lostReason: string;
  convertedStudentDocId: string;
  convertedStudentAdmNo: string;
  convertedAtMs: number;
  createdByUid: string;
  createdByName: string;
  createdAtMs: number;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface ExamDateEntry {
  dateIso: string;
  startTime: string;
  endTime: string;
  className: string;
  subjectName: string;
}

export interface ExamSchedule {
  id: string;
  schoolId: string;
  session: string;
  examType: 'UT_I' | 'UT_II' | 'HALF_YEARLY' | 'YEARLY' | 'CUSTOM';
  title: string;
  entries: ExamDateEntry[];
  withholdAdmitCardAboveDuesRs: number;
  admitCardOverrideStudentIds: string[];
  admitCardInstructions: string;
  createdByUid: string;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  updatedAt?: unknown;
}

export interface ExamRoom {
  id: string;
  schoolId: string;
  roomName: string;
  capacity: number;
  active: boolean;
  updatedByUid: string;
  clientEditedAtMs: number;
  updatedAt?: unknown;
}

export interface ExamSeatingAllocation {
  studentId: string;
  studentName: string;
  className: string;
  section: string;
  rollNo: number;
  roomId: string;
  roomName: string;
  seatNo: number;
}

export interface ExamSeating {
  id: string;
  schoolId: string;
  session: string;
  examId: string;
  allocationMode: 'BY_ROLL_NUMBER' | 'MIXED_BY_CLASS';
  includedClasses: string[];
  roomIds: string[];
  allocations: ExamSeatingAllocation[];
  unallocatedStudentIds: string[];
  updatedByUid: string;
  clientEditedAtMs: number;
  updatedAt?: unknown;
}

export interface ExamInvigilatorDuty {
  id: string;
  schoolId: string;
  session: string;
  examId: string;
  examTitle: string;
  dateIso: string;
  startTime: string;
  endTime: string;
  roomId: string;
  roomName: string;
  teacherId: string;
  teacherUid: string;
  teacherName: string;
  assignedManually: boolean;
  updatedByUid: string;
  clientEditedAtMs: number;
  updatedAt?: unknown;
}

export interface StockTransaction {
  id: string;
  schoolId: string;
  session: string;
  itemId: string;
  itemName: string;
  txType: 'STOCK_IN' | 'ADJUSTMENT';
  dateIso: string;
  quantityDelta: number;
  unitCostRs: number;
  totalCostRs: number;
  supplier: string;
  reason: string;
  createdByUid: string;
  createdByName: string;
  createdAtMs: number;
  createdAt?: unknown;
}

export interface TransportStop {
  stopId: string;
  stopName: string;
  monthlyFeeRs: number;
  pickupOnlyFeeRs?: number;
  dropOnlyFeeRs?: number;
  pickupTime?: string;
}

export interface TransportRoute {
  id: string;
  schoolId: string;
  routeName: string;
  vehicleNumber: string;
  vehicleType: string;
  seatCapacity: number;
  driverName: string;
  driverPhone: string;
  monthlyFeeRs: number;
  pickupOnlyFeeRs?: number;
  dropOnlyFeeRs?: number;
  vehicleOwnership?: 'OWN' | 'RENTED';
  ownerContractorName?: string;
  ownerContractorPhone?: string;
  monthlyRentRs?: number;
  driverLicenceNo?: string;
  driverLicenceExpiryIso?: string;
  conductorName?: string;
  conductorPhone?: string;
  stops: TransportStop[];
  active: boolean;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  updatedAt?: unknown;
}

export interface TransportVehicleDocument {
  id: string;
  schoolId: string;
  routeId: string;
  vehicleNumber: string;
  docType: 'INSURANCE' | 'FITNESS' | 'PERMIT' | 'PUC' | 'ROAD_TAX' | 'OTHER';
  documentNumber: string;
  expiryDateIso: string;
  photoBase64: string;
  note: string;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  updatedAt?: unknown;
}

export interface SalaryComponentItem {
  name: string;
  amountRs: number;
}

export interface SalaryRuleConfig {
  schoolId: string;
  perDayBasis: 'FIXED_30_DAYS' | 'WORKING_DAYS_IN_MONTH';
  freeLeavesPerMonth: number;
  halfDayAbsenceWeight: number;
  halfDayConsumesFreeLeave: boolean;
  lateDaysPerHalfDayPenalty: number;
  fixedPerAbsentDayDeductionRs: number;
  defaultAllowances: SalaryComponentItem[];
  defaultDeductions: SalaryComponentItem[];
  allowTeachersToViewOwnSlips: boolean;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  updatedAt?: unknown;
}

export interface StaffSalaryProfile {
  id: string;
  staffId: string;
  staffName: string;
  designation: string;
  isTeachingStaff: boolean;
  linkedMemberUid: string;
  joiningDateIso: string;
  allSchools: boolean;
  schoolIds: string[];
  primarySchoolId: string;
  basicMonthlySalaryRs: number;
  allowances: SalaryComponentItem[];
  fixedDeductions: SalaryComponentItem[];
  active: boolean;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  updatedAt?: unknown;
}

export interface SalaryMonthlyRecord {
  id: string;
  schoolId: string;
  yearMonth: string;
  staffId: string;
  staffName: string;
  designation: string;
  staffUid: string;
  joiningDateIso: string;
  workingDaysInMonth: number;
  presentDays: number;
  absentDays: number;
  onLeaveDays: number;
  halfDays: number;
  lateDays: number;
  freeLeavesApplied: number;
  unpaidAbsenceDays: number;
  perDayRateRs: number;
  basicSalaryRs: number;
  allowances: SalaryComponentItem[];
  totalAllowancesRs: number;
  grossEarningsRs: number;
  attendanceDeductionRs: number;
  fixedDeductions: SalaryComponentItem[];
  totalFixedDeductionsRs: number;
  advanceDeductionRs: number;
  linkedAdvanceIds: string[];
  manualAdjustmentRs: number;
  adjustmentRemark: string;
  netPayableRs: number;
  status: 'PENDING' | 'PAID';
  paidDateIso: string;
  paymentMode: PaymentMode;
  paymentReference: string;
  teacherSelfViewEnabled: boolean;
  lastLockOverrideReason: string;
  updatedByUid: string;
  updatedByName: string;
  clientEditedAtMs: number;
  updatedAt?: unknown;
}

export interface StaffSalaryAdvance {
  id: string;
  schoolId: string;
  staffId: string;
  staffName: string;
  staffUid: string;
  advanceDateIso: string;
  principalAmountRs: number;
  monthlyInstalmentRs: number;
  repaidAmountRs: number;
  repayments: Array<{ yearMonth: string; amountRs: number; dateIso: string }>;
  paymentMode: PaymentMode;
  note: string;
  status: 'ACTIVE' | 'CLOSED';
  createdByUid: string;
  createdByName: string;
  updatedByUid: string;
  clientEditedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface SalaryMonthLock {
  id: string;
  schoolId: string;
  yearMonth: string;
  locked: boolean;
  lockedByUid: string;
  lockedByName: string;
  lockedAtMs: number;
  note: string;
  updatedByUid: string;
  clientEditedAtMs: number;
  updatedAt?: unknown;
}

export interface ClassDiaryEntry {
  id: string;
  schoolId: string;
  session: string;
  dateIso: string;
  className: string;
  section: string;
  subjectName: string;
  classwork: string;
  homework: string;
  note: string;
  photoBase64: string;
  authorUid: string;
  authorName: string;
  createdAtMs: number;
  updatedByUid: string;
  updatedByName: string;
  updatedAtMs: number;
  editHistory: Array<{ editedByName: string; editedAtMs: number; summary: string }>;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface SchoolBirthdayConfig {
  schoolId: string;
  birthdayWishesEnabled: boolean;
  wishTemplateEn: string;
  wishTemplateHi: string;
  excludedStudentKeys: string[];
  excludedTeacherIds: string[];
  staffDobByTeacherId: Record<string, string>;
  updatedByUid: string;
  updatedByName: string;
  updatedAtMs: number;
  updatedAt?: unknown;
}

export interface BirthdayWish {
  id: string;
  schoolId: string;
  personType: 'STUDENT' | 'TEACHER';
  personId: string;
  personName: string;
  celebrationDateIso: string;
  celebrationYear: number;
  wishedByUid: string;
  wishedByName: string;
  wishedAtMs: number;
  channel: 'WHATSAPP' | 'COPY' | 'CARD' | 'MANUAL' | 'SHARE';
  className?: string;
  section?: string;
  updatedAt?: unknown;
}

export interface StudentRemark {
  id: string;
  schoolId: string;
  session: string;
  studentId: string;
  studentAdmNo: string;
  studentName: string;
  className: string;
  section: string;
  rollNo: number;
  dateIso: string;
  category: string;
  note: string;
  followUpDateIso: string;
  followUpCompleted: boolean;
  followUpCompletedNote: string;
  status: 'ACTIVE' | 'CANCELLED';
  cancelledReason: string;
  cancelledByUid: string;
  cancelledByName: string;
  cancelledAtMs: number;
  authorUid: string;
  authorName: string;
  createdAtMs: number;
  updatedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface ParentMeeting {
  id: string;
  schoolId: string;
  session: string;
  title: string;
  dateIso: string;
  timeLabel: string;
  className: string;
  section: string;
  agenda: string;
  entries: Array<{
    studentId: string;
    studentName: string;
    admNo: string;
    attended: boolean;
    guardianName: string;
    note: string;
  }>;
  createdByUid: string;
  createdByName: string;
  createdAtMs: number;
  updatedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface AuthorizedPickup {
  id: string;
  schoolId: string;
  studentId: string;
  studentAdmNo: string;
  studentName: string;
  className: string;
  section: string;
  personName: string;
  relation: string;
  mobile: string;
  photoBase64: string;
  updatedByUid: string;
  updatedByName: string;
  updatedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface GatePass {
  id: string;
  passNumber: string;
  schoolId: string;
  session: string;
  dateIso: string;
  leaveTime: string;
  studentId: string;
  studentAdmNo: string;
  studentName: string;
  className: string;
  section: string;
  rollNo: number;
  reason: string;
  pickupPersonId: string;
  pickupPersonName: string;
  pickupRelation: string;
  pickupMobile: string;
  isOneTimePickup: boolean;
  oneTimeNote: string;
  guardianPhoneConfirmed: boolean;
  approvedByUid: string;
  approvedByName: string;
  markedHalfDayAttendance: boolean;
  attendanceNote: string;
  createdByUid: string;
  createdByName: string;
  createdAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface VisitorEntry {
  id: string;
  schoolId: string;
  dateIso: string;
  visitorName: string;
  mobile: string;
  purpose: string;
  whomToMeet: string;
  timeIn: string;
  timeOut: string;
  status: 'IN' | 'OUT';
  photoBase64: string;
  recordedByUid: string;
  recordedByName: string;
  signedOutByUid: string;
  signedOutByName: string;
  createdAtMs: number;
  updatedAtMs: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export type SignatureSlot =
  | 'PRINCIPAL'
  | 'DIRECTOR_OWNER'
  | 'EXAM_INCHARGE'
  | 'FEE_CLERK'
  | 'CLASS_TEACHER'
  | 'SCHOOL_SEAL'
  | 'CUSTOM';

export interface SchoolSignature {
  id: string;
  schoolId: string;
  slot: SignatureSlot;
  label: string;
  teacherId: string;
  imageBase64: string;
  widthPx: number;
  heightPx: number;
  effectiveFrom: string;
  active: boolean;
  createdBy: string;
  createdAt?: unknown;
}

export interface AuditLogEntry {
  id: string;
  actorUid: string;
  actorName: string;
  action: string;
  targetType: string;
  targetId: string;
  summary: string;
  schoolId?: string;
  createdAt?: unknown;
}

export interface SessionTransition {
  id: string;
  schoolId: string;
  fromSession: string;
  toSession: string;
  startDateIso: string;
  endDateIso: string;
  status: 'IN_PROGRESS' | 'COMPLETED' | 'ROLLED_BACK' | 'UNDONE';
  copyOptions: Record<string, boolean>;
  totalStudentsEvaluated: number;
  promotedCount: number;
  gracePromotedCount: number;
  detainedCount: number;
  leftCount: number;
  passedOutCount: number;
  totalDuesCarriedForwardRs: number;
  totalBatches: number;
  completedBatches: number;
  createdStudentDocIds: string[];
  createdFeeOverrideDocIds: string[];
  createdPromotionRecordIds: string[];
  createdFeeStructureDocId: string;
  createdCalendarDocId: string;
  previousCurrentSession: string;
  previousSessionsCsv: string;
  appliedByUid: string;
  appliedByName: string;
  appliedAtMs: number;
  undoExpiresAtMs: number;
  undoneByUid: string;
  undoneByName: string;
  undoneAtMs: number;
  updatedAt?: unknown;
}

export interface PromotionRecord {
  id: string;
  schoolId: string;
  transitionId: string;
  fromSession: string;
  toSession: string;
  oldStudentDocId: string;
  newStudentDocId: string;
  admNo: string;
  studentName: string;
  fatherName: string;
  mobile: string;
  fromClassName: string;
  fromSection: string;
  fromRollNo: number;
  toClassName: string;
  toSection: string;
  toRollNo: number;
  annualPercent: number;
  annualResultStatus: 'PASS' | 'FAIL' | 'PENDING';
  decision: 'PROMOTED' | 'PROMOTED_BY_GRACE' | 'DETAINED' | 'LEFT' | 'PASSED_OUT';
  isAlumni: boolean;
  graceRemark: string;
  graceApprovedByUid: string;
  graceApprovedByName: string;
  carriedForwardDueRs: number;
  confirmedByUid: string;
  confirmedByName: string;
  confirmedAtMs: number;
  updatedAt?: unknown;
}
