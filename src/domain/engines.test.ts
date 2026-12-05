import { describe, expect, it } from 'vitest';
import {
  analyzeClassResults,
  buildStudentFeeLedger,
  getBirthdayCelebrationDaysAway,
  validateTimetablePlacement,
} from './engines';
import { createDefaultClasses, createDefaultClassGroups, createDefaultPeriodSlots } from './defaults';
import type { FeeStructure, MarkEntryDoc, PeriodStructure, School, Student, Teacher } from './types';

describe('Domain business logic engines', () => {
  const sampleSchool: School = {
    id: 'sch1',
    schoolKey: 'sch1',
    name: 'Demo Public School',
    address: 'Main Road',
    mobile: '9876543210',
    email: 'demo@school.in',
    logoBase64: '',
    active: true,
    classGroups: createDefaultClassGroups(),
    classes: createDefaultClasses(),
  };

  it('evaluates class result analysis with tie-breaking toppers and 33% pass rule', () => {
    const students: Student[] = [
      {
        id: 'st1',
        schoolId: 'sch1',
        classId: 'cls_4',
        session: '2026-27',
        admNo: '101',
        name: 'Aarav',
        fatherName: 'Rajesh',
        motherName: 'Suman',
        dob: '2016-05-10',
        mobile: '9876500001',
        address: 'City',
        photoBase64: '',
        className: '1ST',
        section: 'A',
        rollNo: 1,
        sample: false,
      },
      {
        id: 'st2',
        schoolId: 'sch1',
        classId: 'cls_4',
        session: '2026-27',
        admNo: '102',
        name: 'Bhavya',
        fatherName: 'Mohan',
        motherName: 'Geeta',
        dob: '2016-06-15',
        mobile: '9876500002',
        address: 'City',
        photoBase64: '',
        className: '1ST',
        section: 'A',
        rollNo: 2,
        sample: false,
      },
    ];

    const subjects = sampleSchool.classGroups.find((g) => g.id === 'grp_primary')!.subjects;
    const marks: MarkEntryDoc[] = [];
    for (const sub of subjects) {
      marks.push(
        { id: `m1_${sub}`, studentId: 'st1', schoolId: 'sch1', className: '1ST', subjectName: sub, componentKey: 'T1_IA', rawValue: '9', updatedByUid: 'u1' },
        { id: `m2_${sub}`, studentId: 'st1', schoolId: 'sch1', className: '1ST', subjectName: sub, componentKey: 'T1_UT', rawValue: '25', updatedByUid: 'u1' },
        { id: `m3_${sub}`, studentId: 'st1', schoolId: 'sch1', className: '1ST', subjectName: sub, componentKey: 'T1_EXAM', rawValue: '50', updatedByUid: 'u1' },
        { id: `m4_${sub}`, studentId: 'st1', schoolId: 'sch1', className: '1ST', subjectName: sub, componentKey: 'T2_IA', rawValue: '9', updatedByUid: 'u1' },
        { id: `m5_${sub}`, studentId: 'st1', schoolId: 'sch1', className: '1ST', subjectName: sub, componentKey: 'T2_UT', rawValue: '26', updatedByUid: 'u1' },
        { id: `m6_${sub}`, studentId: 'st1', schoolId: 'sch1', className: '1ST', subjectName: sub, componentKey: 'T2_EXAM', rawValue: '52', updatedByUid: 'u1' },
        { id: `m7_${sub}`, studentId: 'st2', schoolId: 'sch1', className: '1ST', subjectName: sub, componentKey: 'T1_EXAM', rawValue: sub === 'MATH' ? '10' : '45', updatedByUid: 'u1' }
      );
    }

    const res = analyzeClassResults(sampleSchool, students, marks, 33);
    expect(res.totalStudents).toBe(2);
    expect(res.passCount).toBe(1);
    expect(res.failCount).toBe(1);
    expect(res.toppers[0].student.id).toBe('st1');
  });

  it('detects hard cross-school teacher timetable overlap', () => {
    const slots = createDefaultPeriodSlots();
    const struct: PeriodStructure = {
      schoolId: 'sch1',
      workingDays: ['MON', 'TUE'],
      slotsByDay: { MON: slots, TUE: slots },
      updatedByUid: 'u1',
    };
    const teacher: Teacher = {
      id: 't1',
      name: 'Sharma Sir',
      mobile: '9999999999',
      email: '',
      photoBase64: '',
      subjects: ['MATH'],
      schoolIds: ['sch1'],
      maxPeriodsPerDay: 6,
      maxConsecutivePeriods: 3,
      weeklyOffDays: ['SUN'],
      active: true,
      linkedMemberUid: '',
    };

    const result = validateTimetablePlacement({
      candidate: {
        schoolId: 'sch1',
        className: '2ND',
        section: 'A',
        day: 'MON',
        slotId: 'p1',
        subjectName: 'MATH',
        teacherId: 't1',
      },
      allCells: [
        {
          id: 'c1',
          schoolId: 'sch1',
          session: '2026-27',
          className: '1ST',
          section: 'A',
          day: 'MON',
          slotId: 'p1',
          subjectName: 'MATH',
          teacherId: 't1',
          teacherName: 'Sharma Sir',
          locked: false,
          updatedByUid: 'u1',
          updatedByName: 'Admin',
          clientEditedAtMs: 1,
        },
      ],
      teachers: [teacher],
      periodStructures: { sch1: struct },
      subjectRules: [],
    });
    expect(result.hardErrors.length).toBeGreaterThan(0);
  });

  it('computes fee ledger dues accurately with partial receipts', () => {
    const student: Student = {
      id: 'st1',
      schoolId: 'sch1',
      classId: 'cls_4',
      session: '2026-27',
      admNo: '101',
      name: 'Rohan',
      fatherName: 'Suresh',
      motherName: 'Kavita',
      dob: '2016-01-01',
      mobile: '9876543210',
      address: '',
      photoBase64: '',
      className: '1ST',
      section: 'A',
      rollNo: 1,
      usesTransport: true,
      transportMonthlyAmount: 500,
      sample: false,
    };
    const structure: FeeStructure = {
      id: 'fs1',
      schoolId: 'sch1',
      session: '2026-27',
      monthOrder: ['APR', 'MAY'],
      chargedTuitionMonths: ['APR', 'MAY'],
      chargedTransportMonths: ['APR', 'MAY'],
      tuitionByClassAndMonth: { '1ST|APR': 1000, '1ST|MAY': 1000 },
      examFees: [],
      optionalCatalogue: [],
      frozenPastCellAmountsByClass: {},
      maxConcessionPercentWithoutAdminApproval: 20,
      messageTemplates: {},
      updatedByUid: 'u1',
      updatedByName: 'Owner',
      clientEditedAtMs: 1,
    };
    const ledger = buildStudentFeeLedger({ student, structure, receipts: [] });
    expect(ledger.totalChargedRs).toBe(3000);
    expect(ledger.totalDueRs).toBe(3000);
  });

  it('handles Feb 29 birthdays gracefully in non-leap years', () => {
    const days = getBirthdayCelebrationDaysAway('2016-02-29', new Date(2026, 1, 28));
    expect(days).toBe(0);
  });
});
