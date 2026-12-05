import React, { useEffect, useMemo, useState } from 'react';
import {
  ArrowRight,
  Banknote,
  BookMarked,
  Bus,
  Download,
  IndianRupee,
  Package,
  Plus,
  Receipt,
  Users,
} from 'lucide-react';
import { useOrg } from '../../store/OrgContext';
import {
  fetchCollectionList,
  getNextSequenceReceiptNumber,
  makeSafeId,
  writeGenericDoc,
  type CashBookEntry,
  type FeeReceipt,
  type FeeStructure,
  type SalaryMonthlyRecord,
  type StudentFeeOverride,
} from '../../store/firestoreRepo';
import {
  ACADEMIC_MONTHS,
  buildWhatsAppUrl,
  DEFAULT_EXPENSE_CATEGORIES,
  DEFAULT_INCOME_CATEGORIES,
  todayIsoDate,
} from '../../domain/defaults';
import { buildStudentFeeLedger, buildUnifiedCashBook } from '../../domain/engines';
import type { PaymentMode } from '../../domain/types';
import { buildFeeReceiptPdf } from '../../utils/pdfGenerator';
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

export const FinanceHubView: React.FC = () => {
  const { setActiveRoute, canView, isOwner } = useOrg();
  const cards = [
    { route: 'finance-fees' as const, title: 'Fee Management & Collect', desc: 'Collect fees, configure monthly structure, dues & WhatsApp', show: canView('fees'), icon: IndianRupee },
    { route: 'finance-fee-register' as const, title: 'Fee Receipt Register', desc: 'Daily collection register, PDF receipts & cancellations', show: canView('fees'), icon: Receipt },
    { route: 'finance-cashbook' as const, title: 'Cash Book & Day Closing', desc: 'Auto-merges fee receipts & paid salaries + cash reconciliation', show: canView('cashBook'), icon: BookMarked },
    { route: 'finance-salary' as const, title: 'Staff Salary & Payroll', desc: 'Attendance-linked monthly sheet, advances, locks & payslips', show: isOwner || canView('salary'), icon: Users },
    { route: 'finance-transport' as const, title: 'Transport Routes & Vehicles', desc: 'Stops, Both/Pickup/Drop fees & vehicle document expiry', show: canView('transport'), icon: Bus },
    { route: 'finance-stock' as const, title: 'Stock & Inventory', desc: 'Books/uniform catalogue, stock-in & receipt stock-out', show: canView('stock'), icon: Package },
  ].filter((c) => c.show);

  return (
    <div className="space-y-6">
      <SectionHeader title="Finance & Operations" subtitle="Fee collection, cash book reconciliation, staff payroll, transport & stock" />
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        {cards.map((c) => {
          const Icon = c.icon;
          return (
            <Card key={c.route} className="p-5 flex flex-col justify-between hover:border-[#0E4A6F]/50 transition-colors">
              <div>
                <div className="w-9 h-9 rounded-lg bg-[#0E4A6F]/10 text-[#0E4A6F] dark:text-sky-300 flex items-center justify-center mb-3">
                  <Icon className="w-4 h-4" />
                </div>
                <h3 className="text-sm font-semibold">{c.title}</h3>
                <p className="text-xs text-slate-500 mt-1">{c.desc}</p>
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

export const FeeManagementView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, activeSession, students, canEdit, showToast } = useOrg();
  const editable = canEdit('fees');
  const [tab, setTab] = useState<'COLLECT' | 'STRUCTURE' | 'DUES'>('COLLECT');
  const [structure, setStructure] = useState<FeeStructure | null>(null);
  const [overrides, setOverrides] = useState<StudentFeeOverride[]>([]);
  const [receipts, setReceipts] = useState<FeeReceipt[]>([]);

  const [selectedStudentId, setSelectedStudentId] = useState('');
  const [selectedCellKeys, setSelectedCellKeys] = useState<string[]>([]);
  const [concessionRs, setConcessionRs] = useState(0);
  const [concessionRemark, setConcessionRemark] = useState('');
  const [amountPaid, setAmountPaid] = useState(0);
  const [paymentMode, setPaymentMode] = useState<PaymentMode>('CASH');

  // Fee structure quick edit
  const [tuitionByClass, setTuitionByClass] = useState<Record<string, number>>({});

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const [fs, ov, rc] = await Promise.all([
      fetchCollectionList<FeeStructure>(['organisations', activeOrgId, 'feeStructures'], activeSchool.id),
      fetchCollectionList<StudentFeeOverride>(['organisations', activeOrgId, 'studentFeeOverrides'], activeSchool.id),
      fetchCollectionList<FeeReceipt>(['organisations', activeOrgId, 'feeReceipts'], activeSchool.id),
    ]);
    const foundFs = fs.find((f) => f.session === activeSession) ?? null;
    setStructure(foundFs);
    setOverrides(ov.filter((o) => o.session === activeSession));
    setReceipts(rc.filter((r) => r.session === activeSession).sort((a, b) => b.issuedAtMs - a.issuedAtMs));
    if (foundFs) {
      setTuitionByClass(foundFs.tuitionByClassAndMonth);
    }
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id, activeSession]);

  const activeStudents = useMemo(
    () => students.filter((s) => (s.status ?? 'ACTIVE') === 'ACTIVE').sort((a, b) => a.name.localeCompare(b.name)),
    [students]
  );

  useEffect(() => {
    if (activeStudents.length > 0 && !activeStudents.some((s) => s.id === selectedStudentId)) {
      setSelectedStudentId(activeStudents[0].id);
    }
  }, [activeStudents, selectedStudentId]);

  const ledgers = useMemo(() => {
    return activeStudents.map((st) =>
      buildStudentFeeLedger({
        student: st,
        structure: structure ?? undefined,
        override: overrides.find((o) => o.studentId === st.id),
        receipts,
      })
    );
  }, [activeStudents, structure, overrides, receipts]);

  const selectedLedger = ledgers.find((l) => l.student.id === selectedStudentId) ?? null;

  const selectedSubtotal = useMemo(() => {
    if (!selectedLedger) return 0;
    return selectedLedger.items
      .filter((i) => selectedCellKeys.includes(i.cellKey) && i.dueRs > 0)
      .reduce((a, b) => a + b.dueRs, 0);
  }, [selectedLedger, selectedCellKeys]);

  useEffect(() => {
    const net = Math.max(0, selectedSubtotal - concessionRs);
    setAmountPaid(net);
  }, [selectedSubtotal, concessionRs]);

  const handleSaveStructure = async () => {
    if (!activeOrgId || !activeSchool || !authUser) return;
    const id = structure?.id || `fs_${activeSchool.id}_${activeSession}`.replace(/[^a-zA-Z0-9_-]/g, '_');
    await writeGenericDoc(
      ['organisations', activeOrgId, 'feeStructures', id],
      {
        schoolId: activeSchool.id,
        session: activeSession,
        monthOrder: [...ACADEMIC_MONTHS],
        chargedTuitionMonths: [...ACADEMIC_MONTHS],
        chargedTransportMonths: [...ACADEMIC_MONTHS],
        tuitionByClassAndMonth: tuitionByClass,
        examFees: structure?.examFees ?? [],
        optionalCatalogue: structure?.optionalCatalogue ?? [],
        frozenPastCellAmountsByClass: structure?.frozenPastCellAmountsByClass ?? {},
        maxConcessionPercentWithoutAdminApproval: 20,
        messageTemplates: structure?.messageTemplates ?? {},
        updatedByUid: authUser.uid,
        updatedByName: activeMember?.name || 'Admin',
        clientEditedAtMs: Date.now(),
      },
      !structure
    );
    showToast('Fee structure saved.');
    refresh();
  };

  const handleCollect = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool || !authUser || !selectedLedger) return;
    const picked = selectedLedger.items.filter((i) => selectedCellKeys.includes(i.cellKey) && i.dueRs > 0);
    if (picked.length === 0) {
      showToast('Select at least one due fee head.');
      return;
    }
    const totalBefore = picked.reduce((a, b) => a + b.dueRs, 0);
    const conc = Math.max(0, Math.min(totalBefore, Math.round(concessionRs)));
    const net = totalBefore - conc;
    const paid = Math.max(1, Math.min(net, Math.round(amountPaid)));
    const seq = getNextSequenceReceiptNumber(receipts);
    const id = makeSafeId('rcp');

    await writeGenericDoc(
      ['organisations', activeOrgId, 'feeReceipts', id],
      {
        schoolId: activeSchool.id,
        session: activeSession,
        receiptNumber: seq.receiptNumber,
        deviceNodeCode: seq.deviceNodeCode,
        sequenceNo: seq.sequenceNo,
        receiptDateIso: todayIsoDate(),
        studentId: selectedLedger.student.id,
        studentName: selectedLedger.student.name,
        studentAdmNo: selectedLedger.student.admNo,
        fatherName: selectedLedger.student.fatherName,
        className: selectedLedger.student.className,
        section: selectedLedger.student.section,
        rollNo: selectedLedger.student.rollNo,
        lineItems: picked.map((p, idx) => ({
          lineId: `ln_${idx + 1}`,
          cellKey: p.cellKey,
          headType: p.headType,
          label: p.label,
          amountRs: p.dueRs,
          monthCode: p.monthCode || '',
        })),
        totalBeforeConcession: totalBefore,
        concessionMode: conc > 0 ? 'RUPEES' : 'NONE',
        concessionScope: 'WHOLE_RECEIPT',
        concessionTargetLineId: '',
        concessionInputValue: conc,
        concessionAmount: conc,
        concessionRemark: conc > 0 ? concessionRemark || 'Fee concession' : '',
        concessionGivenByUid: conc > 0 ? authUser.uid : '',
        concessionGivenByName: conc > 0 ? activeMember?.name || 'Clerk' : '',
        concessionApprovedByAdminUid: '',
        concessionApprovedByAdminName: '',
        netPayableAmount: net,
        amountPaid: paid,
        balanceDueOnReceipt: net - paid,
        paymentMode,
        paymentNote: '',
        status: 'ISSUED',
        receivedByUid: authUser.uid,
        receivedByName: activeMember?.name || 'Clerk',
        issuedAtMs: Date.now(),
        cancelledAtMs: 0,
        cancelledByUid: '',
        cancelledByName: '',
        cancelReason: '',
      },
      true
    );
    showToast(`Receipt ${seq.receiptNumber} issued (Rs. ${paid}).`);
    setSelectedCellKeys([]);
    setConcessionRs(0);
    setConcessionRemark('');
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Fee Management"
        subtitle="Collect fee receipts, configure monthly tuition by class, and track WhatsApp dues"
        actions={
          <div className="flex gap-2">
            <Button size="sm" variant={tab === 'COLLECT' ? 'primary' : 'outline'} onClick={() => setTab('COLLECT')}>Collect Fees</Button>
            <Button size="sm" variant={tab === 'STRUCTURE' ? 'primary' : 'outline'} onClick={() => setTab('STRUCTURE')}>Fee Structure</Button>
            <Button size="sm" variant={tab === 'DUES' ? 'primary' : 'outline'} onClick={() => setTab('DUES')}>Dues Queue</Button>
          </div>
        }
      />

      {tab === 'COLLECT' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-5">
          <Card className="p-5 lg:col-span-2 space-y-4">
            <Select label="Select Student" value={selectedStudentId} onChange={(e) => { setSelectedStudentId(e.target.value); setSelectedCellKeys([]); }}>
              {activeStudents.map((s) => (
                <option key={s.id} value={s.id}>{s.name} ({s.className}-{s.section}, Roll {s.rollNo})</option>
              ))}
            </Select>

            {selectedLedger && (
              <div className="space-y-2">
                <div className="text-xs text-slate-500 flex justify-between">
                  <span>Charged: Rs. {selectedLedger.totalChargedRs}</span>
                  <span>Paid: Rs. {selectedLedger.totalPaidRs}</span>
                  <span className="font-semibold text-rose-600">Due: Rs. {selectedLedger.totalDueRs}</span>
                </div>
                <div className="max-h-72 overflow-y-auto divide-y divide-slate-100 dark:divide-slate-800 border rounded-lg">
                  {selectedLedger.items.filter((i) => i.dueRs > 0).length === 0 ? (
                    <div className="p-4 text-sm text-slate-500">All scheduled fees cleared (or configure Fee Structure first).</div>
                  ) : (
                    selectedLedger.items
                      .filter((i) => i.dueRs > 0)
                      .map((item) => {
                        const checked = selectedCellKeys.includes(item.cellKey);
                        return (
                          <label key={item.cellKey} className="flex items-center justify-between px-3 py-2 text-sm cursor-pointer hover:bg-slate-50 dark:hover:bg-slate-800/40">
                            <span className="flex items-center gap-2">
                              <input
                                type="checkbox"
                                checked={checked}
                                onChange={() =>
                                  setSelectedCellKeys((prev) =>
                                    checked ? prev.filter((k) => k !== item.cellKey) : [...prev, item.cellKey]
                                  )
                                }
                              />
                              <span>{item.label}</span>
                            </span>
                            <span className="font-mono-tabular font-semibold">Rs. {item.dueRs}</span>
                          </label>
                        );
                      })
                  )}
                </div>
              </div>
            )}
          </Card>

          <Card className="p-5">
            <form onSubmit={handleCollect} className="space-y-3">
              <h3 className="text-sm font-semibold">Receipt Checkout</h3>
              <div className="text-sm flex justify-between"><span>Selected Subtotal</span><span className="font-mono-tabular font-semibold">Rs. {selectedSubtotal}</span></div>
              <Input label="Concession (Rs.)" type="number" min={0} max={selectedSubtotal} value={concessionRs} onChange={(e) => setConcessionRs(Number(e.target.value))} />
              {concessionRs > 0 && (
                <Input label="Concession Remark *" value={concessionRemark} onChange={(e) => setConcessionRemark(e.target.value)} required />
              )}
              <Input label="Amount Paid (Rs.) *" type="number" min={1} value={amountPaid} onChange={(e) => setAmountPaid(Number(e.target.value))} required />
              <Select label="Payment Mode" value={paymentMode} onChange={(e) => setPaymentMode(e.target.value as PaymentMode)}>
                <option value="CASH">Cash</option>
                <option value="UPI">UPI</option>
                <option value="CHEQUE">Cheque</option>
                <option value="OTHER">Other</option>
              </Select>
              <Button type="submit" disabled={!editable || selectedSubtotal === 0} className="w-full">
                <Receipt className="w-4 h-4" />Issue Receipt
              </Button>
            </form>
          </Card>
        </div>
      )}

      {tab === 'STRUCTURE' && (
        <Card className="p-5 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-sm font-semibold">Monthly Tuition Fee by Class ({activeSession})</h3>
              <p className="text-xs text-slate-500">Set monthly rate and click Save Fee Structure</p>
            </div>
            {editable && <Button size="sm" onClick={handleSaveStructure}>Save Fee Structure</Button>}
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3">
            {(activeSchool?.classes ?? []).map((cls) => {
              const sampleVal = tuitionByClass[`${cls.name}|APR`] ?? 0;
              return (
                <div key={cls.id} className="rounded-lg border border-slate-200 dark:border-slate-800 p-3">
                  <div className="text-xs font-semibold mb-1">{cls.name} (Monthly Rs.)</div>
                  <input
                    type="number"
                    min={0}
                    disabled={!editable}
                    value={sampleVal}
                    onChange={(e) => {
                      const v = Math.max(0, Number(e.target.value) || 0);
                      const next = { ...tuitionByClass };
                      ACADEMIC_MONTHS.forEach((m) => {
                        next[`${cls.name}|${m}`] = v;
                      });
                      setTuitionByClass(next);
                    }}
                    className="w-full rounded border border-slate-300 dark:border-slate-700 px-2 py-1 text-sm font-mono-tabular"
                  />
                </div>
              );
            })}
          </div>
        </Card>
      )}

      {tab === 'DUES' && (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr><th className="px-4 py-3">Student</th><th className="px-4 py-3">Class</th><th className="px-4 py-3">Charged</th><th className="px-4 py-3">Paid</th><th className="px-4 py-3">Due</th><th className="px-4 py-3 text-right">Reminder</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {ledgers.filter((l) => l.totalDueRs > 0).map((l) => (
                <tr key={l.student.id}>
                  <td className="px-4 py-2.5 font-medium">{l.student.name}</td>
                  <td className="px-4 py-2.5">{l.student.className}-{l.student.section}</td>
                  <td className="px-4 py-2.5 font-mono-tabular">Rs. {l.totalChargedRs}</td>
                  <td className="px-4 py-2.5 font-mono-tabular text-emerald-600">Rs. {l.totalPaidRs}</td>
                  <td className="px-4 py-2.5 font-mono-tabular font-semibold text-rose-600">Rs. {l.totalDueRs}</td>
                  <td className="px-4 py-2.5 text-right">
                    <a
                      href={buildWhatsAppUrl(l.student.mobile, `Dear Parent, fee due for ${l.student.name} (${l.student.className}) is Rs. ${l.totalDueRs}. Please clear at school office. - ${activeSchool?.name || ''}`)}
                      target="_blank"
                      rel="noreferrer"
                      className="px-2.5 py-1 rounded border border-emerald-300 text-emerald-700 text-xs font-medium"
                    >
                      WhatsApp Due
                    </a>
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

export const FeeRegisterView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, activeSession, canEdit, showToast } = useOrg();
  const editable = canEdit('fees');
  const [receipts, setReceipts] = useState<FeeReceipt[]>([]);

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const rows = await fetchCollectionList<FeeReceipt>(['organisations', activeOrgId, 'feeReceipts'], activeSchool.id);
    setReceipts(rows.filter((r) => r.session === activeSession).sort((a, b) => b.issuedAtMs - a.issuedAtMs));
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id, activeSession]);

  return (
    <div className="space-y-5">
      <SectionHeader title="Fee Receipt Register" subtitle={`${receipts.length} receipts in ${activeSession}`} />
      {receipts.length === 0 ? (
        <EmptyState title="No receipts issued" description="Issued fee receipts appear here with PDF download and cancellation support." />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr><th className="px-4 py-3">Receipt No</th><th className="px-4 py-3">Date</th><th className="px-4 py-3">Student</th><th className="px-4 py-3">Paid</th><th className="px-4 py-3">Mode</th><th className="px-4 py-3">Status</th><th className="px-4 py-3 text-right">Actions</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {receipts.map((r) => (
                <tr key={r.id}>
                  <td className="px-4 py-2.5 font-mono-tabular font-semibold">{r.receiptNumber}</td>
                  <td className="px-4 py-2.5 font-mono-tabular text-xs">{r.receiptDateIso}</td>
                  <td className="px-4 py-2.5">{r.studentName} ({r.className}-{r.section})</td>
                  <td className="px-4 py-2.5 font-mono-tabular font-semibold">Rs. {r.amountPaid}</td>
                  <td className="px-4 py-2.5 text-xs">{r.paymentMode}</td>
                  <td className="px-4 py-2.5"><StatusDot tone={r.status === 'ISSUED' ? 'emerald' : 'rose'} label={r.status} /></td>
                  <td className="px-4 py-2.5 text-right space-x-2">
                    {activeSchool && (
                      <Button size="sm" variant="outline" onClick={() => buildFeeReceiptPdf(activeSchool, r).save(`${r.receiptNumber}.pdf`)}>
                        <Download className="w-3.5 h-3.5" />PDF
                      </Button>
                    )}
                    {editable && r.status === 'ISSUED' && (
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={async () => {
                          const reason = prompt('Cancel reason?');
                          if (!reason || !activeOrgId || !authUser) return;
                          await writeGenericDoc(
                            ['organisations', activeOrgId, 'feeReceipts', r.id],
                            {
                              status: 'CANCELLED',
                              cancelledAtMs: Date.now(),
                              cancelledByUid: authUser.uid,
                              cancelledByName: activeMember?.name || 'Clerk',
                              cancelReason: reason,
                            },
                            false
                          );
                          showToast('Receipt cancelled.');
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
    </div>
  );
};

export const CashBookView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, canEdit, showToast } = useOrg();
  const editable = canEdit('cashBook');
  const [entries, setEntries] = useState<CashBookEntry[]>([]);
  const [receipts, setReceipts] = useState<FeeReceipt[]>([]);
  const [salaries, setSalaries] = useState<SalaryMonthlyRecord[]>([]);
  const [modalOpen, setModalOpen] = useState(false);

  const [entryType, setEntryType] = useState<'EXPENSE' | 'OTHER_INCOME'>('EXPENSE');
  const [category, setCategory] = useState(DEFAULT_EXPENSE_CATEGORIES[0]);
  const [amount, setAmount] = useState(500);
  const [mode, setMode] = useState<PaymentMode>('CASH');
  const [note, setNote] = useState('');

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const [cb, rcp, sal] = await Promise.all([
      fetchCollectionList<CashBookEntry>(['organisations', activeOrgId, 'cashBookEntries'], activeSchool.id),
      fetchCollectionList<FeeReceipt>(['organisations', activeOrgId, 'feeReceipts'], activeSchool.id),
      fetchCollectionList<SalaryMonthlyRecord>(['organisations', activeOrgId, 'salaryMonthlyRecords'], activeSchool.id).catch(() => [] as SalaryMonthlyRecord[]),
    ]);
    setEntries(cb);
    setReceipts(rcp);
    setSalaries(sal.filter((s) => s.status === 'PAID'));
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id]);

  const unifiedLines = useMemo(
    () =>
      buildUnifiedCashBook({
        manualEntries: entries,
        receipts,
        paidSalaries: salaries,
      }),
    [entries, receipts, salaries]
  );

  const totalIn = unifiedLines.filter((l) => l.direction === 'IN').reduce((a, b) => a + b.amount, 0);
  const totalOut = unifiedLines.filter((l) => l.direction === 'OUT').reduce((a, b) => a + b.amount, 0);

  const handleAddEntry = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool || !authUser) return;
    const now = Date.now();
    await writeGenericDoc(
      ['organisations', activeOrgId, 'cashBookEntries', makeSafeId('cb')],
      {
        schoolId: activeSchool.id,
        dateIso: todayIsoDate(),
        entryType,
        category,
        amount: Math.max(1, Math.round(amount)),
        paymentMode: mode,
        note: note.trim(),
        billPhotoBase64: '',
        status: 'ACTIVE',
        approvedByAdminUid: authUser.uid,
        approvedByAdminName: activeMember?.name || 'Admin',
        approvalNote: '',
        createdByUid: authUser.uid,
        createdByName: activeMember?.name || 'Staff',
        createdAtMs: now,
        updatedByUid: authUser.uid,
        updatedByName: activeMember?.name || 'Staff',
        lastEditReason: '',
        clientEditedAtMs: now,
        cancelledAtMs: 0,
        cancelledByUid: '',
        cancelledByName: '',
        cancelReason: '',
      },
      true
    );
    showToast('Cash book entry saved.');
    setModalOpen(false);
    setNote('');
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Unified Cash Book & Day Closing"
        subtitle="Automatically merges active Fee Receipts (IN) & Paid Salaries (OUT) with manual entries"
        actions={editable ? <Button size="sm" onClick={() => setModalOpen(true)}><Plus className="w-4 h-4" />Add Income / Expense</Button> : undefined}
      />

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <Card className="p-4"><div className="text-xs text-slate-500">Total Cash/Bank In</div><div className="text-xl font-bold font-mono-tabular text-emerald-600 mt-1">Rs. {totalIn}</div></Card>
        <Card className="p-4"><div className="text-xs text-slate-500">Total Cash/Bank Out</div><div className="text-xl font-bold font-mono-tabular text-rose-600 mt-1">Rs. {totalOut}</div></Card>
        <Card className="p-4"><div className="text-xs text-slate-500">Net Closing Balance</div><div className="text-xl font-bold font-mono-tabular mt-1">Rs. {totalIn - totalOut}</div></Card>
      </div>

      <Card className="overflow-x-auto">
        <table className="w-full text-sm text-left">
          <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
            <tr><th className="px-4 py-3">Date</th><th className="px-4 py-3">Category</th><th className="px-4 py-3">Description</th><th className="px-4 py-3">Mode</th><th className="px-4 py-3 text-right">Amount</th></tr>
          </thead>
          <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
            {unifiedLines.map((l) => (
              <tr key={l.id}>
                <td className="px-4 py-2.5 font-mono-tabular text-xs">{l.dateIso}</td>
                <td className="px-4 py-2.5 font-medium">{l.category}</td>
                <td className="px-4 py-2.5 text-slate-600 dark:text-slate-300">{l.description}</td>
                <td className="px-4 py-2.5 text-xs">{l.paymentMode}</td>
                <td className={`px-4 py-2.5 text-right font-mono-tabular font-semibold ${l.direction === 'IN' ? 'text-emerald-600' : 'text-rose-600'}`}>
                  {l.direction === 'IN' ? `+Rs. ${l.amount}` : `-Rs. ${l.amount}`}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </Card>

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title="Record Cash Book Entry">
        <form onSubmit={handleAddEntry} className="space-y-3">
          <Select
            label="Entry Type"
            value={entryType}
            onChange={(e) => {
              const tVal = e.target.value as 'EXPENSE' | 'OTHER_INCOME';
              setEntryType(tVal);
              setCategory(tVal === 'EXPENSE' ? DEFAULT_EXPENSE_CATEGORIES[0] : DEFAULT_INCOME_CATEGORIES[0]);
            }}
          >
            <option value="EXPENSE">Expense (Cash Out)</option>
            <option value="OTHER_INCOME">Other Income (Cash In)</option>
          </Select>
          <Select label="Category" value={category} onChange={(e) => setCategory(e.target.value)}>
            {(entryType === 'EXPENSE' ? DEFAULT_EXPENSE_CATEGORIES : DEFAULT_INCOME_CATEGORIES).map((c) => (
              <option key={c} value={c}>{c}</option>
            ))}
          </Select>
          <Input label="Amount (Rs.) *" type="number" min={1} value={amount} onChange={(e) => setAmount(Number(e.target.value))} required />
          <Select label="Payment Mode" value={mode} onChange={(e) => setMode(e.target.value as PaymentMode)}>
            <option value="CASH">Cash</option>
            <option value="UPI">UPI</option>
            <option value="CHEQUE">Cheque</option>
          </Select>
          <Input label="Note / Bill Ref" value={note} onChange={(e) => setNote(e.target.value)} />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit"><Banknote className="w-4 h-4" />Save Entry</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
