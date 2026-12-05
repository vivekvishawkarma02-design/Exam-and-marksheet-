import React, { useMemo, useState } from 'react';
import {
  ArrowRight,
  Award,
  Cake,
  Download,
  Edit3,
  FileSpreadsheet,
  MessageSquare,
  Plus,
  Search,
  ShieldCheck,
  TrendingUp,
  Trash2,
  UserCheck,
  UserPlus,
  Users,
} from 'lucide-react';
import { doc, serverTimestamp, writeBatch } from 'firebase/firestore';
import { db } from '../../lib/firebase';
import { useOrg } from '../../store/OrgContext';
import {
  deleteStudentDoc,
  fetchCollectionList,
  makeSafeId,
  saveStudentDoc,
  writeGenericDoc,
  type AdmissionEnquiry,
} from '../../store/firestoreRepo';
import {
  buildWhatsAppUrl,
  DEFAULT_ENQUIRY_SOURCES,
  normalizeIndianPhone,
  t,
  todayIsoDate,
} from '../../domain/defaults';
import type { Student } from '../../domain/types';
import { downloadTextFile, parseCsvText, toCsvString } from '../../utils/csvUtils';
import {
  Button,
  Card,
  EmptyState,
  Input,
  Modal,
  SectionHeader,
  Select,
  StatusDot,
  fileToCompressedBase64,
} from '../../components/ui/Primitives';

export const StudentsHubView: React.FC = () => {
  const { setActiveRoute, isHindi, canView, students } = useOrg();
  const cards = [
    { route: 'students-register' as const, en: 'Student Register & Profile', hi: 'छात्र रजिस्टर', desc: 'Add, edit, search, photo & unified profile', show: canView('students') || canView('studentRegister'), icon: Users },
    { route: 'students-enquiry' as const, en: 'Admission Enquiry', hi: 'प्रवेश पूछताछ', desc: 'Follow-ups, WhatsApp & convert to admission', show: canView('enquiry'), icon: UserPlus },
    { route: 'students-import' as const, en: 'Bulk CSV Import', hi: 'बल्क CSV इम्पोर्ट', desc: 'Upload CSV roster with preview & validation', show: canView('students') || canView('studentRegister'), icon: FileSpreadsheet },
    { route: 'students-certificates' as const, en: 'Certificates (TC / Bonafide)', hi: 'प्रमाण पत्र', desc: 'Numbered TC, Bonafide & Character PDFs', show: canView('certificates'), icon: Award },
    { route: 'students-remarks' as const, en: 'Remarks & PTM', hi: 'टिप्पणी व पीटीएम', desc: 'Behaviour notes, follow-ups & PTM log', show: canView('studentRemarks'), icon: MessageSquare },
    { route: 'students-gate' as const, en: 'Gate Pass & Visitors', hi: 'गेट पास व आगंतुक', desc: 'Authorized pickups, early leave & visitor log', show: canView('gate'), icon: ShieldCheck },
    { route: 'students-birthdays' as const, en: 'Birthdays', hi: 'जन्मदिन', desc: 'Today & upcoming 7 days wishes', show: canView('students') || canView('studentRegister'), icon: Cake },
    { route: 'students-promotion' as const, en: 'Session & Class Promotion', hi: 'सत्र पदोन्नति', desc: '33% pass promotion wizard & carry-forward dues', show: canView('sessionPromotion'), icon: TrendingUp },
  ].filter((c) => c.show);

  return (
    <div className="space-y-6">
      <SectionHeader
        title={t(isHindi, 'छात्र प्रबंधन', 'Students Workspace')}
        subtitle={`${students.filter((s) => (s.status ?? 'ACTIVE') === 'ACTIVE').length} active students in current session`}
      />
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        {cards.map((c) => {
          const Icon = c.icon;
          return (
            <Card key={c.route} className="p-5 flex flex-col justify-between hover:border-[#0E4A6F]/50 transition-colors">
              <div>
                <div className="w-9 h-9 rounded-lg bg-[#0E4A6F]/10 text-[#0E4A6F] dark:text-sky-300 flex items-center justify-center mb-3">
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

export const StudentRegisterView: React.FC = () => {
  const { activeOrgId, activeSchool, activeSession, students, canEdit, isHindi, showToast } = useOrg();
  const editable = canEdit('students') || canEdit('studentRegister');

  const [classFilter, setClassFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState<'ACTIVE' | 'LEFT' | 'ALL'>('ACTIVE');
  const [search, setSearch] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<Student | null>(null);
  const [profileStudent, setProfileStudent] = useState<Student | null>(null);

  const [form, setForm] = useState({
    admNo: '',
    name: '',
    fatherName: '',
    motherName: '',
    dob: '',
    mobile: '',
    secondMobile: '',
    address: '',
    className: activeSchool?.classes?.[0]?.name || '1ST',
    section: 'A',
    rollNo: 1,
    admissionDate: todayIsoDate(),
    previousSchool: '',
    photoBase64: '',
    status: 'ACTIVE' as 'ACTIVE' | 'LEFT' | 'ARCHIVED',
  });

  const classes = activeSchool?.classes ?? [];

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return students
      .filter((s) => (statusFilter === 'ALL' ? true : (s.status ?? 'ACTIVE') === statusFilter))
      .filter((s) => (classFilter === 'ALL' ? true : s.className === classFilter))
      .filter(
        (s) =>
          !q ||
          s.name.toLowerCase().includes(q) ||
          s.admNo.toLowerCase().includes(q) ||
          s.fatherName.toLowerCase().includes(q) ||
          s.mobile.includes(q)
      )
      .sort((a, b) => a.className.localeCompare(b.className) || a.rollNo - b.rollNo);
  }, [students, statusFilter, classFilter, search]);

  const openNew = () => {
    const defaultClass = classes[0]?.name || '1ST';
    const nextRoll =
      students.filter((s) => s.className === defaultClass).reduce((m, s) => Math.max(m, s.rollNo), 0) + 1;
    setEditing(null);
    setForm({
      admNo: `ADM-${students.length + 101}`,
      name: '',
      fatherName: '',
      motherName: '',
      dob: '',
      mobile: '',
      secondMobile: '',
      address: '',
      className: defaultClass,
      section: classes[0]?.sections?.[0] || 'A',
      rollNo: nextRoll,
      admissionDate: todayIsoDate(),
      previousSchool: '',
      photoBase64: '',
      status: 'ACTIVE',
    });
    setModalOpen(true);
  };

  const openEdit = (st: Student) => {
    setEditing(st);
    setForm({
      admNo: st.admNo,
      name: st.name,
      fatherName: st.fatherName,
      motherName: st.motherName,
      dob: st.dob,
      mobile: st.mobile,
      secondMobile: st.secondMobile || '',
      address: st.address,
      className: st.className,
      section: st.section,
      rollNo: st.rollNo,
      admissionDate: st.admissionDate || '',
      previousSchool: st.previousSchool || '',
      photoBase64: st.photoBase64 || '',
      status: st.status ?? 'ACTIVE',
    });
    setModalOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool) return;
    const cls = classes.find((c) => c.name === form.className);
    try {
      await saveStudentDoc(activeOrgId, activeSchool.id, {
        id: editing?.id,
        isNew: !editing,
        schoolId: activeSchool.id,
        classId: cls?.id || 'cls_1',
        session: activeSession,
        admNo: form.admNo.trim(),
        name: form.name.trim(),
        fatherName: form.fatherName.trim(),
        motherName: form.motherName.trim(),
        dob: form.dob.trim(),
        mobile: form.mobile.trim(),
        secondMobile: form.secondMobile.trim(),
        address: form.address.trim(),
        photoBase64: form.photoBase64,
        className: form.className,
        section: form.section.trim() || 'A',
        rollNo: Math.max(1, Number(form.rollNo) || 1),
        admissionDate: form.admissionDate.trim(),
        previousSchool: form.previousSchool.trim(),
        status: form.status,
        sample: editing?.sample ?? false,
      });
      showToast(editing ? 'Student updated.' : 'Student added.');
      setModalOpen(false);
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to save student.');
    }
  };

  const handleExportCsv = () => {
    const csv = toCsvString(
      ['AdmNo', 'Name', 'FatherName', 'MotherName', 'DOB', 'Class', 'Section', 'RollNo', 'Mobile', 'Address', 'Status'],
      filtered.map((s) => [
        s.admNo,
        s.name,
        s.fatherName,
        s.motherName,
        s.dob,
        s.className,
        s.section,
        s.rollNo,
        s.mobile,
        s.address,
        s.status ?? 'ACTIVE',
      ])
    );
    downloadTextFile(csv, `students_${activeSession}.csv`);
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title={t(isHindi, 'छात्र रजिस्टर', 'Student Register')}
        subtitle={`${filtered.length} students · ${activeSchool?.name || ''}`}
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <Button variant="outline" size="sm" onClick={handleExportCsv}>
              <Download className="w-3.5 h-3.5" />
              Export CSV
            </Button>
            {editable && (
              <Button size="sm" onClick={openNew}>
                <Plus className="w-4 h-4" />
                Add Student
              </Button>
            )}
          </div>
        }
      />

      <Card className="p-4 flex flex-wrap items-center gap-3">
        <div className="relative flex-1 min-w-[200px]">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search name, Adm No, father, mobile..."
            className="w-full pl-9 pr-3 py-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-white dark:bg-[#0E1924] text-sm"
          />
        </div>
        <select
          value={classFilter}
          onChange={(e) => setClassFilter(e.target.value)}
          className="rounded-lg border border-slate-300 dark:border-slate-700 bg-white dark:bg-[#0E1924] px-3 py-2 text-sm"
        >
          <option value="ALL">All Classes</option>
          {classes.map((c) => (
            <option key={c.id} value={c.name}>
              {c.name}
            </option>
          ))}
        </select>
        <select
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value as 'ACTIVE' | 'LEFT' | 'ALL')}
          className="rounded-lg border border-slate-300 dark:border-slate-700 bg-white dark:bg-[#0E1924] px-3 py-2 text-sm"
        >
          <option value="ACTIVE">Active</option>
          <option value="LEFT">Left / TC</option>
          <option value="ALL">All Statuses</option>
        </select>
      </Card>

      {filtered.length === 0 ? (
        <EmptyState
          title="No students found"
          description="Add students manually or use Bulk CSV Import to upload your roster."
          action={editable ? <Button size="sm" onClick={openNew}>Add First Student</Button> : undefined}
        />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Roll</th>
                <th className="px-4 py-3">Adm No</th>
                <th className="px-4 py-3">Student</th>
                <th className="px-4 py-3">Class</th>
                <th className="px-4 py-3">Father</th>
                <th className="px-4 py-3">Mobile</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {filtered.map((s) => (
                <tr key={s.id} className="hover:bg-slate-50/70 dark:hover:bg-slate-800/30">
                  <td className="px-4 py-2.5 font-mono-tabular font-semibold">{s.rollNo}</td>
                  <td className="px-4 py-2.5 font-mono-tabular text-xs">{s.admNo}</td>
                  <td className="px-4 py-2.5">
                    <button
                      type="button"
                      onClick={() => setProfileStudent(s)}
                      className="font-semibold text-[#0E4A6F] dark:text-sky-300 hover:underline text-left cursor-pointer"
                    >
                      {s.name}
                    </button>
                  </td>
                  <td className="px-4 py-2.5">{s.className}-{s.section}</td>
                  <td className="px-4 py-2.5 text-slate-600 dark:text-slate-300">{s.fatherName || '-'}</td>
                  <td className="px-4 py-2.5 font-mono-tabular text-xs">{s.mobile || '-'}</td>
                  <td className="px-4 py-2.5">
                    <StatusDot
                      tone={(s.status ?? 'ACTIVE') === 'ACTIVE' ? 'emerald' : 'amber'}
                      label={s.status ?? 'ACTIVE'}
                    />
                  </td>
                  <td className="px-4 py-2.5 text-right whitespace-nowrap space-x-1">
                    {editable && (
                      <>
                        <Button size="sm" variant="ghost" onClick={() => openEdit(s)}>
                          <Edit3 className="w-3.5 h-3.5" />
                        </Button>
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={async () => {
                            if (activeOrgId && activeSchool && confirm(`Delete ${s.name}?`)) {
                              await deleteStudentDoc(activeOrgId, activeSchool.id, s.id);
                              showToast('Student deleted.');
                            }
                          }}
                        >
                          <Trash2 className="w-3.5 h-3.5 text-rose-500" />
                        </Button>
                      </>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      {/* Add/Edit Modal */}
      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editing ? `Edit ${editing.name}` : 'Add Student'}
        maxWidth="max-w-2xl"
      >
        <form onSubmit={handleSave} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Input label="Admission No *" value={form.admNo} onChange={(e) => setForm({ ...form, admNo: e.target.value })} required />
            <Select label="Class *" value={form.className} onChange={(e) => setForm({ ...form, className: e.target.value })}>
              {classes.map((c) => (
                <option key={c.id} value={c.name}>{c.name}</option>
              ))}
            </Select>
            <div className="grid grid-cols-2 gap-2">
              <Input label="Section *" value={form.section} onChange={(e) => setForm({ ...form, section: e.target.value.toUpperCase() })} required />
              <Input label="Roll No *" type="number" min={1} value={form.rollNo} onChange={(e) => setForm({ ...form, rollNo: Number(e.target.value) })} required />
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input label="Student Full Name *" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required />
            <Input label="Date of Birth (YYYY-MM-DD)" value={form.dob} onChange={(e) => setForm({ ...form, dob: e.target.value })} placeholder="2017-08-15" />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input label="Father's Name" value={form.fatherName} onChange={(e) => setForm({ ...form, fatherName: e.target.value })} />
            <Input label="Mother's Name" value={form.motherName} onChange={(e) => setForm({ ...form, motherName: e.target.value })} />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input label="Primary Mobile" value={form.mobile} onChange={(e) => setForm({ ...form, mobile: e.target.value })} />
            <Input label="Second Mobile" value={form.secondMobile} onChange={(e) => setForm({ ...form, secondMobile: e.target.value })} />
          </div>

          <Input label="Residential Address" value={form.address} onChange={(e) => setForm({ ...form, address: e.target.value })} />

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Input label="Admission Date" value={form.admissionDate} onChange={(e) => setForm({ ...form, admissionDate: e.target.value })} />
            <Input label="Previous School" value={form.previousSchool} onChange={(e) => setForm({ ...form, previousSchool: e.target.value })} />
            <Select label="Status" value={form.status} onChange={(e) => setForm({ ...form, status: e.target.value as 'ACTIVE' | 'LEFT' | 'ARCHIVED' })}>
              <option value="ACTIVE">ACTIVE</option>
              <option value="LEFT">LEFT</option>
            </Select>
          </div>

          <div>
            <span className="block text-xs font-medium text-slate-600 dark:text-slate-300 mb-1">Student Photo (optional)</span>
            <input
              type="file"
              accept="image/*"
              onChange={async (e) => {
                const file = e.target.files?.[0];
                if (file) {
                  const b64 = await fileToCompressedBase64(file);
                  setForm({ ...form, photoBase64: b64 });
                }
              }}
              className="text-xs text-slate-500"
            />
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit">Save Student</Button>
          </div>
        </form>
      </Modal>

      {/* Unified Student Profile Modal */}
      <Modal
        open={Boolean(profileStudent)}
        onClose={() => setProfileStudent(null)}
        title="Unified Student Profile"
        maxWidth="max-w-xl"
      >
        {profileStudent && (
          <div className="space-y-4 text-sm">
            <div className="flex items-center gap-4">
              {profileStudent.photoBase64 ? (
                <img src={profileStudent.photoBase64} alt={profileStudent.name} className="w-16 h-16 rounded-xl object-cover border" />
              ) : (
                <div className="w-16 h-16 rounded-xl bg-[#0E4A6F]/10 text-[#0E4A6F] flex items-center justify-center font-bold text-xl">
                  {profileStudent.name.charAt(0)}
                </div>
              )}
              <div>
                <h4 className="text-base font-bold">{profileStudent.name}</h4>
                <p className="text-xs text-slate-500">
                  Class {profileStudent.className}-{profileStudent.section} · Roll {profileStudent.rollNo} · Adm {profileStudent.admNo}
                </p>
                <p className="text-xs text-slate-500 mt-0.5">
                  Father: {profileStudent.fatherName || '-'} · Mother: {profileStudent.motherName || '-'}
                </p>
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3 rounded-lg bg-slate-50 dark:bg-slate-900 p-3 text-xs">
              <div><span className="text-slate-500">DOB:</span> {profileStudent.dob || '-'}</div>
              <div><span className="text-slate-500">Mobile:</span> {profileStudent.mobile || '-'}</div>
              <div className="col-span-2"><span className="text-slate-500">Address:</span> {profileStudent.address || '-'}</div>
              <div><span className="text-slate-500">Transport:</span> {profileStudent.usesTransport ? `${profileStudent.transportRouteName} (${profileStudent.transportStopName})` : 'No'}</div>
              <div><span className="text-slate-500">Status:</span> {profileStudent.status ?? 'ACTIVE'}</div>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
};

export const EnquiryView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, activeSession, canEdit, showToast } = useOrg();
  const editable = canEdit('enquiry');
  const [list, setList] = useState<AdmissionEnquiry[]>([]);
  const [loaded, setLoaded] = useState(false);
  const [modalOpen, setModalOpen] = useState(false);

  const [form, setForm] = useState({
    childName: '',
    classWanted: activeSchool?.classes?.[0]?.name || 'NURSERY',
    guardianName: '',
    mobile: '',
    source: 'Walk-in',
    notes: '',
    nextFollowUpDateIso: todayIsoDate(),
  });

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const rows = await fetchCollectionList<AdmissionEnquiry>(
      ['organisations', activeOrgId, 'admissionEnquiries'],
      activeSchool.id
    );
    setList(rows.sort((a, b) => b.createdAtMs - a.createdAtMs));
    setLoaded(true);
  };

  React.useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id]);

  const handleAdd = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool || !authUser) return;
    const id = makeSafeId('enq');
    const nowMs = Date.now();
    await writeGenericDoc(
      ['organisations', activeOrgId, 'admissionEnquiries', id],
      {
        schoolId: activeSchool.id,
        session: activeSession,
        childName: form.childName.trim(),
        classWanted: form.classWanted,
        guardianName: form.guardianName.trim(),
        mobile: normalizeIndianPhone(form.mobile),
        source: form.source,
        notes: form.notes.trim(),
        enquiryDateIso: todayIsoDate(),
        nextFollowUpDateIso: form.nextFollowUpDateIso || todayIsoDate(),
        status: 'NEW',
        lostReason: '',
        convertedStudentDocId: '',
        convertedStudentAdmNo: '',
        convertedAtMs: 0,
        createdByUid: authUser.uid,
        createdByName: activeMember?.name || 'Staff',
        createdAtMs: nowMs,
        updatedByUid: authUser.uid,
        updatedByName: activeMember?.name || 'Staff',
        clientEditedAtMs: nowMs,
      },
      true
    );
    showToast('Admission enquiry saved.');
    setModalOpen(false);
    refresh();
  };

  const handleConvert = async (enq: AdmissionEnquiry) => {
    if (!activeOrgId || !activeSchool || !authUser) return;
    const cls = activeSchool.classes.find((c) => c.name === enq.classWanted) ?? activeSchool.classes[0];
    const admNo = `ADM-${Math.floor(1000 + Math.random() * 9000)}`;
    const stId = await saveStudentDoc(activeOrgId, activeSchool.id, {
      isNew: true,
      schoolId: activeSchool.id,
      classId: cls?.id || 'cls_1',
      session: activeSession,
      admNo,
      name: enq.childName,
      fatherName: enq.guardianName,
      motherName: '',
      dob: '',
      mobile: enq.mobile,
      address: '',
      photoBase64: '',
      className: cls?.name || enq.classWanted || '1ST',
      section: 'A',
      rollNo: 1,
      admissionDate: todayIsoDate(),
      status: 'ACTIVE',
      sample: false,
    });
    await writeGenericDoc(
      ['organisations', activeOrgId, 'admissionEnquiries', enq.id],
      {
        status: 'ADMITTED',
        convertedStudentDocId: stId,
        convertedStudentAdmNo: admNo,
        convertedAtMs: Date.now(),
        updatedByUid: authUser.uid,
        updatedByName: activeMember?.name || 'Staff',
        clientEditedAtMs: Date.now(),
      },
      false
    );
    showToast(`Converted ${enq.childName} to Student (${admNo}).`);
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Admission Enquiries"
        subtitle="Track leads, follow-ups, WhatsApp outreach & 1-click admission conversion"
        actions={editable ? <Button size="sm" onClick={() => setModalOpen(true)}><Plus className="w-4 h-4" />New Enquiry</Button> : undefined}
      />

      {loaded && list.length === 0 ? (
        <EmptyState title="No admission enquiries yet" description="Record walk-in or phone enquiries to track follow-ups and convert to students." />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Child</th>
                <th className="px-4 py-3">Class</th>
                <th className="px-4 py-3">Guardian & Mobile</th>
                <th className="px-4 py-3">Follow-Up</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {list.map((e) => (
                <tr key={e.id}>
                  <td className="px-4 py-2.5 font-medium">{e.childName}</td>
                  <td className="px-4 py-2.5">{e.classWanted}</td>
                  <td className="px-4 py-2.5">
                    <div>{e.guardianName}</div>
                    <div className="text-xs font-mono-tabular text-slate-500">{e.mobile}</div>
                  </td>
                  <td className="px-4 py-2.5 font-mono-tabular text-xs">{e.nextFollowUpDateIso}</td>
                  <td className="px-4 py-2.5 text-xs font-semibold">{e.status}</td>
                  <td className="px-4 py-2.5 text-right space-x-2 whitespace-nowrap">
                    <a
                      href={buildWhatsAppUrl(e.mobile, `Hello ${e.guardianName}, regarding admission enquiry for ${e.childName} at ${activeSchool?.name || 'our school'}.`)}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex items-center px-2.5 py-1 rounded-md border border-emerald-300 text-emerald-700 dark:text-emerald-300 text-xs font-medium"
                    >
                      WhatsApp
                    </a>
                    {editable && e.status !== 'ADMITTED' && (
                      <Button size="sm" variant="secondary" onClick={() => handleConvert(e)}>
                        <UserCheck className="w-3.5 h-3.5" />
                        Admit
                      </Button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title="New Admission Enquiry">
        <form onSubmit={handleAdd} className="space-y-3">
          <Input label="Child Name *" value={form.childName} onChange={(e) => setForm({ ...form, childName: e.target.value })} required />
          <Select label="Class Wanted" value={form.classWanted} onChange={(e) => setForm({ ...form, classWanted: e.target.value })}>
            {(activeSchool?.classes ?? []).map((c) => (
              <option key={c.id} value={c.name}>{c.name}</option>
            ))}
          </Select>
          <Input label="Guardian Name *" value={form.guardianName} onChange={(e) => setForm({ ...form, guardianName: e.target.value })} required />
          <Input label="Mobile *" value={form.mobile} onChange={(e) => setForm({ ...form, mobile: e.target.value })} required />
          <Select label="Source" value={form.source} onChange={(e) => setForm({ ...form, source: e.target.value })}>
            {DEFAULT_ENQUIRY_SOURCES.map((src) => <option key={src} value={src}>{src}</option>)}
          </Select>
          <Input label="Next Follow-Up Date" type="date" value={form.nextFollowUpDateIso} onChange={(e) => setForm({ ...form, nextFollowUpDateIso: e.target.value })} />
          <Input label="Notes" value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit">Save Enquiry</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};

export const BulkImportView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, activeSession, students, showToast } = useOrg();
  const [csvText, setCsvText] = useState('');
  const [importing, setImporting] = useState(false);

  const parsedRows = useMemo(() => {
    const rows = parseCsvText(csvText);
    if (rows.length < 2) return [];
    return rows.slice(1).map((cols, idx) => ({
      rowIndex: idx + 2,
      admNo: cols[0] || `ADM-${students.length + idx + 1}`,
      name: cols[1] || '',
      fatherName: cols[2] || '',
      motherName: cols[3] || '',
      dob: cols[4] || '',
      className: cols[5] || activeSchool?.classes?.[0]?.name || '1ST',
      section: cols[6] || 'A',
      rollNo: Math.max(1, Number(cols[7]) || idx + 1),
      mobile: normalizeIndianPhone(cols[8] || ''),
      address: cols[9] || '',
    })).filter((r) => r.name.trim().length > 0);
  }, [csvText, students.length, activeSchool]);

  const handleDownloadTemplate = () => {
    const template = toCsvString(
      ['AdmNo', 'StudentName', 'FatherName', 'MotherName', 'DOB_YYYY-MM-DD', 'ClassName', 'Section', 'RollNo', 'Mobile', 'Address'],
      [['ADM-201', 'Rohan Kumar', 'Mahesh Kumar', 'Sita Devi', '2016-05-12', '1ST', 'A', '1', '9876543210', 'Civil Lines']]
    );
    downloadTextFile(template, 'student_import_template.csv');
  };

  const handleImport = async () => {
    if (!activeOrgId || !activeSchool || !authUser || parsedRows.length === 0) return;
    setImporting(true);
    try {
      const batch = writeBatch(db);
      for (const row of parsedRows.slice(0, 400)) {
        const cls = activeSchool.classes.find((c) => c.name.toUpperCase() === row.className.toUpperCase()) ?? activeSchool.classes[0];
        const id = makeSafeId('stu');
        batch.set(doc(db, 'organisations', activeOrgId, 'schools', activeSchool.id, 'students', id), {
          schoolId: activeSchool.id,
          classId: cls?.id || 'cls_1',
          session: activeSession,
          admNo: row.admNo,
          name: row.name,
          fatherName: row.fatherName,
          motherName: row.motherName,
          dob: row.dob,
          mobile: row.mobile,
          address: row.address,
          photoBase64: '',
          className: cls?.name || row.className,
          section: row.section || 'A',
          rollNo: row.rollNo,
          status: 'ACTIVE',
          sample: false,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
      }
      batch.set(doc(db, 'organisations', activeOrgId, 'bulkImportLogs', makeSafeId('imp')), {
        schoolId: activeSchool.id,
        session: activeSession,
        fileName: 'web_csv_import.csv',
        totalRows: parsedRows.length,
        addedCount: parsedRows.length,
        updatedCount: 0,
        skippedCount: 0,
        errorCount: 0,
        updateMatchingEnabled: false,
        actorUid: authUser.uid,
        actorName: activeMember?.name || 'Owner',
        importedAtMs: Date.now(),
        createdAt: serverTimestamp(),
      });
      await batch.commit();
      showToast(`Imported ${parsedRows.length} students into ${activeSchool.name}.`);
      setCsvText('');
    } finally {
      setImporting(false);
    }
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Bulk CSV Student Import"
        subtitle="Download CSV template, upload or paste rows, review preview, and batch import"
        actions={<Button variant="outline" size="sm" onClick={handleDownloadTemplate}><Download className="w-4 h-4" />Download CSV Template</Button>}
      />
      <Card className="p-5 space-y-4">
        <div className="flex flex-wrap items-center gap-4">
          <input
            type="file"
            accept=".csv,text/csv"
            onChange={(e) => {
              const file = e.target.files?.[0];
              if (!file) return;
              const reader = new FileReader();
              reader.onload = () => setCsvText(String(reader.result || ''));
              reader.readAsText(file);
            }}
            className="text-sm"
          />
          <span className="text-xs text-slate-500">Or paste CSV below (first line header):</span>
        </div>
        <textarea
          rows={6}
          value={csvText}
          onChange={(e) => setCsvText(e.target.value)}
          placeholder="AdmNo,StudentName,FatherName,MotherName,DOB,ClassName,Section,RollNo,Mobile,Address"
          className="w-full rounded-lg border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-[#0E1924] p-3 text-xs font-mono-tabular"
        />
        {parsedRows.length > 0 && (
          <div className="flex items-center justify-between pt-2">
            <span className="text-sm font-medium">{parsedRows.length} valid student rows ready to import</span>
            <Button onClick={handleImport} disabled={importing}>{importing ? 'Importing...' : `Import ${parsedRows.length} Students`}</Button>
          </div>
        )}
      </Card>
    </div>
  );
};
