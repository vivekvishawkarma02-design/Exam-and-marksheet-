import {
  calculateClassRanks,
  calculatePercentage,
  calculateStudentPerformance,
  type MarkComponentKey,
  type StudentPerformanceReport,
  type SubjectMarksInput,
} from '@lib/calc';
import { ACADEMIC_MONTHS } from './defaults';
import type {
  CashBookEntry,
  ClassAssignment,
  DayCode,
  FeeReceipt,
  FeeStructure,
  MarkEntryDoc,
  OptionalFeeItem,
  PeriodSlot,
  PeriodStructure,
  SalaryRuleConfig,
  School,
  SchoolCalendar,
  StaffSalaryAdvance,
  StaffSalaryProfile,
  StockTransaction,
  Student,
  StudentAttendance,
  StudentFeeOverride,
  SubjectRule,
  Teacher,
  TeacherAttendanceDoc,
  TeacherLeave,
  TimetableCell,
} from './types';

// =============================================================================
// 1. SCHOOL & SUBJECT HELPERS
// =============================================================================
export function getSubjectsForClass(school: School | null, className: string): string[] {
  if (!school) return [];
  const cls = school.classes.find((c) => c.name === className);
  if (!cls) return [];
  const grp = school.classGroups.find((g) => g.id === cls.groupId);
  return grp?.subjects ?? [];
}

export function buildSubjectMarksInput(
  subjects: string[],
  studentMarks: MarkEntryDoc[]
): SubjectMarksInput[] {
  const bySub = new Map<string, Partial<Record<MarkComponentKey, string>>>();
  for (const m of studentMarks) {
    const existing = bySub.get(m.subjectName) ?? {};
    existing[m.componentKey] = m.rawValue;
    bySub.set(m.subjectName, existing);
  }
  return subjects.map((subject) => {
    const map = bySub.get(subject) ?? {};
    return {
      subject,
      term1: { ia: map.T1_IA ?? '', ut: map.T1_UT ?? '', exam: map.T1_EXAM ?? '' },
      term2: { ia: map.T2_IA ?? '', ut: map.T2_UT ?? '', exam: map.T2_EXAM ?? '' },
    };
  });
}

// =============================================================================
// 2. RESULT ANALYSIS ENGINE (Phase 17)
// =============================================================================
export interface AnalysedStudentRow {
  student: Student;
  report: StudentPerformanceReport;
  classRank?: number;
  weakestSubjects: Array<{ subject: string; percent: number }>;
  overallPercent: number;
  term1Percent: number;
  term2Percent: number;
  deltaPercent: number;
}

export interface ClassResultSummary {
  totalStudents: number;
  evaluatedCount: number;
  passCount: number;
  failCount: number;
  pendingCount: number;
  passPercent: number;
  averagePercent: number;
  highestPercent: number;
  lowestPercent: number;
  students: AnalysedStudentRow[];
  toppers: AnalysedStudentRow[];
  subjectBreakdown: Array<{
    subject: string;
    averagePercent: number;
    passCount: number;
    failCount: number;
    evaluatedCount: number;
    highestScore: number;
    lowestScore: number;
  }>;
  weakStudents: AnalysedStudentRow[];
  missingMarks: Array<{
    studentId: string;
    studentName: string;
    rollNo: number;
    subject: string;
    missingComponents: MarkComponentKey[];
  }>;
}

export function analyzeClassResults(
  school: School | null,
  students: Student[],
  marks: MarkEntryDoc[],
  passPercent = 33,
  examScope: 'ANNUAL' | 'TERM1' | 'TERM2' = 'ANNUAL'
): ClassResultSummary {
  const activeStudents = students
    .filter((s) => (s.status ?? 'ACTIVE') === 'ACTIVE')
    .slice()
    .sort((a, b) => a.rollNo - b.rollNo);

  const marksByStudent = new Map<string, MarkEntryDoc[]>();
  for (const m of marks) {
    const arr = marksByStudent.get(m.studentId) ?? [];
    arr.push(m);
    marksByStudent.set(m.studentId, arr);
  }

  const reports: StudentPerformanceReport[] = [];
  const rows: AnalysedStudentRow[] = [];

  for (const st of activeStudents) {
    const subjects = getSubjectsForClass(school, st.className);
    const stMarks = marksByStudent.get(st.id) ?? [];
    const input = buildSubjectMarksInput(subjects, stMarks);
    const report = calculateStudentPerformance(st.id, input, passPercent);
    reports.push(report);

    const scorePercent =
      examScope === 'TERM1'
        ? report.term1Percentage
        : examScope === 'TERM2'
        ? report.term2Percentage
        : report.overallPercentage;

    const weakestSubjects = report.subjects
      .filter((s) => {
        const pct =
          examScope === 'TERM1'
            ? s.term1.percentage
            : examScope === 'TERM2'
            ? s.term2.percentage
            : s.grandPercentage;
        return s.hasAnyEntry && pct < passPercent;
      })
      .map((s) => ({
        subject: s.subject,
        percent:
          examScope === 'TERM1'
            ? s.term1.percentage
            : examScope === 'TERM2'
            ? s.term2.percentage
            : s.grandPercentage,
      }));

    rows.push({
      student: st,
      report,
      weakestSubjects,
      overallPercent: scorePercent,
      term1Percent: report.term1Percentage,
      term2Percent: report.term2Percentage,
      deltaPercent: Math.round((report.term2Percentage - report.term1Percentage) * 100) / 100,
    });
  }

  const rankMap = calculateClassRanks(reports);
  rows.forEach((r) => {
    r.classRank = rankMap.get(r.student.id);
  });

  const evaluated = rows.filter((r) =>
    examScope === 'TERM1'
      ? r.report.term1Result !== 'Pending'
      : examScope === 'TERM2'
      ? r.report.term2Result !== 'Pending'
      : r.report.overallResult !== 'Pending'
  );

  const passCount = evaluated.filter((r) => {
    const status =
      examScope === 'TERM1'
        ? r.report.term1Result
        : examScope === 'TERM2'
        ? r.report.term2Result
        : r.report.overallResult;
    return status === 'PASS';
  }).length;

  const failCount = evaluated.length - passCount;
  const pendingCount = rows.length - evaluated.length;

  const sumPct = evaluated.reduce((acc, r) => acc + r.overallPercent, 0);
  const averagePercent = evaluated.length > 0 ? Math.round((sumPct / evaluated.length) * 100) / 100 : 0;
  const highestPercent = evaluated.length > 0 ? Math.max(...evaluated.map((r) => r.overallPercent)) : 0;
  const lowestPercent = evaluated.length > 0 ? Math.min(...evaluated.map((r) => r.overallPercent)) : 0;

  // Toppers with 3 tie-break rules: higher overall %, higher Term-II %, lower roll no
  const toppers = evaluated
    .slice()
    .sort((a, b) => {
      if (Math.abs(b.overallPercent - a.overallPercent) > 0.001) {
        return b.overallPercent - a.overallPercent;
      }
      if (Math.abs(b.term2Percent - a.term2Percent) > 0.001) {
        return b.term2Percent - a.term2Percent;
      }
      return a.student.rollNo - b.student.rollNo;
    });

  // Subject breakdown sorted weakest-first
  const allSubjects = Array.from(
    new Set(rows.flatMap((r) => r.report.subjects.map((s) => s.subject)))
  );
  const subjectBreakdown = allSubjects
    .map((subject) => {
      const subRows = rows
        .map((r) => r.report.subjects.find((s) => s.subject === subject))
        .filter((s): s is NonNullable<typeof s> => Boolean(s && s.hasAnyEntry));

      const pcts = subRows.map((s) =>
        examScope === 'TERM1'
          ? s.term1.percentage
          : examScope === 'TERM2'
          ? s.term2.percentage
          : s.grandPercentage
      );
      const subPass = pcts.filter((p) => p + 1e-6 >= passPercent).length;
      const avg = pcts.length > 0 ? Math.round((pcts.reduce((a, b) => a + b, 0) / pcts.length) * 100) / 100 : 0;
      return {
        subject,
        averagePercent: avg,
        passCount: subPass,
        failCount: pcts.length - subPass,
        evaluatedCount: pcts.length,
        highestScore: pcts.length > 0 ? Math.max(...pcts) : 0,
        lowestScore: pcts.length > 0 ? Math.min(...pcts) : 0,
      };
    })
    .sort((a, b) => a.averagePercent - b.averagePercent);

  const weakStudents = evaluated
    .filter((r) => {
      const status =
        examScope === 'TERM1'
          ? r.report.term1Result
          : examScope === 'TERM2'
          ? r.report.term2Result
          : r.report.overallResult;
      return status === 'FAIL' || r.overallPercent < passPercent + 7;
    })
    .sort((a, b) => a.overallPercent - b.overallPercent);

  const requiredComponents: MarkComponentKey[] =
    examScope === 'TERM1'
      ? ['T1_IA', 'T1_UT', 'T1_EXAM']
      : examScope === 'TERM2'
      ? ['T2_IA', 'T2_UT', 'T2_EXAM']
      : ['T1_IA', 'T1_UT', 'T1_EXAM', 'T2_IA', 'T2_UT', 'T2_EXAM'];

  const missingMarks: ClassResultSummary['missingMarks'] = [];
  for (const st of activeStudents) {
    const subs = getSubjectsForClass(school, st.className);
    const stMarks = marksByStudent.get(st.id) ?? [];
    for (const subject of subs) {
      const missingComponents = requiredComponents.filter((comp) => {
        const m = stMarks.find((x) => x.subjectName === subject && x.componentKey === comp);
        return !m || m.rawValue.trim() === '';
      });
      if (missingComponents.length > 0) {
        missingMarks.push({
          studentId: st.id,
          studentName: st.name,
          rollNo: st.rollNo,
          subject,
          missingComponents,
        });
      }
    }
  }

  return {
    totalStudents: activeStudents.length,
    evaluatedCount: evaluated.length,
    passCount,
    failCount,
    pendingCount,
    passPercent: evaluated.length > 0 ? calculatePercentage(passCount, evaluated.length) : 0,
    averagePercent,
    highestPercent,
    lowestPercent,
    students: rows,
    toppers,
    subjectBreakdown,
    weakStudents,
    missingMarks,
  };
}

// =============================================================================
// 3. TIMETABLE VALIDATION, CONFLICTS & AUTO-GENERATE ENGINE (Phase 5 & 6)
// =============================================================================
export interface TimetableCheckResult {
  hardErrors: string[];
  softWarnings: string[];
}

export function validateTimetablePlacement(params: {
  candidate: {
    schoolId: string;
    className: string;
    section: string;
    day: DayCode;
    slotId: string;
    subjectName: string;
    teacherId: string;
  };
  allCells: TimetableCell[];
  teachers: Teacher[];
  periodStructures: Record<string, PeriodStructure>;
  subjectRules: SubjectRule[];
}): TimetableCheckResult {
  const { candidate, allCells, teachers, periodStructures, subjectRules } = params;
  const hardErrors: string[] = [];
  const softWarnings: string[] = [];

  const teacher = teachers.find((t) => t.id === candidate.teacherId);
  const struct = periodStructures[candidate.schoolId];
  const daySlots = struct?.slotsByDay?.[candidate.day] ?? [];
  const targetSlot = daySlots.find((s) => s.slotId === candidate.slotId);

  if (targetSlot?.isBreak) {
    hardErrors.push('Cannot assign a period inside a recess/break slot.');
  }

  if (candidate.teacherId && teacher) {
    if (!teacher.active) {
      hardErrors.push(`Teacher "${teacher.name}" is marked inactive.`);
    }
    if (teacher.weeklyOffDays.includes(candidate.day)) {
      hardErrors.push(`${candidate.day} is a weekly off-day for ${teacher.name}.`);
    }

    // Same-class clash check (different subject in same slot is overwritten, but warn if locked)
    const existingClassCell = allCells.find(
      (c) =>
        c.schoolId === candidate.schoolId &&
        c.className === candidate.className &&
        c.section === candidate.section &&
        c.day === candidate.day &&
        c.slotId === candidate.slotId
    );
    if (existingClassCell?.locked) {
      hardErrors.push('This slot is locked. Unlock it before changing.');
    }

    // Cross-school real-clock teacher overlap
    const teacherDayCells = allCells.filter(
      (c) =>
        c.teacherId === candidate.teacherId &&
        c.day === candidate.day &&
        !(
          c.schoolId === candidate.schoolId &&
          c.className === candidate.className &&
          c.section === candidate.section &&
          c.slotId === candidate.slotId
        )
    );

    if (targetSlot) {
      for (const other of teacherDayCells) {
        const otherStruct = periodStructures[other.schoolId];
        const otherSlot = otherStruct?.slotsByDay?.[other.day]?.find(
          (s) => s.slotId === other.slotId
        );
        if (!otherSlot) continue;
        const overlaps =
          targetSlot.startMinutes < otherSlot.endMinutes &&
          otherSlot.startMinutes < targetSlot.endMinutes;
        if (overlaps) {
          hardErrors.push(
            `${teacher.name} is already teaching ${other.className}-${other.section} (${other.subjectName}) during overlapping time (${otherSlot.startTime}–${otherSlot.endTime}).`
          );
        }
      }
    }

    // Daily max periods check
    if (teacherDayCells.length + 1 > teacher.maxPeriodsPerDay) {
      hardErrors.push(
        `Exceeds ${teacher.name}'s daily limit of ${teacher.maxPeriodsPerDay} periods.`
      );
    }

    // Consecutive period soft warning
    if (targetSlot && teacher.maxConsecutivePeriods > 0) {
      const nonBreakSlots = daySlots.filter((s) => !s.isBreak);
      const idx = nonBreakSlots.findIndex((s) => s.slotId === targetSlot.slotId);
      if (idx !== -1) {
        let consecutive = 1;
        for (let i = idx - 1; i >= 0; i--) {
          if (teacherDayCells.some((c) => c.schoolId === candidate.schoolId && c.slotId === nonBreakSlots[i].slotId)) {
            consecutive++;
          } else break;
        }
        for (let i = idx + 1; i < nonBreakSlots.length; i++) {
          if (teacherDayCells.some((c) => c.schoolId === candidate.schoolId && c.slotId === nonBreakSlots[i].slotId)) {
            consecutive++;
          } else break;
        }
        if (consecutive > teacher.maxConsecutivePeriods) {
          softWarnings.push(
            `Consecutive periods for ${teacher.name} would reach ${consecutive} (limit ${teacher.maxConsecutivePeriods}).`
          );
        }
      }
    }
  }

  // Subject rules
  const rule = subjectRules.find(
    (r) => r.schoolId === candidate.schoolId && r.subjectName === candidate.subjectName
  );
  if (rule) {
    const classDaySubjectCells = allCells.filter(
      (c) =>
        c.schoolId === candidate.schoolId &&
        c.className === candidate.className &&
        c.section === candidate.section &&
        c.day === candidate.day &&
        c.subjectName === candidate.subjectName &&
        c.slotId !== candidate.slotId
    );
    if (rule.maxOncePerDay && classDaySubjectCells.length > 0 && !rule.allowDoublePeriod) {
      softWarnings.push(`${candidate.subjectName} is already scheduled on ${candidate.day}.`);
    }
    if (targetSlot && rule.preferredTimeOfDay !== 'NO_PREFERENCE') {
      const isMorning = targetSlot.startMinutes < 11 * 60 + 30;
      if (rule.preferredTimeOfDay === 'MORNING' && !isMorning) {
        softWarnings.push(`${candidate.subjectName} prefers a Morning slot.`);
      }
      if (rule.preferredTimeOfDay === 'AFTERNOON' && isMorning) {
        softWarnings.push(`${candidate.subjectName} prefers an Afternoon slot.`);
      }
    }
  }

  return { hardErrors, softWarnings };
}

export function autoGenerateTimetableDraft(params: {
  schoolId: string;
  session: string;
  assignments: ClassAssignment[];
  existingCells: TimetableCell[];
  periodStructure: PeriodStructure;
  teachers: Teacher[];
  allOrgCells: TimetableCell[];
  periodStructuresBySchool: Record<string, PeriodStructure>;
  subjectRules: SubjectRule[];
  actorUid: string;
  actorName: string;
  targetClassFilter?: string;
}): { generatedCells: TimetableCell[]; unplaced: Array<{ classSection: string; subject: string; remaining: number }> } {
  const {
    schoolId,
    session,
    assignments,
    existingCells,
    periodStructure,
    teachers,
    allOrgCells,
    periodStructuresBySchool,
    subjectRules,
    actorUid,
    actorName,
    targetClassFilter,
  } = params;

  const workingDays = periodStructure.workingDays;
  // Keep locked cells and cells outside target filter
  const otherSchoolCells = allOrgCells.filter((c) => c.schoolId !== schoolId);
  const keptCells = existingCells.filter((c) => {
    if (c.locked) return true;
    if (targetClassFilter && `${c.className}|${c.section}` !== targetClassFilter) return true;
    return false;
  });

  const workingCells = [...otherSchoolCells, ...keptCells];
  const unplaced: Array<{ classSection: string; subject: string; remaining: number }> = [];

  const filteredAssignments = targetClassFilter
    ? assignments.filter((a) => `${a.className}|${a.section}` === targetClassFilter)
    : assignments;

  for (const assign of filteredAssignments) {
    const classSlots: Array<{ day: DayCode; slot: PeriodSlot }> = [];
    for (const day of workingDays) {
      const slots = (periodStructure.slotsByDay[day] ?? []).filter((s) => !s.isBreak);
      for (const slot of slots) {
        classSlots.push({ day, slot });
      }
    }

    for (const subAssign of assign.subjectAssignments) {
      const alreadyCount = workingCells.filter(
        (c) =>
          c.schoolId === schoolId &&
          c.className === assign.className &&
          c.section === assign.section &&
          c.subjectName === subAssign.subjectName
      ).length;

      let needed = Math.max(0, subAssign.periodsPerWeek - alreadyCount);
      const teacher = teachers.find((t) => t.id === subAssign.teacherId);
      if (!teacher || !teacher.active) {
        if (needed > 0) {
          unplaced.push({
            classSection: `${assign.className}-${assign.section}`,
            subject: subAssign.subjectName,
            remaining: needed,
          });
        }
        continue;
      }

      // Spread across days round-robin
      const slotsByDay = workingDays.map((day) =>
        classSlots.filter((cs) => cs.day === day)
      );
      let pass = 0;
      while (needed > 0 && pass < 20) {
        let placedThisPass = false;
        for (const dayGroup of slotsByDay) {
          if (needed <= 0) break;
          for (const { day, slot } of dayGroup) {
            if (needed <= 0) break;
            const occupied = workingCells.some(
              (c) =>
                c.schoolId === schoolId &&
                c.className === assign.className &&
                c.section === assign.section &&
                c.day === day &&
                c.slotId === slot.slotId
            );
            if (occupied) continue;

            // Avoid same subject twice same day in first pass
            const sameDaySub = workingCells.some(
              (c) =>
                c.schoolId === schoolId &&
                c.className === assign.className &&
                c.section === assign.section &&
                c.day === day &&
                c.subjectName === subAssign.subjectName
            );
            if (pass === 0 && sameDaySub) continue;

            const check = validateTimetablePlacement({
              candidate: {
                schoolId,
                className: assign.className,
                section: assign.section,
                day,
                slotId: slot.slotId,
                subjectName: subAssign.subjectName,
                teacherId: teacher.id,
              },
              allCells: workingCells,
              teachers,
              periodStructures: periodStructuresBySchool,
              subjectRules,
            });

            if (check.hardErrors.length === 0 && (pass > 0 || check.softWarnings.length === 0)) {
              const id = `tt_${schoolId}_${session}_${assign.className}_${assign.section}_${day}_${slot.slotId}`.replace(
                /[^a-zA-Z0-9_-]/g,
                '_'
              );
              workingCells.push({
                id,
                schoolId,
                session,
                className: assign.className,
                section: assign.section,
                day,
                slotId: slot.slotId,
                subjectName: subAssign.subjectName,
                teacherId: teacher.id,
                teacherName: teacher.name,
                locked: false,
                updatedByUid: actorUid,
                updatedByName: actorName,
                clientEditedAtMs: Date.now(),
              });
              needed--;
              placedThisPass = true;
              break;
            }
          }
        }
        if (!placedThisPass && pass >= 2) break;
        pass++;
      }

      if (needed > 0) {
        unplaced.push({
          classSection: `${assign.className}-${assign.section}`,
          subject: subAssign.subjectName,
          remaining: needed,
        });
      }
    }
  }

  return {
    generatedCells: workingCells.filter((c) => c.schoolId === schoolId),
    unplaced,
  };
}

export function rankSubstituteTeachers(params: {
  schoolId: string;
  day: DayCode;
  dateIso: string;
  targetSlot: PeriodSlot;
  subjectName: string;
  absentTeacherId: string;
  teachers: Teacher[];
  allOrgCells: TimetableCell[];
  leaves: TeacherLeave[];
  periodStructures: Record<string, PeriodStructure>;
}): Array<{ teacher: Teacher; free: boolean; teachesSubject: boolean; dayLoad: number; reason?: string }> {
  const {
    schoolId,
    day,
    dateIso,
    targetSlot,
    subjectName,
    absentTeacherId,
    teachers,
    allOrgCells,
    leaves,
    periodStructures,
  } = params;

  return teachers
    .filter((t) => t.active && t.id !== absentTeacherId && (t.schoolIds.length === 0 || t.schoolIds.includes(schoolId)))
    .map((teacher) => {
      const onLeave = leaves.some(
        (lv) =>
          lv.teacherId === teacher.id &&
          lv.status === 'APPROVED' &&
          lv.startDate <= dateIso &&
          lv.endDate >= dateIso
      );
      if (onLeave) {
        return { teacher, free: false, teachesSubject: false, dayLoad: 99, reason: 'On Leave' };
      }
      if (teacher.weeklyOffDays.includes(day)) {
        return { teacher, free: false, teachesSubject: false, dayLoad: 99, reason: 'Off Day' };
      }

      const teacherDayCells = allOrgCells.filter((c) => c.teacherId === teacher.id && c.day === day);
      const hasOverlap = teacherDayCells.some((c) => {
        const s = periodStructures[c.schoolId]?.slotsByDay?.[day]?.find((x) => x.slotId === c.slotId);
        if (!s) return false;
        return targetSlot.startMinutes < s.endMinutes && s.startMinutes < targetSlot.endMinutes;
      });
      const teachesSubject = teacher.subjects.some(
        (sub) => sub.trim().toLowerCase() === subjectName.trim().toLowerCase()
      );
      const free = !hasOverlap && teacherDayCells.length < teacher.maxPeriodsPerDay;
      return {
        teacher,
        free,
        teachesSubject,
        dayLoad: teacherDayCells.length,
        reason: hasOverlap
          ? 'Busy in another class'
          : teacherDayCells.length >= teacher.maxPeriodsPerDay
          ? 'Daily limit reached'
          : undefined,
      };
    })
    .sort((a, b) => {
      if (a.free !== b.free) return a.free ? -1 : 1;
      if (a.teachesSubject !== b.teachesSubject) return a.teachesSubject ? -1 : 1;
      return a.dayLoad - b.dayLoad;
    });
}

// =============================================================================
// 4. ATTENDANCE WEIGHT ENGINE (Phase 8)
// =============================================================================
export function calculateStudentAttendanceSummaryFromDocs(params: {
  studentId: string;
  docs: StudentAttendance[];
  calendar?: SchoolCalendar;
}): {
  t1Present: number;
  t1Working: number;
  t2Present: number;
  t2Working: number;
  totalPresent: number;
  totalWorking: number;
  percentage: number;
} {
  const { studentId, docs, calendar } = params;
  const halfSet = new Set((calendar?.halfWorkingDays ?? []).map((h) => h.dateIso));

  let t1P = 0;
  let t1W = 0;
  let t2P = 0;
  let t2W = 0;

  for (const doc of docs) {
    const code = doc.entries[studentId];
    if (!code) continue;
    const isHalfSchedule = halfSet.has(doc.date);
    const workingWeight = isHalfSchedule ? 0.5 : 1;
    let presentWeight = 0;
    if (code === 'P' || code === 'LT') presentWeight = workingWeight;
    else if (code === 'H') presentWeight = Math.min(workingWeight, 0.5);

    const inTerm2 = calendar ? doc.date >= calendar.term2StartDate : false;
    if (inTerm2) {
      t2P += presentWeight;
      t2W += workingWeight;
    } else {
      t1P += presentWeight;
      t1W += workingWeight;
    }
  }

  const t1Present = Math.round(t1P);
  const t1Working = Math.round(t1W);
  const t2Present = Math.round(t2P);
  const t2Working = Math.round(t2W);
  const totalPresent = t1Present + t2Present;
  const totalWorking = t1Working + t2Working;
  return {
    t1Present,
    t1Working,
    t2Present,
    t2Working,
    totalPresent,
    totalWorking,
    percentage: calculatePercentage(totalPresent, totalWorking),
  };
}

// =============================================================================
// 5. FEE LEDGER & DUES ENGINE (Phase 9)
// =============================================================================
export interface FeeLedgerItem {
  cellKey: string;
  headType: 'TUITION' | 'TRANSPORT' | 'EXAM' | 'OPTIONAL' | 'PREV_DUE';
  label: string;
  monthCode?: string;
  amountRs: number;
  paidRs: number;
  dueRs: number;
}

export interface StudentFeeLedger {
  student: Student;
  items: FeeLedgerItem[];
  totalChargedRs: number;
  totalPaidRs: number;
  totalConcessionRs: number;
  totalDueRs: number;
  receiptCount: number;
}

export function buildStudentFeeLedger(params: {
  student: Student;
  structure?: FeeStructure;
  override?: StudentFeeOverride;
  receipts: FeeReceipt[];
}): StudentFeeLedger {
  const { student, structure, override, receipts } = params;
  const items: FeeLedgerItem[] = [];

  if (override?.previousSessionDueAmount && override.previousSessionDueAmount > 0) {
    items.push({
      cellKey: 'PREV_SESSION_DUE',
      headType: 'PREV_DUE',
      label: override.previousSessionDueLabel || 'Previous Session Balance Due',
      amountRs: override.previousSessionDueAmount,
      paidRs: 0,
      dueRs: override.previousSessionDueAmount,
    });
  }

  const monthOrder = structure?.monthOrder ?? [...ACADEMIC_MONTHS];
  const chargedTuition = new Set(structure?.chargedTuitionMonths ?? monthOrder);
  const chargedTransport = new Set(structure?.chargedTransportMonths ?? monthOrder);

  for (const month of monthOrder) {
    if (chargedTuition.has(month)) {
      const cellKey = `TUITION_${month}`;
      const base = structure?.tuitionByClassAndMonth?.[`${student.className}|${month}`] ?? 0;
      const amt = override?.cellOverrides?.[cellKey] ?? base;
      if (amt > 0) {
        items.push({
          cellKey,
          headType: 'TUITION',
          label: `Tuition (${month})`,
          monthCode: month,
          amountRs: amt,
          paidRs: 0,
          dueRs: amt,
        });
      }
    }

    if (student.usesTransport && chargedTransport.has(month)) {
      const startIdx = student.transportStartMonth
        ? monthOrder.indexOf(student.transportStartMonth)
        : 0;
      const endIdx = student.transportEndMonth
        ? monthOrder.indexOf(student.transportEndMonth)
        : monthOrder.length - 1;
      const curIdx = monthOrder.indexOf(month);
      if (curIdx >= (startIdx === -1 ? 0 : startIdx) && curIdx <= (endIdx === -1 ? monthOrder.length - 1 : endIdx)) {
        const cellKey = `TRANSPORT_${month}`;
        let base = student.transportMonthlyAmount ?? 0;
        if (
          student.transportFeeEffectiveFromMonth &&
          student.transportPriorMonthlyAmount !== undefined
        ) {
          const effIdx = monthOrder.indexOf(student.transportFeeEffectiveFromMonth);
          if (effIdx !== -1 && curIdx < effIdx) {
            base = student.transportPriorMonthlyAmount;
          }
        }
        const amt = override?.cellOverrides?.[cellKey] ?? base;
        if (amt > 0) {
          items.push({
            cellKey,
            headType: 'TRANSPORT',
            label: `Transport (${month})`,
            monthCode: month,
            amountRs: amt,
            paidRs: 0,
            dueRs: amt,
          });
        }
      }
    }
  }

  for (const exam of structure?.examFees ?? []) {
    const cellKey = `EXAM_${exam.id}`;
    const amt = override?.cellOverrides?.[cellKey] ?? exam.amountRs;
    if (amt > 0) {
      items.push({
        cellKey,
        headType: 'EXAM',
        label: exam.name,
        monthCode: exam.dueMonth,
        amountRs: amt,
        paidRs: 0,
        dueRs: amt,
      });
    }
  }

  const activeReceipts = receipts.filter(
    (r) => r.studentId === student.id && r.status === 'ISSUED'
  );

  // Track paid amounts against scheduled cellKeys + total concessions
  let totalPaidOnScheduled = 0;
  let totalConcessionRs = 0;
  let totalAmountPaid = 0;

  for (const rec of activeReceipts) {
    totalAmountPaid += rec.amountPaid;
    totalConcessionRs += rec.concessionAmount;
    for (const line of rec.lineItems) {
      const target = items.find((i) => i.cellKey === line.cellKey);
      if (target) {
        target.paidRs += line.amountRs;
        totalPaidOnScheduled += line.amountRs;
      }
    }
  }

  // Handle unallocated balance / partial payment difference gracefully
  for (const item of items) {
    item.dueRs = Math.max(0, item.amountRs - item.paidRs);
  }

  const totalChargedRs = items.reduce((acc, i) => acc + i.amountRs, 0);
  // Effective due subtracts total amount paid + concessions across scheduled items
  const rawRemaining = totalChargedRs - (totalPaidOnScheduled > 0 ? Math.min(totalChargedRs, totalAmountPaid + totalConcessionRs) : 0);
  const totalDueRs = Math.max(0, Math.min(items.reduce((acc, i) => acc + i.dueRs, 0), rawRemaining));

  return {
    student,
    items,
    totalChargedRs,
    totalPaidRs: totalAmountPaid,
    totalConcessionRs,
    totalDueRs,
    receiptCount: activeReceipts.length,
  };
}

// =============================================================================
// 6. STOCK & INVENTORY ENGINE (Phase 11)
// =============================================================================
export function computeStockBalances(
  catalogue: OptionalFeeItem[],
  transactions: StockTransaction[],
  receipts: FeeReceipt[]
): Array<{
  item: OptionalFeeItem;
  stockInQty: number;
  issuedQty: number;
  adjustmentQty: number;
  currentQty: number;
  isLowStock: boolean;
}> {
  return catalogue.map((item) => {
    const itemTxs = transactions.filter((tx) => tx.itemId === item.id);
    const stockInQty = itemTxs
      .filter((tx) => tx.txType === 'STOCK_IN')
      .reduce((acc, tx) => acc + tx.quantityDelta, 0);
    const adjustmentQty = itemTxs
      .filter((tx) => tx.txType === 'ADJUSTMENT')
      .reduce((acc, tx) => acc + tx.quantityDelta, 0);

    const issuedQty = receipts
      .filter((r) => r.status === 'ISSUED')
      .reduce((acc, r) => {
        const lineQty = r.lineItems
          .filter((li) => li.optionalItemId === item.id || li.label === item.name)
          .reduce((la, li) => la + (li.quantity ?? 1), 0);
        return acc + lineQty;
      }, 0);

    const baseQty = item.stockQty ?? 0;
    const currentQty = Math.max(0, baseQty + stockInQty + adjustmentQty - issuedQty);
    const threshold = item.lowStockThreshold ?? 5;
    return {
      item,
      stockInQty,
      issuedQty,
      adjustmentQty,
      currentQty,
      isLowStock: (item.trackStock ?? true) && currentQty <= threshold,
    };
  });
}

// =============================================================================
// 7. CASH BOOK ENGINE (Phase 10)
// =============================================================================
export interface UnifiedCashFlowLine {
  id: string;
  dateIso: string;
  direction: 'IN' | 'OUT';
  source: 'FEE_RECEIPT' | 'SALARY' | 'MANUAL_INCOME' | 'MANUAL_EXPENSE';
  category: string;
  description: string;
  amount: number;
  paymentMode: string;
}

export function buildUnifiedCashBook(params: {
  manualEntries: CashBookEntry[];
  receipts: FeeReceipt[];
  paidSalaries: Array<{
    id: string;
    paidDateIso: string;
    staffName: string;
    designation: string;
    netPayableRs: number;
    paymentMode: string;
  }>;
}): UnifiedCashFlowLine[] {
  const lines: UnifiedCashFlowLine[] = [];

  for (const e of params.manualEntries) {
    if (e.status !== 'ACTIVE') continue;
    lines.push({
      id: e.id,
      dateIso: e.dateIso,
      direction: e.entryType === 'OTHER_INCOME' ? 'IN' : 'OUT',
      source: e.entryType === 'OTHER_INCOME' ? 'MANUAL_INCOME' : 'MANUAL_EXPENSE',
      category: e.category,
      description: e.note || e.category,
      amount: e.amount,
      paymentMode: e.paymentMode,
    });
  }

  for (const r of params.receipts) {
    if (r.status !== 'ISSUED') continue;
    lines.push({
      id: `fee_${r.id}`,
      dateIso: r.receiptDateIso,
      direction: 'IN',
      source: 'FEE_RECEIPT',
      category: 'Fee Collection',
      description: `${r.receiptNumber} · ${r.studentName} (${r.className}-${r.section})`,
      amount: r.amountPaid,
      paymentMode: r.paymentMode,
    });
  }

  for (const s of params.paidSalaries) {
    lines.push({
      id: `sal_${s.id}`,
      dateIso: s.paidDateIso,
      direction: 'OUT',
      source: 'SALARY',
      category: 'Staff Salary',
      description: `${s.staffName} (${s.designation})`,
      amount: s.netPayableRs,
      paymentMode: s.paymentMode,
    });
  }

  return lines.sort((a, b) => b.dateIso.localeCompare(a.dateIso));
}

// =============================================================================
// 8. STAFF SALARY ENGINE (Phase 12)
// =============================================================================
export function calculateStaffMonthlySalary(params: {
  profile: StaffSalaryProfile;
  yearMonth: string;
  rules: SalaryRuleConfig;
  attendanceDocs: TeacherAttendanceDoc[];
  advances: StaffSalaryAdvance[];
  manualAdjustmentRs?: number;
}): {
  workingDaysInMonth: number;
  presentDays: number;
  absentDays: number;
  onLeaveDays: number;
  halfDays: number;
  lateDays: number;
  freeLeavesApplied: number;
  unpaidAbsenceDays: number;
  perDayRateRs: number;
  totalAllowancesRs: number;
  grossEarningsRs: number;
  attendanceDeductionRs: number;
  totalFixedDeductionsRs: number;
  advanceDeductionRs: number;
  linkedAdvanceIds: string[];
  netPayableRs: number;
} {
  const { profile, yearMonth, rules, attendanceDocs, advances, manualAdjustmentRs = 0 } = params;
  const [y, m] = yearMonth.split('-').map(Number);
  const daysInMonth = y && m ? new Date(y, m, 0).getDate() : 30;
  const workingDaysInMonth = rules.perDayBasis === 'FIXED_30_DAYS' ? 30 : daysInMonth;

  const monthDocs = attendanceDocs.filter(
    (d) => d.teacherId === profile.staffId && d.date.startsWith(yearMonth)
  );
  const presentDays = monthDocs.filter((d) => d.status === 'PRESENT').length;
  const absentDays = monthDocs.filter((d) => d.status === 'ABSENT').length;
  const onLeaveDays = monthDocs.filter((d) => d.status === 'ON_LEAVE').length;
  const halfDays = monthDocs.filter((d) => d.status === 'HALF_DAY').length;
  const lateDays = 0;

  const totalAllowancesRs = profile.allowances.reduce((a, b) => a + b.amountRs, 0);
  const grossEarningsRs = profile.basicMonthlySalaryRs + totalAllowancesRs;
  const perDayRateRs =
    rules.fixedPerAbsentDayDeductionRs > 0
      ? rules.fixedPerAbsentDayDeductionRs
      : Math.round(grossEarningsRs / Math.max(1, workingDaysInMonth));

  const absenceUnits =
    absentDays + onLeaveDays + halfDays * rules.halfDayAbsenceWeight;
  const freeLeavesApplied = Math.min(rules.freeLeavesPerMonth, Math.floor(absenceUnits));
  const unpaidAbsenceDays = Math.max(0, absenceUnits - freeLeavesApplied);
  const attendanceDeductionRs = Math.round(unpaidAbsenceDays * perDayRateRs);

  const totalFixedDeductionsRs = profile.fixedDeductions.reduce((a, b) => a + b.amountRs, 0);

  let advanceDeductionRs = 0;
  const linkedAdvanceIds: string[] = [];
  for (const adv of advances) {
    if (adv.staffId !== profile.staffId || adv.status !== 'ACTIVE') continue;
    const balance = Math.max(0, adv.principalAmountRs - adv.repaidAmountRs);
    if (balance <= 0) continue;
    const due = Math.min(balance, adv.monthlyInstalmentRs || balance);
    if (due > 0) {
      advanceDeductionRs += due;
      linkedAdvanceIds.push(adv.id);
    }
  }

  const netPayableRs = Math.max(
    0,
    grossEarningsRs -
      attendanceDeductionRs -
      totalFixedDeductionsRs -
      advanceDeductionRs +
      manualAdjustmentRs
  );

  return {
    workingDaysInMonth,
    presentDays,
    absentDays,
    onLeaveDays,
    halfDays,
    lateDays,
    freeLeavesApplied,
    unpaidAbsenceDays,
    perDayRateRs,
    totalAllowancesRs,
    grossEarningsRs,
    attendanceDeductionRs,
    totalFixedDeductionsRs,
    advanceDeductionRs,
    linkedAdvanceIds,
    netPayableRs,
  };
}

// =============================================================================
// 9. BIRTHDAY MATCHER ENGINE (Phase 18 - handles Feb 29 on non-leap years)
// =============================================================================
export function parseDobMonthDay(dobRaw: string): { month: number; day: number } | null {
  const s = dobRaw.trim();
  if (!s) return null;
  // Support YYYY-MM-DD or DD-MM-YYYY or DD/MM/YYYY
  const iso = /^(\d{4})[-/](\d{1,2})[-/](\d{1,2})$/.exec(s);
  if (iso) {
    return { month: Number(iso[2]), day: Number(iso[3]) };
  }
  const dmy = /^(\d{1,2})[-/](\d{1,2})[-/](\d{4})$/.exec(s);
  if (dmy) {
    return { month: Number(dmy[2]), day: Number(dmy[1]) };
  }
  return null;
}

export function isLeapYear(year: number): boolean {
  return (year % 4 === 0 && year % 100 !== 0) || year % 400 === 0;
}

export function getBirthdayCelebrationDaysAway(
  dobRaw: string,
  refDate = new Date()
): number | null {
  const parsed = parseDobMonthDay(dobRaw);
  if (!parsed) return null;
  const year = refDate.getFullYear();
  const month = parsed.month;
  let day = parsed.day;
  if (month === 2 && day === 29 && !isLeapYear(year)) {
    day = 28;
  }
  const todayMid = new Date(year, refDate.getMonth(), refDate.getDate()).getTime();
  let target = new Date(year, month - 1, day).getTime();
  if (target < todayMid) {
    const nextYear = year + 1;
    let nextDay = parsed.day;
    if (month === 2 && nextDay === 29 && !isLeapYear(nextYear)) nextDay = 28;
    target = new Date(nextYear, month - 1, nextDay).getTime();
  }
  return Math.round((target - todayMid) / 86400000);
}
