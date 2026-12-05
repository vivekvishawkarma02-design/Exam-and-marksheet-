import React, { useMemo, useState } from 'react';
import {
  AlertCircle,
  ArrowRight,
  Award,
  BarChart3,
  BookOpen,
  CalendarCheck,
  CheckCircle2,
  ClipboardList,
  Download,
  History,
  Printer,
  RotateCcw,
  Upload,
} from 'lucide-react';
import {
  calculateClassRanks,
  calculateStudentPerformance,
  MAX_MARKS,
  validateMarkInput,
  type MarkComponentKey,
} from '@lib/calc';
import { useOrg } from '../../store/OrgContext';
import {
  saveCoScholasticEntry,
  saveMarkEntry,
  saveTermInfoEntry,
} from '../../store/firestoreRepo';
import { CO_SCHOLASTIC_AREAS, CO_SCHOLASTIC_GRADES, t } from '../../domain/defaults';
import {
  canTeacherEditExamComponent,
  isClassTeacherFor,
  isTeacherAssignedSubject,
} from '../../domain/access';
import {
  analyzeClassResults,
  buildSubjectMarksInput,
  getSubjectsForClass,
} from '../../domain/engines';
import {
  buildAnnualReportPdf,
  buildLandscapeSlipPdf,
  exportAnnualReportsZip,
  type SlipKind,
} from '../../utils/pdfGenerator';
import { downloadBlob, downloadTextFile, parseCsvText, toCsvString } from '../../utils/csvUtils';
import {
  Button,
  Card,
  EmptyState,
  Modal,
  SectionHeader,
  Select,
  StatusDot,
} from '../../components/ui/Primitives';

const COMPONENTS: Array<{ key: MarkComponentKey; label: string; max: number }> = [
  { key: 'T1_IA', label: 'T1 IA (10)', max: MAX_MARKS.IA },
  { key: 'T1_UT', label: 'UT1 (30)', max: MAX_MARKS.UT },
  { key: 'T1_EXAM', label: 'Half-Yearly (60)', max: MAX_MARKS.EXAM },
  { key: 'T2_IA', label: 'T2 IA (10)', max: MAX_MARKS.IA },
  { key: 'T2_UT', label: 'UT2 (30)', max: MAX_MARKS.UT },
  { key: 'T2_EXAM', label: 'Yearly (60)', max: MAX_MARKS.EXAM },
];

export const AcademicsHubView: React.FC = () => {
  const { setActiveRoute, isHindi, canView } = useOrg();
  const cards = [
    { route: 'academics-marks' as const, en: 'Marks Entry (10/30/60)', hi: 'अंक प्रविष्टि', desc: 'Class grid, single student, CSV & edit history', show: canView('marks'), icon: ClipboardList },
    { route: 'academics-pending-marks' as const, en: 'Pending Marks', hi: 'लंबित अंक', desc: 'Missing marks tracker across classes', show: canView('marks'), icon: AlertCircle },
    { route: 'academics-co-scholastic' as const, en: 'Co-Scholastic & Term Info', hi: 'सह-शैक्षिक व उपस्थिति', desc: '5-area grades, remarks, promoted to', show: canView('coScholastic'), icon: CheckCircle2 },
    { route: 'academics-reports' as const, en: 'Report Cards PDF & ZIP', hi: 'रिपोर्ट कार्ड PDF', desc: 'A4 Landscape slips & Portrait Annual cards', show: canView('reports'), icon: Award },
    { route: 'academics-result-analysis' as const, en: 'Result Analysis', hi: 'परिणाम विश्लेषण', desc: 'Toppers, weakest subjects, Class comparison', show: canView('resultAnalysis'), icon: BarChart3 },
    { route: 'academics-exams' as const, en: 'Exams, Seating & Admit Cards', hi: 'परीक्षा व प्रवेश पत्र', desc: 'Date sheets, rooms, duties & admit PDFs', show: canView('exams'), icon: CalendarCheck },
    { route: 'academics-attendance' as const, en: 'Student Attendance', hi: 'छात्र उपस्थिति', desc: 'Daily P/A/L/Lt/H, calendar & register', show: canView('attendance'), icon: CalendarCheck },
    { route: 'academics-timetable' as const, en: 'Timetable, Leaves & Subs', hi: 'समय सारणी', desc: 'Auto-generate, cross-school clashes & subs', show: canView('timetable'), icon: BookOpen },
    { route: 'academics-diary' as const, en: 'Class Diary', hi: 'कक्षा डायरी', desc: 'Daily classwork, homework & parent note', show: canView('classDiary'), icon: BookOpen },
    { route: 'academics-teachers' as const, en: 'Teachers & Period Setup', hi: 'शिक्षक व पीरियड', desc: 'Faculty, bell timings, assignments & rules', show: canView('teachers'), icon: ClipboardList },
  ].filter((c) => c.show);

  return (
    <div className="space-y-6">
      <SectionHeader
        title={t(isHindi, 'शैक्षणिक कार्यक्षेत्र', 'Academics Workspace')}
        subtitle="Unified 10/30/60 assessment, attendance, timetable, exams & analytics"
      />
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        {cards.map((c) => {
          const Icon = c.icon;
          return (
            <Card key={c.route} className="p-5 flex flex-col justify-between hover:border-[#0E4A6F]/50 transition-colors">
              <div>
                <div className="w-9 h-9 rounded-lg bg-[#0D6E75]/10 text-[#0D6E75] dark:text-teal-300 flex items-center justify-center mb-3">
                  <Icon className="w-4 h-4" />
                </div>
                <h3 className="text-sm font-semibold">{t(isHindi, c.hi, c.en)}</h3>
                <p className="text-xs text-slate-500 dark:text-slate-400 mt-1">{c.desc}</p>
              </div>
              <Button variant="outline" size="sm" className="mt-4 w-full justify-between" onClick={() => setActiveRoute(c.route)}>
                <span>Open</span>
                <ArrowRight className="w-3.5 h-3.5" />
              </Button>
            </Card>
          );
        })}
      </div>
    </div>
  );
};

export const MarksEntryView: React.FC = () => {
  const {
    authUser,
    activeOrgId,
    activeMember,
    teacherScope,
    activeSchool,
    students,
    marks,
    markEditLogs,
    canEdit,
    isOwner,
    showToast,
  } = useOrg();

  const editable = canEdit('marks');
  const classes = activeSchool?.classes ?? [];
  const [selectedClass, setSelectedClass] = useState(classes[0]?.name || '');
  const [selectedSection, setSelectedSection] = useState('A');
  const [mode, setMode] = useState<'CLASS_GRID' | 'ONE_STUDENT'>('CLASS_GRID');
  const subjects = useMemo(() => getSubjectsForClass(activeSchool, selectedClass), [activeSchool, selectedClass]);
  const [selectedSubject, setSelectedSubject] = useState(subjects[0] || '');
  const [selectedStudentId, setSelectedStudentId] = useState('');
  const [historyOpen, setHistoryOpen] = useState(false);
  const [lastUndo, setLastUndo] = useState<{
    studentId: string;
    studentName: string;
    className: string;
    subjectName: string;
    componentKey: MarkComponentKey;
    prevVal: string;
    docId: string;
  } | null>(null);

  React.useEffect(() => {
    if (!selectedClass && classes[0]) setSelectedClass(classes[0].name);
  }, [classes, selectedClass]);

  React.useEffect(() => {
    if (subjects.length > 0 && !subjects.includes(selectedSubject)) {
      setSelectedSubject(subjects[0]);
    }
  }, [subjects, selectedSubject]);

  const classStudents = useMemo(() => {
    return students
      .filter((s) => (s.status ?? 'ACTIVE') === 'ACTIVE' && s.className === selectedClass && s.section === selectedSection)
      .sort((a, b) => a.rollNo - b.rollNo);
  }, [students, selectedClass, selectedSection]);

  React.useEffect(() => {
    if (classStudents.length > 0 && !classStudents.some((s) => s.id === selectedStudentId)) {
      setSelectedStudentId(classStudents[0].id);
    }
  }, [classStudents, selectedStudentId]);

  const getMarkDoc = (studentId: string, subjectName: string, comp: MarkComponentKey) =>
    marks.find(
      (m) => m.studentId === studentId && m.subjectName === subjectName && m.componentKey === comp
    );

  const canEditCell = (subjectName: string, comp: MarkComponentKey) => {
    if (!editable) return false;
    if (isOwner || activeMember?.role !== 'TEACHER') return true;
    return (
      isTeacherAssignedSubject(activeMember, teacherScope, activeSchool?.id || '', selectedClass, selectedSection, subjectName) &&
      canTeacherEditExamComponent(activeSchool?.openExamsForTeachers, comp)
    );
  };

  const commitMark = async (
    studentId: string,
    studentName: string,
    subjectName: string,
    comp: MarkComponentKey,
    rawInput: string,
    max: number
  ) => {
    if (!activeOrgId || !activeSchool || !authUser) return;
    const validation = validateMarkInput(rawInput, max);
    if (!validation.valid) {
      showToast(validation.error);
      return;
    }
    const existing = getMarkDoc(studentId, subjectName, comp);
    const oldVal = existing?.rawValue ?? '';
    if (oldVal === validation.normalized) return;

    const docId = await saveMarkEntry({
      orgId: activeOrgId,
      schoolId: activeSchool.id,
      studentId,
      studentName,
      className: selectedClass,
      subjectName,
      componentKey: comp,
      rawValue: validation.normalized,
      oldValue: oldVal,
      actorUid: authUser.uid,
      actorName: activeMember?.name || authUser.displayName || 'Staff',
      existingDocId: existing?.id,
    });
    setLastUndo({
      studentId,
      studentName,
      className: selectedClass,
      subjectName,
      componentKey: comp,
      prevVal: oldVal,
      docId,
    });
  };

  const handleExportMarksCsv = () => {
    const csv = toCsvString(
      ['AdmNo', 'RollNo', 'StudentName', 'Class', 'Section', 'Subject', 'T1_IA', 'T1_UT', 'T1_EXAM', 'T2_IA', 'T2_UT', 'T2_EXAM'],
      classStudents.map((st) => [
        st.admNo,
        st.rollNo,
        st.name,
        st.className,
        st.section,
        selectedSubject,
        ...COMPONENTS.map((c) => getMarkDoc(st.id, selectedSubject, c.key)?.rawValue ?? ''),
      ])
    );
    downloadTextFile(csv, `marks_${selectedClass}_${selectedSubject}.csv`);
  };

  const handleImportMarksCsv = async (file: File) => {
    const text = await file.text();
    const rows = parseCsvText(text);
    if (rows.length < 2) return;
    let count = 0;
    for (const r of rows.slice(1)) {
      const admNo = r[0];
      const st = classStudents.find((s) => s.admNo === admNo || String(s.rollNo) === r[1]);
      if (!st) continue;
      const sub = r[5] || selectedSubject;
      for (let i = 0; i < COMPONENTS.length; i++) {
        const comp = COMPONENTS[i];
        const raw = r[6 + i] ?? '';
        if (raw !== '' && canEditCell(sub, comp.key)) {
          await commitMark(st.id, st.name, sub, comp.key, raw, comp.max);
          count++;
        }
      }
    }
    showToast(`Imported ${count} mark cells from CSV.`);
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Marks Entry (10 / 30 / 60)"
        subtitle="IA (10) + UT (30) + Term Exam (60) = 100 per term · Type numeric mark or AB"
        actions={
          <div className="flex flex-wrap items-center gap-2">
            {lastUndo && editable && (
              <Button
                size="sm"
                variant="outline"
                onClick={async () => {
                  if (!activeOrgId || !activeSchool || !authUser) return;
                  await saveMarkEntry({
                    orgId: activeOrgId,
                    schoolId: activeSchool.id,
                    studentId: lastUndo.studentId,
                    studentName: lastUndo.studentName,
                    className: lastUndo.className,
                    subjectName: lastUndo.subjectName,
                    componentKey: lastUndo.componentKey,
                    rawValue: lastUndo.prevVal,
                    oldValue: 'UNDO',
                    actorUid: authUser.uid,
                    actorName: activeMember?.name || 'Staff',
                    existingDocId: lastUndo.docId,
                  });
                  setLastUndo(null);
                  showToast('Reverted last mark edit.');
                }}
              >
                <RotateCcw className="w-3.5 h-3.5" />Undo
              </Button>
            )}
            <Button size="sm" variant="outline" onClick={() => setHistoryOpen(true)}>
              <History className="w-3.5 h-3.5" />Edit Log ({markEditLogs.length})
            </Button>
            <Button size="sm" variant="outline" onClick={handleExportMarksCsv}>
              <Download className="w-3.5 h-3.5" />Export CSV
            </Button>
            {editable && (
              <label className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-slate-300 dark:border-slate-700 text-xs font-medium cursor-pointer hover:bg-slate-50 dark:hover:bg-slate-800">
                <Upload className="w-3.5 h-3.5" />Import CSV
                <input
                  type="file"
                  accept=".csv,text/csv"
                  className="hidden"
                  onChange={(e) => {
                    const f = e.target.files?.[0];
                    if (f) handleImportMarksCsv(f);
                  }}
                />
              </label>
            )}
          </div>
        }
      />

      <Card className="p-4 flex flex-wrap items-end gap-3">
        <div className="w-40">
          <Select label="Class" value={selectedClass} onChange={(e) => setSelectedClass(e.target.value)}>
            {classes.map((c) => <option key={c.id} value={c.name}>{c.name}</option>)}
          </Select>
        </div>
        <div className="w-28">
          <Select label="Section" value={selectedSection} onChange={(e) => setSelectedSection(e.target.value)}>
            {(classes.find((c) => c.name === selectedClass)?.sections ?? ['A']).map((sec) => (
              <option key={sec} value={sec}>{sec}</option>
            ))}
          </Select>
        </div>
        {mode === 'CLASS_GRID' ? (
          <div className="w-52">
            <Select label="Subject" value={selectedSubject} onChange={(e) => setSelectedSubject(e.target.value)}>
              {subjects.map((sub) => <option key={sub} value={sub}>{sub}</option>)}
            </Select>
          </div>
        ) : (
          <div className="w-56">
            <Select label="Student" value={selectedStudentId} onChange={(e) => setSelectedStudentId(e.target.value)}>
              {classStudents.map((st) => <option key={st.id} value={st.id}>{st.rollNo}. {st.name}</option>)}
            </Select>
          </div>
        )}
        <div className="flex gap-1 ml-auto">
          <Button size="sm" variant={mode === 'CLASS_GRID' ? 'primary' : 'outline'} onClick={() => setMode('CLASS_GRID')}>Class Grid</Button>
          <Button size="sm" variant={mode === 'ONE_STUDENT' ? 'primary' : 'outline'} onClick={() => setMode('ONE_STUDENT')}>One Student</Button>
        </div>
      </Card>

      {classStudents.length === 0 ? (
        <EmptyState title="No students in this class/section" description="Select another class or add students in Student Register." />
      ) : mode === 'CLASS_GRID' ? (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr>
                <th className="px-3 py-3">Roll</th>
                <th className="px-3 py-3">Student</th>
                {COMPONENTS.map((c) => <th key={c.key} className="px-2 py-3 text-center">{c.label}</th>)}
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {classStudents.map((st) => (
                <tr key={st.id}>
                  <td className="px-3 py-2 font-mono-tabular font-semibold">{st.rollNo}</td>
                  <td className="px-3 py-2 font-medium">{st.name}</td>
                  {COMPONENTS.map((comp) => {
                    const current = getMarkDoc(st.id, selectedSubject, comp.key)?.rawValue ?? '';
                    const allowed = canEditCell(selectedSubject, comp.key);
                    return (
                      <td key={comp.key} className="px-2 py-1.5 text-center">
                        <input
                          type="text"
                          defaultValue={current}
                          key={`${st.id}_${selectedSubject}_${comp.key}_${current}`}
                          disabled={!allowed}
                          placeholder="-"
                          onBlur={(e) => commitMark(st.id, st.name, selectedSubject, comp.key, e.target.value, comp.max)}
                          className="w-16 text-center rounded border border-slate-300 dark:border-slate-700 bg-white dark:bg-[#0E1924] px-1.5 py-1 text-xs font-mono-tabular disabled:opacity-50"
                        />
                      </td>
                    );
                  })}
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Subject</th>
                {COMPONENTS.map((c) => <th key={c.key} className="px-2 py-3 text-center">{c.label}</th>)}
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {subjects.map((sub) => {
                const st = classStudents.find((s) => s.id === selectedStudentId);
                if (!st) return null;
                return (
                  <tr key={sub}>
                    <td className="px-4 py-2 font-medium">{sub}</td>
                    {COMPONENTS.map((comp) => {
                      const current = getMarkDoc(st.id, sub, comp.key)?.rawValue ?? '';
                      const allowed = canEditCell(sub, comp.key);
                      return (
                        <td key={comp.key} className="px-2 py-1.5 text-center">
                          <input
                            type="text"
                            defaultValue={current}
                            key={`${st.id}_${sub}_${comp.key}_${current}`}
                            disabled={!allowed}
                            placeholder="-"
                            onBlur={(e) => commitMark(st.id, st.name, sub, comp.key, e.target.value, comp.max)}
                            className="w-16 text-center rounded border border-slate-300 dark:border-slate-700 bg-white dark:bg-[#0E1924] px-1.5 py-1 text-xs font-mono-tabular disabled:opacity-50"
                          />
                        </td>
                      );
                    })}
                  </tr>
                );
              })}
            </tbody>
          </table>
        </Card>
      )}

      <Modal open={historyOpen} onClose={() => setHistoryOpen(false)} title="Mark Edit History" maxWidth="max-w-2xl">
        <div className="space-y-2 max-h-[60vh] overflow-y-auto text-xs">
          {markEditLogs.slice().sort((a, b) => b.clientEditedAtMs - a.clientEditedAtMs).slice(0, 60).map((l) => (
            <div key={l.id} className="flex justify-between border-b border-slate-100 dark:border-slate-800 pb-2">
              <div>
                <span className="font-semibold">{l.studentName}</span> · {l.subjectName} ({l.componentKey})
                <div className="text-slate-500">By {l.editorName}</div>
              </div>
              <div className="font-mono-tabular">
                {l.oldValue || 'blank'} → <span className="font-bold text-[#0D6E75]">{l.newValue || 'blank'}</span>
              </div>
            </div>
          ))}
        </div>
      </Modal>
    </div>
  );
};

export const PendingMarksView: React.FC = () => {
  const { activeOrg, activeSchool, students, marks, setActiveRoute } = useOrg();
  const analysis = useMemo(
    () => analyzeClassResults(activeSchool, students, marks, activeOrg?.settings?.passPercent ?? 33),
    [activeSchool, students, marks, activeOrg]
  );

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Pending Marks Tracker"
        subtitle={`${analysis.missingMarks.length} subject rows have blank 10/30/60 components`}
        actions={<Button size="sm" onClick={() => setActiveRoute('academics-marks')}>Go to Marks Entry</Button>}
      />
      {analysis.missingMarks.length === 0 ? (
        <EmptyState title="All marks entered!" description="Every active student has complete Term-I and Term-II marks." />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Roll</th>
                <th className="px-4 py-3">Student</th>
                <th className="px-4 py-3">Subject</th>
                <th className="px-4 py-3">Missing Components</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {analysis.missingMarks.slice(0, 100).map((m, i) => (
                <tr key={`${m.studentId}_${m.subject}_${i}`}>
                  <td className="px-4 py-2 font-mono-tabular">{m.rollNo}</td>
                  <td className="px-4 py-2 font-medium">{m.studentName}</td>
                  <td className="px-4 py-2">{m.subject}</td>
                  <td className="px-4 py-2 font-mono-tabular text-xs text-amber-600 dark:text-amber-400">
                    {m.missingComponents.join(', ')}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}
    </div>
  );
};

export const CoScholasticView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, teacherScope, activeSchool, students, coScholastic, termInfo, canEdit, isOwner, showToast } = useOrg();
  const baseEdit = canEdit('coScholastic');
  const classes = activeSchool?.classes ?? [];
  const [selectedClass, setSelectedClass] = useState(classes[0]?.name || '');
  const [termNo, setTermNo] = useState<1 | 2>(1);

  const classStudents = useMemo(
    () => students.filter((s) => (s.status ?? 'ACTIVE') === 'ACTIVE' && s.className === selectedClass).sort((a, b) => a.rollNo - b.rollNo),
    [students, selectedClass]
  );

  const canEditStudent = (st: { className: string; section: string }) => {
    if (!baseEdit) return false;
    if (isOwner || activeMember?.role !== 'TEACHER') return true;
    return isClassTeacherFor(teacherScope, activeSchool?.id || '', st.className, st.section);
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Co-Scholastic Grades & Term Info"
        subtitle="5 CBSE areas (A/B/C), attendance days, teacher remarks, and Promoted To"
      />
      <Card className="p-4 flex flex-wrap gap-3">
        <div className="w-44">
          <Select label="Class" value={selectedClass} onChange={(e) => setSelectedClass(e.target.value)}>
            {classes.map((c) => <option key={c.id} value={c.name}>{c.name}</option>)}
          </Select>
        </div>
        <div className="w-36">
          <Select label="Term" value={String(termNo)} onChange={(e) => setTermNo(Number(e.target.value) as 1 | 2)}>
            <option value="1">Term-I</option>
            <option value="2">Term-II</option>
          </Select>
        </div>
      </Card>

      <Card className="overflow-x-auto">
        <table className="w-full text-sm text-left">
          <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
            <tr>
              <th className="px-3 py-3">Roll</th>
              <th className="px-3 py-3">Student</th>
              {CO_SCHOLASTIC_AREAS.map((a) => <th key={a.code} className="px-2 py-3 text-center">{a.label}</th>)}
              <th className="px-2 py-3">Present / Working</th>
              <th className="px-2 py-3">Remarks</th>
              <th className="px-2 py-3">Promoted To</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
            {classStudents.map((st) => {
              const allowed = canEditStudent(st);
              const ti = termInfo.find((t) => t.studentId === st.id && t.termNo === termNo);
              return (
                <tr key={st.id}>
                  <td className="px-3 py-2 font-mono-tabular">{st.rollNo}</td>
                  <td className="px-3 py-2 font-medium">{st.name}</td>
                  {CO_SCHOLASTIC_AREAS.map((area) => {
                    const entry = coScholastic.find((c) => c.studentId === st.id && c.termNo === termNo && c.areaCode === area.code);
                    return (
                      <td key={area.code} className="px-2 py-2 text-center">
                        <select
                          value={entry?.grade || ''}
                          disabled={!allowed}
                          onChange={async (e) => {
                            if (!activeOrgId || !activeSchool || !authUser) return;
                            await saveCoScholasticEntry({
                              orgId: activeOrgId,
                              schoolId: activeSchool.id,
                              studentId: st.id,
                              termNo,
                              areaCode: area.code,
                              grade: e.target.value,
                              actorUid: authUser.uid,
                              existsAlready: Boolean(entry),
                            });
                            showToast('Saved grade.');
                          }}
                          className="rounded border border-slate-300 dark:border-slate-700 bg-white dark:bg-[#0E1924] px-2 py-1 text-xs"
                        >
                          <option value="">-</option>
                          {CO_SCHOLASTIC_GRADES.map((g) => <option key={g} value={g}>{g}</option>)}
                        </select>
                      </td>
                    );
                  })}
                  <td className="px-2 py-2 whitespace-nowrap">
                    <input
                      type="number"
                      defaultValue={ti?.daysPresent ?? 0}
                      disabled={!allowed}
                      className="w-12 rounded border border-slate-300 dark:border-slate-700 px-1 py-0.5 text-xs font-mono-tabular text-center"
                      onBlur={async (e) => {
                        if (!activeOrgId || !activeSchool || !authUser) return;
                        const dp = Math.max(0, Number(e.target.value) || 0);
                        await saveTermInfoEntry({
                          orgId: activeOrgId,
                          schoolId: activeSchool.id,
                          studentId: st.id,
                          termNo,
                          daysPresent: dp,
                          workingDays: Math.max(dp, ti?.workingDays ?? 0),
                          remarks: ti?.remarks ?? '',
                          promotedTo: ti?.promotedTo ?? '',
                          reportDate: ti?.reportDate ?? '',
                          attendanceManualOverride: true,
                          actorUid: authUser.uid,
                          existsAlready: Boolean(ti),
                        });
                      }}
                    />
                    <span className="mx-1 text-slate-400">/</span>
                    <input
                      type="number"
                      defaultValue={ti?.workingDays ?? 0}
                      disabled={!allowed}
                      className="w-12 rounded border border-slate-300 dark:border-slate-700 px-1 py-0.5 text-xs font-mono-tabular text-center"
                      onBlur={async (e) => {
                        if (!activeOrgId || !activeSchool || !authUser) return;
                        const wd = Math.max(0, Number(e.target.value) || 0);
                        await saveTermInfoEntry({
                          orgId: activeOrgId,
                          schoolId: activeSchool.id,
                          studentId: st.id,
                          termNo,
                          daysPresent: Math.min(wd, ti?.daysPresent ?? 0),
                          workingDays: wd,
                          remarks: ti?.remarks ?? '',
                          promotedTo: ti?.promotedTo ?? '',
                          reportDate: ti?.reportDate ?? '',
                          attendanceManualOverride: true,
                          actorUid: authUser.uid,
                          existsAlready: Boolean(ti),
                        });
                      }}
                    />
                  </td>
                  <td className="px-2 py-2">
                    <input
                      type="text"
                      defaultValue={ti?.remarks ?? ''}
                      disabled={!allowed}
                      placeholder="Good progress"
                      className="w-36 rounded border border-slate-300 dark:border-slate-700 px-2 py-1 text-xs"
                      onBlur={async (e) => {
                        if (!activeOrgId || !activeSchool || !authUser) return;
                        await saveTermInfoEntry({
                          orgId: activeOrgId,
                          schoolId: activeSchool.id,
                          studentId: st.id,
                          termNo,
                          daysPresent: ti?.daysPresent ?? 0,
                          workingDays: ti?.workingDays ?? 0,
                          remarks: e.target.value,
                          promotedTo: ti?.promotedTo ?? '',
                          reportDate: ti?.reportDate ?? '',
                          attendanceManualOverride: Boolean(ti?.attendanceManualOverride),
                          actorUid: authUser.uid,
                          existsAlready: Boolean(ti),
                        });
                      }}
                    />
                  </td>
                  <td className="px-2 py-2">
                    <input
                      type="text"
                      defaultValue={ti?.promotedTo ?? ''}
                      disabled={!allowed}
                      placeholder="Next Class"
                      className="w-24 rounded border border-slate-300 dark:border-slate-700 px-2 py-1 text-xs"
                      onBlur={async (e) => {
                        if (!activeOrgId || !activeSchool || !authUser) return;
                        await saveTermInfoEntry({
                          orgId: activeOrgId,
                          schoolId: activeSchool.id,
                          studentId: st.id,
                          termNo,
                          daysPresent: ti?.daysPresent ?? 0,
                          workingDays: ti?.workingDays ?? 0,
                          remarks: ti?.remarks ?? '',
                          promotedTo: e.target.value,
                          reportDate: ti?.reportDate ?? '',
                          attendanceManualOverride: Boolean(ti?.attendanceManualOverride),
                          actorUid: authUser.uid,
                          existsAlready: Boolean(ti),
                        });
                      }}
                    />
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

export const ReportsView: React.FC = () => {
  const { activeOrg, activeSchool, activeSession, students, marks, coScholastic, termInfo, showToast } = useOrg();
  const classes = activeSchool?.classes ?? [];
  const [selectedClass, setSelectedClass] = useState(classes[0]?.name || '');
  const [slipKind, setSlipKind] = useState<SlipKind | 'ANNUAL'>('ANNUAL');
  const [perPage, setPerPage] = useState<1 | 2>(2);
  const [zipping, setZipping] = useState(false);

  const passPercent = activeOrg?.settings?.passPercent ?? 33;
  const classStudents = useMemo(
    () => students.filter((s) => (s.status ?? 'ACTIVE') === 'ACTIVE' && s.className === selectedClass).sort((a, b) => a.rollNo - b.rollNo),
    [students, selectedClass]
  );

  const reports = useMemo(() => {
    return classStudents.map((st) => {
      const subs = getSubjectsForClass(activeSchool, st.className);
      const stMarks = marks.filter((m) => m.studentId === st.id);
      return calculateStudentPerformance(st.id, buildSubjectMarksInput(subs, stMarks), passPercent);
    });
  }, [classStudents, activeSchool, marks, passPercent]);

  const rankMap = useMemo(() => calculateClassRanks(reports), [reports]);

  const handleBatchDownload = async () => {
    if (!activeSchool || classStudents.length === 0) return;
    if (slipKind === 'ANNUAL') {
      setZipping(true);
      try {
        const blob = await exportAnnualReportsZip({
          school: activeSchool,
          students: classStudents,
          session: activeSession,
          marks,
          coScholastic,
          termInfo,
          showClassRank: activeOrg?.settings?.showClassRank ?? true,
          showPhotoAndAdm: activeOrg?.settings?.showPhotoAndAdmOnAnnual ?? true,
          passPercent,
          signatures: [],
        });
        downloadBlob(blob, `${selectedClass}_Annual_Report_Cards_${activeSession}.zip`);
        showToast('Batch ZIP exported.');
      } finally {
        setZipping(false);
      }
    } else {
      const pdf = buildLandscapeSlipPdf({
        school: activeSchool,
        students: classStudents,
        session: activeSession,
        marks,
        slipKind,
        perPage,
        passPercent,
      });
      pdf.save(`${selectedClass}_${slipKind}_Slips.pdf`);
    }
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Report Cards & A4 PDF Export"
        subtitle="A4 Landscape Unit/Half-Yearly slips (1 or 2 per page) and A4 Portrait Annual consolidated cards"
        actions={
          <div className="flex flex-wrap gap-2">
            <Button size="sm" variant="outline" onClick={() => window.print()}>
              <Printer className="w-3.5 h-3.5" />Print Summary
            </Button>
            <Button size="sm" onClick={handleBatchDownload} disabled={zipping || classStudents.length === 0}>
              <Download className="w-3.5 h-3.5" />
              {zipping ? 'Generating ZIP...' : slipKind === 'ANNUAL' ? 'Batch Annual ZIP' : `Batch ${slipKind} PDF`}
            </Button>
          </div>
        }
      />

      <Card className="p-4 flex flex-wrap gap-3">
        <div className="w-44">
          <Select label="Class" value={selectedClass} onChange={(e) => setSelectedClass(e.target.value)}>
            {classes.map((c) => <option key={c.id} value={c.name}>{c.name}</option>)}
          </Select>
        </div>
        <div className="w-52">
          <Select label="Report Format" value={slipKind} onChange={(e) => setSlipKind(e.target.value as SlipKind | 'ANNUAL')}>
            <option value="ANNUAL">Annual Consolidated (A4 Portrait)</option>
            <option value="UT1">Unit Test-I Slip (A4 Landscape)</option>
            <option value="UT2">Unit Test-II Slip (A4 Landscape)</option>
            <option value="HALF_YEARLY">Half-Yearly Slip (A4 Landscape)</option>
            <option value="PAIR_UT_HY">UT-I & Half-Yearly Pair</option>
          </Select>
        </div>
        {slipKind !== 'ANNUAL' && (
          <div className="w-40">
            <Select label="Cards per A4" value={String(perPage)} onChange={(e) => setPerPage(Number(e.target.value) as 1 | 2)}>
              <option value="2">2 Cards / Page</option>
              <option value="1">1 Card / Page</option>
            </Select>
          </div>
        )}
      </Card>

      {classStudents.length === 0 ? (
        <EmptyState title="No students in class" description="Add students to generate report cards." />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Roll</th>
                <th className="px-4 py-3">Student</th>
                <th className="px-4 py-3">Term-I</th>
                <th className="px-4 py-3">Term-II</th>
                <th className="px-4 py-3">Annual Total</th>
                <th className="px-4 py-3">% / Grade</th>
                <th className="px-4 py-3">Result</th>
                <th className="px-4 py-3 text-right">Download PDF</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {classStudents.map((st, idx) => {
                const perf = reports[idx];
                const rank = rankMap.get(st.id);
                return (
                  <tr key={st.id}>
                    <td className="px-4 py-2.5 font-mono-tabular font-semibold">{st.rollNo}</td>
                    <td className="px-4 py-2.5 font-medium">{st.name}</td>
                    <td className="px-4 py-2.5 font-mono-tabular">{perf.term1Total}/{perf.term1Max}</td>
                    <td className="px-4 py-2.5 font-mono-tabular">{perf.term2Total}/{perf.term2Max}</td>
                    <td className="px-4 py-2.5 font-mono-tabular font-semibold">{perf.overallTotal}/{perf.overallMax}</td>
                    <td className="px-4 py-2.5 font-mono-tabular">{perf.overallPercentage}% ({perf.overallGrade})</td>
                    <td className="px-4 py-2.5">
                      <StatusDot
                        tone={perf.overallResult === 'PASS' ? 'emerald' : perf.overallResult === 'FAIL' ? 'rose' : 'amber'}
                        label={`${perf.overallResult}${rank ? ` · #${rank}` : ''}`}
                      />
                    </td>
                    <td className="px-4 py-2.5 text-right">
                      {activeSchool && (
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => {
                            if (slipKind === 'ANNUAL') {
                              buildAnnualReportPdf({
                                school: activeSchool,
                                student: st,
                                session: activeSession,
                                marks,
                                coScholastic,
                                termInfo,
                                classRank: rank,
                                showClassRank: activeOrg?.settings?.showClassRank ?? true,
                                showPhotoAndAdm: activeOrg?.settings?.showPhotoAndAdmOnAnnual ?? true,
                                passPercent,
                              }).save(`${st.rollNo}_${st.name}_Annual_Report.pdf`);
                            } else {
                              buildLandscapeSlipPdf({
                                school: activeSchool,
                                students: [st],
                                session: activeSession,
                                marks,
                                slipKind,
                                perPage: 1,
                                passPercent,
                              }).save(`${st.rollNo}_${st.name}_${slipKind}.pdf`);
                            }
                          }}
                        >
                          <Download className="w-3.5 h-3.5" />PDF
                        </Button>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </Card>
      )}
    </div>
  );
};

export const ResultAnalysisView: React.FC = () => {
  const { activeOrg, activeSchool, students, marks } = useOrg();
  const classes = activeSchool?.classes ?? [];
  const [selectedClass, setSelectedClass] = useState(classes[0]?.name || 'ALL');
  const [examScope, setExamScope] = useState<'ANNUAL' | 'TERM1' | 'TERM2'>('ANNUAL');
  const [tab, setTab] = useState<'OVERVIEW' | 'TOPPERS' | 'SUBJECTS' | 'WEAK' | 'PROGRESS' | 'MISSING'>('OVERVIEW');

  const scopedStudents = useMemo(
    () => (selectedClass === 'ALL' ? students : students.filter((s) => s.className === selectedClass)),
    [students, selectedClass]
  );

  const summary = useMemo(
    () => analyzeClassResults(activeSchool, scopedStudents, marks, activeOrg?.settings?.passPercent ?? 33, examScope),
    [activeSchool, scopedStudents, marks, activeOrg, examScope]
  );

  const handleExportAnalysis = () => {
    const csv = toCsvString(
      ['RollNo', 'Student', 'Class', 'Term1%', 'Term2%', 'Overall%', 'Delta%', 'Result', 'Rank'],
      summary.students.map((r) => [
        r.student.rollNo,
        r.student.name,
        `${r.student.className}-${r.student.section}`,
        r.term1Percent,
        r.term2Percent,
        r.overallPercent,
        r.deltaPercent,
        r.report.overallResult,
        r.classRank ?? '-',
      ])
    );
    downloadTextFile(csv, `result_analysis_${selectedClass}_${examScope}.csv`);
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Result Analysis (Read-Only)"
        subtitle="Class Overview, Toppers (3-tier tie break), Subject-Wise weakest first, Weak Students, Progress & Missing Marks"
        actions={<Button size="sm" variant="outline" onClick={handleExportAnalysis}><Download className="w-3.5 h-3.5" />Export CSV</Button>}
      />

      <Card className="p-4 flex flex-wrap gap-3 items-end">
        <div className="w-40">
          <Select label="Class" value={selectedClass} onChange={(e) => setSelectedClass(e.target.value)}>
            <option value="ALL">All Classes</option>
            {classes.map((c) => <option key={c.id} value={c.name}>{c.name}</option>)}
          </Select>
        </div>
        <div className="w-36">
          <Select label="Exam Scope" value={examScope} onChange={(e) => setExamScope(e.target.value as 'ANNUAL' | 'TERM1' | 'TERM2')}>
            <option value="ANNUAL">Annual</option>
            <option value="TERM1">Term-I</option>
            <option value="TERM2">Term-II</option>
          </Select>
        </div>
        <div className="flex flex-wrap gap-1.5 ml-auto">
          {(['OVERVIEW', 'TOPPERS', 'SUBJECTS', 'WEAK', 'PROGRESS', 'MISSING'] as const).map((tKey) => (
            <Button key={tKey} size="sm" variant={tab === tKey ? 'primary' : 'outline'} onClick={() => setTab(tKey)}>
              {tKey}
            </Button>
          ))}
        </div>
      </Card>

      {tab === 'OVERVIEW' && (
        <div className="grid grid-cols-2 lg:grid-cols-5 gap-4">
          <Card className="p-4"><div className="text-xs text-slate-500">Evaluated</div><div className="text-xl font-bold font-mono-tabular mt-1">{summary.evaluatedCount}/{summary.totalStudents}</div></Card>
          <Card className="p-4"><div className="text-xs text-slate-500">Pass %</div><div className="text-xl font-bold font-mono-tabular mt-1 text-emerald-600">{summary.passPercent}%</div></Card>
          <Card className="p-4"><div className="text-xs text-slate-500">Class Average</div><div className="text-xl font-bold font-mono-tabular mt-1">{summary.averagePercent}%</div></Card>
          <Card className="p-4"><div className="text-xs text-slate-500">Highest</div><div className="text-xl font-bold font-mono-tabular mt-1">{summary.highestPercent}%</div></Card>
          <Card className="p-4"><div className="text-xs text-slate-500">Failed</div><div className="text-xl font-bold font-mono-tabular mt-1 text-rose-600">{summary.failCount}</div></Card>
        </div>
      )}

      {tab === 'TOPPERS' && (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr><th className="px-4 py-3">Rank</th><th className="px-4 py-3">Student</th><th className="px-4 py-3">Class</th><th className="px-4 py-3">Score %</th><th className="px-4 py-3">Term-II %</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {summary.toppers.map((r, idx) => (
                <tr key={r.student.id}>
                  <td className="px-4 py-2.5 font-mono-tabular font-bold">#{idx + 1}</td>
                  <td className="px-4 py-2.5 font-medium">{r.student.name}</td>
                  <td className="px-4 py-2.5">{r.student.className}-{r.student.section}</td>
                  <td className="px-4 py-2.5 font-mono-tabular">{r.overallPercent}%</td>
                  <td className="px-4 py-2.5 font-mono-tabular">{r.term2Percent}%</td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      {tab === 'SUBJECTS' && (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr><th className="px-4 py-3">Subject (Weakest First)</th><th className="px-4 py-3">Average %</th><th className="px-4 py-3">Pass</th><th className="px-4 py-3">Fail</th><th className="px-4 py-3">Range</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {summary.subjectBreakdown.map((sub) => (
                <tr key={sub.subject}>
                  <td className="px-4 py-2.5 font-medium">{sub.subject}</td>
                  <td className="px-4 py-2.5 font-mono-tabular">{sub.averagePercent}%</td>
                  <td className="px-4 py-2.5 font-mono-tabular text-emerald-600">{sub.passCount}</td>
                  <td className="px-4 py-2.5 font-mono-tabular text-rose-600">{sub.failCount}</td>
                  <td className="px-4 py-2.5 font-mono-tabular text-xs">{sub.lowestScore}% – {sub.highestScore}%</td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      {tab === 'WEAK' && (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr><th className="px-4 py-3">Student</th><th className="px-4 py-3">Overall %</th><th className="px-4 py-3">Subjects Below Pass Threshold</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {summary.weakStudents.map((r) => (
                <tr key={r.student.id}>
                  <td className="px-4 py-2.5 font-medium">{r.student.name} ({r.student.className}-{r.student.section})</td>
                  <td className="px-4 py-2.5 font-mono-tabular text-rose-600">{r.overallPercent}%</td>
                  <td className="px-4 py-2.5 text-xs">{r.weakestSubjects.map((w) => `${w.subject} (${w.percent}%)`).join(', ') || 'Borderline overall'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      {tab === 'PROGRESS' && (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr><th className="px-4 py-3">Student</th><th className="px-4 py-3">Term-I %</th><th className="px-4 py-3">Term-II %</th><th className="px-4 py-3">Delta</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {summary.students.map((r) => (
                <tr key={r.student.id}>
                  <td className="px-4 py-2.5 font-medium">{r.student.name}</td>
                  <td className="px-4 py-2.5 font-mono-tabular">{r.term1Percent}%</td>
                  <td className="px-4 py-2.5 font-mono-tabular">{r.term2Percent}%</td>
                  <td className={`px-4 py-2.5 font-mono-tabular font-semibold ${r.deltaPercent >= 0 ? 'text-emerald-600' : 'text-rose-600'}`}>
                    {r.deltaPercent >= 0 ? `+${r.deltaPercent}%` : `${r.deltaPercent}%`}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      {tab === 'MISSING' && (
        <Card className="p-4 text-sm">
          {summary.missingMarks.length} pending subject mark rows detected across selected students. Open Pending Marks to complete entry.
        </Card>
      )}
    </div>
  );
};
