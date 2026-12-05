import React, { useState } from 'react';
import {
  BookOpen,
  Building2,
  GraduationCap,
  Home,
  IndianRupee,
  LogOut,
  Menu,
  Moon,
  Settings,
  Sun,
  Users,
  Wifi,
  WifiOff,
  X,
} from 'lucide-react';
import { t } from '../../domain/defaults';
import { getEffectiveRoleDisplay } from '../../domain/access';
import { useOrg, type ActiveRoute, type WorkspaceSection } from '../../store/OrgContext';

const SECTION_ITEMS: Array<{
  section: WorkspaceSection;
  route: ActiveRoute;
  en: string;
  hi: string;
  icon: React.ComponentType<{ className?: string }>;
}> = [
  { section: 'HOME', route: 'home', en: 'Home', hi: 'होम', icon: Home },
  { section: 'STUDENTS', route: 'students-hub', en: 'Students', hi: 'छात्र', icon: Users },
  { section: 'ACADEMICS', route: 'academics-hub', en: 'Academics', hi: 'शैक्षणिक', icon: BookOpen },
  { section: 'FINANCE', route: 'finance-hub', en: 'Finance & Ops', hi: 'वित्त व संचालन', icon: IndianRupee },
  { section: 'MANAGE', route: 'manage-hub', en: 'Manage', hi: 'प्रबंधन', icon: Settings },
];

export function routeToSection(route: ActiveRoute): WorkspaceSection {
  if (route === 'home') return 'HOME';
  if (route.startsWith('students-')) return 'STUDENTS';
  if (route.startsWith('academics-')) return 'ACADEMICS';
  if (route.startsWith('finance-')) return 'FINANCE';
  return 'MANAGE';
}

export const WorkspaceShell: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const {
    activeOrg,
    activeMember,
    schools,
    activeSchool,
    selectSchool,
    activeSession,
    selectSession,
    isOnline,
    isHindi,
    isDark,
    toggleHindi,
    toggleDark,
    activeRoute,
    setActiveRoute,
    selectOrg,
    logout,
    canView,
    isOwner,
    toastMessage,
  } = useOrg();

  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const currentSection = routeToSection(activeRoute);
  const sessions = (activeOrg?.settings?.sessionsCsv || '2025-26,2026-27,2027-28')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);

  const allSubNavLinks: Array<{
    route: ActiveRoute;
    en: string;
    hi: string;
    visible: boolean;
  }> = [
    // Students
    { route: 'students-register', en: 'Student Register', hi: 'छात्र रजिस्टर', visible: currentSection === 'STUDENTS' && (canView('students') || canView('studentRegister')) },
    { route: 'students-enquiry', en: 'Admission Enquiry', hi: 'प्रवेश पूछताछ', visible: currentSection === 'STUDENTS' && canView('enquiry') },
    { route: 'students-import', en: 'Bulk CSV Import', hi: 'बल्क CSV इम्पोर्ट', visible: currentSection === 'STUDENTS' && (canView('students') || canView('studentRegister')) },
    { route: 'students-certificates', en: 'Certificates', hi: 'प्रमाण पत्र', visible: currentSection === 'STUDENTS' && canView('certificates') },
    { route: 'students-remarks', en: 'Remarks & PTM', hi: 'टिप्पणी व पीटीएम', visible: currentSection === 'STUDENTS' && canView('studentRemarks') },
    { route: 'students-gate', en: 'Gate Pass & Visitors', hi: 'गेट पास व आगंतुक', visible: currentSection === 'STUDENTS' && canView('gate') },
    { route: 'students-birthdays', en: 'Birthdays', hi: 'जन्मदिन', visible: currentSection === 'STUDENTS' && (canView('students') || canView('studentRegister') || canView('teachers')) },
    { route: 'students-promotion', en: 'Session Promotion', hi: 'सत्र पदोन्नति', visible: currentSection === 'STUDENTS' && canView('sessionPromotion') },

    // Academics
    { route: 'academics-marks', en: 'Marks Entry', hi: 'अंक प्रविष्टि', visible: currentSection === 'ACADEMICS' && canView('marks') },
    { route: 'academics-pending-marks', en: 'Pending Marks', hi: 'लंबित अंक', visible: currentSection === 'ACADEMICS' && canView('marks') },
    { route: 'academics-co-scholastic', en: 'Co-Scholastic', hi: 'सह-शैक्षिक', visible: currentSection === 'ACADEMICS' && canView('coScholastic') },
    { route: 'academics-reports', en: 'Report Cards PDF', hi: 'रिपोर्ट कार्ड PDF', visible: currentSection === 'ACADEMICS' && canView('reports') },
    { route: 'academics-result-analysis', en: 'Result Analysis', hi: 'परिणाम विश्लेषण', visible: currentSection === 'ACADEMICS' && canView('resultAnalysis') },
    { route: 'academics-exams', en: 'Exams & Seating', hi: 'परीक्षा व बैठक', visible: currentSection === 'ACADEMICS' && canView('exams') },
    { route: 'academics-attendance', en: 'Attendance', hi: 'उपस्थिति', visible: currentSection === 'ACADEMICS' && canView('attendance') },
    { route: 'academics-timetable', en: 'Timetable & Leaves', hi: 'समय सारणी', visible: currentSection === 'ACADEMICS' && canView('timetable') },
    { route: 'academics-diary', en: 'Class Diary', hi: 'कक्षा डायरी', visible: currentSection === 'ACADEMICS' && canView('classDiary') },
    { route: 'academics-teachers', en: 'Teachers & Periods', hi: 'शिक्षक व पीरियड', visible: currentSection === 'ACADEMICS' && canView('teachers') },
    { route: 'academics-staff-attendance', en: 'Staff Attendance', hi: 'स्टाफ उपस्थिति', visible: currentSection === 'ACADEMICS' && (canView('timetable') || canView('salary')) },
    { route: 'academics-workload', en: 'Workload Report', hi: 'कार्यभार रिपोर्ट', visible: currentSection === 'ACADEMICS' && (canView('teachers') || canView('timetable')) },

    // Finance
    { route: 'finance-fees', en: 'Fee Management', hi: 'शुल्क प्रबंधन', visible: currentSection === 'FINANCE' && canView('fees') },
    { route: 'finance-fee-register', en: 'Fee Register', hi: 'शुल्क रजिस्टर', visible: currentSection === 'FINANCE' && canView('fees') },
    { route: 'finance-cashbook', en: 'Cash Book', hi: 'रोकड़ बही', visible: currentSection === 'FINANCE' && canView('cashBook') },
    { route: 'finance-salary', en: 'Staff Salary', hi: 'स्टाफ वेतन', visible: currentSection === 'FINANCE' && (isOwner || canView('salary')) },
    { route: 'finance-transport', en: 'Transport', hi: 'परिवहन', visible: currentSection === 'FINANCE' && canView('transport') },
    { route: 'finance-stock', en: 'Stock & Inventory', hi: 'स्टॉक व इन्वेंटरी', visible: currentSection === 'FINANCE' && canView('stock') },

    // Manage
    { route: 'manage-members', en: 'Members & RBAC', hi: 'सदस्य व अधिकार', visible: currentSection === 'MANAGE' && canView('members') },
    { route: 'manage-schools', en: 'Schools & Classes', hi: 'स्कूल व कक्षाएँ', visible: currentSection === 'MANAGE' && (isOwner || canView('settings')) },
    { route: 'manage-settings', en: 'Settings & Data', hi: 'सेटिंग्स व डेटा', visible: currentSection === 'MANAGE' && (isOwner || canView('settings')) },
    { route: 'manage-backup', en: 'Backup ZIP Export', hi: 'बैकअप ZIP', visible: currentSection === 'MANAGE' && isOwner },
    { route: 'manage-subscription', en: 'Plan & Billing Status', hi: 'योजना स्थिति', visible: currentSection === 'MANAGE' },
  ];
  const subNavLinks = allSubNavLinks.filter((x) => x.visible);

  return (
    <div className="min-h-screen flex bg-[#F1F6FB] dark:bg-[#0B141E] text-slate-900 dark:text-slate-100">
      {/* Desktop Left Sidebar */}
      <aside className="hidden lg:flex lg:flex-col w-64 shrink-0 border-r border-slate-200 dark:border-slate-800 bg-white dark:bg-[#13202E] no-print">
        <div className="p-4 border-b border-slate-200 dark:border-slate-800 flex items-center gap-3">
          {activeSchool?.logoBase64 ? (
            <img
              src={activeSchool.logoBase64}
              alt={activeSchool.name}
              className="w-9 h-9 rounded-lg object-cover border border-slate-200 dark:border-slate-700"
            />
          ) : (
            <div className="w-9 h-9 rounded-lg bg-[#0E4A6F] text-white flex items-center justify-center shrink-0">
              <GraduationCap className="w-5 h-5" />
            </div>
          )}
          <div className="min-w-0">
            <div className="text-sm font-bold truncate">{activeOrg?.name || 'Organisation'}</div>
            <div className="text-[11px] text-slate-500 dark:text-slate-400 truncate">
              {activeMember ? getEffectiveRoleDisplay(activeMember) : ''} · {activeOrg?.code}
            </div>
          </div>
        </div>

        <nav className="p-3 space-y-1 flex-1 overflow-y-auto">
          {SECTION_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = currentSection === item.section;
            return (
              <div key={item.section}>
                <button
                  type="button"
                  onClick={() => setActiveRoute(item.route)}
                  className={`w-full flex items-center gap-2.5 px-3 py-2 rounded-lg text-sm font-medium transition-colors cursor-pointer ${
                    active
                      ? 'bg-[#0E4A6F] text-white'
                      : 'text-slate-700 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800'
                  }`}
                >
                  <Icon className="w-4 h-4 shrink-0" />
                  <span>{t(isHindi, item.hi, item.en)}</span>
                </button>
                {active && subNavLinks.length > 0 && (
                  <div className="mt-1 ml-4 pl-3 border-l border-slate-200 dark:border-slate-700 space-y-0.5">
                    {subNavLinks.map((sub) => (
                      <button
                        key={sub.route}
                        type="button"
                        onClick={() => setActiveRoute(sub.route)}
                        className={`w-full text-left px-2.5 py-1.5 rounded-md text-xs font-medium transition-colors cursor-pointer ${
                          activeRoute === sub.route
                            ? 'bg-sky-50 dark:bg-sky-950/60 text-[#0E4A6F] dark:text-sky-300 font-semibold'
                            : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-slate-200'
                        }`}
                      >
                        {t(isHindi, sub.hi, sub.en)}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            );
          })}
        </nav>

        <div className="p-3 border-t border-slate-200 dark:border-slate-800 space-y-1.5">
          <button
            type="button"
            onClick={() => selectOrg(null)}
            className="w-full flex items-center gap-2 px-3 py-1.5 rounded-lg text-xs font-medium text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 cursor-pointer"
          >
            <Building2 className="w-3.5 h-3.5" />
            {t(isHindi, 'संगठन बदलें', 'Switch Organisation')}
          </button>
          <button
            type="button"
            onClick={logout}
            className="w-full flex items-center gap-2 px-3 py-1.5 rounded-lg text-xs font-medium text-rose-600 dark:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 cursor-pointer"
          >
            <LogOut className="w-3.5 h-3.5" />
            {t(isHindi, 'साइन आउट', 'Sign Out')}
          </button>
        </div>
      </aside>

      {/* Main Content Area */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Top Bar */}
        <header className="h-14 border-b border-slate-200 dark:border-slate-800 bg-white dark:bg-[#13202E] px-4 flex items-center justify-between gap-3 no-print sticky top-0 z-30">
          <div className="flex items-center gap-2 min-w-0">
            <button
              type="button"
              onClick={() => setMobileMenuOpen(true)}
              className="lg:hidden p-2 rounded-lg text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800"
            >
              <Menu className="w-5 h-5" />
            </button>
            <select
              aria-label="Active School"
              value={activeSchool?.id || ''}
              onChange={(e) => selectSchool(e.target.value)}
              className="rounded-lg border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-[#0E1924] px-2.5 py-1.5 text-xs font-semibold text-slate-800 dark:text-slate-100 max-w-[180px] sm:max-w-[240px]"
            >
              {schools.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name}
                </option>
              ))}
            </select>

            <select
              aria-label="Academic Session"
              value={activeSession}
              onChange={(e) => selectSession(e.target.value)}
              className="rounded-lg border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-[#0E1924] px-2.5 py-1.5 text-xs font-mono-tabular font-semibold text-slate-800 dark:text-slate-100"
            >
              {sessions.map((ses) => (
                <option key={ses} value={ses}>
                  {ses}
                </option>
              ))}
            </select>
          </div>

          <div className="flex items-center gap-2">
            <span
              className="hidden sm:inline-flex items-center gap-1.5 text-xs text-slate-500 dark:text-slate-400 px-2"
              title={isOnline ? 'Online & Synced' : 'Offline Cache Active'}
            >
              {isOnline ? (
                <Wifi className="w-3.5 h-3.5 text-emerald-600" />
              ) : (
                <WifiOff className="w-3.5 h-3.5 text-amber-500" />
              )}
              <span>{isOnline ? 'Synced' : 'Offline'}</span>
            </span>

            <button
              type="button"
              onClick={toggleHindi}
              className="px-2.5 py-1.5 rounded-lg border border-slate-300 dark:border-slate-700 text-xs font-medium hover:bg-slate-100 dark:hover:bg-slate-800 cursor-pointer whitespace-nowrap"
            >
              {isHindi ? 'EN' : 'हिन्दी'}
            </button>

            <button
              type="button"
              onClick={toggleDark}
              aria-label="Toggle theme"
              className="p-2 rounded-lg border border-slate-300 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-slate-800 cursor-pointer"
            >
              {isDark ? <Sun className="w-4 h-4 text-amber-400" /> : <Moon className="w-4 h-4 text-slate-600" />}
            </button>
          </div>
        </header>

        {/* Sub-route quick strip on mobile/tablet when inside a section */}
        {subNavLinks.length > 0 && (
          <div className="lg:hidden border-b border-slate-200 dark:border-slate-800 bg-white dark:bg-[#13202E] px-3 py-2 flex items-center gap-2 overflow-x-auto no-print">
            {subNavLinks.map((sub) => (
              <button
                key={sub.route}
                type="button"
                onClick={() => setActiveRoute(sub.route)}
                className={`px-3 py-1.5 rounded-lg text-xs font-medium whitespace-nowrap ${
                  activeRoute === sub.route
                    ? 'bg-[#0E4A6F] text-white'
                    : 'bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-300'
                }`}
              >
                {t(isHindi, sub.hi, sub.en)}
              </button>
            ))}
          </div>
        )}

        <main className="flex-1 p-4 sm:p-6 pb-24 lg:pb-8 max-w-[1440px] w-full mx-auto">
          {children}
        </main>

        {/* Mobile Bottom Navigation */}
        <nav className="lg:hidden fixed bottom-0 inset-x-0 border-t border-slate-200 dark:border-slate-800 bg-white dark:bg-[#13202E] flex items-center justify-around py-1.5 z-30 no-print">
          {SECTION_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = currentSection === item.section;
            return (
              <button
                key={item.section}
                type="button"
                onClick={() => setActiveRoute(item.route)}
                className={`flex flex-col items-center gap-0.5 px-2 py-1 rounded-md text-[11px] font-medium ${
                  active ? 'text-[#0E4A6F] dark:text-sky-300' : 'text-slate-500 dark:text-slate-400'
                }`}
              >
                <Icon className="w-4 h-4" />
                <span>{t(isHindi, item.hi, item.en)}</span>
              </button>
            );
          })}
        </nav>
      </div>

      {/* Mobile Drawer */}
      {mobileMenuOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div className="w-72 bg-white dark:bg-[#13202E] h-full p-4 flex flex-col border-r border-slate-200 dark:border-slate-800">
            <div className="flex items-center justify-between pb-3 border-b border-slate-200 dark:border-slate-800">
              <span className="font-bold text-sm">{activeOrg?.name}</span>
              <button type="button" onClick={() => setMobileMenuOpen(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="flex-1 overflow-y-auto py-3 space-y-1">
              {SECTION_ITEMS.map((item) => (
                <button
                  key={item.section}
                  type="button"
                  onClick={() => {
                    setActiveRoute(item.route);
                    setMobileMenuOpen(false);
                  }}
                  className="w-full text-left px-3 py-2 rounded-lg text-sm font-medium hover:bg-slate-100 dark:hover:bg-slate-800"
                >
                  {t(isHindi, item.hi, item.en)}
                </button>
              ))}
            </div>
            <div className="pt-3 border-t border-slate-200 dark:border-slate-800 space-y-2">
              <button
                type="button"
                onClick={() => {
                  setMobileMenuOpen(false);
                  selectOrg(null);
                }}
                className="w-full text-left px-3 py-2 text-xs text-slate-600 dark:text-slate-300"
              >
                Switch Organisation
              </button>
              <button
                type="button"
                onClick={logout}
                className="w-full text-left px-3 py-2 text-xs text-rose-600"
              >
                Sign Out
              </button>
            </div>
          </div>
          <div className="flex-1 bg-slate-950/40" onClick={() => setMobileMenuOpen(false)} />
        </div>
      )}

      {/* Non-blocking Toast */}
      {toastMessage && (
        <div className="fixed bottom-20 lg:bottom-6 right-6 z-50 rounded-lg bg-slate-900 dark:bg-slate-100 text-white dark:text-slate-900 px-4 py-2.5 text-sm font-medium shadow-lg no-print">
          {toastMessage}
        </div>
      )}
    </div>
  );
};
