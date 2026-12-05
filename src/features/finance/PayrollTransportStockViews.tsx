import React, { useEffect, useMemo, useState } from 'react';
import { Bus, CheckCircle2, Download, Lock, Package, Plus } from 'lucide-react';
import { useOrg } from '../../store/OrgContext';
import {
  fetchCollectionList,
  makeSafeId,
  saveStudentDoc,
  writeGenericDoc,
  type FeeReceipt,
  type FeeStructure,
  type SalaryMonthLock,
  type SalaryMonthlyRecord,
  type SalaryRuleConfig,
  type StaffSalaryAdvance,
  type StaffSalaryProfile,
  type StockTransaction,
  type TeacherAttendanceDoc,
  type TransportRoute,
} from '../../store/firestoreRepo';
import { currentYearMonth, todayIsoDate } from '../../domain/defaults';
import { calculateStaffMonthlySalary, computeStockBalances } from '../../domain/engines';
import { buildSalarySlipPdf } from '../../utils/pdfGenerator';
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

export const StaffSalaryView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, teachers, isOwner, canEdit, showToast } = useOrg();
  const canEditSalary = isOwner || canEdit('salary');
  const [yearMonth, setYearMonth] = useState(currentYearMonth());
  const [profiles, setProfiles] = useState<StaffSalaryProfile[]>([]);
  const [records, setRecords] = useState<SalaryMonthlyRecord[]>([]);
  const [advances, setAdvances] = useState<StaffSalaryAdvance[]>([]);
  const [rules, setRules] = useState<SalaryRuleConfig | null>(null);
  const [locks, setLocks] = useState<SalaryMonthLock[]>([]);
  const [attendance, setAttendance] = useState<TeacherAttendanceDoc[]>([]);
  const [modalOpen, setModalOpen] = useState(false);

  const [staffId, setStaffId] = useState('');
  const [staffName, setStaffName] = useState('');
  const [designation, setDesignation] = useState('Teacher');
  const [basicRs, setBasicRs] = useState(15000);

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const [pr, rc, adv, rl, lk, att] = await Promise.all([
      fetchCollectionList<StaffSalaryProfile>(['organisations', activeOrgId, 'staffSalaryProfiles']),
      fetchCollectionList<SalaryMonthlyRecord>(['organisations', activeOrgId, 'salaryMonthlyRecords'], activeSchool.id),
      fetchCollectionList<StaffSalaryAdvance>(['organisations', activeOrgId, 'staffSalaryAdvances'], activeSchool.id),
      fetchCollectionList<SalaryRuleConfig>(['organisations', activeOrgId, 'salaryRuleConfigs'], activeSchool.id),
      fetchCollectionList<SalaryMonthLock>(['organisations', activeOrgId, 'salaryMonthLocks'], activeSchool.id),
      fetchCollectionList<TeacherAttendanceDoc>(['organisations', activeOrgId, 'teacherAttendance'], activeSchool.id),
    ]);
    setProfiles(pr);
    setRecords(rc.filter((r) => r.yearMonth === yearMonth));
    setAdvances(adv);
    setRules(rl[0] ?? null);
    setLocks(lk.filter((l) => l.yearMonth === yearMonth));
    setAttendance(att);
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id, yearMonth]);

  const activeRule: SalaryRuleConfig = rules ?? {
    schoolId: activeSchool?.id || '',
    perDayBasis: 'FIXED_30_DAYS',
    freeLeavesPerMonth: 1,
    halfDayAbsenceWeight: 0.5,
    halfDayConsumesFreeLeave: true,
    lateDaysPerHalfDayPenalty: 3,
    fixedPerAbsentDayDeductionRs: 0,
    defaultAllowances: [],
    defaultDeductions: [],
    allowTeachersToViewOwnSlips: false,
    updatedByUid: authUser?.uid || '',
    updatedByName: activeMember?.name || 'Owner',
    clientEditedAtMs: Date.now(),
  };

  const monthLocked = locks.some((l) => l.locked);

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool || !authUser) return;
    const sid = staffId || makeSafeId('stf');
    await writeGenericDoc(
      ['organisations', activeOrgId, 'staffSalaryProfiles', sid],
      {
        staffId: sid,
        staffName: staffName.trim(),
        designation: designation.trim(),
        isTeachingStaff: true,
        linkedMemberUid: '',
        joiningDateIso: todayIsoDate(),
        allSchools: false,
        schoolIds: [activeSchool.id],
        primarySchoolId: activeSchool.id,
        basicMonthlySalaryRs: Math.max(0, Math.round(basicRs)),
        allowances: [],
        fixedDeductions: [],
        active: true,
        updatedByUid: authUser.uid,
        updatedByName: activeMember?.name || 'Owner',
        clientEditedAtMs: Date.now(),
      },
      !profiles.some((p) => p.id === sid)
    );
    showToast('Staff salary profile saved.');
    setModalOpen(false);
    refresh();
  };

  const handleMarkPaid = async (profile: StaffSalaryProfile) => {
    if (!activeOrgId || !activeSchool || !authUser) return;
    const calc = calculateStaffMonthlySalary({
      profile,
      yearMonth,
      rules: activeRule,
      attendanceDocs: attendance,
      advances,
    });
    const existing = records.find((r) => r.staffId === profile.staffId);
    const id = existing?.id || `sal_${activeSchool.id}_${yearMonth}_${profile.staffId}`.replace(/[^a-zA-Z0-9_-]/g, '_');
    await writeGenericDoc(
      ['organisations', activeOrgId, 'salaryMonthlyRecords', id],
      {
        schoolId: activeSchool.id,
        yearMonth,
        staffId: profile.staffId,
        staffName: profile.staffName,
        designation: profile.designation,
        staffUid: profile.linkedMemberUid,
        joiningDateIso: profile.joiningDateIso,
        ...calc,
        basicSalaryRs: profile.basicMonthlySalaryRs,
        allowances: profile.allowances,
        fixedDeductions: profile.fixedDeductions,
        manualAdjustmentRs: 0,
        adjustmentRemark: '',
        status: 'PAID',
        paidDateIso: todayIsoDate(),
        paymentMode: 'CASH',
        paymentReference: '',
        teacherSelfViewEnabled: activeRule.allowTeachersToViewOwnSlips,
        lastLockOverrideReason: monthLocked ? 'Owner update' : '',
        updatedByUid: authUser.uid,
        updatedByName: activeMember?.name || 'Owner',
        clientEditedAtMs: Date.now(),
      },
      !existing
    );
    showToast(`Marked salary PAID for ${profile.staffName} (auto-reflected in Cash Book).`);
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Staff Salary & Payroll"
        subtitle="Owner-first access · Attendance-linked calculations · Paid entries post to Cash Book"
        actions={
          <div className="flex flex-wrap gap-2 items-center">
            <input
              type="month"
              value={yearMonth}
              onChange={(e) => setYearMonth(e.target.value)}
              className="rounded-lg border border-slate-300 dark:border-slate-700 bg-white dark:bg-[#0E1924] px-3 py-1.5 text-sm font-mono-tabular"
            />
            {isOwner && activeOrgId && activeSchool && authUser && (
              <Button
                size="sm"
                variant="outline"
                onClick={async () => {
                  const lockId = `sallock_${activeSchool.id}_${yearMonth}`;
                  await writeGenericDoc(
                    ['organisations', activeOrgId, 'salaryMonthLocks', lockId],
                    {
                      schoolId: activeSchool.id,
                      yearMonth,
                      locked: !monthLocked,
                      lockedByUid: authUser.uid,
                      lockedByName: activeMember?.name || 'Owner',
                      lockedAtMs: Date.now(),
                      note: '',
                      updatedByUid: authUser.uid,
                      clientEditedAtMs: Date.now(),
                    },
                    locks.length === 0
                  );
                  showToast(monthLocked ? 'Month unlocked.' : 'Month locked.');
                  refresh();
                }}
              >
                <Lock className="w-3.5 h-3.5" />{monthLocked ? 'Unlock Month' : 'Lock Month'}
              </Button>
            )}
            {canEditSalary && (
              <Button
                size="sm"
                onClick={() => {
                  setStaffId(teachers[0]?.id || '');
                  setStaffName(teachers[0]?.name || '');
                  setModalOpen(true);
                }}
              >
                <Plus className="w-4 h-4" />Add Staff Salary Profile
              </Button>
            )}
          </div>
        }
      />

      {profiles.length === 0 ? (
        <EmptyState title="No staff salary profiles" description="Add staff profiles to calculate attendance-linked monthly payroll." />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr><th className="px-4 py-3">Staff</th><th className="px-4 py-3">Designation</th><th className="px-4 py-3">Basic</th><th className="px-4 py-3">Deductions</th><th className="px-4 py-3">Net Payable</th><th className="px-4 py-3">Status</th><th className="px-4 py-3 text-right">Action</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {profiles.map((p) => {
                const calc = calculateStaffMonthlySalary({
                  profile: p,
                  yearMonth,
                  rules: activeRule,
                  attendanceDocs: attendance,
                  advances,
                });
                const rec = records.find((r) => r.staffId === p.staffId);
                return (
                  <tr key={p.id}>
                    <td className="px-4 py-2.5 font-medium">{p.staffName}</td>
                    <td className="px-4 py-2.5 text-xs text-slate-500">{p.designation}</td>
                    <td className="px-4 py-2.5 font-mono-tabular">Rs. {p.basicMonthlySalaryRs}</td>
                    <td className="px-4 py-2.5 font-mono-tabular text-rose-600">-Rs. {calc.attendanceDeductionRs + calc.advanceDeductionRs}</td>
                    <td className="px-4 py-2.5 font-mono-tabular font-semibold">Rs. {rec?.netPayableRs ?? calc.netPayableRs}</td>
                    <td className="px-4 py-2.5"><StatusDot tone={rec?.status === 'PAID' ? 'emerald' : 'amber'} label={rec?.status ?? 'PENDING'} /></td>
                    <td className="px-4 py-2.5 text-right space-x-2">
                      {rec && activeSchool && (
                        <Button size="sm" variant="outline" onClick={() => buildSalarySlipPdf(activeSchool, rec).save(`Payslip_${p.staffName}_${yearMonth}.pdf`)}>
                          <Download className="w-3.5 h-3.5" />Slip
                        </Button>
                      )}
                      {canEditSalary && rec?.status !== 'PAID' && (
                        <Button size="sm" variant="secondary" onClick={() => handleMarkPaid(p)}>
                          <CheckCircle2 className="w-3.5 h-3.5" />Mark Paid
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

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title="Add Staff Salary Profile">
        <form onSubmit={handleSaveProfile} className="space-y-3">
          {teachers.length > 0 && (
            <Select
              label="Link Existing Teacher (optional)"
              value={staffId}
              onChange={(e) => {
                const tr = teachers.find((t) => t.id === e.target.value);
                setStaffId(e.target.value);
                if (tr) setStaffName(tr.name);
              }}
            >
              <option value="">-- Custom Staff --</option>
              {teachers.map((tr) => <option key={tr.id} value={tr.id}>{tr.name}</option>)}
            </Select>
          )}
          <Input label="Staff Name *" value={staffName} onChange={(e) => setStaffName(e.target.value)} required />
          <Input label="Designation *" value={designation} onChange={(e) => setDesignation(e.target.value)} required />
          <Input label="Basic Monthly Salary (Rs.) *" type="number" min={0} value={basicRs} onChange={(e) => setBasicRs(Number(e.target.value))} required />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit">Save Profile</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};

export const TransportView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, students, canEdit, showToast } = useOrg();
  const editable = canEdit('transport');
  const [routes, setRoutes] = useState<TransportRoute[]>([]);
  const [modalOpen, setModalOpen] = useState(false);

  const [routeName, setRouteName] = useState('');
  const [vehicleNumber, setVehicleNumber] = useState('');
  const [driverName, setDriverName] = useState('');
  const [monthlyFeeRs, setMonthlyFeeRs] = useState(800);

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const rows = await fetchCollectionList<TransportRoute>(['organisations', activeOrgId, 'transportRoutes'], activeSchool.id);
    setRoutes(rows);
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id]);

  const handleSaveRoute = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool || !authUser) return;
    await writeGenericDoc(
      ['organisations', activeOrgId, 'transportRoutes', makeSafeId('rt')],
      {
        schoolId: activeSchool.id,
        routeName: routeName.trim(),
        vehicleNumber: vehicleNumber.trim(),
        vehicleType: 'BUS',
        seatCapacity: 40,
        driverName: driverName.trim(),
        driverPhone: '',
        monthlyFeeRs: Math.max(0, Math.round(monthlyFeeRs)),
        stops: [{ stopId: 'stp_1', stopName: 'Main Chowk', monthlyFeeRs: Math.round(monthlyFeeRs) }],
        active: true,
        updatedByUid: authUser.uid,
        updatedByName: activeMember?.name || 'Admin',
        clientEditedAtMs: Date.now(),
      },
      true
    );
    showToast('Transport route saved.');
    setModalOpen(false);
    setRouteName('');
    refresh();
  };

  const transportStudents = useMemo(
    () => students.filter((s) => s.usesTransport),
    [students]
  );

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Transport Routes & Student Riders"
        subtitle={`${routes.length} routes · ${transportStudents.length} students enrolled in school transport`}
        actions={editable ? <Button size="sm" onClick={() => setModalOpen(true)}><Plus className="w-4 h-4" />Add Route</Button> : undefined}
      />

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {routes.map((rt) => (
          <Card key={rt.id} className="p-4 flex justify-between items-center">
            <div>
              <div className="font-semibold text-sm flex items-center gap-2"><Bus className="w-4 h-4 text-[#0E4A6F]" />{rt.routeName}</div>
              <div className="text-xs text-slate-500 mt-0.5">Vehicle: {rt.vehicleNumber || '-'} · Driver: {rt.driverName || '-'}</div>
            </div>
            <div className="text-right font-mono-tabular text-sm font-semibold">Rs. {rt.monthlyFeeRs}/mo</div>
          </Card>
        ))}
      </div>

      {editable && routes.length > 0 && students.length > 0 && activeOrgId && activeSchool && (
        <Card className="p-4 flex flex-wrap items-center justify-between gap-3">
          <div className="text-sm font-medium">Quick-assign a student to transport</div>
          <div className="flex gap-2">
            <Button
              size="sm"
              variant="outline"
              onClick={async () => {
                const st = students.find((s) => !s.usesTransport) ?? students[0];
                const rt = routes[0];
                await saveStudentDoc(activeOrgId, activeSchool.id, {
                  ...st,
                  usesTransport: true,
                  transportRouteId: rt.id,
                  transportRouteName: rt.routeName,
                  transportStopId: rt.stops[0]?.stopId || 'stp_1',
                  transportStopName: rt.stops[0]?.stopName || 'Main Stop',
                  transportTripType: 'BOTH_WAYS',
                  transportMonthlyAmount: rt.monthlyFeeRs,
                });
                showToast(`Assigned ${st.name} to ${rt.routeName}.`);
              }}
            >
              Enroll First Unassigned Student
            </Button>
          </div>
        </Card>
      )}

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title="Add Transport Route">
        <form onSubmit={handleSaveRoute} className="space-y-3">
          <Input label="Route Name *" value={routeName} onChange={(e) => setRouteName(e.target.value)} placeholder="Route 1 - City Center" required />
          <Input label="Vehicle Number" value={vehicleNumber} onChange={(e) => setVehicleNumber(e.target.value)} placeholder="UP-32-AB-1234" />
          <Input label="Driver Name" value={driverName} onChange={(e) => setDriverName(e.target.value)} />
          <Input label="Monthly Fee (Rs.)" type="number" min={0} value={monthlyFeeRs} onChange={(e) => setMonthlyFeeRs(Number(e.target.value))} />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit">Save Route</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};

export const StockView: React.FC = () => {
  const { authUser, activeOrgId, activeMember, activeSchool, activeSession, canEdit, showToast } = useOrg();
  const editable = canEdit('stock');
  const [structure, setStructure] = useState<FeeStructure | null>(null);
  const [txs, setTxs] = useState<StockTransaction[]>([]);
  const [receipts, setReceipts] = useState<FeeReceipt[]>([]);
  const [modalOpen, setModalOpen] = useState(false);

  const [itemName, setItemName] = useState('School Tie & Belt');
  const [priceRs, setPriceRs] = useState(250);
  const [initialQty, setInitialQty] = useState(50);

  const refresh = async () => {
    if (!activeOrgId || !activeSchool) return;
    const [fs, stx, rcp] = await Promise.all([
      fetchCollectionList<FeeStructure>(['organisations', activeOrgId, 'feeStructures'], activeSchool.id),
      fetchCollectionList<StockTransaction>(['organisations', activeOrgId, 'stockTransactions'], activeSchool.id),
      fetchCollectionList<FeeReceipt>(['organisations', activeOrgId, 'feeReceipts'], activeSchool.id),
    ]);
    setStructure(fs.find((f) => f.session === activeSession) ?? null);
    setTxs(stx.filter((t) => t.session === activeSession));
    setReceipts(rcp.filter((r) => r.session === activeSession));
  };

  useEffect(() => {
    refresh();
  }, [activeOrgId, activeSchool?.id, activeSession]);

  const balances = useMemo(
    () => computeStockBalances(structure?.optionalCatalogue ?? [], txs, receipts),
    [structure?.optionalCatalogue, txs, receipts]
  );

  const handleAddItem = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !activeSchool || !authUser) return;
    const newItem = {
      id: makeSafeId('itm'),
      name: itemName.trim(),
      amountRs: Math.max(0, Math.round(priceRs)),
      stockQty: Math.max(0, Math.round(initialQty)),
      lowStockThreshold: 5,
      trackStock: true,
    };
    const fsId = structure?.id || `fs_${activeSchool.id}_${activeSession}`.replace(/[^a-zA-Z0-9_-]/g, '_');
    await writeGenericDoc(
      ['organisations', activeOrgId, 'feeStructures', fsId],
      structure
        ? {
            optionalCatalogue: [...structure.optionalCatalogue, newItem],
            updatedByUid: authUser.uid,
            updatedByName: activeMember?.name || 'Admin',
            clientEditedAtMs: Date.now(),
          }
        : {
            schoolId: activeSchool.id,
            session: activeSession,
            monthOrder: ['APR', 'MAY', 'JUN', 'JUL', 'AUG', 'SEP', 'OCT', 'NOV', 'DEC', 'JAN', 'FEB', 'MAR'],
            chargedTuitionMonths: ['APR', 'MAY', 'JUN', 'JUL', 'AUG', 'SEP', 'OCT', 'NOV', 'DEC', 'JAN', 'FEB', 'MAR'],
            chargedTransportMonths: ['APR', 'MAY', 'JUN', 'JUL', 'AUG', 'SEP', 'OCT', 'NOV', 'DEC', 'JAN', 'FEB', 'MAR'],
            tuitionByClassAndMonth: {},
            examFees: [],
            optionalCatalogue: [newItem],
            frozenPastCellAmountsByClass: {},
            maxConcessionPercentWithoutAdminApproval: 20,
            messageTemplates: {},
            updatedByUid: authUser.uid,
            updatedByName: activeMember?.name || 'Admin',
            clientEditedAtMs: Date.now(),
          },
      !structure
    );
    showToast(`Added ${newItem.name} to shared catalogue.`);
    setModalOpen(false);
    refresh();
  };

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Stock & Inventory"
        subtitle="Shared catalogue with Fee Optional Items · Auto stock-out on receipt & restock on cancel"
        actions={editable ? <Button size="sm" onClick={() => setModalOpen(true)}><Plus className="w-4 h-4" />Add Stock Item</Button> : undefined}
      />

      {balances.length === 0 ? (
        <EmptyState title="No inventory items yet" description="Add books, uniforms, or stationery items to track stock levels." />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-[#0E1924] text-xs uppercase text-slate-500">
              <tr><th className="px-4 py-3">Item</th><th className="px-4 py-3">Rate</th><th className="px-4 py-3">Issued</th><th className="px-4 py-3">In Stock</th><th className="px-4 py-3 text-right">Stock-In</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {balances.map((b) => (
                <tr key={b.item.id}>
                  <td className="px-4 py-2.5 font-medium flex items-center gap-2"><Package className="w-4 h-4 text-slate-400" />{b.item.name}</td>
                  <td className="px-4 py-2.5 font-mono-tabular">Rs. {b.item.amountRs}</td>
                  <td className="px-4 py-2.5 font-mono-tabular">{b.issuedQty}</td>
                  <td className={`px-4 py-2.5 font-mono-tabular font-semibold ${b.isLowStock ? 'text-rose-600' : 'text-emerald-600'}`}>{b.currentQty}</td>
                  <td className="px-4 py-2.5 text-right">
                    {editable && (
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={async () => {
                          if (!activeOrgId || !activeSchool || !authUser) return;
                          await writeGenericDoc(
                            ['organisations', activeOrgId, 'stockTransactions', makeSafeId('stx')],
                            {
                              schoolId: activeSchool.id,
                              session: activeSession,
                              itemId: b.item.id,
                              itemName: b.item.name,
                              txType: 'STOCK_IN',
                              dateIso: todayIsoDate(),
                              quantityDelta: 10,
                              unitCostRs: b.item.amountRs,
                              totalCostRs: b.item.amountRs * 10,
                              supplier: 'Vendor',
                              reason: 'Restock +10',
                              createdByUid: authUser.uid,
                              createdByName: activeMember?.name || 'Admin',
                              createdAtMs: Date.now(),
                            },
                            true
                          );
                          showToast(`Added +10 ${b.item.name}`);
                          refresh();
                        }}
                      >
                        +10 Stock In
                      </Button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title="Add Inventory Item">
        <form onSubmit={handleAddItem} className="space-y-3">
          <Input label="Item Name *" value={itemName} onChange={(e) => setItemName(e.target.value)} required />
          <Input label="Selling Price (Rs.) *" type="number" min={0} value={priceRs} onChange={(e) => setPriceRs(Number(e.target.value))} required />
          <Input label="Opening Stock Qty *" type="number" min={0} value={initialQty} onChange={(e) => setInitialQty(Number(e.target.value))} required />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit">Add Item</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
