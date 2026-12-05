import React, { useEffect, useMemo, useState } from 'react';
import {
  Award,
  Cake,
  CheckCircle2,
  Download,
  Plus,
  ShieldCheck,
  TrendingUp,
} from 'lucide-react';
import { doc, serverTimestamp, writeBatch } from 'firebase/firestore';
import { db } from '../../lib/firebase';
import { calculateStudentPerformance } from '@lib/calc';
import { useOrg } from '../../store/OrgContext';
import {
  deleteGenericDoc,
  fetchCollectionList,
  getNextCertificateNumber,
  makeSafeId,
  writeGenericDoc,
  type AuthorizedPickup,
  type BirthdayWish,
  type GatePass,
  type ParentMeeting,
  type SchoolCertificate,
  type StudentRemark,
  type VisitorEntry,
} from '../../store/firestoreRepo';
import {
  buildWhatsAppUrl,
  DEFAULT_REMARK_CATEGORIES,
  todayIsoDate,
} from '../../domain/defaults';
import {
  buildSubjectMarksInput,
  getBirthdayCelebrationDaysAway,
  getSubjectsForClass,
} from '../../domain/engines';
import { buildCertificatePdf, buildGatePassPdf } from '../../utils/pdfGenerator';
import {
  Button,
  Card,
  EmptyState,
  Input,
  Modal,
  SectionHeader,
  Select,
  StatusDot,
} from '../../components/ui/Primitives';

export const CertificatesView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, activeSession, students, canEdit, showToast } = useOrg();
  const editable = canEdit('certificates');
  const [certs, setCerts] = useState<SchoolCertificate[]>([]);
  const [modalOpen, setModalOpen] = useState(false);
  const [studentId, setStudentId] = useState('');
  const [certType, setCertType] = useState<'TC' | 'BONAFIDE' | 'CHARACTER'>('BONAFIDE');
  const [reason, setReason] = useState('');
  const [conduct, setConduct] = useState('Good');

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const rows = await fetchCollectionList<SchoolCertificate>(
      ['organisations', activeOrgId, 'schoolCertificates'],
      activeSchool.id
    );
    setCerts(rows.sort((a, b) => b.issuedAtMs - a.issuedAtMs));
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id]);

  const handleIssue = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool || !authUser) return;
    const st = students.find((s) => s.id === studentId);
    if (!st) return;
    const num = getNextCertificateNumber(certs, certType);
    const id = makeSafeId('cert');
    await writeGenericDoc(
      ['organisations', activeOrgId, 'schoolCertificates', id],
      {
        schoolId: activeSchool.id,
        session: activeSession,
        certificateType: certType,
        certificateNumber: num.certificateNumber,
        deviceNodeCode: num.deviceNodeCode,
        sequenceNo: num.sequenceNo,
        issueDateIso: todayIsoDate(),
        studentId: st.id,
        studentName: st.name,
        studentAdmNo: st.admNo,
        fatherName: st.fatherName,
        motherName: st.motherName,
        dob: st.dob,
        className: st.className,
        section: st.section,
        rollNo: st.rollNo,
        admissionDate: st.admissionDate || '',
        address: st.address,
        reasonForLeaving: reason,
        lastAttendanceDateIso: todayIsoDate(),
        conduct: conduct || 'Good',
        promotionStatus: '',
        feeDuesStatus: 'Cleared',
        remarks: '',
        status: 'ISSUED',
        issuedByUid: authUser.uid,
        issuedByName: activeMember?.name || 'Admin',
        issuedAtMs: Date.now(),
        cancelledAtMs: 0,
        cancelledByUid: '',
        cancelledByName: '',
        cancelReason: '',
        reissuedFromCertId: '',
        reissuedFromCertNumber: '',
      },
      true
    );
    showToast(`Issued ${num.certificateNumber}`);
    setModalOpen(false);
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="School Certificates (TC / Bonafide / Character)"
        subtitle="Numbered certificate register with instant A4 PDF generation"
        actions={
          editable ? (
            <Button size="sm" onClick={() => { setStudentId(students[0]?.id || ''); setModalOpen(true); }}>
              <Plus className="w-4 h-4" />Issue Certificate
            </Button>
          ) : undefined
        }
      />

      {certs.length === 0 ? (
        <EmptyState title="No certificates issued" description="Issue TC, Bonafide, or Character certificates with PDF download." />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Number</th>
                <th className="px-4 py-3">Type</th>
                <th className="px-4 py-3">Student</th>
                <th className="px-4 py-3">Date</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {certs.map((c) => (
                <tr key={c.id}>
                  <td className="px-4 py-2.5 font-mono-tabular font-semibold">{c.certificateNumber}</td>
                  <td className="px-4 py-2.5">{c.certificateType}</td>
                  <td className="px-4 py-2.5">{c.studentName} ({c.className}-{c.section})</td>
                  <td className="px-4 py-2.5 font-mono-tabular text-xs">{c.issueDateIso}</td>
                  <td className="px-4 py-2.5">
                    <StatusDot tone={c.status === 'ISSUED' ? 'emerald' : 'rose'} label={c.status} />
                  </td>
                  <td className="px-4 py-2.5 text-right space-x-2">
                    {activeSchool && (
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() => buildCertificatePdf(activeSchool, c).save(`${c.certificateNumber}.pdf`)}
                      >
                        <Download className="w-3.5 h-3.5" />PDF
                      </Button>
                    )}
                    {editable && c.status === 'ISSUED' && (
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={async () => {
                          const cancelReason = prompt('Reason for cancelling certificate?');
                          if (!cancelReason || !activeOrgId || !authUser) return;
                          await writeGenericDoc(
                            ['organisations', activeOrgId, 'schoolCertificates', c.id],
                            {
                              status: 'CANCELLED',
                              cancelledAtMs: Date.now(),
                              cancelledByUid: authUser.uid,
                              cancelledByName: activeMember?.name || 'Admin',
                              cancelReason,
                            },
                            false
                          );
                          showToast('Certificate cancelled.');
                          refresh();
                        }}
                      >
                        Cancel
                      </Button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title="Issue School Certificate">
        <form onSubmit={handleIssue} className="space-y-3">
          <Select label="Student *" value={studentId} onChange={(e) => setStudentId(e.target.value)} required>
            {students.map((s) => <option key={s.id} value={s.id}>{s.name} ({s.className}-{s.section})</option>)}
          </Select>
          <Select label="Certificate Type *" value={certType} onChange={(e) => setCertType(e.target.value as 'TC' | 'BONAFIDE' | 'CHARACTER')}>
            <option value="BONAFIDE">Bonafide Certificate</option>
            <option value="CHARACTER">Character Certificate</option>
            <option value="TC">Transfer Certificate (TC)</option>
          </Select>
          <Input label="Conduct" value={conduct} onChange={(e) => setConduct(e.target.value)} required />
          <Input label="Reason / Purpose" value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Parent transfer / scholarship" />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit"><Award className="w-4 h-4" />Issue</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};

export const RemarksAndPtmView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, activeSession, students, canEdit, showToast } = useOrg();
  const editable = canEdit('studentRemarks');
  const [tab, setTab] = useState<'REMARKS' | 'PTM'>('REMARKS');
  const [remarks, setRemarks] = useState<StudentRemark[]>([]);
  const [ptms, setPtms] = useState<ParentMeeting[]>([]);
  const [modalOpen, setModalOpen] = useState(false);

  const [studentId, setStudentId] = useState('');
  const [category, setCategory] = useState(DEFAULT_REMARK_CATEGORIES[0]);
  const [note, setNote] = useState('');
  const [followUpDateIso, setFollowUpDateIso] = useState('');

  const [ptmTitle, setPtmTitle] = useState('');
  const [ptmDate, setPtmDate] = useState(todayIsoDate());
  const [ptmTime, setPtmTime] = useState('10:00 AM');
  const [ptmClass, setPtmClass] = useState('1ST');

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const [rList, pList] = await Promise.all([
      fetchCollectionList<StudentRemark>(['organisations', activeOrgId, 'studentRemarks'], activeSchool.id),
      fetchCollectionList<ParentMeeting>(['organisations', activeOrgId, 'parentMeetings'], activeSchool.id),
    ]);
    setRemarks(rList.sort((a, b) => b.createdAtMs - a.createdAtMs));
    setPtms(pList.sort((a, b) => b.createdAtMs - a.createdAtMs));
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id]);

  const handleSaveRemark = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool || !authUser) return;
    const st = students.find((s) => s.id === studentId);
    if (!st) return;
    const now = Date.now();
    await writeGenericDoc(
      ['organisations', activeOrgId, 'studentRemarks', makeSafeId('rem')],
      {
        schoolId: activeSchool.id,
        session: activeSession,
        studentId: st.id,
        studentAdmNo: st.admNo,
        studentName: st.name,
        className: st.className,
        section: st.section,
        rollNo: st.rollNo,
        dateIso: todayIsoDate(),
        category,
        note: note.trim(),
        followUpDateIso,
        followUpCompleted: false,
        followUpCompletedNote: '',
        status: 'ACTIVE',
        cancelledReason: '',
        cancelledByUid: '',
        cancelledByName: '',
        cancelledAtMs: 0,
        authorUid: authUser.uid,
        authorName: activeMember?.name || 'Teacher',
        createdAtMs: now,
        updatedAtMs: now,
      },
      true
    );
    showToast('Remark saved.');
    setModalOpen(false);
    setNote('');
    refresh();
  };

  const handleSavePtm = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool || !authUser) return;
    const now = Date.now();
    const classStudents = students.filter((s) => ptmClass === 'ALL' || s.className === ptmClass);
    await writeGenericDoc(
      ['organisations', activeOrgId, 'parentMeetings', makeSafeId('ptm')],
      {
        schoolId: activeSchool.id,
        session: activeSession,
        title: ptmTitle.trim(),
        dateIso: ptmDate,
        timeLabel: ptmTime,
        className: ptmClass,
        section: 'A',
        agenda: 'Term progress & attendance review',
        entries: classStudents.map((s) => ({
          studentId: s.id,
          studentName: s.name,
          admNo: s.admNo,
          attended: false,
          guardianName: s.fatherName,
          note: '',
        })),
        createdByUid: authUser.uid,
        createdByName: activeMember?.name || 'Teacher',
        createdAtMs: now,
        updatedAtMs: now,
      },
      true
    );
    showToast('PTM scheduled.');
    setModalOpen(false);
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Student Remarks & PTM Log"
        subtitle="Behaviour & academic observations with follow-ups and parent-teacher meetings"
        actions={
          <div className="flex gap-2">
            <Button size="sm" variant={tab === 'REMARKS' ? 'primary' : 'outline'} onClick={() => setTab('REMARKS')}>Remarks</Button>
            <Button size="sm" variant={tab === 'PTM' ? 'primary' : 'outline'} onClick={() => setTab('PTM')}>PTM Register</Button>
            {editable && (
              <Button size="sm" variant="secondary" onClick={() => { setStudentId(students[0]?.id || ''); setModalOpen(true); }}>
                <Plus className="w-4 h-4" />{tab === 'REMARKS' ? 'Add Remark' : 'New PTM'}
              </Button>
            )}
          </div>
        }
      />

      {tab === 'REMARKS' ? (
        remarks.length === 0 ? (
          <EmptyState title="No remarks logged" description="Add academic, behaviour, or appreciation remarks for students." />
        ) : (
          <div className="space-y-3">
            {remarks.map((r) => (
              <Card key={r.id} className="p-4 flex flex-wrap items-center justify-between gap-3">
                <div>
                  <div className="text-sm font-semibold">{r.studentName} ({r.className}-{r.section}) · <span className="text-[#0D6E75]">{r.category}</span></div>
                  <p className="text-sm text-slate-600 dark:text-slate-300 mt-0.5">{r.note}</p>
                  <div className="text-xs text-slate-500 mt-1">By {r.authorName} on {r.dateIso}{r.followUpDateIso ? ` · Follow-up: ${r.followUpDateIso}` : ''}</div>
                </div>
                {r.followUpDateIso && !r.followUpCompleted && editable && (
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={async () => {
                      if (!activeOrgId) return;
                      await writeGenericDoc(
                        ['organisations', activeOrgId, 'studentRemarks', r.id],
                        { followUpCompleted: true, followUpCompletedNote: 'Completed', updatedAtMs: Date.now() },
                        false
                      );
                      refresh();
                    }}
                  >
                    <CheckCircle2 className="w-3.5 h-3.5" />Mark Follow-up Done
                  </Button>
                )}
              </Card>
            ))}
          </div>
        )
      ) : ptms.length === 0 ? (
        <EmptyState title="No PTM sessions logged" description="Schedule Parent-Teacher Meetings and track parent attendance." />
      ) : (
        <div className="space-y-3">
          {ptms.map((p) => (
            <Card key={p.id} className="p-4">
              <div className="font-semibold text-sm">{p.title} ({p.className})</div>
              <div className="text-xs text-slate-500">{p.dateIso} · {p.timeLabel} · {p.entries.length} parents listed</div>
            </Card>
          ))}
        </div>
      )}

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title={tab === 'REMARKS' ? 'Add Student Remark' : 'Schedule PTM'}>
        {tab === 'REMARKS' ? (
          <form onSubmit={handleSaveRemark} className="space-y-3">
            <Select label="Student *" value={studentId} onChange={(e) => setStudentId(e.target.value)}>
              {students.map((s) => <option key={s.id} value={s.id}>{s.name} ({s.className}-{s.section})</option>)}
            </Select>
            <Select label="Category" value={category} onChange={(e) => setCategory(e.target.value)}>
              {DEFAULT_REMARK_CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
            </Select>
            <Input label="Observation / Note *" value={note} onChange={(e) => setNote(e.target.value)} required />
            <Input label="Follow-Up Date (optional)" type="date" value={followUpDateIso} onChange={(e) => setFollowUpDateIso(e.target.value)} />
            <div className="flex justify-end gap-2 pt-2">
              <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
              <Button type="submit">Save Remark</Button>
            </div>
          </form>
        ) : (
          <form onSubmit={handleSavePtm} className="space-y-3">
            <Input label="PTM Title *" value={ptmTitle} onChange={(e) => setPtmTitle(e.target.value)} placeholder="Term-I Parent Review" required />
            <Input label="Date" type="date" value={ptmDate} onChange={(e) => setPtmDate(e.target.value)} required />
            <Input label="Time" value={ptmTime} onChange={(e) => setPtmTime(e.target.value)} required />
            <Select label="Class" value={ptmClass} onChange={(e) => setPtmClass(e.target.value)}>
              <option value="ALL">ALL</option>
              {(activeSchool?.classes ?? []).map((c) => <option key={c.id} value={c.name}>{c.name}</option>)}
            </Select>
            <div className="flex justify-end gap-2 pt-2">
              <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
              <Button type="submit">Create PTM</Button>
            </div>
          </form>
        )}
      </Modal>
    </div>
  );
};

export const GateAndVisitorsView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, activeSession, students, canEdit, showToast } = useOrg();
  const editable = canEdit('gate');
  const [tab, setTab] = useState<'PASSES' | 'VISITORS' | 'PICKUPS'>('PASSES');
  const [passes, setPasses] = useState<GatePass[]>([]);
  const [visitors, setVisitors] = useState<VisitorEntry[]>([]);
  const [pickups, setPickups] = useState<AuthorizedPickup[]>([]);
  const [modalOpen, setModalOpen] = useState(false);

  const [studentId, setStudentId] = useState('');
  const [pickupName, setPickupName] = useState('');
  const [pickupRelation, setPickupRelation] = useState('Father');
  const [pickupMobile, setPickupMobile] = useState('');
  const [reason, setReason] = useState('');
  const [phoneConfirmed, setPhoneConfirmed] = useState(true);

  const [visitorName, setVisitorName] = useState('');
  const [visitorMobile, setVisitorMobile] = useState('');
  const [visitorPurpose, setVisitorPurpose] = useState('');
  const [whomToMeet, setWhomToMeet] = useState('Principal');

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const [gp, vis, pk] = await Promise.all([
      fetchCollectionList<GatePass>(['organisations', activeOrgId, 'gatePasses'], activeSchool.id),
      fetchCollectionList<VisitorEntry>(['organisations', activeOrgId, 'visitorEntries'], activeSchool.id),
      fetchCollectionList<AuthorizedPickup>(['organisations', activeOrgId, 'studentAuthorizedPickups'], activeSchool.id),
    ]);
    setPasses(gp.sort((a, b) => b.createdAtMs - a.createdAtMs));
    setVisitors(vis.sort((a, b) => b.createdAtMs - a.createdAtMs));
    setPickups(pk);
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id]);

  const handleIssuePass = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool || !authUser) return;
    const st = students.find((s) => s.id === studentId);
    if (!st) return;
    const passNumber = `GP-${String(passes.length + 1).padStart(4, '0')}`;
    const nowTime = new Date().toTimeString().slice(0, 5);
    await writeGenericDoc(
      ['organisations', activeOrgId, 'gatePasses', makeSafeId('gp')],
      {
        passNumber,
        schoolId: activeSchool.id,
        session: activeSession,
        dateIso: todayIsoDate(),
        leaveTime: nowTime,
        studentId: st.id,
        studentAdmNo: st.admNo,
        studentName: st.name,
        className: st.className,
        section: st.section,
        rollNo: st.rollNo,
        reason: reason.trim(),
        pickupPersonId: '',
        pickupPersonName: pickupName.trim(),
        pickupRelation,
        pickupMobile,
        isOneTimePickup: true,
        oneTimeNote: 'Gate check',
        guardianPhoneConfirmed: phoneConfirmed,
        approvedByUid: authUser.uid,
        approvedByName: activeMember?.name || 'Admin',
        markedHalfDayAttendance: false,
        attendanceNote: '',
        createdByUid: authUser.uid,
        createdByName: activeMember?.name || 'Staff',
        createdAtMs: Date.now(),
      },
      true
    );
    showToast(`Gate pass ${passNumber} issued.`);
    setModalOpen(false);
    refresh();
  };

  const handleLogVisitor = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool || !authUser) return;
    const now = Date.now();
    await writeGenericDoc(
      ['organisations', activeOrgId, 'visitorEntries', makeSafeId('vis')],
      {
        schoolId: activeSchool.id,
        dateIso: todayIsoDate(),
        visitorName: visitorName.trim(),
        mobile: visitorMobile.trim(),
        purpose: visitorPurpose.trim(),
        whomToMeet: whomToMeet.trim(),
        timeIn: new Date().toTimeString().slice(0, 5),
        timeOut: '',
        status: 'IN',
        photoBase64: '',
        recordedByUid: authUser.uid,
        recordedByName: activeMember?.name || 'Gate',
        signedOutByUid: '',
        signedOutByName: '',
        createdAtMs: now,
        updatedAtMs: now,
      },
      true
    );
    showToast('Visitor checked in.');
    setModalOpen(false);
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Gate Pass, Pickups & Visitor Register"
        subtitle="Verified student early release passes and school campus visitor log"
        actions={
          <div className="flex flex-wrap gap-2">
            <Button size="sm" variant={tab === 'PASSES' ? 'primary' : 'outline'} onClick={() => setTab('PASSES')}>Gate Passes</Button>
            <Button size="sm" variant={tab === 'VISITORS' ? 'primary' : 'outline'} onClick={() => setTab('VISITORS')}>Visitors</Button>
            <Button size="sm" variant={tab === 'PICKUPS' ? 'primary' : 'outline'} onClick={() => setTab('PICKUPS')}>Authorized Pickups</Button>
            {editable && tab !== 'PICKUPS' && (
              <Button size="sm" variant="secondary" onClick={() => { setStudentId(students[0]?.id || ''); setModalOpen(true); }}>
                <Plus className="w-4 h-4" />{tab === 'PASSES' ? 'Issue Gate Pass' : 'Check-In Visitor'}
              </Button>
            )}
          </div>
        }
      />

      {tab === 'PASSES' && (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Pass No</th>
                <th className="px-4 py-3">Student</th>
                <th className="px-4 py-3">Pickup Person</th>
                <th className="px-4 py-3">Reason</th>
                <th className="px-4 py-3 text-right">PDF</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {passes.map((p) => (
                <tr key={p.id}>
                  <td className="px-4 py-2.5 font-mono-tabular font-semibold">{p.passNumber}</td>
                  <td className="px-4 py-2.5">{p.studentName} ({p.className}-{p.section})</td>
                  <td className="px-4 py-2.5">{p.pickupPersonName} ({p.pickupRelation})</td>
                  <td className="px-4 py-2.5">{p.reason}</td>
                  <td className="px-4 py-2.5 text-right">
                    {activeSchool && (
                      <Button size="sm" variant="outline" onClick={() => buildGatePassPdf(activeSchool, p).save(`${p.passNumber}.pdf`)}>
                        <Download className="w-3.5 h-3.5" />PDF
                      </Button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      {tab === 'VISITORS' && (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Visitor</th>
                <th className="px-4 py-3">Purpose</th>
                <th className="px-4 py-3">To Meet</th>
                <th className="px-4 py-3">In / Out</th>
                <th className="px-4 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {visitors.map((v) => (
                <tr key={v.id}>
                  <td className="px-4 py-2.5 font-medium">{v.visitorName} <span className="text-xs text-slate-500">{v.mobile}</span></td>
                  <td className="px-4 py-2.5">{v.purpose}</td>
                  <td className="px-4 py-2.5">{v.whomToMeet}</td>
                  <td className="px-4 py-2.5 font-mono-tabular text-xs">{v.timeIn} – {v.timeOut || 'Inside'}</td>
                  <td className="px-4 py-2.5 text-right">
                    {v.status === 'IN' && editable && (
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={async () => {
                          if (!activeOrgId || !authUser) return;
                          await writeGenericDoc(
                            ['organisations', activeOrgId, 'visitorEntries', v.id],
                            {
                              status: 'OUT',
                              timeOut: new Date().toTimeString().slice(0, 5),
                              signedOutByUid: authUser.uid,
                              signedOutByName: activeMember?.name || 'Gate',
                              updatedAtMs: Date.now(),
                            },
                            false
                          );
                          refresh();
                        }}
                      >
                        Sign Out
                      </Button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      {tab === 'PICKUPS' && (
        <Card className="p-4">
          {pickups.length === 0 ? (
            <div className="text-sm text-slate-500">No saved pickup guardians yet.</div>
          ) : (
            <div className="space-y-2">
              {pickups.map((pk) => (
                <div key={pk.id} className="flex justify-between text-sm border-b pb-2">
                  <span>{pk.personName} ({pk.relation}) for {pk.studentName}</span>
                  {editable && (
                    <button
                      type="button"
                      className="text-xs text-rose-600"
                      onClick={() => activeOrgId && deleteGenericDoc(['organisations', activeOrgId, 'studentAuthorizedPickups', pk.id]).then(refresh)}
                    >
                      Remove
                    </button>
                  )}
                </div>
              ))}
            </div>
          )}
        </Card>
      )}

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title={tab === 'PASSES' ? 'Issue Gate Pass' : 'Visitor Check-In'}>
        {tab === 'PASSES' ? (
          <form onSubmit={handleIssuePass} className="space-y-3">
            <Select label="Student *" value={studentId} onChange={(e) => setStudentId(e.target.value)}>
              {students.map((s) => <option key={s.id} value={s.id}>{s.name} ({s.className}-{s.section})</option>)}
            </Select>
            <Input label="Pickup Person Name *" value={pickupName} onChange={(e) => setPickupName(e.target.value)} required />
            <div className="grid grid-cols-2 gap-2">
              <Input label="Relation" value={pickupRelation} onChange={(e) => setPickupRelation(e.target.value)} required />
              <Input label="Mobile" value={pickupMobile} onChange={(e) => setPickupMobile(e.target.value)} />
            </div>
            <Input label="Reason for Early Leave *" value={reason} onChange={(e) => setReason(e.target.value)} required />
            <label className="flex items-center gap-2 text-xs">
              <input type="checkbox" checked={phoneConfirmed} onChange={(e) => setPhoneConfirmed(e.target.checked)} />
              Guardian confirmed by phone call
            </label>
            <div className="flex justify-end gap-2 pt-2">
              <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
              <Button type="submit" disabled={!phoneConfirmed}><ShieldCheck className="w-4 h-4" />Issue Pass</Button>
            </div>
          </form>
        ) : (
          <form onSubmit={handleLogVisitor} className="space-y-3">
            <Input label="Visitor Name *" value={visitorName} onChange={(e) => setVisitorName(e.target.value)} required />
            <Input label="Mobile" value={visitorMobile} onChange={(e) => setVisitorMobile(e.target.value)} />
            <Input label="Purpose *" value={visitorPurpose} onChange={(e) => setVisitorPurpose(e.target.value)} required />
            <Input label="Whom to Meet *" value={whomToMeet} onChange={(e) => setWhomToMeet(e.target.value)} required />
            <div className="flex justify-end gap-2 pt-2">
              <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
              <Button type="submit">Log Visitor</Button>
            </div>
          </form>
        )}
      </Modal>
    </div>
  );
};

export const BirthdaysView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, students, teachers, showToast } = useOrg();
  const [wishes, setWishes] = useState<BirthdayWish[]>([]);

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const rows = await fetchCollectionList<BirthdayWish>(
      ['organisations', activeOrgId, 'birthdayWishes'],
      activeSchool.id
    );
    setWishes(rows);
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id]);

  const upcoming = useMemo(() => {
    const items: Array<{ type: 'STUDENT' | 'TEACHER'; id: string; name: string; sub: string; mobile: string; daysAway: number }> = [];
    for (const s of students) {
      const d = getBirthdayCelebrationDaysAway(s.dob);
      if (d !== null && d <= 7) {
        items.push({ type: 'STUDENT', id: s.id, name: s.name, sub: `${s.className}-${s.section}`, mobile: s.mobile, daysAway: d });
      }
    }
    for (const tr of teachers) {
      if (!tr.dob) continue;
      const d = getBirthdayCelebrationDaysAway(tr.dob);
      if (d !== null && d <= 7) {
        items.push({ type: 'TEACHER', id: tr.id, name: tr.name, sub: 'Teacher', mobile: tr.mobile, daysAway: d });
      }
    }
    return items.sort((a, b) => a.daysAway - b.daysAway);
  }, [students, teachers]);

  const logWish = async (item: typeof upcoming[number]) => {
    if (!activeOrgId || !activeSchool || !authUser) return;
    await writeGenericDoc(
      ['organisations', activeOrgId, 'birthdayWishes', `${item.id}_${todayIsoDate()}`],
      {
        schoolId: activeSchool.id,
        personType: item.type,
        personId: item.id,
        personName: item.name,
        celebrationDateIso: todayIsoDate(),
        celebrationYear: new Date().getFullYear(),
        wishedByUid: authUser.uid,
        wishedByName: activeMember?.name || 'Staff',
        wishedAtMs: Date.now(),
        channel: 'WHATSAPP',
      },
      false
    ).catch(async () => {
      await writeGenericDoc(
        ['organisations', activeOrgId, 'birthdayWishes', makeSafeId('bday')],
        {
          schoolId: activeSchool.id,
          personType: item.type,
          personId: item.id,
          personName: item.name,
          celebrationDateIso: todayIsoDate(),
          celebrationYear: new Date().getFullYear(),
          wishedByUid: authUser.uid,
          wishedByName: activeMember?.name || 'Staff',
          wishedAtMs: Date.now(),
          channel: 'WHATSAPP',
        },
        true
      );
    });
    showToast(`Birthday wish logged for ${item.name}`);
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Birthdays (Today & Next 7 Days)"
        subtitle="Includes Leap Year Feb 29 handling and direct WhatsApp wishes"
      />
      {upcoming.length === 0 ? (
        <EmptyState title="No birthdays in the next 7 days" description="Ensure student DOBs (YYYY-MM-DD) are filled in the Student Register." />
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {upcoming.map((item) => {
            const wished = wishes.some((w) => w.personId === item.id && w.celebrationDateIso === todayIsoDate());
            const msg = `Happy Birthday ${item.name}! Wishing you a wonderful year ahead from ${activeSchool?.name || 'School'}.`;
            return (
              <Card key={item.id} className="p-4 flex items-center justify-between gap-3">
                <div className="flex items-center gap-3">
                  <div className="w-10 h-10 rounded-lg bg-amber-50 dark:bg-amber-950/40 text-amber-600 flex items-center justify-center">
                    <Cake className="w-5 h-5" />
                  </div>
                  <div>
                    <div className="font-semibold text-sm">{item.name}</div>
                    <div className="text-xs text-slate-500">{item.sub} · {item.daysAway === 0 ? 'Today!' : `In ${item.daysAway} day(s)`}</div>
                  </div>
                </div>
                <a
                  href={buildWhatsAppUrl(item.mobile, msg)}
                  target="_blank"
                  rel="noreferrer"
                  onClick={() => logWish(item)}
                  className="px-3 py-1.5 rounded-lg bg-[#0D6E75] text-white text-xs font-medium"
                >
                  {wished ? 'Wished ✓' : 'Send WhatsApp'}
                </a>
              </Card>
            );
          })}
        </div>
      )}
    </div>
  );
};

export const SessionPromotionView: React.FC = () => {
  const { authUser, activeOrgId, activeOrg, activeMember, activeSchool, activeSession, students, marks, canEdit, showToast } = useOrg();
  const editable = canEdit('sessionPromotion');
  const [targetSession, setTargetSession] = useState('2027-28');
  const [applying, setApplying] = useState(false);

  const classes = activeSchool?.classes ?? [];
  const passPercent = activeOrg?.settings?.passPercent ?? 33;

  const promotionPlan = useMemo(() => {
    const classNames = classes.map((c) => c.name);
    return students
      .filter((s) => (s.status ?? 'ACTIVE') === 'ACTIVE')
      .map((s) => {
        const subs = getSubjectsForClass(activeSchool, s.className);
        const stMarks = marks.filter((m) => m.studentId === s.id);
        const perf = calculateStudentPerformance(s.id, buildSubjectMarksInput(subs, stMarks), passPercent);
        const idx = classNames.indexOf(s.className);
        const nextClass = idx !== -1 && idx + 1 < classNames.length ? classNames[idx + 1] : 'PASSED_OUT';
        const decision: 'PROMOTED' | 'DETAINED' | 'PASSED_OUT' =
          perf.overallResult === 'FAIL' ? 'DETAINED' : nextClass === 'PASSED_OUT' ? 'PASSED_OUT' : 'PROMOTED';
        return {
          student: s,
          percent: perf.overallPercentage,
          result: perf.overallResult,
          toClass: decision === 'DETAINED' ? s.className : nextClass,
          decision,
        };
      });
  }, [students, classes, activeSchool, marks, passPercent]);

  const handleApply = async () => {
    if (!activeOrgId || !activeOrg || !activeSchool || !authUser || promotionPlan.length === 0) return;
    if (targetSession.trim() === activeSession) {
      showToast('Target session must differ from current session.');
      return;
    }
    setApplying(true);
    try {
      const transitionId = makeSafeId('trn');
      const batch = writeBatch(db);
      const createdStudentIds: string[] = [];
      const createdPromoIds: string[] = [];

      let promotedCount = 0;
      let detainedCount = 0;
      let passedOutCount = 0;

      for (const row of promotionPlan) {
        const promoId = makeSafeId('prm');
        createdPromoIds.push(promoId);
        let newStuId = '';
        if (row.decision === 'PASSED_OUT') {
          passedOutCount++;
        } else {
          if (row.decision === 'PROMOTED') promotedCount++;
          else detainedCount++;
          newStuId = makeSafeId('stu');
          createdStudentIds.push(newStuId);
          const toCls = classes.find((c) => c.name === row.toClass) ?? classes[0];
          batch.set(doc(db, 'organisations', activeOrgId, 'schools', activeSchool.id, 'students', newStuId), {
            schoolId: activeSchool.id,
            classId: toCls?.id || row.student.classId,
            session: targetSession.trim(),
            admNo: row.student.admNo,
            name: row.student.name,
            fatherName: row.student.fatherName,
            motherName: row.student.motherName,
            dob: row.student.dob,
            mobile: row.student.mobile,
            address: row.student.address,
            photoBase64: row.student.photoBase64,
            className: row.toClass,
            section: row.student.section,
            rollNo: row.student.rollNo,
            status: 'ACTIVE',
            sample: false,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          });
        }

        batch.set(doc(db, 'organisations', activeOrgId, 'promotionRecords', promoId), {
          schoolId: activeSchool.id,
          transitionId,
          fromSession: activeSession,
          toSession: targetSession.trim(),
          oldStudentDocId: row.student.id,
          newStudentDocId: newStuId,
          admNo: row.student.admNo,
          studentName: row.student.name,
          fatherName: row.student.fatherName,
          mobile: row.student.mobile,
          fromClassName: row.student.className,
          fromSection: row.student.section,
          fromRollNo: row.student.rollNo,
          toClassName: row.toClass === 'PASSED_OUT' ? '' : row.toClass,
          toSection: row.student.section,
          toRollNo: row.student.rollNo,
          annualPercent: row.percent,
          annualResultStatus: row.result === 'PASS' ? 'PASS' : row.result === 'FAIL' ? 'FAIL' : 'PENDING',
          decision: row.decision,
          isAlumni: row.decision === 'PASSED_OUT',
          graceRemark: '',
          graceApprovedByUid: '',
          graceApprovedByName: '',
          carriedForwardDueRs: 0,
          confirmedByUid: authUser.uid,
          confirmedByName: activeMember?.name || 'Admin',
          confirmedAtMs: Date.now(),
          updatedAt: serverTimestamp(),
        });
      }

      batch.set(doc(db, 'organisations', activeOrgId, 'sessionTransitions', transitionId), {
        schoolId: activeSchool.id,
        fromSession: activeSession,
        toSession: targetSession.trim(),
        startDateIso: `${targetSession.slice(0, 4)}-04-01`,
        endDateIso: `${Number(targetSession.slice(0, 4)) + 1}-03-31`,
        status: 'COMPLETED',
        copyOptions: { copyStudents: true },
        totalStudentsEvaluated: promotionPlan.length,
        promotedCount,
        gracePromotedCount: 0,
        detainedCount,
        leftCount: 0,
        passedOutCount,
        totalDuesCarriedForwardRs: 0,
        totalBatches: 1,
        completedBatches: 1,
        createdStudentDocIds: createdStudentIds,
        createdFeeOverrideDocIds: [],
        createdPromotionRecordIds: createdPromoIds,
        createdFeeStructureDocId: '',
        createdCalendarDocId: '',
        previousCurrentSession: activeOrg.settings.currentSession,
        previousSessionsCsv: activeOrg.settings.sessionsCsv,
        appliedByUid: authUser.uid,
        appliedByName: activeMember?.name || 'Admin',
        appliedAtMs: Date.now(),
        undoExpiresAtMs: Date.now() + 7 * 86400000,
        undoneByUid: '',
        undoneByName: '',
        undoneAtMs: 0,
        updatedAt: serverTimestamp(),
      });

      const nextCsv = Array.from(
        new Set([...activeOrg.settings.sessionsCsv.split(',').map((x) => x.trim()), targetSession.trim()])
      ).join(',');
      batch.update(doc(db, 'organisations', activeOrgId), {
        'settings.currentSession': targetSession.trim(),
        'settings.sessionsCsv': nextCsv,
        updatedAt: serverTimestamp(),
      });

      await batch.commit();
      showToast(`Promoted ${promotedCount} students to ${targetSession}.`);
    } finally {
      setApplying(false);
    }
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Session & Class Promotion"
        subtitle={`Evaluate ${activeSession} results (${passPercent}% pass rule) and promote to next session`}
        actions={
          editable ? (
            <div className="flex items-center gap-2">
              <input
                type="text"
                value={targetSession}
                onChange={(e) => setTargetSession(e.target.value)}
                className="rounded-lg border border-slate-300 dark:border-slate-700 bg-white dark:bg-[#0E1924] px-3 py-1.5 text-sm font-mono-tabular w-28"
              />
              <Button size="sm" onClick={handleApply} disabled={applying || promotionPlan.length === 0}>
                <TrendingUp className="w-4 h-4" />
                {applying ? 'Applying...' : `Promote to ${targetSession}`}
              </Button>
            </div>
          ) : undefined
        }
      />

      <Card className="overflow-x-auto">
        <table className="w-full text-sm text-left">
          <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-3">Student</th>
              <th className="px-4 py-3">Current Class</th>
              <th className="px-4 py-3">Annual %</th>
              <th className="px-4 py-3">Result</th>
              <th className="px-4 py-3">Decision</th>
              <th className="px-4 py-3">Next Class</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
            {promotionPlan.map((r) => (
              <tr key={r.student.id}>
                <td className="px-4 py-2.5 font-medium">{r.student.name}</td>
                <td className="px-4 py-2.5">{r.student.className}-{r.student.section}</td>
                <td className="px-4 py-2.5 font-mono-tabular">{r.percent}%</td>
                <td className="px-4 py-2.5">{r.result}</td>
                <td className="px-4 py-2.5 font-semibold text-xs">{r.decision}</td>
                <td className="px-4 py-2.5">{r.toClass}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </Card>
    </div>
  );
};
