import React, { useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  Calendar,
  Check,
  Plus,
  Sparkles,
} from 'lucide-react';
import { doc, serverTimestamp, writeBatch } from 'firebase/firestore';
import { db } from '../../lib/firebase';
import { useOrg } from '../../store/OrgContext';
import {
  fetchCollectionList,
  makeSafeId,
  saveTermInfoEntry,
  writeGenericDoc,
  type ClassAssignment,
  type PeriodStructure,
  type SchoolCalendar,
  type StudentAttendance,
  type SubjectRule,
  type Substitution,
  type Teacher,
  type TeacherAttendanceDoc,
  type TeacherLeave,
  type TimetableCell,
} from '../../store/firestoreRepo';
import {
  createDefaultPeriodSlots,
  dateToEpochDay,
  DAY_LABELS,
  getDayCodeFromDate,
  todayIsoDate,
  WORKING_DAYS_DEFAULT,
} from '../../domain/defaults';
import {
  autoGenerateTimetableDraft,
  calculateStudentAttendanceSummaryFromDocs,
  rankSubstituteTeachers,
  validateTimetablePlacement,
} from '../../domain/engines';
import type { DayCode, StudentAttendanceCode, TeacherAttendanceStatus } from '../../domain/types';
import {
  Button,
  Card,
  Input,
  Modal,
  SectionHeader,
  Select,
  StatusDot,
} from '../../components/ui/Primitives';

export const StudentAttendanceView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, activeSession, students, termInfo, canEdit, showToast } = useOrg();
  const editable = canEdit('attendance');
  const classes = activeSchool?.classes ?? [];
  const [selectedClass, setSelectedClass] = useState(classes[0]?.name || '');
  const [selectedSection, setSelectedSection] = useState('A');
  const [dateIso, setDateIso] = useState(todayIsoDate());
  const [tab, setTab] = useState<'DAILY' | 'CALENDAR' | 'LOW'>('DAILY');
  const [docs, setDocs] = useState<StudentAttendance[]>([]);
  const [calendar, setCalendar] = useState<SchoolCalendar | null>(null);
  const [draftEntries, setDraftEntries] = useState<Record<string, StudentAttendanceCode>>({});

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const [attDocs, cals] = await Promise.all([
      fetchCollectionList<StudentAttendance>(['organisations', activeOrgId, 'studentAttendance'], activeSchool.id),
      fetchCollectionList<SchoolCalendar>(['organisations', activeOrgId, 'schoolCalendars'], activeSchool.id),
    ]);
    setDocs(attDocs.filter((d) => d.session === activeSession));
    setCalendar(cals.find((c) => c.session === activeSession) ?? null);
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id, activeSession]);

  const classStudents = useMemo(
    () =>
      students
        .filter((s) => (s.status ?? 'ACTIVE') === 'ACTIVE' && s.className === selectedClass && s.section === selectedSection)
        .sort((a, b) => a.rollNo - b.rollNo),
    [students, selectedClass, selectedSection]
  );

  useEffect(() => {
    const existing = docs.find(
      (d) => d.className === selectedClass && d.section === selectedSection && d.date === dateIso
    );
    const next: Record<string, StudentAttendanceCode> = {};
    for (const s of classStudents) {
      next[s.id] = existing?.entries?.[s.id] ?? 'P';
    }
    setDraftEntries(next);
  }, [docs, selectedClass, selectedSection, dateIso, classStudents]);

  const handleSaveRoll = async () => {
    if (!activeOrgId || !activeSchool || !authUser) return;
    const existing = docs.find(
      (d) => d.className === selectedClass && d.section === selectedSection && d.date === dateIso
    );
    const docId =
      existing?.id ||
      `att_${activeSchool.id}_${activeSession}_${selectedClass}_${selectedSection}_${dateIso}`.replace(/[^a-zA-Z0-9_-]/g, '_');

    const vals = Object.values(draftEntries);
    const now = Date.now();
    await writeGenericDoc(
      ['organisations', activeOrgId, 'studentAttendance', docId],
      {
        schoolId: activeSchool.id,
        session: activeSession,
        className: selectedClass,
        section: selectedSection,
        date: dateIso,
        dateEpochDay: dateToEpochDay(dateIso),
        entries: draftEntries,
        presentCount: vals.filter((v) => v === 'P').length,
        absentCount: vals.filter((v) => v === 'A').length,
        leaveCount: vals.filter((v) => v === 'L').length,
        lateCount: vals.filter((v) => v === 'LT').length,
        halfDayCount: vals.filter((v) => v === 'H').length,
        totalStudents: classStudents.length,
        updatedByUid: authUser.uid,
        updatedByName: activeMember?.name || 'Teacher',
        clientEditedAtMs: now,
      },
      !existing
    );

    if (activeSchool.autoFillReportAttendance !== false) {
      const updatedDocs = existing
        ? docs.map((d) => (d.id === existing.id ? { ...d, entries: draftEntries } : d))
        : [
            ...docs,
            {
              id: docId,
              schoolId: activeSchool.id,
              session: activeSession,
              className: selectedClass,
              section: selectedSection,
              date: dateIso,
              dateEpochDay: dateToEpochDay(dateIso),
              entries: draftEntries,
              presentCount: 0,
              absentCount: 0,
              leaveCount: 0,
              lateCount: 0,
              halfDayCount: 0,
              totalStudents: classStudents.length,
              updatedByUid: authUser.uid,
              updatedByName: '',
              clientEditedAtMs: now,
            },
          ];
      for (const st of classStudents) {
        const sum = calculateStudentAttendanceSummaryFromDocs({
          studentId: st.id,
          docs: updatedDocs,
          calendar: calendar ?? undefined,
        });
        const t1 = termInfo.find((t) => t.studentId === st.id && t.termNo === 1);
        if (!t1?.attendanceManualOverride) {
          await saveTermInfoEntry({
            orgId: activeOrgId,
            schoolId: activeSchool.id,
            studentId: st.id,
            termNo: 1,
            daysPresent: sum.t1Present,
            workingDays: sum.t1Working,
            remarks: t1?.remarks ?? '',
            promotedTo: t1?.promotedTo ?? '',
            reportDate: t1?.reportDate ?? '',
            attendanceManualOverride: false,
            actorUid: authUser.uid,
            existsAlready: Boolean(t1),
          });
        }
      }
    }

    showToast('Attendance saved.');
    refresh();
  };

  const lowAttendanceRows = useMemo(() => {
    return classStudents
      .map((st) => ({
        student: st,
        summary: calculateStudentAttendanceSummaryFromDocs({
          studentId: st.id,
          docs,
          calendar: calendar ?? undefined,
        }),
      }))
      .filter((r) => r.summary.totalWorking > 0 && r.summary.percentage < 75);
  }, [classStudents, docs, calendar]);

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Student Attendance"
        subtitle="Daily P/A/L/LT/H roll call, school calendar & low-attendance alert (<75%)"
        actions={
          <div className="flex gap-2">
            <Button size="sm" variant={tab === 'DAILY' ? 'primary' : 'outline'} onClick={() => setTab('DAILY')}>Daily Roll</Button>
            <Button size="sm" variant={tab === 'CALENDAR' ? 'primary' : 'outline'} onClick={() => setTab('CALENDAR')}>Calendar</Button>
            <Button size="sm" variant={tab === 'LOW' ? 'primary' : 'outline'} onClick={() => setTab('LOW')}>Low Attendance ({lowAttendanceRows.length})</Button>
          </div>
        }
      />

      {tab === 'DAILY' && (
        <>
          <Card className="p-4 flex flex-wrap items-end gap-3">
            <div className="w-40">
              <Select label="Class" value={selectedClass} onChange={(e) => setSelectedClass(e.target.value)}>
                {classes.map((c) => <option key={c.id} value={c.name}>{c.name}</option>)}
              </Select>
            </div>
            <div className="w-28">
              <Select label="Section" value={selectedSection} onChange={(e) => setSelectedSection(e.target.value)}>
                <option value="A">A</option>
                <option value="B">B</option>
              </Select>
            </div>
            <div className="w-44">
              <Input label="Date" type="date" value={dateIso} onChange={(e) => setDateIso(e.target.value)} />
            </div>
            {editable && classStudents.length > 0 && (
              <div className="ml-auto flex gap-2">
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => {
                    const next: Record<string, StudentAttendanceCode> = {};
                    classStudents.forEach((s) => (next[s.id] = 'P'));
                    setDraftEntries(next);
                  }}
                >
                  All Present
                </Button>
                <Button size="sm" onClick={handleSaveRoll}>
                  <Check className="w-4 h-4" />Save Attendance
                </Button>
              </div>
            )}
          </Card>

          <Card className="overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
                <tr><th className="px-4 py-3">Roll</th><th className="px-4 py-3">Student</th><th className="px-4 py-3">Status</th></tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {classStudents.map((st) => {
                  const code = draftEntries[st.id] ?? 'P';
                  return (
                    <tr key={st.id}>
                      <td className="px-4 py-2 font-mono-tabular">{st.rollNo}</td>
                      <td className="px-4 py-2 font-medium">{st.name}</td>
                      <td className="px-4 py-2 flex gap-1.5">
                        {(['P', 'A', 'L', 'LT', 'H'] as StudentAttendanceCode[]).map((opt) => (
                          <button
                            key={opt}
                            type="button"
                            disabled={!editable}
                            onClick={() => setDraftEntries({ ...draftEntries, [st.id]: opt })}
                            className={`px-2.5 py-1 rounded text-xs font-semibold border cursor-pointer ${
                              code === opt
                                ? opt === 'P'
                                  ? 'bg-emerald-600 text-white border-emerald-600'
                                  : opt === 'A'
                                  ? 'bg-rose-600 text-white border-rose-600'
                                  : 'bg-[#0E4A6F] text-white border-[#0E4A6F]'
                                : 'border-slate-300 dark:border-slate-700 text-slate-600 dark:text-slate-300'
                            }`}
                          >
                            {opt}
                          </button>
                        ))}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </Card>
        </>
      )}

      {tab === 'CALENDAR' && (
        <Card className="p-5 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="font-semibold text-sm">Academic Term Dates & Holidays ({activeSession})</h3>
              <p className="text-xs text-slate-500">Used to split Term-I and Term-II attendance counts on report cards</p>
            </div>
            {editable && activeOrgId && activeSchool && authUser && (
              <Button
                size="sm"
                onClick={async () => {
                  const id = `cal_${activeSchool.id}_${activeSession}`.replace(/[^a-zA-Z0-9_-]/g, '_');
                  const y = activeSession.slice(0, 4);
                  await writeGenericDoc(
                    ['organisations', activeOrgId, 'schoolCalendars', id],
                    {
                      schoolId: activeSchool.id,
                      session: activeSession,
                      workingDays: WORKING_DAYS_DEFAULT,
                      holidays: calendar?.holidays ?? [],
                      halfWorkingDays: calendar?.halfWorkingDays ?? [],
                      workingDayExceptions: calendar?.workingDayExceptions ?? [],
                      term1StartDate: `${y}-04-01`,
                      term1EndDate: `${y}-09-30`,
                      term2StartDate: `${y}-10-01`,
                      term2EndDate: `${Number(y) + 1}-03-31`,
                      updatedByUid: authUser.uid,
                    },
                    !calendar
                  );
                  showToast('School calendar saved.');
                  refresh();
                }}
              >
                <Calendar className="w-3.5 h-3.5" />Initialize Default Calendar
              </Button>
            )}
          </div>
          {calendar && (
            <div className="text-xs text-slate-600 dark:text-slate-300 grid grid-cols-2 gap-3">
              <div>Term-I: {calendar.term1StartDate} to {calendar.term1EndDate}</div>
              <div>Term-II: {calendar.term2StartDate} to {calendar.term2EndDate}</div>
            </div>
          )}
        </Card>
      )}

      {tab === 'LOW' && (
        <Card className="p-4">
          {lowAttendanceRows.length === 0 ? (
            <div className="text-sm text-slate-500">No students below 75% attendance in selected class.</div>
          ) : (
            <div className="space-y-2 text-sm">
              {lowAttendanceRows.map((r) => (
                <div key={r.student.id} className="flex justify-between border-b pb-2">
                  <span>{r.student.name} ({r.student.className}-{r.student.section})</span>
                  <span className="font-mono-tabular text-rose-600 font-semibold">
                    {r.summary.totalPresent}/{r.summary.totalWorking} ({r.summary.percentage}%)
                  </span>
                </div>
              ))}
            </div>
          )}
        </Card>
      )}
    </div>
  );
};

export const TimetableView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, activeSession, teachers, canEdit, showToast } = useOrg();
  const editable = canEdit('timetable');
  const [tab, setTab] = useState<'CLASS_GRID' | 'TEACHER_GRID' | 'FREE_PERIODS' | 'LEAVES' | 'SUBS'>('CLASS_GRID');
  const [cells, setCells] = useState<TimetableCell[]>([]);
  const [periodStruct, setPeriodStruct] = useState<PeriodStructure | null>(null);
  const [assignments, setAssignments] = useState<ClassAssignment[]>([]);
  const [rules, setRules] = useState<SubjectRule[]>([]);
  const [leaves, setLeaves] = useState<TeacherLeave[]>([]);
  const [subs, setSubs] = useState<Substitution[]>([]);

  const classes = activeSchool?.classes ?? [];
  const [selectedClass, setSelectedClass] = useState(classes[0]?.name || '');
  const [selectedSection, setSelectedSection] = useState('A');
  const [selectedTeacherId, setSelectedTeacherId] = useState('');
  const [freeDay, setFreeDay] = useState<DayCode>('MON');

  // Cell editor modal
  const [editSlot, setEditSlot] = useState<{ day: DayCode; slotId: string; label: string } | null>(null);
  const [cellSubject, setCellSubject] = useState('');
  const [cellTeacherId, setCellTeacherId] = useState('');
  const [cellLocked, setCellLocked] = useState(false);

  // Leave modal
  const [leaveOpen, setLeaveOpen] = useState(false);
  const [leaveTeacherId, setLeaveTeacherId] = useState('');
  const [leaveStart, setLeaveStart] = useState(todayIsoDate());
  const [leaveEnd, setLeaveEnd] = useState(todayIsoDate());
  const [leaveReason, setLeaveReason] = useState('CASUAL_LEAVE');

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const [allCells, structs, clsAssigns, sRules, tLeaves, tSubs] = await Promise.all([
      fetchCollectionList<TimetableCell>(['organisations', activeOrgId, 'timetableCells']),
      fetchCollectionList<PeriodStructure>(['organisations', activeOrgId, 'periodStructures']),
      fetchCollectionList<ClassAssignment>(['organisations', activeOrgId, 'classAssignments'], activeSchool.id),
      fetchCollectionList<SubjectRule>(['organisations', activeOrgId, 'subjectRules'], activeSchool.id),
      fetchCollectionList<TeacherLeave>(['organisations', activeOrgId, 'teacherLeaves']),
      fetchCollectionList<Substitution>(['organisations', activeOrgId, 'substitutions'], activeSchool.id),
    ]);
    setCells(allCells.filter((c) => c.session === activeSession));
    const foundStruct = structs.find((s) => s.schoolId === activeSchool.id);
    setPeriodStruct(
      foundStruct ?? {
        schoolId: activeSchool.id,
        workingDays: WORKING_DAYS_DEFAULT,
        slotsByDay: Object.fromEntries(WORKING_DAYS_DEFAULT.map((d) => [d, createDefaultPeriodSlots()])),
        updatedByUid: authUser?.uid || '',
      }
    );
    setAssignments(clsAssigns);
    setRules(sRules);
    setLeaves(tLeaves);
    setSubs(tSubs);
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id, activeSession]);

  const schoolCells = useMemo(
    () => cells.filter((c) => c.schoolId === activeSchool?.id),
    [cells, activeSchool?.id]
  );

  const periodStructsMap = useMemo(() => {
    const m: Record<string, PeriodStructure> = {};
    if (activeSchool && periodStruct) m[activeSchool.id] = periodStruct;
    return m;
  }, [activeSchool, periodStruct]);

  const conflictCheck = useMemo(() => {
    if (!editSlot || !activeSchool) return { hardErrors: [], softWarnings: [] };
    return validateTimetablePlacement({
      candidate: {
        schoolId: activeSchool.id,
        className: selectedClass,
        section: selectedSection,
        day: editSlot.day,
        slotId: editSlot.slotId,
        subjectName: cellSubject,
        teacherId: cellTeacherId,
      },
      allCells: cells,
      teachers,
      periodStructures: periodStructsMap,
      subjectRules: rules,
    });
  }, [editSlot, activeSchool, selectedClass, selectedSection, cellSubject, cellTeacherId, cells, teachers, periodStructsMap, rules]);

  const handleSaveCell = async () => {
    if (!editSlot || !activeOrgId || !activeSchool || !authUser || conflictCheck.hardErrors.length > 0) return;
    const tr = teachers.find((t) => t.id === cellTeacherId);
    const id = `tt_${activeSchool.id}_${activeSession}_${selectedClass}_${selectedSection}_${editSlot.day}_${editSlot.slotId}`.replace(
      /[^a-zA-Z0-9_-]/g,
      '_'
    );
    const existing = schoolCells.find(
      (c) => c.className === selectedClass && c.section === selectedSection && c.day === editSlot.day && c.slotId === editSlot.slotId
    );
    await writeGenericDoc(
      ['organisations', activeOrgId, 'timetableCells', existing?.id || id],
      {
        schoolId: activeSchool.id,
        session: activeSession,
        className: selectedClass,
        section: selectedSection,
        day: editSlot.day,
        slotId: editSlot.slotId,
        subjectName: cellSubject || 'GENERAL',
        teacherId: cellTeacherId,
        teacherName: tr?.name || '',
        locked: cellLocked,
        updatedByUid: authUser.uid,
        updatedByName: activeMember?.name || 'Admin',
        clientEditedAtMs: Date.now(),
      },
      !existing
    );
    showToast('Timetable slot updated.');
    setEditSlot(null);
    refresh();
  };

  const handleAutoGenerate = async () => {
    if (!activeOrgId || !activeSchool || !periodStruct || !authUser) return;
    if (assignments.length === 0) {
      showToast('Configure Class Subject Assignments in Teachers & Periods first.');
      return;
    }
    const { generatedCells, unplaced } = autoGenerateTimetableDraft({
      schoolId: activeSchool.id,
      session: activeSession,
      assignments,
      existingCells: schoolCells,
      periodStructure: periodStruct,
      teachers,
      allOrgCells: cells,
      periodStructuresBySchool: periodStructsMap,
      subjectRules: rules,
      actorUid: authUser.uid,
      actorName: activeMember?.name || 'Admin',
    });

    const batch = writeBatch(db);
    for (const c of generatedCells) {
      batch.set(doc(db, 'organisations', activeOrgId, 'timetableCells', c.id), {
        ...c,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    }
    await batch.commit();
    showToast(
      unplaced.length === 0
        ? `Auto-generated ${generatedCells.length} timetable cells.`
        : `Generated ${generatedCells.length} cells (${unplaced.length} could not fit constraints).`
    );
    refresh();
  };

  const workingDays = periodStruct?.workingDays ?? WORKING_DAYS_DEFAULT;
  const slots = periodStruct?.slotsByDay?.[workingDays[0]] ?? createDefaultPeriodSlots();

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Timetable, Leaves & Substitutions"
        subtitle="Cross-school conflict validation, Auto-Generate, Free Periods & Leave Substitutions"
        actions={
          <div className="flex flex-wrap gap-2">
            {(['CLASS_GRID', 'TEACHER_GRID', 'FREE_PERIODS', 'LEAVES', 'SUBS'] as const).map((tKey) => (
              <Button key={tKey} size="sm" variant={tab === tKey ? 'primary' : 'outline'} onClick={() => setTab(tKey)}>
                {tKey.replace('_', ' ')}
              </Button>
            ))}
            {editable && (
              <Button size="sm" variant="secondary" onClick={handleAutoGenerate}>
                <Sparkles className="w-3.5 h-3.5" />Auto-Generate
              </Button>
            )}
          </div>
        }
      />

      {tab === 'CLASS_GRID' && (
        <>
          <Card className="p-4 flex flex-wrap gap-3">
            <div className="w-40">
              <Select label="Class" value={selectedClass} onChange={(e) => setSelectedClass(e.target.value)}>
                {classes.map((c) => <option key={c.id} value={c.name}>{c.name}</option>)}
              </Select>
            </div>
            <div className="w-28">
              <Select label="Section" value={selectedSection} onChange={(e) => setSelectedSection(e.target.value)}>
                <option value="A">A</option>
                <option value="B">B</option>
              </Select>
            </div>
          </Card>

          <Card className="overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] uppercase text-slate-500">
                <tr>
                  <th className="px-3 py-3">Period</th>
                  {workingDays.map((d) => <th key={d} className="px-3 py-3 text-center">{DAY_LABELS[d].short}</th>)}
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {slots.map((slot) => (
                  <tr key={slot.slotId} className={slot.isBreak ? 'bg-slate-50/70 dark:bg-slate-900/40' : ''}>
                    <td className="px-3 py-2 font-medium whitespace-nowrap">
                      <div>{slot.label}</div>
                      <div className="text-[11px] font-mono-tabular text-slate-500">{slot.startTime}–{slot.endTime}</div>
                    </td>
                    {workingDays.map((day) => {
                      if (slot.isBreak) {
                        return <td key={day} className="px-2 py-2 text-center text-slate-400">RECESS</td>;
                      }
                      const cell = schoolCells.find(
                        (c) => c.className === selectedClass && c.section === selectedSection && c.day === day && c.slotId === slot.slotId
                      );
                      return (
                        <td key={day} className="px-2 py-2 text-center">
                          <button
                            type="button"
                            disabled={!editable}
                            onClick={() => {
                              setEditSlot({ day, slotId: slot.slotId, label: slot.label });
                              setCellSubject(cell?.subjectName || '');
                              setCellTeacherId(cell?.teacherId || teachers[0]?.id || '');
                              setCellLocked(Boolean(cell?.locked));
                            }}
                            className="w-full rounded-lg border border-slate-200 dark:border-slate-700 p-2 hover:border-[#0E4A6F] text-left cursor-pointer"
                          >
                            {cell ? (
                              <>
                                <div className="font-semibold text-[#0E4A6F] dark:text-sky-300 truncate">{cell.subjectName}</div>
                                <div className="text-[11px] text-slate-500 truncate">{cell.teacherName || 'Unassigned'}</div>
                              </>
                            ) : (
                              <span className="text-slate-400">+ Assign</span>
                            )}
                          </button>
                        </td>
                      );
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
          </Card>
        </>
      )}

      {tab === 'TEACHER_GRID' && (
        <Card className="p-4 space-y-4">
          <div className="w-60">
            <Select label="Teacher" value={selectedTeacherId || teachers[0]?.id || ''} onChange={(e) => setSelectedTeacherId(e.target.value)}>
              {teachers.map((tr) => <option key={tr.id} value={tr.id}>{tr.name}</option>)}
            </Select>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-3 text-xs">
            {workingDays.map((d) => {
              const tid = selectedTeacherId || teachers[0]?.id;
              const dayCells = cells.filter((c) => c.teacherId === tid && c.day === d);
              return (
                <div key={d} className="rounded-lg border border-slate-200 dark:border-slate-800 p-3">
                  <div className="font-semibold mb-2">{DAY_LABELS[d].en}</div>
                  {dayCells.length === 0 ? (
                    <div className="text-slate-400">Free all day</div>
                  ) : (
                    dayCells.map((c) => (
                      <div key={c.id} className="py-1 border-b border-slate-100 dark:border-slate-800 last:border-0">
                        <span className="font-mono-tabular">{c.slotId}</span> · {c.className}-{c.section} ({c.subjectName})
                      </div>
                    ))
                  )}
                </div>
              );
            })}
          </div>
        </Card>
      )}

      {tab === 'FREE_PERIODS' && (
        <Card className="p-4 space-y-4">
          <div className="w-44">
            <Select label="Day" value={freeDay} onChange={(e) => setFreeDay(e.target.value as DayCode)}>
              {workingDays.map((d) => <option key={d} value={d}>{DAY_LABELS[d].en}</option>)}
            </Select>
          </div>
          <div className="space-y-2 text-xs">
            {slots.filter((s) => !s.isBreak).map((slot) => {
              const busyIds = new Set(cells.filter((c) => c.day === freeDay && c.slotId === slot.slotId).map((c) => c.teacherId));
              const freeTeachers = teachers.filter((tr) => tr.active && !busyIds.has(tr.id));
              return (
                <div key={slot.slotId} className="flex flex-wrap items-center justify-between border-b pb-2">
                  <span className="font-semibold">{slot.label} ({slot.startTime}–{slot.endTime})</span>
                  <span className="text-slate-600 dark:text-slate-300">
                    Free: {freeTeachers.map((t) => t.name).join(', ') || 'None'}
                  </span>
                </div>
              );
            })}
          </div>
        </Card>
      )}

      {tab === 'LEAVES' && (
        <div className="space-y-4">
          <div className="flex justify-end">
            <Button size="sm" onClick={() => { setLeaveTeacherId(teachers[0]?.id || ''); setLeaveOpen(true); }}>
              <Plus className="w-4 h-4" />Apply Teacher Leave
            </Button>
          </div>
          <Card className="overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
                <tr><th className="px-4 py-3">Teacher</th><th className="px-4 py-3">Dates</th><th className="px-4 py-3">Type</th><th className="px-4 py-3">Status</th><th className="px-4 py-3 text-right">Action</th></tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {leaves.map((lv) => (
                  <tr key={lv.id}>
                    <td className="px-4 py-2.5 font-medium">{lv.teacherName}</td>
                    <td className="px-4 py-2.5 font-mono-tabular text-xs">{lv.startDate} to {lv.endDate}</td>
                    <td className="px-4 py-2.5 text-xs">{lv.reasonType}</td>
                    <td className="px-4 py-2.5"><StatusDot tone={lv.status === 'APPROVED' ? 'emerald' : lv.status === 'REJECTED' ? 'rose' : 'amber'} label={lv.status} /></td>
                    <td className="px-4 py-2.5 text-right space-x-2">
                      {editable && lv.status === 'PENDING' && (
                        <>
                          <Button
                            size="sm"
                            variant="secondary"
                            onClick={async () => {
                              if (!activeOrgId || !authUser) return;
                              await writeGenericDoc(
                                ['organisations', activeOrgId, 'teacherLeaves', lv.id],
                                { status: 'APPROVED', approvedByUid: authUser.uid, approvedByName: activeMember?.name || 'Admin', approvedAtMs: Date.now(), updatedByUid: authUser.uid, updatedByName: activeMember?.name || 'Admin', clientEditedAtMs: Date.now() },
                                false
                              );
                              refresh();
                            }}
                          >
                            Approve
                          </Button>
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={async () => {
                              if (!activeOrgId || !authUser) return;
                              await writeGenericDoc(
                                ['organisations', activeOrgId, 'teacherLeaves', lv.id],
                                { status: 'REJECTED', approvedByUid: authUser.uid, approvedByName: activeMember?.name || 'Admin', approvedAtMs: Date.now(), updatedByUid: authUser.uid, updatedByName: activeMember?.name || 'Admin', clientEditedAtMs: Date.now() },
                                false
                              );
                              refresh();
                            }}
                          >
                            Reject
                          </Button>
                        </>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </Card>
        </div>
      )}

      {tab === 'SUBS' && (
        <Card className="p-5 space-y-4">
          <div className="text-sm font-semibold">Today&apos;s Substitutions ({todayIsoDate()})</div>
          {(() => {
            const today = todayIsoDate();
            const day = getDayCodeFromDate(today);
            const absentTeacherIds = new Set(
              leaves.filter((l) => l.status === 'APPROVED' && l.startDate <= today && l.endDate >= today).map((l) => l.teacherId)
            );
            const impacted = schoolCells.filter((c) => c.day === day && absentTeacherIds.has(c.teacherId));
            if (impacted.length === 0) {
              return <div className="text-sm text-slate-500">No approved teacher leaves affecting today&apos;s timetable ({day}).</div>;
            }
            return impacted.map((cell) => {
              const slot = slots.find((s) => s.slotId === cell.slotId);
              const ranked = slot
                ? rankSubstituteTeachers({
                    schoolId: activeSchool?.id || '',
                    day,
                    dateIso: today,
                    targetSlot: slot,
                    subjectName: cell.subjectName,
                    absentTeacherId: cell.teacherId,
                    teachers,
                    allOrgCells: cells,
                    leaves,
                    periodStructures: periodStructsMap,
                  })
                : [];
              const existingSub = subs.find(
                (s) => s.date === today && s.className === cell.className && s.section === cell.section && s.slotId === cell.slotId
              );
              return (
                <div key={cell.id} className="flex flex-wrap items-center justify-between gap-3 border-b pb-3 text-sm">
                  <div>
                    <div className="font-semibold">{cell.className}-{cell.section} · {cell.subjectName} ({slot?.label})</div>
                    <div className="text-xs text-slate-500">Absent: {cell.teacherName}</div>
                  </div>
                  {existingSub ? (
                    <span className="text-xs font-semibold text-emerald-600">Assigned: {existingSub.substituteTeacherName}</span>
                  ) : (
                    editable && (
                      <div className="flex gap-2">
                        {ranked.slice(0, 2).map((cand) => (
                          <Button
                            key={cand.teacher.id}
                            size="sm"
                            variant={cand.free ? 'secondary' : 'outline'}
                            onClick={async () => {
                              if (!activeOrgId || !activeSchool || !authUser || !slot) return;
                              await writeGenericDoc(
                                ['organisations', activeOrgId, 'substitutions', makeSafeId('sub')],
                                {
                                  date: today,
                                  day,
                                  schoolId: activeSchool.id,
                                  session: activeSession,
                                  className: cell.className,
                                  section: cell.section,
                                  slotId: cell.slotId,
                                  slotLabel: slot.label,
                                  startMinutes: slot.startMinutes,
                                  endMinutes: slot.endMinutes,
                                  subjectName: cell.subjectName,
                                  absentTeacherId: cell.teacherId,
                                  absentTeacherName: cell.teacherName,
                                  leaveId: '',
                                  substituteTeacherId: cand.teacher.id,
                                  substituteTeacherName: cand.teacher.name,
                                  overrideUsed: !cand.free,
                                  overrideReason: cand.free ? '' : cand.reason || 'Manual',
                                  updatedByUid: authUser.uid,
                                  updatedByName: activeMember?.name || 'Admin',
                                  clientEditedAtMs: Date.now(),
                                },
                                true
                              );
                              showToast(`Assigned ${cand.teacher.name} as substitute.`);
                              refresh();
                            }}
                          >
                            {cand.teacher.name} {cand.teachesSubject ? '★' : ''} ({cand.dayLoad})
                          </Button>
                        ))}
                      </div>
                    )
                  )}
                </div>
              );
            });
          })()}
        </Card>
      )}

      {/* Cell Assignment Modal */}
      <Modal open={Boolean(editSlot)} onClose={() => setEditSlot(null)} title={`Assign ${editSlot?.day} ${editSlot?.label}`}>
        <div className="space-y-4">
          <Input label="Subject Name" value={cellSubject} onChange={(e) => setCellSubject(e.target.value)} placeholder="MATHS" />
          <Select label="Teacher" value={cellTeacherId} onChange={(e) => setCellTeacherId(e.target.value)}>
            <option value="">-- Select Teacher --</option>
            {teachers.map((tr) => <option key={tr.id} value={tr.id}>{tr.name}</option>)}
          </Select>
          <label className="flex items-center gap-2 text-xs">
            <input type="checkbox" checked={cellLocked} onChange={(e) => setCellLocked(e.target.checked)} />
            Lock slot during Auto-Generate
          </label>
          {conflictCheck.hardErrors.length > 0 && (
            <div className="rounded-lg bg-rose-50 dark:bg-rose-950/40 border border-rose-200 p-3 text-xs text-rose-700 space-y-1">
              {conflictCheck.hardErrors.map((e, i) => <div key={i} className="flex items-center gap-1"><AlertTriangle className="w-3.5 h-3.5 shrink-0" />{e}</div>)}
            </div>
          )}
          {conflictCheck.softWarnings.length > 0 && (
            <div className="rounded-lg bg-amber-50 dark:bg-amber-950/40 border border-amber-200 p-3 text-xs text-amber-800 space-y-1">
              {conflictCheck.softWarnings.map((w, i) => <div key={i}>{w}</div>)}
            </div>
          )}
          <div className="flex justify-end gap-2">
            <Button variant="outline" onClick={() => setEditSlot(null)}>Cancel</Button>
            <Button onClick={handleSaveCell} disabled={conflictCheck.hardErrors.length > 0}>Save Cell</Button>
          </div>
        </div>
      </Modal>

      {/* Apply Leave Modal */}
      <Modal open={leaveOpen} onClose={() => setLeaveOpen(false)} title="Apply Teacher Leave">
        <div className="space-y-3">
          <Select label="Teacher" value={leaveTeacherId} onChange={(e) => setLeaveTeacherId(e.target.value)}>
            {teachers.map((tr) => <option key={tr.id} value={tr.id}>{tr.name}</option>)}
          </Select>
          <div className="grid grid-cols-2 gap-2">
            <Input label="Start Date" type="date" value={leaveStart} onChange={(e) => setLeaveStart(e.target.value)} />
            <Input label="End Date" type="date" value={leaveEnd} onChange={(e) => setLeaveEnd(e.target.value)} />
          </div>
          <Select label="Reason Type" value={leaveReason} onChange={(e) => setLeaveReason(e.target.value)}>
            <option value="CASUAL_LEAVE">Casual Leave</option>
            <option value="SICK">Sick Leave</option>
            <option value="DUTY">Official Duty</option>
            <option value="OTHER">Other</option>
          </Select>
          <div className="flex justify-end gap-2 pt-2">
            <Button variant="outline" onClick={() => setLeaveOpen(false)}>Cancel</Button>
            <Button
              onClick={async () => {
                if (!activeOrgId || !authUser) return;
                const tr = teachers.find((t) => t.id === leaveTeacherId);
                if (!tr) return;
                await writeGenericDoc(
                  ['organisations', activeOrgId, 'teacherLeaves', makeSafeId('lv')],
                  {
                    teacherId: tr.id,
                    teacherName: tr.name,
                    startDate: leaveStart,
                    endDate: leaveEnd,
                    reasonType: leaveReason,
                    reasonNote: '',
                    halfDay: false,
                    halfDaySlotIds: [],
                    status: editable ? 'APPROVED' : 'PENDING',
                    requestedByUid: authUser.uid,
                    requestedByName: activeMember?.name || tr.name,
                    approvedByUid: editable ? authUser.uid : '',
                    approvedByName: editable ? activeMember?.name || 'Admin' : '',
                    approvedAtMs: editable ? Date.now() : 0,
                    updatedByUid: authUser.uid,
                    updatedByName: activeMember?.name || 'Staff',
                    clientEditedAtMs: Date.now(),
                  },
                  true
                );
                showToast('Leave saved.');
                setLeaveOpen(false);
                refresh();
              }}
            >
              Submit Leave
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  );
};

export const StaffAttendanceView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, teachers, canEdit, showToast } = useOrg();
  const editable = canEdit('timetable');
  const [dateIso, setDateIso] = useState(todayIsoDate());
  const [docs, setDocs] = useState<TeacherAttendanceDoc[]>([]);

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const rows = await fetchCollectionList<TeacherAttendanceDoc>(
      ['organisations', activeOrgId, 'teacherAttendance'],
      activeSchool.id
    );
    setDocs(rows.filter((d) => d.date === dateIso));
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id, dateIso]);

  const setStatus = async (tr: Teacher, status: TeacherAttendanceStatus) => {
    if (!activeOrgId || !activeSchool || !authUser) return;
    const existing = docs.find((d) => d.teacherId === tr.id);
    const id = existing?.id || `tatt_${activeSchool.id}_${dateIso}_${tr.id}`.replace(/[^a-zA-Z0-9_-]/g, '_');
    await writeGenericDoc(
      ['organisations', activeOrgId, 'teacherAttendance', id],
      {
        date: dateIso,
        schoolId: activeSchool.id,
        teacherId: tr.id,
        teacherName: tr.name,
        status,
        note: '',
        linkedLeaveId: '',
        updatedByUid: authUser.uid,
        updatedByName: activeMember?.name || 'Admin',
        clientEditedAtMs: Date.now(),
      },
      !existing
    );
    showToast(`${tr.name}: ${status}`);
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Staff Attendance"
        subtitle="Feeds directly into Monthly Staff Salary calculations"
        actions={<Input type="date" value={dateIso} onChange={(e) => setDateIso(e.target.value)} />}
      />
      <Card className="overflow-x-auto">
        <table className="w-full text-sm text-left">
          <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
            <tr><th className="px-4 py-3">Teacher</th><th className="px-4 py-3">Subjects</th><th className="px-4 py-3">Status</th></tr>
          </thead>
          <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
            {teachers.map((tr) => {
              const cur = docs.find((d) => d.teacherId === tr.id)?.status ?? 'PRESENT';
              return (
                <tr key={tr.id}>
                  <td className="px-4 py-2.5 font-medium">{tr.name}</td>
                  <td className="px-4 py-2.5 text-xs text-slate-500">{tr.subjects.join(', ')}</td>
                  <td className="px-4 py-2.5 flex gap-1.5">
                    {(['PRESENT', 'ABSENT', 'ON_LEAVE', 'HALF_DAY'] as TeacherAttendanceStatus[]).map((st) => (
                      <Button
                        key={st}
                        size="sm"
                        disabled={!editable}
                        variant={cur === st ? 'primary' : 'outline'}
                        onClick={() => setStatus(tr, st)}
                      >
                        {st.replace('_', ' ')}
                      </Button>
                    ))}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </Card>
    </div>
  );
};

export const WorkloadReportView: React.FC = () => {
  const { activeOrgId, activeSchool, activeSession, teachers } = useOrg();
  const [cells, setCells] = useState<TimetableCell[]>([]);

  useEffect(() => {
    if (!activeOrgId || !activeSchool) return;
    fetchCollectionList<TimetableCell>(['organisations', activeOrgId, 'timetableCells'], activeSchool.id).then((rows) =>
      setCells(rows.filter((c) => c.session === activeSession))
    );
  }, [activeOrgId, activeSchool?.id, activeSession]);

  return (
    <div className="space-y-5">
      <SectionHeader title="Teacher Workload Report" subtitle="Weekly scheduled periods vs daily capacity" />
      <Card className="overflow-x-auto">
        <table className="w-full text-sm text-left">
          <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
            <tr><th className="px-4 py-3">Teacher</th><th className="px-4 py-3">Weekly Periods</th><th className="px-4 py-3">Max / Day</th><th className="px-4 py-3">Status</th></tr>
          </thead>
          <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
            {teachers.map((tr) => {
              const count = cells.filter((c) => c.teacherId === tr.id).length;
              return (
                <tr key={tr.id}>
                  <td className="px-4 py-2.5 font-medium">{tr.name}</td>
                  <td className="px-4 py-2.5 font-mono-tabular font-semibold">{count}</td>
                  <td className="px-4 py-2.5 font-mono-tabular">{tr.maxPeriodsPerDay}</td>
                  <td className="px-4 py-2.5"><StatusDot tone={tr.active ? 'emerald' : 'slate'} label={tr.active ? 'Active' : 'Inactive'} /></td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </Card>
    </div>
  );
};
