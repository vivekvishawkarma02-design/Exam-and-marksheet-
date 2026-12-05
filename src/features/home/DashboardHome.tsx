import React, { useMemo, useState } from 'react';
import {
  ArrowRight,
  Award,
  BookOpen,
  CalendarCheck,
  CheckCircle2,
  ClipboardList,
  Database,
  FileSpreadsheet,
  IndianRupee,
  Pin,
  Search,
  Sparkles,
  Users,
} from 'lucide-react';
import { useOrg, type ActiveRoute } from '../../store/OrgContext';
import { clearSampleStudents, seedSampleSchoolData } from '../../store/firestoreRepo';
import { t, todayIsoDate } from '../../domain/defaults';
import { getBirthdayCelebrationDaysAway } from '../../domain/engines';
import { Button, Card, SectionHeader } from '../../components/ui/Primitives';

const ROUTE_META: Partial<Record<ActiveRoute, { en: string; hi: string; icon: React.ComponentType<{ className?: string }> }>> = {
  'academics-marks': { en: 'Marks Entry', hi: 'अंक प्रविष्टि', icon: ClipboardList },
  'academics-reports': { en: 'Report Cards PDF', hi: 'रिपोर्ट कार्ड', icon: Award },
  'finance-fees': { en: 'Collect Fees', hi: 'शुल्क संग्रह', icon: IndianRupee },
  'academics-attendance': { en: 'Student Attendance', hi: 'छात्र उपस्थिति', icon: CalendarCheck },
  'students-register': { en: 'Student Register', hi: 'छात्र रजिस्टर', icon: Users },
  'academics-timetable': { en: 'Timetable & Subs', hi: 'समय सारणी', icon: BookOpen },
  'academics-result-analysis': { en: 'Result Analysis', hi: 'परिणाम विश्लेषण', icon: FileSpreadsheet },
  'finance-cashbook': { en: 'Cash Book', hi: 'रोकड़ बही', icon: IndianRupee },
};

export const DashboardHome: React.FC = () => {
  const {
    authUser,
    activeOrgId,
    activeMember,
    activeSchool,
    activeSession,
    students,
    marks,
    teachers,
    isHindi,
    isOwner,
    canView,
    pinnedRoutes,
    togglePinRoute,
    setActiveRoute,
    showToast,
  } = useOrg();

  const [searchQuery, setSearchQuery] = useState('');
  const [seeding, setSeeding] = useState(false);

  const activeStudents = useMemo(
    () => students.filter((s) => (s.status ?? 'ACTIVE') === 'ACTIVE'),
    [students]
  );

  const searchResults = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return [];
    return activeStudents
      .filter(
        (s) =>
          s.name.toLowerCase().includes(q) ||
          s.admNo.toLowerCase().includes(q) ||
          s.fatherName.toLowerCase().includes(q) ||
          s.mobile.includes(q)
      )
      .slice(0, 6);
  }, [activeStudents, searchQuery]);

  const todayBirthdays = useMemo(() => {
    return activeStudents.filter((s) => getBirthdayCelebrationDaysAway(s.dob) === 0);
  }, [activeStudents]);

  const hasSampleStudents = useMemo(() => students.some((s) => s.sample), [students]);

  const marksCompletionPct = useMemo(() => {
    if (!activeSchool || activeStudents.length === 0) return 0;
    let totalExpected = 0;
    for (const s of activeStudents) {
      const cls = activeSchool.classes.find((c) => c.name === s.className);
      const grp = activeSchool.classGroups.find((g) => g.id === cls?.groupId);
      totalExpected += (grp?.subjects.length ?? 0) * 6;
    }
    if (totalExpected === 0) return 0;
    const filled = marks.filter((m) => m.rawValue.trim() !== '').length;
    return Math.min(100, Math.round((filled / totalExpected) * 100));
  }, [activeSchool, activeStudents, marks]);

  const setupChecklist = [
    { label: 'Create Organisation & School Profile', done: Boolean(activeSchool?.name) },
    { label: 'Upload School Logo', done: Boolean(activeSchool?.logoBase64) },
    { label: 'Configure Classes & Subjects', done: (activeSchool?.classes?.length ?? 0) > 0 },
    { label: 'Add Students / Import CSV', done: activeStudents.length > 0 },
    { label: 'Add Teachers & Subject Rules', done: teachers.length > 0 },
    { label: 'Enter Term Marks (10/30/60)', done: marks.length > 0 },
  ];

  const handleLoadSample = async () => {
    if (!activeOrgId || !activeSchool || !authUser) return;
    setSeeding(true);
    try {
      await seedSampleSchoolData({
        orgId: activeOrgId,
        school: activeSchool,
        session: activeSession,
        actorUid: authUser.uid,
        actorName: activeMember?.name || authUser.displayName || 'Owner',
      });
      showToast('Sample students and 10/30/60 marks loaded.');
    } finally {
      setSeeding(false);
    }
  };

  const handleClearSample = async () => {
    if (!activeOrgId || !activeSchool) return;
    setSeeding(true);
    try {
      await clearSampleStudents(activeOrgId, activeSchool.id);
      showToast('Sample students cleared.');
    } finally {
      setSeeding(false);
    }
  };

  const greetingName = activeMember?.name || authUser?.displayName || 'Staff';

  return (
    <div className="space-y-6">
      <SectionHeader
        title={`${t(isHindi, 'नमस्ते', 'Today')}, ${greetingName}`}
        subtitle={`${activeSchool?.name || 'No School Selected'} · ${t(isHindi, 'सत्र', 'Session')} ${activeSession} · ${todayIsoDate()}`}
        actions={
          isOwner && activeSchool ? (
            <div className="flex items-center gap-2">
              {activeStudents.length === 0 && (
                <Button size="sm" variant="secondary" onClick={handleLoadSample} disabled={seeding}>
                  <Sparkles className="w-3.5 h-3.5" />
                  {seeding ? 'Loading...' : t(isHindi, 'नमूना डेटा लोड करें', 'Load Sample Data')}
                </Button>
              )}
              {hasSampleStudents && (
                <Button size="sm" variant="outline" onClick={handleClearSample} disabled={seeding}>
                  <Database className="w-3.5 h-3.5" />
                  {t(isHindi, 'नमूना हटाएँ', 'Clear Sample')}
                </Button>
              )}
            </div>
          ) : undefined
        }
      />

      {/* Quick Student Search Bar */}
      <Card className="p-4">
        <div className="relative">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder={t(
              isHindi,
              'नाम, प्रवेश संख्या, पिता का नाम या मोबाइल से छात्र खोजें...',
              'Quick search student by name, Adm No, father name, or mobile...'
            )}
            className="w-full pl-9 pr-4 py-2 rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-[#0E1924] text-sm focus:outline-none focus:ring-2 focus:ring-[#0E4A6F]/30"
          />
        </div>
        {searchResults.length > 0 && (
          <div className="mt-3 divide-y divide-slate-100 dark:divide-slate-800 border-t border-slate-100 dark:border-slate-800">
            {searchResults.map((s) => (
              <div key={s.id} className="py-2 flex items-center justify-between gap-2 text-sm">
                <div>
                  <span className="font-semibold">{s.name}</span>{' '}
                  <span className="text-xs text-slate-500">
                    ({s.className}-{s.section}, Roll {s.rollNo}, Adm {s.admNo})
                  </span>
                </div>
                <div className="flex items-center gap-2">
                  {canView('fees') && (
                    <Button size="sm" variant="outline" onClick={() => setActiveRoute('finance-fees')}>
                      Fee
                    </Button>
                  )}
                  {canView('reports') && (
                    <Button size="sm" variant="outline" onClick={() => setActiveRoute('academics-reports')}>
                      Report
                    </Button>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
      </Card>

      {/* Role-aware KPI Row */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <Card className="p-4">
          <div className="text-xs font-medium text-slate-500 dark:text-slate-400">
            {t(isHindi, 'सक्रिय छात्र', 'Active Students')}
          </div>
          <div className="text-2xl font-bold font-mono-tabular mt-1">{activeStudents.length}</div>
          <div className="text-xs text-slate-500 mt-1">
            {(activeSchool?.classes ?? []).length} {t(isHindi, 'कक्षाएँ', 'Classes')}
          </div>
        </Card>

        <Card className="p-4">
          <div className="text-xs font-medium text-slate-500 dark:text-slate-400">
            {t(isHindi, 'अंक पूर्णता', 'Marks Completion')}
          </div>
          <div className="text-2xl font-bold font-mono-tabular mt-1">{marksCompletionPct}%</div>
          <div className="w-full h-1.5 rounded-full bg-slate-100 dark:bg-slate-800 mt-2 overflow-hidden">
            <div className="h-full bg-[#0D6E75]" style={{ width: `${marksCompletionPct}%` }} />
          </div>
        </Card>

        <Card className="p-4">
          <div className="text-xs font-medium text-slate-500 dark:text-slate-400">
            {t(isHindi, 'शिक्षक स्टाफ', 'Teachers')}
          </div>
          <div className="text-2xl font-bold font-mono-tabular mt-1">
            {teachers.filter((tr) => tr.active).length}
          </div>
          <div className="text-xs text-slate-500 mt-1">
            {t(isHindi, 'सक्रिय शिक्षक', 'Active Faculty')}
          </div>
        </Card>

        <Card className="p-4">
          <div className="text-xs font-medium text-slate-500 dark:text-slate-400">
            {t(isHindi, 'आज के जन्मदिन', "Today's Birthdays")}
          </div>
          <div className="text-2xl font-bold font-mono-tabular mt-1">{todayBirthdays.length}</div>
          <button
            type="button"
            onClick={() => setActiveRoute('students-birthdays')}
            className="text-xs text-[#0E4A6F] dark:text-sky-300 font-medium mt-1 hover:underline cursor-pointer"
          >
            {t(isHindi, 'जन्मदिन देखें →', 'View Birthdays →')}
          </button>
        </Card>
      </div>

      {/* Pinned Shortcuts + Role Quick Actions */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-5">
        <Card className="p-5 lg:col-span-2">
          <div className="flex items-center justify-between mb-4">
            <h2 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
              {t(isHindi, 'पिन किए गए दैनिक कार्य', 'Pinned Daily Shortcuts')}
            </h2>
            <span className="text-xs text-slate-500">
              {t(isHindi, 'क्लिक कर सीधे खोलें', 'Click to jump directly')}
            </span>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            {(Object.keys(ROUTE_META) as ActiveRoute[]).map((route) => {
              const meta = ROUTE_META[route];
              if (!meta) return null;
              const Icon = meta.icon;
              const pinned = pinnedRoutes.includes(route);
              return (
                <div
                  key={route}
                  className="flex items-center justify-between rounded-lg border border-slate-200 dark:border-slate-800 px-3.5 py-2.5 hover:border-[#0E4A6F]/50 transition-colors"
                >
                  <button
                    type="button"
                    onClick={() => setActiveRoute(route)}
                    className="flex items-center gap-2.5 text-sm font-medium text-slate-800 dark:text-slate-100 flex-1 text-left cursor-pointer"
                  >
                    <Icon className="w-4 h-4 text-[#0E4A6F] dark:text-sky-300 shrink-0" />
                    <span>{t(isHindi, meta.hi, meta.en)}</span>
                    <ArrowRight className="w-3.5 h-3.5 text-slate-400 ml-auto mr-2" />
                  </button>
                  <button
                    type="button"
                    onClick={() => togglePinRoute(route)}
                    title={pinned ? 'Unpin' : 'Pin'}
                    className={`p-1 rounded ${pinned ? 'text-[#0D6E75]' : 'text-slate-300 hover:text-slate-500'}`}
                  >
                    <Pin className="w-3.5 h-3.5" />
                  </button>
                </div>
              );
            })}
          </div>
        </Card>

        {/* First-Time Setup Guide */}
        <Card className="p-5">
          <h2 className="text-sm font-semibold text-slate-900 dark:text-slate-100 mb-3">
            {t(isHindi, 'स्कूल सेटअप मार्गदर्शिका', 'School Setup Checklist')}
          </h2>
          <div className="space-y-2.5">
            {setupChecklist.map((step) => (
              <div key={step.label} className="flex items-center gap-2.5 text-xs">
                <CheckCircle2
                  className={`w-4 h-4 shrink-0 ${
                    step.done ? 'text-emerald-600' : 'text-slate-300 dark:text-slate-700'
                  }`}
                />
                <span className={step.done ? 'text-slate-700 dark:text-slate-200' : 'text-slate-400'}>
                  {step.label}
                </span>
              </div>
            ))}
          </div>
        </Card>
      </div>
    </div>
  );
};
