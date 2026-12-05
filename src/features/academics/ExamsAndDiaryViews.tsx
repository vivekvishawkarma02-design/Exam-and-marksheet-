import React, { useEffect, useState } from 'react';
import { BookOpen, Calendar, Download, Plus, Users } from 'lucide-react';
import { doc, serverTimestamp, setDoc } from 'firebase/firestore';
import { db } from '../../lib/firebase';
import { useOrg } from '../../store/OrgContext';
import {
  fetchCollectionList,
  makeSafeId,
  writeGenericDoc,
  type ClassAssignment,
  type ClassDiaryEntry,
  type ExamRoom,
  type ExamSchedule,
  type ExamSeating,
  type PeriodStructure,
  type Teacher,
} from '../../store/firestoreRepo';
import { createDefaultPeriodSlots, todayIsoDate, WORKING_DAYS_DEFAULT } from '../../domain/defaults';
import { buildAdmitCardPdf } from '../../utils/pdfGenerator';
import {
  Button,
  Card,
  EmptyState,
  Input,
  Modal,
  SectionHeader,
  Select,
} from '../../components/ui/Primitives';

export const ExamsView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, activeSession, students, canEdit, showToast } = useOrg();
  const editable = canEdit('exams');
  const [schedules, setSchedules] = useState<ExamSchedule[]>([]);
  const [rooms, setRooms] = useState<ExamRoom[]>([]);
  const [seatings, setSeatings] = useState<ExamSeating[]>([]);
  const [modalOpen, setModalOpen] = useState(false);

  const [title, setTitle] = useState('Half-Yearly Examination');
  const [examType, setExamType] = useState<ExamSchedule['examType']>('HALF_YEARLY');
  const [withholdDues, setWithholdDues] = useState(0);
  const [dateIso, setDateIso] = useState(todayIsoDate());
  const [className, setClassName] = useState(activeSchool?.classes?.[0]?.name || '1ST');
  const [subjectName, setSubjectName] = useState('ENGLISH');

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const [ex, rm, st] = await Promise.all([
      fetchCollectionList<ExamSchedule>(['organisations', activeOrgId, 'examSchedules'], activeSchool.id),
      fetchCollectionList<ExamRoom>(['organisations', activeOrgId, 'examRooms'], activeSchool.id),
      fetchCollectionList<ExamSeating>(['organisations', activeOrgId, 'examSeatings'], activeSchool.id),
    ]);
    setSchedules(ex.filter((e) => e.session === activeSession));
    setRooms(rm);
    setSeatings(st.filter((s) => s.session === activeSession));
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id, activeSession]);

  const handleCreateSchedule = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool || !authUser) return;
    const id = makeSafeId('exm');
    await setDoc(doc(db, 'organisations', activeOrgId, 'examSchedules', id), {
      schoolId: activeSchool.id,
      session: activeSession,
      examType,
      title: title.trim(),
      entries: [
        { dateIso, startTime: '09:00', endTime: '12:00', className, subjectName },
      ],
      withholdAdmitCardAboveDuesRs: Number(withholdDues) || 0,
      admitCardOverrideStudentIds: [],
      admitCardInstructions: 'Bring your school ID card and stationery. Reach 15 minutes early.',
      createdByUid: authUser.uid,
      updatedByUid: authUser.uid,
      updatedByName: activeMember?.name || 'Admin',
      clientEditedAtMs: Date.now(),
      updatedAt: serverTimestamp(),
    });
    showToast('Exam schedule created.');
    setModalOpen(false);
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Exams, Rooms & Admit Cards"
        subtitle="Exam date sheets, room capacity & printable A5 Admit Cards"
        actions={
          editable ? (
            <Button size="sm" onClick={() => setModalOpen(true)}>
              <Plus className="w-4 h-4" />New Exam Schedule
            </Button>
          ) : undefined
        }
      />

      {schedules.length === 0 ? (
        <EmptyState title="No exam schedules yet" description="Create an exam date sheet to generate student Admit Cards." />
      ) : (
        <div className="space-y-4">
          {schedules.map((ex) => {
            const seating = seatings.find((s) => s.examId === ex.id);
            return (
              <Card key={ex.id} className="p-5 space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <h3 className="text-base font-bold">{ex.title} ({ex.examType})</h3>
                    <p className="text-xs text-slate-500">
                      {ex.entries.length} scheduled papers · {rooms.length} exam rooms
                    </p>
                  </div>
                  {activeSchool && students[0] && (
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() => {
                        const st = students.find((s) => ex.entries.some((e) => e.className === s.className)) ?? students[0];
                        const alloc = seating?.allocations?.find((a) => a.studentId === st.id);
                        buildAdmitCardPdf(activeSchool, st, ex, alloc?.roomName, alloc?.seatNo).save(
                          `AdmitCard_${st.name}.pdf`
                        );
                      }}
                    >
                      <Download className="w-3.5 h-3.5" />Sample Admit Card PDF
                    </Button>
                  )}
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2 text-xs">
                  {ex.entries.map((entry, idx) => (
                    <div key={idx} className="rounded border border-slate-200 dark:border-slate-800 px-3 py-2">
                      <span className="font-mono-tabular font-semibold">{entry.dateIso}</span> · {entry.className} · {entry.subjectName}
                    </div>
                  ))}
                </div>
              </Card>
            );
          })}
        </div>
      )}

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title="Create Exam Schedule">
        <form onSubmit={handleCreateSchedule} className="space-y-3">
          <Input label="Exam Title *" value={title} onChange={(e) => setTitle(e.target.value)} required />
          <Select label="Exam Type" value={examType} onChange={(e) => setExamType(e.target.value as ExamSchedule['examType'])}>
            <option value="UT_I">UT-I</option>
            <option value="HALF_YEARLY">Half-Yearly</option>
            <option value="UT_II">UT-II</option>
            <option value="YEARLY">Yearly / Annual</option>
            <option value="CUSTOM">Custom</option>
          </Select>
          <div className="grid grid-cols-3 gap-2">
            <Input label="First Paper Date" type="date" value={dateIso} onChange={(e) => setDateIso(e.target.value)} />
            <Select label="Class" value={className} onChange={(e) => setClassName(e.target.value)}>
              {(activeSchool?.classes ?? []).map((c) => <option key={c.id} value={c.name}>{c.name}</option>)}
            </Select>
            <Input label="Subject" value={subjectName} onChange={(e) => setSubjectName(e.target.value)} />
          </div>
          <Input label="Withhold Admit Card if Fee Due > Rs." type="number" min={0} value={withholdDues} onChange={(e) => setWithholdDues(Number(e.target.value))} />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit"><Calendar className="w-4 h-4" />Save Schedule</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};

export const ClassDiaryView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, activeSession, canEdit, showToast } = useOrg();
  const editable = canEdit('classDiary');
  const [entries, setEntries] = useState<ClassDiaryEntry[]>([]);
  const [modalOpen, setModalOpen] = useState(false);

  const [className, setClassName] = useState(activeSchool?.classes?.[0]?.name || '1ST');
  const [section, setSection] = useState('A');
  const [subjectName, setSubjectName] = useState('ENGLISH');
  const [classwork, setClasswork] = useState('');
  const [homework, setHomework] = useState('');
  const [note, setNote] = useState('');

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const rows = await fetchCollectionList<ClassDiaryEntry>(
      ['organisations', activeOrgId, 'classDiaryEntries'],
      activeSchool.id
    );
    setEntries(rows.filter((r) => r.session === activeSession).sort((a, b) => b.createdAtMs - a.createdAtMs));
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id, activeSession]);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool || !authUser) return;
    const now = Date.now();
    await writeGenericDoc(
      ['organisations', activeOrgId, 'classDiaryEntries', makeSafeId('dry')],
      {
        schoolId: activeSchool.id,
        session: activeSession,
        dateIso: todayIsoDate(),
        className,
        section,
        subjectName: subjectName.trim() || 'GENERAL',
        classwork: classwork.trim(),
        homework: homework.trim(),
        note: note.trim(),
        photoBase64: '',
        authorUid: authUser.uid,
        authorName: activeMember?.name || 'Teacher',
        createdAtMs: now,
        updatedByUid: authUser.uid,
        updatedByName: activeMember?.name || 'Teacher',
        updatedAtMs: now,
        editHistory: [],
      },
      true
    );
    showToast('Class diary posted.');
    setModalOpen(false);
    setClasswork('');
    setHomework('');
    setNote('');
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Class Diary & Homework"
        subtitle="Daily classwork, homework & guardian instructions by class & subject"
        actions={editable ? <Button size="sm" onClick={() => setModalOpen(true)}><Plus className="w-4 h-4" />Post Diary</Button> : undefined}
      />
      {entries.length === 0 ? (
        <EmptyState title="No diary entries yet" description="Post daily classwork and homework for students and parents." />
      ) : (
        <div className="space-y-3">
          {entries.map((d) => (
            <Card key={d.id} className="p-4 space-y-1.5">
              <div className="flex justify-between text-xs text-slate-500">
                <span className="font-semibold text-[#0E4A6F] dark:text-sky-300">{d.className}-{d.section} · {d.subjectName}</span>
                <span className="font-mono-tabular">{d.dateIso} · By {d.authorName}</span>
              </div>
              {d.classwork && <div className="text-sm"><span className="font-semibold">Classwork:</span> {d.classwork}</div>}
              {d.homework && <div className="text-sm"><span className="font-semibold">Homework:</span> {d.homework}</div>}
              {d.note && <div className="text-xs text-slate-500">{d.note}</div>}
            </Card>
          ))}
        </div>
      )}

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title="Post Class Diary">
        <form onSubmit={handleSave} className="space-y-3">
          <div className="grid grid-cols-3 gap-2">
            <Select label="Class" value={className} onChange={(e) => setClassName(e.target.value)}>
              {(activeSchool?.classes ?? []).map((c) => <option key={c.id} value={c.name}>{c.name}</option>)}
            </Select>
            <Input label="Section" value={section} onChange={(e) => setSection(e.target.value.toUpperCase())} />
            <Input label="Subject" value={subjectName} onChange={(e) => setSubjectName(e.target.value)} required />
          </div>
          <Input label="Classwork" value={classwork} onChange={(e) => setClasswork(e.target.value)} />
          <Input label="Homework" value={homework} onChange={(e) => setHomework(e.target.value)} />
          <Input label="Note" value={note} onChange={(e) => setNote(e.target.value)} />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit"><BookOpen className="w-4 h-4" />Post Entry</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};

export const TeachersSetupView: React.FC = () => {
  const { authUser, activeOrgId, activeSchool, teachers, canEdit, showToast } = useOrg();
  const editable = canEdit('teachers');
  const [tab, setTab] = useState<'TEACHERS' | 'PERIODS' | 'ASSIGNMENTS'>('TEACHERS');
  const [modalOpen, setModalOpen] = useState(false);
  const [name, setName] = useState('');
  const [mobile, setMobile] = useState('');
  const [subjectsCsv, setSubjectsCsv] = useState('ENGLISH,MATHS');
  const [maxPerDay, setMaxPerDay] = useState(6);
  const [periodStruct, setPeriodStruct] = useState<PeriodStructure | null>(null);
  const [assignments, setAssignments] = useState<ClassAssignment[]>([]);
  const [localTeachers, setLocalTeachers] = useState<Teacher[]>(teachers);

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const [trList, psList, caList] = await Promise.all([
      fetchCollectionList<Teacher>(['organisations', activeOrgId, 'teachers']),
      fetchCollectionList<PeriodStructure>(['organisations', activeOrgId, 'periodStructures']),
      fetchCollectionList<ClassAssignment>(['organisations', activeOrgId, 'classAssignments'], activeSchool.id),
    ]);
    setLocalTeachers(trList);
    setPeriodStruct(psList.find((p) => p.schoolId === activeSchool.id) ?? null);
    setAssignments(caList);
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id]);

  const handleSaveTeacher = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool) return;
    await writeGenericDoc(
      ['organisations', activeOrgId, 'teachers', makeSafeId('tchr')],
      {
        name: name.trim(),
        mobile: mobile.trim(),
        email: '',
        photoBase64: '',
        subjects: subjectsCsv.split(',').map((s) => s.trim()).filter(Boolean),
        schoolIds: [activeSchool.id],
        maxPeriodsPerDay: Number(maxPerDay) || 6,
        maxConsecutivePeriods: 3,
        weeklyOffDays: ['SUN'],
        active: true,
        linkedMemberUid: '',
      },
      true
    );
    showToast('Teacher added.');
    setModalOpen(false);
    setName('');
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Teachers, Period Structure & Class Assignments"
        subtitle="Manage faculty, bell timings, and subject-teacher allocations"
        actions={
          <div className="flex gap-2">
            <Button size="sm" variant={tab === 'TEACHERS' ? 'primary' : 'outline'} onClick={() => setTab('TEACHERS')}>Teachers</Button>
            <Button size="sm" variant={tab === 'PERIODS' ? 'primary' : 'outline'} onClick={() => setTab('PERIODS')}>Period Structure</Button>
            <Button size="sm" variant={tab === 'ASSIGNMENTS' ? 'primary' : 'outline'} onClick={() => setTab('ASSIGNMENTS')}>Class Assignments</Button>
            {editable && tab === 'TEACHERS' && (
              <Button size="sm" variant="secondary" onClick={() => setModalOpen(true)}>
                <Plus className="w-4 h-4" />Add Teacher
              </Button>
            )}
          </div>
        }
      />

      {tab === 'TEACHERS' && (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr><th className="px-4 py-3">Name</th><th className="px-4 py-3">Mobile</th><th className="px-4 py-3">Subjects</th><th className="px-4 py-3">Max/Day</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {localTeachers.map((tr) => (
                <tr key={tr.id}>
                  <td className="px-4 py-2.5 font-medium">{tr.name}</td>
                  <td className="px-4 py-2.5 font-mono-tabular text-xs">{tr.mobile || '-'}</td>
                  <td className="px-4 py-2.5 text-xs">{tr.subjects.join(', ')}</td>
                  <td className="px-4 py-2.5 font-mono-tabular">{tr.maxPeriodsPerDay}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      {tab === 'PERIODS' && (
        <Card className="p-5 space-y-4">
          <div className="flex justify-between items-center">
            <div className="text-sm font-semibold">Bell Timing & Working Days</div>
            {editable && activeOrgId && activeSchool && authUser && (
              <Button
                size="sm"
                onClick={async () => {
                  const slots = createDefaultPeriodSlots();
                  await writeGenericDoc(
                    ['organisations', activeOrgId, 'periodStructures', activeSchool.id],
                    {
                      schoolId: activeSchool.id,
                      workingDays: WORKING_DAYS_DEFAULT,
                      slotsByDay: Object.fromEntries(WORKING_DAYS_DEFAULT.map((d) => [d, slots])),
                      updatedByUid: authUser.uid,
                    },
                    !periodStruct
                  );
                  showToast('Saved default 7-period bell schedule.');
                  refresh();
                }}
              >
                Save Default 7-Period Schedule
              </Button>
            )}
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-xs">
            {(periodStruct?.slotsByDay?.MON ?? createDefaultPeriodSlots()).map((s) => (
              <div key={s.slotId} className="rounded border border-slate-200 dark:border-slate-800 p-2.5">
                <div className="font-semibold">{s.label}</div>
                <div className="font-mono-tabular text-slate-500">{s.startTime} – {s.endTime}</div>
              </div>
            ))}
          </div>
        </Card>
      )}

      {tab === 'ASSIGNMENTS' && (
        <Card className="p-5 space-y-3">
          {assignments.length === 0 ? (
            <div className="text-sm text-slate-500">
              {localTeachers.length === 0 ? 'Add teachers first, then auto-seed class-subject assignments.' : 'No class assignments saved yet.'}
            </div>
          ) : (
            assignments.map((a) => (
              <div key={a.id} className="border-b pb-2 text-sm">
                <span className="font-semibold">{a.className}-{a.section}</span>: {a.subjectAssignments.map((s) => `${s.subjectName} (${s.periodsPerWeek}/wk)`).join(', ')}
              </div>
            ))
          )}
          {editable && localTeachers.length > 0 && activeOrgId && activeSchool && authUser && (
            <Button
              size="sm"
              variant="outline"
              onClick={async () => {
                for (const cls of activeSchool.classes) {
                  const grp = activeSchool.classGroups.find((g) => g.id === cls.groupId);
                  const subs = grp?.subjects ?? ['ENGLISH', 'MATH'];
                  const assignId = `ca_${activeSchool.id}_${cls.name}_A`.replace(/[^a-zA-Z0-9_-]/g, '_');
                  await writeGenericDoc(
                    ['organisations', activeOrgId, 'classAssignments', assignId],
                    {
                      schoolId: activeSchool.id,
                      className: cls.name,
                      section: 'A',
                      classTeacherId: localTeachers[0].id,
                      subjectAssignments: subs.map((s, idx) => ({
                        subjectName: s,
                        teacherId: localTeachers[idx % localTeachers.length].id,
                        periodsPerWeek: 4,
                      })),
                      updatedByUid: authUser.uid,
                    },
                    !assignments.some((x) => x.id === assignId)
                  );
                }
                showToast('Class assignments initialized.');
                refresh();
              }}
            >
              <Users className="w-3.5 h-3.5" />Auto-Map Class Assignments
            </Button>
          )}
        </Card>
      )}

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title="Add Teacher">
        <form onSubmit={handleSaveTeacher} className="space-y-3">
          <Input label="Teacher Name *" value={name} onChange={(e) => setName(e.target.value)} required />
          <Input label="Mobile" value={mobile} onChange={(e) => setMobile(e.target.value)} />
          <Input label="Subjects (comma separated)" value={subjectsCsv} onChange={(e) => setSubjectsCsv(e.target.value)} />
          <Input label="Max Periods / Day" type="number" min={1} max={12} value={maxPerDay} onChange={(e) => setMaxPerDay(Number(e.target.value))} />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit">Save Teacher</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
