import React from 'react';
import { OrgOnboardingScreen, SignInScreen } from './components/auth/AuthAndOnboarding';
import { ErrorBoundary } from './components/ErrorBoundary';
import { WorkspaceShell } from './components/layout/WorkspaceShell';
import { EmptyState } from './components/ui/Primitives';
import {
  ClassDiaryView,
  ExamsView,
  TeachersSetupView,
} from './features/academics/ExamsAndDiaryViews';
import {
  AcademicsHubView,
  CoScholasticView,
  MarksEntryView,
  PendingMarksView,
  ReportsView,
  ResultAnalysisView,
} from './features/academics/MarksAndReportsViews';
import {
  StaffAttendanceView,
  StudentAttendanceView,
  TimetableView,
  WorkloadReportView,
} from './features/academics/TimetableAndAttendanceViews';
import {
  CashBookView,
  FeeManagementView,
  FeeRegisterView,
  FinanceHubView,
} from './features/finance/FeesAndCashBookViews';
import {
  StaffSalaryView,
  StockView,
  TransportView,
} from './features/finance/PayrollTransportStockViews';
import { DashboardHome } from './features/home/DashboardHome';
import {
  BackupExportView,
  ManageHubView,
  MembersView,
  SchoolsView,
  SettingsView,
  SubscriptionPlaceholderView,
} from './features/manage/ManageViews';
import {
  BirthdaysView,
  CertificatesView,
  GateAndVisitorsView,
  RemarksAndPtmView,
  SessionPromotionView,
} from './features/students/StudentsOpsViews';
import {
  BulkImportView,
  EnquiryView,
  StudentRegisterView,
  StudentsHubView,
} from './features/students/StudentsViews';
import { OrgProvider, useOrg } from './store/OrgContext';

const RouteDispatcher: React.FC = () => {
  const { activeRoute, setActiveRoute } = useOrg();

  switch (activeRoute) {
    case 'home':
      return <DashboardHome />;
    case 'students-hub':
      return <StudentsHubView />;
    case 'students-register':
      return <StudentRegisterView />;
    case 'students-enquiry':
      return <EnquiryView />;
    case 'students-import':
      return <BulkImportView />;
    case 'students-certificates':
      return <CertificatesView />;
    case 'students-remarks':
      return <RemarksAndPtmView />;
    case 'students-gate':
      return <GateAndVisitorsView />;
    case 'students-birthdays':
      return <BirthdaysView />;
    case 'students-promotion':
      return <SessionPromotionView />;
    case 'academics-hub':
      return <AcademicsHubView />;
    case 'academics-marks':
      return <MarksEntryView />;
    case 'academics-pending-marks':
      return <PendingMarksView />;
    case 'academics-co-scholastic':
      return <CoScholasticView />;
    case 'academics-reports':
      return <ReportsView />;
    case 'academics-result-analysis':
      return <ResultAnalysisView />;
    case 'academics-exams':
      return <ExamsView />;
    case 'academics-attendance':
      return <StudentAttendanceView />;
    case 'academics-timetable':
      return <TimetableView />;
    case 'academics-diary':
      return <ClassDiaryView />;
    case 'academics-teachers':
      return <TeachersSetupView />;
    case 'academics-staff-attendance':
      return <StaffAttendanceView />;
    case 'academics-workload':
      return <WorkloadReportView />;
    case 'finance-hub':
      return <FinanceHubView />;
    case 'finance-fees':
      return <FeeManagementView />;
    case 'finance-fee-register':
      return <FeeRegisterView />;
    case 'finance-cashbook':
      return <CashBookView />;
    case 'finance-salary':
      return <StaffSalaryView />;
    case 'finance-transport':
      return <TransportView />;
    case 'finance-stock':
      return <StockView />;
    case 'manage-hub':
      return <ManageHubView />;
    case 'manage-members':
      return <MembersView />;
    case 'manage-schools':
      return <SchoolsView />;
    case 'manage-settings':
      return <SettingsView />;
    case 'manage-backup':
      return <BackupExportView />;
    case 'manage-subscription':
      return <SubscriptionPlaceholderView />;
    default:
      return (
        <EmptyState
          title="Page not found"
          description="Return to Today Dashboard."
          action={
            <button
              type="button"
              onClick={() => setActiveRoute('home')}
              className="text-sm text-[#0E4A6F] font-semibold"
            >
              Go Home
            </button>
          }
        />
      );
  }
};

const RootGate: React.FC = () => {
  const { authReady, authUser, activeOrgId, activeOrg, activeMember } = useOrg();

  if (!authReady) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-[#F1F6FB] dark:bg-[#0B141E]">
        <div className="text-sm font-medium text-slate-500">Loading workspace...</div>
      </div>
    );
  }

  if (!authUser) {
    return <SignInScreen />;
  }

  if (!activeOrgId || !activeOrg || !activeMember || activeMember.status !== 'active') {
    return <OrgOnboardingScreen />;
  }

  return (
    <WorkspaceShell>
      <RouteDispatcher />
    </WorkspaceShell>
  );
};

export const App: React.FC = () => (
  <ErrorBoundary>
    <OrgProvider>
      <RootGate />
    </OrgProvider>
  </ErrorBoundary>
);

export default App;
