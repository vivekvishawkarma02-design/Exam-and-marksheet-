# Architecture Map, Firestore Listener Audit & Naming Plan

> **Generated in TASK A1-1** (pure documentation baseline — no behaviour, data model, Firestore rules, calculation, PDF, or UI change).
> Codebase snapshot at audit time: **169 Kotlin files** in `app/src/main/java/com/example/`, **47 navigation routes** (`AppRoutes` / `AppNavigationRegistry`), **15 cloud repositories**, **74 Firestore collections**, **58 files >= 1,000 lines**, and **87 `PhaseN...` files**.

---

## Executive Summary — Top 5 Architectural Findings

1. **Severe Duplicate Realtime Firestore Listeners (Read Amplification):** Every app open for an Owner attaches **~80–100 simultaneous `.snapshots()` listeners** across 15 repositories. **14 collections are listened to 2×–5× concurrently** in separate repositories (`teachers` 5×, `feeReceipts` 4×, `feeStructures` 3×, `studentFeeOverrides` 3×, `teacherLeaves` 3×, `cashBookEntries` 2×, `cashBookAuditLogs` 2×, `teacherAttendance` 2×, `schoolCalendars` 2×, `members` 2×, `students`/`marks` duplicated via `observeMultiSchoolPendingBundles`). For a medium 500-student school, this drives an estimated **4,500–9,000+ document reads per cold app open** (before local cache hits), whereas sharing single listeners and moving rare/historical collections to on-demand queries would cut reads by **~70–85%**.
2. **God ViewModel (`SchoolViewModel.kt`, 8,198 lines) & God Shell (`SchoolReportCardApp.kt`, 2,186 lines):** `SchoolViewModel.kt` combined `SchoolUiState` (1,770 lines), 19 observer chains, and 15+ unrelated feature domains in a single file; `SchoolReportCardApp.kt` combined onboarding/auth gating, workspace shell, top bar, dialogs, and all 47 route wirings in one file.
3. **14 Other Oversized Feature Files (>2,000 lines each):** Beyond `SchoolViewModel.kt` and `SchoolReportCardApp.kt`, 13 additional UI/domain/repo files exceed 2,000 lines (led by `Phase9StudentRegisterScreen.kt` at 2,658 lines and `AuthAndOnboardingScreens.kt` at 2,611 lines) and 58 files total exceed 1,000 lines — driving slow Kotlin compilation and high risk of dropped edits.
4. **87 Chronological `PhaseN...` Filenames:** Over half the codebase (`87 / 169` Kotlin files) uses phase-numbered names (`Phase4`..`Phase19`, `PhaseS1`) rather than domain names, making feature discovery hard and causing duplicate repositories (`Phase9/10/11/14Repository` all re-subscribing to `feeReceipts`).
5. **Eager Global Subscriptions Regardless of Active Screen:** `SchoolViewModel.startObservers()` opens listeners for all permitted modules (Salary, Stock, Transport, Exams, Diary, Remarks/PTM, Gate/Visitors, Backup Logs, Promotion Records, Audit Log) immediately upon entering the workspace, even when the user only visits the Home dashboard or Marks Entry.

---

## Part A — Complete Screen / Route Map (`AppNavigationRegistry` & `AppRoutes`)

All **47 routes** defined in `AppRoutes` and registered in `AppNavigationRegistry` (plus pre-workspace auth/onboarding gates).

### Pre-Workspace Gates (Outside `NavHost`)
| Gate / Screen | Screen File | ViewModel / Controller | Repository | Firestore Collections (Read / Write) | Permission Guard |
|---|---|---|---|---|---|
| Crash Report / Firebase Guard | `AuthAndOnboardingScreens.kt` | Local crash pref / `FirebaseApp` | None | None | Always (startup guard) |
| Sign In / Email Verification | `AuthAndOnboardingScreens.kt` | `OrgSessionViewModel` | `OrgCloudRepository` | R: `users/{uid}` (RT) / W: `users/{uid}` | Unauthenticated / unverified |
| Org Picker / Create / Join / Pending | `AuthAndOnboardingScreens.kt` | `OrgSessionViewModel` | `OrgCloudRepository` | R: `users/{uid}`, `orgCodes/{code}`, `organisations/{id}` / W: `organisations`, `orgCodes`, `members`, `joinRequests`, `inviteCodes` | Authenticated without active org |
| Privacy & Terms | `AuthAndOnboardingScreens.kt` | Local state | None | None | Always |

### Workspace Routes (`AppRoutes` — 47 Routes)
| Route (`AppRoutes`) | Screen File | Key `SchoolViewModel` Functions Called | Primary Repository | Firestore Collections Read (Listener) | Firestore Collections Written | Permission Module Guard |
|---|---|---|---|---|---|---|
| `ROUTE_DASHBOARD` (`dashboard`) | `DashboardScreen.kt`, `HomeDailyWorkComponents.kt`, `Phase13TodayHomeComponents.kt`, `Phase7TeacherHomeSection.kt`, `Phase8HomeSummaryCards.kt` | `selectSchool`, `selectClass`, `selectSection`, `focusStudent`, `dismissConflictBanner`, `retrySync`, `togglePhase10HindiLabels`, `skipFirstTimeGuide` | All active org/module repos (via `SchoolUiState`) | Summary across `schools`, `students`, `marks`, `feeReceipts`, `studentAttendance`, `teacherAttendance`, `classDiaryEntries`, `visitorEntries`, `gatePasses`, `admissionEnquiries`, `transportVehicleDocuments`, `backupExportLogs`, `joinRequests` | `users/{uid}` (prefs local), `organisations/{id}` (auto-seed) | Always visible (cards filtered by per-module permissions) |
| `ROUTE_SECTION_STUDENTS` (`section_students`) | `SectionHomePages.kt` | Navigation only (reads counts from `uiState`) | None (reads `uiState`) | `students`, `admissionEnquiries`, `visitorEntries` | None | Visible if >=1 Students card accessible |
| `ROUTE_SECTION_ACADEMICS` (`section_academics`) | `SectionHomePages.kt` | Navigation only (reads counts from `uiState`) | None (reads `uiState`) | `marks`, `teachers`, `timetableCells`, `examInvigilatorDuties` | None | Visible if >=1 Academics card accessible |
| `ROUTE_SECTION_FINANCE` (`section_finance`) | `SectionHomePages.kt` | Navigation only (reads counts from `uiState`) | None (reads `uiState`) | `transportRoutes`, `feeReceipts`, `cashBookEntries` | None | Visible if >=1 Finance & Ops card accessible |
| `ROUTE_SECTION_MANAGE` (`section_manage`) | `SectionHomePages.kt` | Navigation only (reads counts from `uiState`) | None (reads `uiState`) | `orgMembers`, `joinRequests`, `schools`, `backupExportLogs` | None | Always visible |
| `ROUTE_STUDENT_REGISTER` (`student_register`) | `Phase9StudentRegisterScreen.kt` | `saveStudent`, `archiveStudent`, `restoreStudent`, `changeStudentClassAndSection`, `changeStudentRegisterStatus`, `linkStudentsAsSiblings`, `previewStudentDeletion`, `confirmHardDeleteStudent`, `generateStudentAdmissionFormPdf`, `generateStudentIdCardsPdf`, `deleteAuthorizedPickupPerson`, `previewStudentRemarkSummaryPdf` | `OrgAcademicRepository`, `Phase19Repository` | `schools/{s}/students`, `transportRoutes`, `studentRemarks`, `studentAuthorizedPickups` | `schools/{s}/students`, `studentAuthorizedPickups`, `auditLog` | `AppModule.STUDENTS` |
| `ROUTE_STUDENT_PROFILE` (`student_profile`) | `UnifiedStudentProfileScreen.kt` | `focusStudent`, `saveStudent`, `saveMark`, `issueFeeReceipt`, `addStudentRemark`, `issueEarlyLeaveGatePass`, `generatePdfReport`, `generateStudentAdmissionFormPdf`, `generateFeeReceiptPdfPreview` | `OrgAcademicRepository`, `Phase8/9/11/18/19Repository` | `students`, `marks`, `coScholastic`, `termInfo`, `studentAttendance`, `feeStructures`, `studentFeeOverrides`, `feeReceipts`, `transportRoutes`, `studentRemarks`, `parentMeetings`, `studentAuthorizedPickups`, `gatePasses` | Delegates to student/marks/fees/remarks/gate write methods | `canViewStudentProfile()` (`STUDENTS` or related module) |
| `ROUTE_ENQUIRY` (`enquiry`) | `Phase10EnquiryScreen.kt` | `saveAdmissionEnquiry`, `convertEnquiryToStudent`, `saveEnquirySettings` | `Phase10Repository`, `OrgAcademicRepository` | `admissionEnquiries`, `enquirySettings` | `admissionEnquiries`, `enquirySettings`, `schools/{s}/students`, `auditLog` | `AppModule.ENQUIRY` |
| `ROUTE_BULK_IMPORT` (`bulk_import`) | `Phase14BulkImportScreen.kt` | `parseStudentImportFileUri`, `commitBulkStudentImportRows`, `generateBulkImportReportPdfFile`, `togglePhase10HindiLabels` | `Phase14Repository`, `OrgAcademicRepository` | `bulkImportLogs`, `schools/{s}/students` | `schools/{s}/students`, `bulkImportLogs`, `auditLog` | `AppModule.STUDENTS` (`canUseBulkStudentImport`) |
| `ROUTE_CERTIFICATES` (`certificates`) | `Phase10CertificatesScreen.kt` | `issueSchoolCertificate`, `cancelSchoolCertificate`, `generateCertificatePdfPreview` | `Phase10Repository`, `SignatureRepository` | `schoolCertificates`, `schools/{s}/students`, `schoolSignatures`, `schoolSignaturePrintConfigs` | `schoolCertificates`, `auditLog` | `AppModule.CERTIFICATES` |
| `ROUTE_STUDENT_REMARKS` (`phase19_student_remarks`) | `Phase19RemarksAndPtmScreen.kt` | `addStudentRemark`, `cancelStudentRemark`, `toggleRemarkFollowUpCompleted`, `saveSchoolRemarkCategoryConfig`, `saveParentMeeting`, `updatePtmStudentOutcome`, `computePtmStudentSuggestionsForScope`, `previewStudentRemarkSummaryPdf`, `previewPtmSummaryPdf` | `Phase19Repository` | `studentRemarks`, `studentRemarkCategories`, `parentMeetings` | `studentRemarks`, `studentRemarkCategories`, `parentMeetings`, `auditLog` | `AppModule.STUDENT_REMARKS` |
| `ROUTE_GATE_PASS` (`phase19_gate_pass`) | `Phase19GateAndVisitorScreen.kt` | `issueEarlyLeaveGatePass`, `saveAuthorizedPickupPerson`, `deleteAuthorizedPickupPerson`, `addVisitorEntry`, `signOutVisitorEntry`, `previewGatePassA5Pdf`, `exportGateRegisterCsvToUri`, `shareGateRegisterCsv` | `Phase19Repository`, `Phase8Repository` | `studentAuthorizedPickups`, `gatePasses`, `visitorEntries`, `studentAttendance` | `studentAuthorizedPickups`, `gatePasses`, `visitorEntries`, `studentAttendance`, `auditLog` | `AppModule.GATE` |
| `ROUTE_BIRTHDAYS` (`phase18_birthdays`) | `Phase18DiaryAndBirthdayScreens.kt` | `markBirthdayPersonWished`, `saveSchoolBirthdayConfig`, `previewBirthdayCardPdf` | `Phase18Repository` | `schoolBirthdayConfigs`, `birthdayWishes`, `students`, `teachers` | `schoolBirthdayConfigs`, `birthdayWishes` | `AppModule.STUDENTS` / `canViewBirthdays` |
| `ROUTE_SESSION_PROMOTION` (`session_promotion`) | `Phase14SessionPromotionScreen.kt` | `saveClassOrderForActiveSchool`, `buildPromotionDraftsForActiveSchool`, `applyNewSessionAndPromotion`, `undoSessionStartAsOwner`, `rollbackIncompleteTransition`, `generatePromotionRegisterPdfFile`, `selectSession` | `Phase14Repository`, `OrgAcademicRepository` | `schoolClassOrders`, `sessionTransitions`, `promotionRecords`, `schools`, `students`, `feeStructures`, `studentFeeOverrides`, `feeReceipts`, `schoolCalendars` | `schoolClassOrders`, `sessionTransitions`, `promotionRecords`, `schools`, `students`, `feeStructures`, `schoolCalendars`, `organisations/{id}` | `AppModule.SESSION_PROMOTION` |
| `ROUTE_MARKS` (`marks`) | `MarksEntryScreen.kt`, `MarksCsvImportDialog.kt` | `selectClass`, `selectSection`, `selectStudent`, `saveMark`, `undoLastMarkEdit`, `exportMarksCsvTemplateToUri`, `prepareMarksCsvImportFromUri`, `confirmMarksCsvImport`, `cancelPendingMarksCsvImport`, `dismissConflictBanner` | `OrgAcademicRepository` | `schools/{s}/students`, `schools/{s}/marks`, `schools/{s}/markEditLogs`, `teacherScopes` | `schools/{s}/marks`, `schools/{s}/markEditLogs` | `AppModule.MARKS` |
| `ROUTE_PENDING_MARKS` (`pending_marks`) | `Phase7PendingMarksScreen.kt` | `focusSchoolClassSection`, `selectSchool`, `selectClass`, `selectSection` | `OrgAcademicRepository`, `Phase7Repository` | Multi-school `schools/{s}/students` + `schools/{s}/marks`, `teacherScopes` | None (read-only tracker) | `AppModule.MARKS` |
| `ROUTE_COSCHOLASTIC` (`coscholastic`) | `CoScholasticScreen.kt` | `selectClass`, `selectSection`, `selectStudent`, `saveCoScholasticGrade`, `saveTermInfo`, `recalculateStudentTermAttendance` | `OrgAcademicRepository`, `Phase8Repository` | `schools/{s}/coScholastic`, `schools/{s}/termInfo`, `studentAttendance` | `schools/{s}/coScholastic`, `schools/{s}/termInfo` | `AppModule.CO_SCHOLASTIC` |
| `ROUTE_EXAMS` (`exams`) | `Phase11ExamsScreen.kt` | `createOrUpdateExamSchedule`, `deleteExamScheduleRecord`, `addOrUpdateExamPaperEntry`, `saveExamRoomRecord`, `deleteExamRoomRecord`, `autoAllocateExamSeating`, `autoAssignExamInvigilators`, `changeInvigilatorTeacherManually`, `generateExamTimetablePdf`, `generateClassAdmitCardsPdf`, `generateExamDutyListPdf` | `Phase11Repository`, `SignatureRepository` | `examSchedules`, `examRooms`, `examSeatings`, `examInvigilatorDuties`, `teachers`, `teacherLeaves`, `feeStructures`, `feeReceipts`, `studentFeeOverrides`, `schoolSignatures` | `examSchedules`, `examRooms`, `examSeatings`, `examInvigilatorDuties`, `auditLog` | `AppModule.EXAMS` |
| `ROUTE_MY_EXAM_DUTIES` (`my_exam_duties`) | `Phase11ExamsScreen.kt` (`MyExamDutiesScreen`) | Read-only from `uiState.ownExamDuties` | `Phase11Repository` | `examInvigilatorDuties` (own), `examSchedules`, `examRooms` | None | Teacher / linked teacher |
| `ROUTE_REPORTS` (`reports`) | `ReportsScreen.kt` | `selectStudent`, `generatePdfReport`, `generateBatchClassZip`, `saveGeneratedPdfToUri`, `saveGeneratedZipToUri`, `setReportPrintSignaturesOverride`, `preloadPdfCloseInterstitialIfEligible`, `onFinishedPdfPreviewClosed` | `OrgAcademicRepository`, `SignatureRepository` | `students`, `marks`, `coScholastic`, `termInfo`, `schools`, `schoolSignatures`, `schoolSignaturePrintConfigs` | None (local PDF/ZIP export) | `AppModule.REPORTS` |
| `ROUTE_RESULT_ANALYSIS` (`result_analysis`) | `Phase17ResultAnalysisScreen.kt` | `buildScopedResultAnalysisData`, `generateResultAnalysisPdfAndPreview`, `exportResultAnalysisCsvToUri`, `shareResultAnalysisCsv`, `selectSchool` | `OrgAcademicRepository` | `students`, `marks`, `schools`, `schoolClassOrders` | None (read-only analytics + PDF/CSV) | `AppModule.RESULT_ANALYSIS` |
| `ROUTE_STUDENT_ATTENDANCE` (`student_attendance`) | `Phase8StudentAttendanceScreen.kt`, `Phase8AttendanceDailyTab.kt`, `Phase8AttendanceCalendarAndReports.kt` | `saveDailyStudentAttendance`, `saveSchoolCalendar`, `addWorkingDayException`, `updateSchoolAttendanceSettings`, `recalculateSectionTermAttendance`, `dismissAttendanceConflictNotices`, `generateDailyAttendancePdf`, `generateMonthlyRegisterPdf`, `generateStudentAttendanceSummaryPdf`, `generateLowAttendancePdf`, `exportLowAttendanceCsvToUri` | `Phase8Repository`, `OrgAcademicRepository` | `schoolCalendars`, `studentAttendance`, `studentAttendanceEditLogs`, `students` | `schoolCalendars`, `studentAttendance`, `studentAttendanceEditLogs`, `schools/{s}/termInfo`, `schools/{s}` | `AppModule.ATTENDANCE` (or Class Teacher) |
| `ROUTE_TIMETABLE` (`timetable`) | `TimetableScreen.kt`, `TimetableViewsAndPrint.kt`, `Phase6AutoGenerateDialogs.kt`, `Phase6LeaveAndSubsScreen.kt` | `saveTimetableCell`, `toggleTimetableCellLock`, `clearTimetableCell`, `copyTimetableCellToDays`, `startAutoGenerate`, `cancelAutoGenerate`, `applyAutoGenerateResult`, `undoAutoGenerate`, `saveTeacherLeave`, `approveOrRejectLeave`, `cancelTeacherLeave`, `assignSubstitution`, `clearSubstitution`, `generateClassTimetablePdf`, `generateTeacherTimetablePdf`, `generateMasterTimetablePdf`, `generateBatchAllClassesTimetable`, `generateBatchAllTeachersTimetable`, `generateSubstitutionSlipPdf` | `TimetableRepository`, `Phase4Repository`, `Phase6Repository` | `timetableCells`, `timetableLayouts`, `periodStructures`, `teachers`, `classAssignments`, `subjectRules`, `teacherLeaves`, `substitutions`, `timetableUndoSnapshots` | `timetableCells`, `teacherLeaves`, `substitutions`, `timetableUndoSnapshots`, `auditLog` | `AppModule.TIMETABLE` |
| `ROUTE_CLASS_DIARY` (`phase18_class_diary`) | `Phase18DiaryAndBirthdayScreens.kt` | `saveClassDiaryEntry`, `deleteClassDiaryEntry`, `buildWeeklyDiaryBundle`, `previewWeeklyClassDiaryPdf`, `selectClass`, `selectSchool` | `Phase18Repository` | `classDiaryEntries`, `classDiaryHistory`, `classAssignments`, `timetableCells` | `classDiaryEntries`, `classDiaryHistory` | `AppModule.CLASS_DIARY` (or Teacher) |
| `ROUTE_TEACHER_ATTENDANCE` (`teacher_attendance`) | `Phase7WorkloadAndAttendanceScreens.kt` | `saveTeacherAttendance`, `markTeacherAbsentAndCreateLeave`, `generateMonthlyTeacherAttendancePdf` | `Phase7Repository`, `Phase6Repository` | `teacherAttendance`, `teachers`, `teacherLeaves` | `teacherAttendance`, `teacherLeaves`, `auditLog` | `AppModule.TIMETABLE` |
| `ROUTE_TEACHERS` (`teachers_and_assignments`) | `TeachersAndAssignmentsScreen.kt`, `PeriodStructureTab.kt`, `AssignmentsAndRulesTabs.kt` | `saveTeacher`, `setTeacherActive`, `syncTeacherMemberToDirectory`, `previewTeacherDeletion`, `confirmHardDeleteTeacher`, `savePeriodStructure`, `saveClassAssignment`, `saveSubjectRule` | `Phase4Repository`, `Phase7Repository`, `OrgAcademicRepository` | `teachers`, `periodStructures`, `classAssignments`, `subjectRules`, `orgMembers` | `teachers`, `periodStructures`, `timetableLayouts`, `classAssignments`, `subjectRules`, `teacherScopes`, `auditLog` | `AppModule.TEACHERS` |
| `ROUTE_WORKLOAD_REPORT` (`workload_report`) | `Phase7WorkloadAndAttendanceScreens.kt` | `generateWorkloadReportPdf`, `exportWorkloadCsvToUri` | `TimetableRepository`, `Phase4Repository`, `Phase6Repository` | `teachers`, `timetableCells`, `substitutions`, `subjectRules` | None (read-only report) | `AppModule.TIMETABLE` or `AppModule.TEACHERS` |
| `ROUTE_TEACHER_PROFILE` (`teacher_profile`) | `AuthAndOnboardingScreens.kt` (`TeacherProfileOnboardingScreen`) | `completeTeacherProfile` | `OrgCloudRepository`, `Phase4Repository` | `members/{uid}`, `teachers` | `members/{uid}`, `teachers/{member_uid}` | Own Teacher profile |
| `ROUTE_FEE_MANAGEMENT` (`fee_management`) | `Phase9FeeManagementScreen.kt`, `Phase9FeeCollectAndAccountTab.kt`, `Phase9FeeStructureTab.kt`, `Phase9FeeReportsAndQueueTab.kt` | `saveFeeStructure`, `saveStudentFeeOverride`, `deleteStudentFeeOverride`, `issueFeeReceipt`, `cancelFeeReceipt`, `markFeeQueueMessageSent`, `saveFeeMessageTemplates`, `saveSchoolNotice`, `deleteSchoolNotice`, `generateFeeReceiptPdfPreview`, `generateDuesListPdfPreview`, `generateDayCollectionRegisterPdfPreview`, `generateConcessionReportPdfPreview`, `generateOptionalSalesReportPdfPreview`, `generateStudentDuesSlipPdfPreview`, `exportDuesListCsvToUri` | `Phase9Repository`, `SignatureRepository` | `feeStructures`, `studentFeeOverrides`, `feeReceipts`, `feeMessageSentLogs`, `schoolNotices`, `feeAuditLogs`, `students`, `transportRoutes`, `schoolSignatures` | `feeStructures`, `studentFeeOverrides`, `feeReceipts`, `feeMessageSentLogs`, `schoolNotices`, `feeAuditLogs`, `organisations/{id}` | `AppModule.FEES` |
| `ROUTE_FEE_REGISTER` (`fee_register`) | `FeeRegisterScreen.kt` | `generateFeeReceiptPdfPreview`, `cancelFeeReceipt`, `exportDuesListCsvToUri` | `Phase9Repository` | `feeReceipts`, `students`, `feeStructures`, `studentFeeOverrides` | `feeReceipts` (cancel only), `feeAuditLogs` | `AppModule.FEES` |
| `ROUTE_CASH_BOOK` (`cash_book`) | `Phase10CashBookScreen.kt` | `addCashBookEntry`, `editCashBookEntry`, `cancelCashBookEntry`, `saveCashBookDayClosing`, `saveCashBookSettings`, `generateCashBookDayBookPdf`, `generateCashBookMonthSummaryPdf`, `generateCashBookCategoryExpensePdf` | `Phase10Repository` | `cashBookSettings`, `cashBookEntries`, `cashBookDayClosings`, `cashBookAuditLogs`, `feeReceipts` | `cashBookSettings`, `cashBookEntries`, `cashBookDayClosings`, `cashBookAuditLogs` | `AppModule.CASH_BOOK` |
| `ROUTE_SALARY` (`salary`) | `Phase12SalaryScreen.kt` | `saveSalaryRuleConfigForActiveSchool`, `saveStaffSalaryProfileForActiveSchool`, `deleteStaffSalaryProfileForActiveSchool`, `syncTeachersToSalaryProfiles`, `pullAttendanceAndComputeMonthlySalarySheet`, `markStaffSalaryPaid`, `issueStaffSalaryAdvance`, `recordStaffAdvanceManualRepayment`, `setFinishedSalaryMonthLock`, `generateSalarySlipPdfAndPreview`, `generateSalaryMonthSummaryPdfAndPreview`, `exportSalaryMonthCsvFile` | `Phase12Repository` | `salaryRuleConfigs`, `staffSalaryProfiles`, `salaryMonthlyRecords`, `staffSalaryAdvances`, `salaryMonthLocks`, `salaryAuditLogs`, `teachers`, `teacherAttendance`, `teacherLeaves` | `salaryRuleConfigs`, `staffSalaryProfiles`, `salaryMonthlyRecords`, `staffSalaryAdvances`, `salaryMonthLocks`, `salaryAuditLogs` | `AppModule.SALARY` (Owner / explicit grant / own teacher slips) |
| `ROUTE_TRANSPORT` (`transport`) | `Phase11TransportScreen.kt`, `Phase11TransportRoutesTab.kt`, `Phase11TransportStudentsTab.kt`, `Phase11TransportDuesTab.kt`, `Phase11TransportVehiclesTab.kt`, `Phase11TransportRouteEditorDialog.kt`, `Phase11TransportVehiclesDialogs.kt` | `saveTransportRouteRecord`, `deleteTransportRouteRecord`, `toggleTransportRouteActive`, `applyRouteFeeUpdateToStudents`, `moveAllStudentsFromRoute`, `bulkAssignOrMoveTransportStudents`, `bulkChangeStudentTripType`, `bulkRemoveStudentsFromTransport`, `bulkSetStudentTransportMonths`, `overrideStudentTransportFee`, `resetStudentTransportFeeToRoute`, `removeStudentFromTransportRoute`, `saveTransportVehicleDocument`, `deleteTransportVehicleDocument`, `saveTransportExpenseCategories`, `addTransportExpenseToCashBook`, `editTransportExpenseInCashBook`, `cancelTransportExpenseInCashBook`, `applyLegacyTransportMigration`, `generateTransportRouteListPdf`, `generateTransportDriverListPdf`, `generateTransportMonthlySummaryPdf` | `Phase11Repository`, `OrgAcademicRepository` | `transportRoutes`, `transportVehicleDocuments`, `transportSettings`, `cashBookEntries`, `cashBookAuditLogs`, `feeStructures`, `feeReceipts`, `studentFeeOverrides`, `students` | `transportRoutes`, `transportVehicleDocuments`, `transportSettings`, `cashBookEntries`, `cashBookAuditLogs`, `schools/{s}/students`, `auditLog` | `AppModule.TRANSPORT` |
| `ROUTE_STOCK` (`stock`) | `Phase11StockScreen.kt` | `saveStockTransactionRecord`, `deleteStockTransactionRecord`, `generateStockSummaryPdf` | `Phase11Repository` | `stockTransactions` | `stockTransactions`, `auditLog` | `AppModule.STOCK` |
| `ROUTE_MEMBERS` (`members`) | `MembersScreen.kt`, `MembersRoleAndApprovalDialogs.kt` | `approveJoinRequest`, `rejectJoinRequest`, `updateMemberAccess`, `removeMember`, `saveSavedRole`, `deleteSavedRole`, `createInviteCode`, `deleteInviteCode`, `transferOwnership`, `dismissMembersActionErrorDialog` | `OrgCloudRepository` | `members`, `joinRequests`, `savedRoles`, `inviteCodes`, `auditLog`, `deletedUsers` | `members`, `joinRequests`, `savedRoles`, `inviteCodes`, `organisations/{id}`, `orgCodes/{code}`, `users/{uid}`, `auditLog` | `AppModule.MEMBERS` (Owner manages) |
| `ROUTE_SCHOOLS` (`schools`) | `SchoolsScreen.kt`, `SafeRenameAndDeleteDialogs.kt` | `createSchool`, `updateSchool`, `setSchoolActive`, `deleteSchool`, `addClassGroup`, `renameClassGroup`, `deleteClassGroup`, `addSchoolClass`, `updateSchoolClass`, `moveSchoolClass`, `previewClassDeletion`, `confirmDeleteSchoolClass`, `renameClassWithAlias`, `renameSectionWithAlias`, `buildCurrentSessionPropagationPlan`, `clearPropagationState` | `OrgAcademicRepository` | `schools`, `students`, `marks`, `classAssignments`, `timetableCells` | `schools`, `students`, `marks`, `classAssignments`, `timetableCells`, `studentAttendance`, `feeStructures`, `examSchedules`, `auditLog` | `AppModule.SETTINGS` (edit — Owner-only) |
| `ROUTE_SETTINGS` (`settings`) | `SettingsScreen.kt` | Hub routing to the 8 settings groups + `resetDeleteOrgBackupFlag`, `resetMigrationProgress` | `OrgCloudRepository` | `organisations`, `members`, `schools`, `backupExportLogs` | Delegates to group screens | Always visible (sub-groups gated) |
| `ROUTE_SETTINGS_SCHOOL_PROFILE` | `SettingsGroupScreens.kt`, `PhaseS1SignaturesScreen.kt` | `updateSchool`, `uploadSignatureVersion`, `setActiveSignatureVersion`, `deleteSignatureVersion`, `saveSignaturePrintConfig`, `saveSchoolBirthdayConfig` | `OrgAcademicRepository`, `SignatureRepository`, `Phase18Repository` | `schools`, `schoolSignatures`, `schoolSignaturePrintConfigs`, `schoolBirthdayConfigs` | `schools`, `schoolSignatures`, `schoolSignaturePrintConfigs`, `schoolBirthdayConfigs`, `auditLog` | Owner (`AppModule.SETTINGS`) |
| `ROUTE_SETTINGS_ACADEMIC_YEAR` | `SettingsGroupScreens.kt` | `updateSettings`, `addSession`, `selectSession`, `saveSchoolCalendar`, `saveClassOrderForActiveSchool` | `OrgCloudRepository`, `Phase8Repository`, `Phase14Repository` | `organisations`, `schoolCalendars`, `schoolClassOrders` | `organisations`, `schoolCalendars`, `schoolClassOrders` | Owner (`AppModule.SETTINGS`) |
| `ROUTE_SETTINGS_CLASSES_SUBJECTS` | `SettingsGroupScreens.kt` | `addClassGroup`, `renameClassGroup`, `deleteClassGroup`, `addSchoolClass`, `addSubject`, `renameSubject`, `moveSubject`, `deleteSubject`, `resetGroupSubjects`, `renameSubjectWithAlias` | `OrgAcademicRepository` | `schools` | `schools`, `marks`, `classAssignments`, `subjectRules`, `timetableCells` | Owner (`AppModule.SETTINGS`) |
| `ROUTE_SETTINGS_MEMBERS` | `SettingsGroupScreens.kt` | Navigates to `ROUTE_MEMBERS`; `updateSchoolReportCardLinks`, `updateSchoolAttendanceSettings`, `saveSalaryRuleConfigForActiveSchool` | `OrgCloudRepository`, `OrgAcademicRepository`, `Phase12Repository` | `members`, `joinRequests`, `schools`, `salaryRuleConfigs` | `schools`, `salaryRuleConfigs` | Owner (`AppModule.MEMBERS`) |
| `ROUTE_SETTINGS_FEES_MONEY` | `SettingsGroupScreens.kt` | `saveFeeStructure`, `saveFeeMessageTemplates`, `saveCashBookSettings`, `saveTransportExpenseCategories`, `saveSalaryRuleConfigForActiveSchool` | `Phase9/10/11/12Repository` | `feeStructures`, `cashBookSettings`, `transportSettings`, `salaryRuleConfigs` | `feeStructures`, `organisations`, `cashBookSettings`, `transportSettings`, `salaryRuleConfigs` | `AppModule.FEES` / `CASH_BOOK` / `TRANSPORT` / `SALARY` |
| `ROUTE_SETTINGS_EXAMS_REPORTS` | `SettingsGroupScreens.kt` | `updateSettings`, `updateSchoolReportCardLinks`, `updateSchoolAttendanceSettings`, `saveSchoolRemarkCategoryConfig`, `exportMarksCsvTemplateToUri`, `prepareMarksCsvImportFromUri` | `OrgCloudRepository`, `OrgAcademicRepository`, `Phase19Repository` | `organisations`, `schools`, `studentRemarkCategories` | `organisations`, `schools`, `studentRemarkCategories` | Owner (`AppModule.SETTINGS`) |
| `ROUTE_SETTINGS_APPEARANCE` | `SettingsGroupScreens.kt`, `AppearanceSettingsCard.kt` | `setPhase10HindiLabels`, theme/blur local prefs (`HomeLocalPrefsStore` / `OfflinePrefsStore`) | None (local `SharedPreferences`) | None | None | Always visible |
| `ROUTE_SETTINGS_DATA_ACCOUNT` | `SettingsGroupScreens.kt`, `CloudMigrationAndOrgDialogs.kt` | `exportBackupToUri`, `createShareableBackupFile`, `prepareBackupImportFromUri`, `confirmBackupImport`, `confirmLegacyBackupImport`, `uploadLocalRoomDataToCloud`, `leaveOrganisation`, `deleteOrganisation`, `clearSampleData`, `restoreSampleData`, `setDebugSubscriptionSimulation`, `setDebugBypassInstallGrace` | `OrgCloudRepository`, `OrgAcademicRepository` | `organisations`, `schools`, `students`, `marks`, `coScholastic`, `termInfo`, `backupExportLogs` | `organisations`, `orgCodes`, `members`, `users`, all 63 org + 5 school subcollections (on delete/import) | Always visible (Backup/Delete Org Owner-only) |
| `ROUTE_SCHOOL_SUBSCRIPTION` (`phase16_school_subscription`) | `Phase16SchoolSubscriptionScreen.kt` | `refreshSubscriptionOffers`, `startOwnerSubscriptionPurchase`, `restoreOwnerPurchases`, `watchRewardedAdForAdFreeTime`, `dismissLapsedSubscriptionNotice` | `OrgCloudRepository`, `Phase16PlayBillingManager` | `organisations/{id}` (subscription field), `appConfig/ads`, `members/{uid}` (adFree) | `members/{uid}` (rewarded ad-free window), Cloud Function verifies Play token -> `organisations/{id}` | Always visible (purchase Owner-only) |
| `ROUTE_BACKUP_EXPORT` (`backup_export`) | `Phase14BackupExportScreen.kt` | `buildBackupExportZip`, `togglePhase10HindiLabels` | `Phase14Repository`, all snapshot collections | `backupExportLogs` + all in-memory org snapshots | `backupExportLogs` | Owner (`canUseBackupExport`) |

---

## Part B — Complete Firestore Collection & Read-Cost Audit (74 Collections)

Estimates assume a typical **medium 500-student, 2-branch, 25-teacher school** on a **cold app open as Owner** (1st sync before persistent local cache warms, or when server deltas occur). Multiply `Docs` by `Active Listeners` when multiple repos subscribe to the same collection concurrently!

| # | Collection Path (under `organisations/{orgId}/` unless root) | Read / Write Repositories | Feeding Listener Method(s) | Mode | Concurrent Listeners (Owner) | Est. Docs (500-student school) | Est. Reads / Cold App Open | Read-Reduction Priority |
|---|---|---|---|---|---:|---:|---:|---|
| 1 | `users/{uid}` *(root)* | `OrgCloudRepository` (R/W) | `observeUserAccount` + `.get()` | Realtime + 1-shot | 1 | 1 | 1–2 | Low |
| 2 | `orgCodes/{code}` *(root)* | `OrgCloudRepository` (R/W) | `.get()` on join/create/transfer | One-shot | 0 | 1 | 0 (1 on join) | Low |
| 3 | `appConfig/ads` *(root)* | `OrgCloudRepository` (R) | `observeRemoteAdsConfig` | Realtime | 1 | 1 | 1 | Low (cache 24h) |
| 4 | `organisations/{orgId}` *(root)* | `OrgCloudRepository` (R/W) | `observeOrganisation` | Realtime | 1 | 1 | 1 | Low |
| 5 | `members/{uid}` & `members` | `OrgCloudRepository` (R/W) | `observeOwnMemberWithMeta` + `observeOrgMembers` | Realtime (**2×**) | 2 | 25 | 26 | Low |
| 6 | `joinRequests` | `OrgCloudRepository` (R/W) | `observeJoinRequests` | Realtime | 1 | 5 | 5 | Medium (filter `status==pending`) |
| 7 | `savedRoles` | `OrgCloudRepository` (R/W) | `observeSavedRoles` | Realtime | 1 | 5 | 5 | Low |
| 8 | `inviteCodes` | `OrgCloudRepository` (R/W) | `observeInviteCodes` | Realtime | 1 | 5 | 5 | Medium (lazy on Members) |
| 9 | `auditLog` | `OrgCloudRepository` (R/W), `SignatureRepository` (W) | `observeAuditLogs` (limit 200) | Realtime | 1 | 200 | 200 | **HIGH** (lazy on Audit tab!) |
| 10 | `deletedUsers` | `OrgCloudRepository` (R/W) | `observeDeletedUserUids` | Realtime | 1 | 5 | 5 | Low |
| 11 | `schools` | `OrgAcademicRepository` (R/W), `OrgCloudRepository` (R), `Phase14Repository` (W) | `observeAllowedSchools` | Realtime | 1 | 2 | 2 | Low |
| 12 | `schools/{s}/students` | `OrgAcademicRepository` (R/W), `Phase14Repository` (W) | `observeSchoolAcademicData` + `observeMultiSchoolPendingBundles` | Realtime (**2× for active school + 1× per extra school!**) | 3 (for 2 schools) | 500 | **1,000** | **CRITICAL** (dedupe + session filter) |
| 13 | `schools/{s}/marks` | `OrgAcademicRepository` (R/W) | `observeSchoolAcademicData` + `observeMultiSchoolPendingBundles` | Realtime (**2× for active school + 1× per extra school!**) | 3 (for 2 schools) | 2,500 | **5,000+** | **CRITICAL** (biggest single read driver!) |
| 14 | `schools/{s}/coScholastic` | `OrgAcademicRepository` (R/W) | `observeSchoolAcademicData` | Realtime | 1 | 500 | 500 | **HIGH** (lazy on Co-Scholastic/Reports) |
| 15 | `schools/{s}/termInfo` | `OrgAcademicRepository` (R/W) | `observeSchoolAcademicData` | Realtime | 1 | 1,000 | 1,000 | **HIGH** (lazy on Co-Scholastic/Reports) |
| 16 | `schools/{s}/markEditLogs` | `OrgAcademicRepository` (R/W) | `observeSchoolAcademicData` | Realtime | 1 | 100 | 100 | **HIGH** (lazy on Marks history) |
| 17 | `teachers` | `Phase4Repository` (R/W), `Phase6/7/11/12Repository` (R), `OrgCloudRepository` (W) | `observePhase4Data`, `observePhase6Data`, `observePhase7Data`, `observePhase11Data`, `observePhase12Data` | Realtime (**5× DUPLICATE!**) | **5** | 25 | **125** | **CRITICAL** (share 1 listener!) |
| 18 | `periodStructures` | `Phase4Repository` (R/W) | `observePhase4Data` | Realtime | 1 | 2 | 2 | Low |
| 19 | `classAssignments` | `Phase4Repository` (R/W), `OrgAcademicRepository` (W) | `observePhase4Data` | Realtime | 1 | 30 | 30 | Low |
| 20 | `subjectRules` | `Phase4Repository` (R/W), `OrgAcademicRepository` (W) | `observePhase4Data` | Realtime | 1 | 40 | 40 | Low |
| 21 | `timetableCells` | `TimetableRepository` (R/W), `Phase6Repository` (W), `OrgAcademicRepository` (W) | `observeTimetable` | Realtime | 1 | 450 | 450 | **HIGH** (lazy on Timetable/Home) |
| 22 | `timetableLayouts` | `TimetableRepository` (R), `Phase4Repository` (W) | `observeTimetable` | Realtime | 1 | 2 | 2 | Low |
| 23 | `teacherLeaves` | `Phase6Repository` (R/W), `Phase11/12Repository` (R) | `observePhase6Data`, `observePhase11Data`, `observePhase12Data` | Realtime (**3× DUPLICATE!**) | **3** | 40 | **120** | **HIGH** (share 1 listener!) |
| 24 | `substitutions` | `Phase6Repository` (R/W), `OrgAcademicRepository` (W) | `observePhase6Data` | Realtime | 1 | 60 | 60 | Medium (date-bounded) |
| 25 | `timetableUndoSnapshots` | `Phase6Repository` (R/W) | `observePhase6Data` | Realtime | 1 | 5 | 5 | Medium (lazy on Timetable) |
| 26 | `teacherScopes` | `Phase7Repository` (R/W), `OrgCloudRepository` (W), `OrgAcademicRepository` (W) | `observePhase7Data` | Realtime | 1 | 25 | 25 | Low |
| 27 | `teacherAttendance` | `Phase7Repository` (R/W), `Phase12Repository` (R) | `observePhase7Data`, `observePhase12Data` | Realtime (**2× DUPLICATE!**) | **2** | 120 | **240** | **HIGH** (share 1 + month window) |
| 28 | `schoolCalendars` | `Phase8Repository` (R/W), `Phase14Repository` (R/W) | `observePhase8Data`, `observePhase14Data` | Realtime (**2× DUPLICATE!**) | **2** | 2 | 4 | Medium (share 1) |
| 29 | `studentAttendance` | `Phase8Repository` (R/W), `OrgAcademicRepository` (W) | `observePhase8Data` | Realtime | 1 | 400 | 400 | **HIGH** (date-bounded / lazy) |
| 30 | `studentAttendanceEditLogs` | `Phase8Repository` (R/W) | `observePhase8Data` | Realtime | 1 | 50 | 50 | **HIGH** (lazy on Attendance) |
| 31 | `feeStructures` | `Phase9Repository` (R/W), `Phase11/14Repository` (R), `OrgAcademicRepository` (W) | `observePhase9Data`, `observePhase11Data`, `observePhase14Data` | Realtime (**3× DUPLICATE!**) | **3** | 4 | 12 | Medium (share 1) |
| 32 | `studentFeeOverrides` | `Phase9Repository` (R/W), `Phase11/14Repository` (R) | `observePhase9Data`, `observePhase11Data`, `observePhase14Data` | Realtime (**3× DUPLICATE!**) | **3** | 80 | **240** | **HIGH** (share 1!) |
| 33 | `feeReceipts` | `Phase9Repository` (R/W), `Phase10/11/14Repository` (R) | `observePhase9Data`, `observePhase10Data`, `observePhase11Data`, `observePhase14Data` | Realtime (**4× DUPLICATE!**) | **4** | 600 | **2,400** | **CRITICAL** (share 1 + session filter!) |
| 34 | `feeMessageSentLogs` | `Phase9Repository` (R/W) | `observePhase9Data` | Realtime | 1 | 150 | 150 | **HIGH** (lazy on Fees Queue) |
| 35 | `schoolNotices` | `Phase9Repository` (R/W) | `observePhase9Data` | Realtime | 1 | 20 | 20 | Medium (lazy on Fees) |
| 36 | `feeAuditLogs` | `Phase9Repository` (R/W) | `observePhase9Data` | Realtime | 1 | 100 | 100 | **HIGH** (lazy on Fees Audit) |
| 37 | `schoolCertificates` | `Phase10Repository` (R/W) | `observePhase10Data` | Realtime | 1 | 40 | 40 | Medium (lazy on Certificates) |
| 38 | `cashBookSettings` | `Phase10Repository` (R/W) | `observePhase10Data` | Realtime | 1 | 2 | 2 | Low |
| 39 | `cashBookEntries` | `Phase10Repository` (R/W), `Phase11Repository` (R/W) | `observePhase10Data`, `observePhase11Data` | Realtime (**2× DUPLICATE!**) | **2** | 250 | **500** | **HIGH** (share 1 + month window) |
| 40 | `cashBookDayClosings` | `Phase10Repository` (R/W) | `observePhase10Data` | Realtime | 1 | 90 | 90 | Medium (lazy on Cash Book) |
| 41 | `cashBookAuditLogs` | `Phase10Repository` (R/W), `Phase11Repository` (R/W) | `observePhase10Data`, `observePhase11Data` | Realtime (**2× DUPLICATE!**) | **2** | 60 | **120** | **HIGH** (share 1 + lazy) |
| 42 | `admissionEnquiries` | `Phase10Repository` (R/W) | `observePhase10Data` | Realtime | 1 | 60 | 60 | Medium |
| 43 | `enquirySettings` | `Phase10Repository` (R/W) | `observePhase10Data` | Realtime | 1 | 2 | 2 | Low |
| 44 | `examSchedules` | `Phase11Repository` (R/W), `OrgAcademicRepository` (W) | `observePhase11Data` | Realtime | 1 | 10 | 10 | Medium (lazy on Exams) |
| 45 | `examRooms` | `Phase11Repository` (R/W) | `observePhase11Data` | Realtime | 1 | 15 | 15 | Medium (lazy on Exams) |
| 46 | `examSeatings` | `Phase11Repository` (R/W) | `observePhase11Data` | Realtime | 1 | 120 | 120 | **HIGH** (lazy on Exams) |
| 47 | `examInvigilatorDuties` | `Phase11Repository` (R/W) | `observePhase11Data` | Realtime | 1 | 60 | 60 | Medium |
| 48 | `stockTransactions` | `Phase11Repository` (R/W) | `observePhase11Data` | Realtime | 1 | 100 | 100 | **HIGH** (lazy on Stock) |
| 49 | `transportRoutes` | `Phase11Repository` (R/W) | `observePhase11Data` | Realtime | 1 | 8 | 8 | Low |
| 50 | `transportVehicleDocuments` | `Phase11Repository` (R/W) | `observePhase11Data` | Realtime | 1 | 24 | 24 | Low |
| 51 | `transportSettings` | `Phase11Repository` (R/W) | `observePhase11Data` | Realtime | 1 | 2 | 2 | Low |
| 52 | `salaryRuleConfigs` | `Phase12Repository` (R/W) | `observePhase12Data` | Realtime | 1 | 2 | 2 | Low |
| 53 | `staffSalaryProfiles` | `Phase12Repository` (R/W) | `observePhase12Data` | Realtime | 1 | 25 | 25 | Medium (lazy on Salary) |
| 54 | `salaryMonthlyRecords` | `Phase12Repository` (R/W) | `observePhase12Data` (admin vs self branch) | Realtime | 1 | 150 | 150 | **HIGH** (lazy on Salary) |
| 55 | `staffSalaryAdvances` | `Phase12Repository` (R/W) | `observePhase12Data` | Realtime | 1 | 20 | 20 | Medium (lazy on Salary) |
| 56 | `salaryMonthLocks` | `Phase12Repository` (R/W) | `observePhase12Data` | Realtime | 1 | 12 | 12 | Medium (lazy on Salary) |
| 57 | `salaryAuditLogs` | `Phase12Repository` (R/W) | `observePhase12Data` | Realtime | 1 | 50 | 50 | Medium (lazy on Salary) |
| 58 | `schoolClassOrders` | `Phase14Repository` (R/W) | `observePhase14Data` | Realtime | 1 | 2 | 2 | Low |
| 59 | `sessionTransitions` | `Phase14Repository` (R/W) | `observePhase14Data` | Realtime | 1 | 2 | 2 | Low (lazy on Promotion) |
| 60 | `promotionRecords` | `Phase14Repository` (R/W) | `observePhase14Data` | Realtime | 1 | 300 | 300 | **HIGH** (lazy on Promotion!) |
| 61 | `bulkImportLogs` | `Phase14Repository` (R/W) | `observePhase14Data` | Realtime | 1 | 10 | 10 | Medium (lazy on Import) |
| 62 | `backupExportLogs` | `Phase14Repository` (R/W) | `observePhase14Data` | Realtime | 1 | 15 | 15 | Low (limit 1 for reminder) |
| 63 | `classDiaryEntries` | `Phase18Repository` (R/W) | `observePhase18Data` | Realtime | 1 | 200 | 200 | **HIGH** (recent 14-day window) |
| 64 | `classDiaryHistory` | `Phase18Repository` (R/W) | `observePhase18Data` | Realtime | 1 | 40 | 40 | **HIGH** (lazy on Diary history) |
| 65 | `schoolBirthdayConfigs` | `Phase18Repository` (R/W) | `observePhase18Data` | Realtime | 1 | 2 | 2 | Low |
| 66 | `birthdayWishes` | `Phase18Repository` (R/W) | `observePhase18Data` | Realtime | 1 | 50 | 50 | Medium (date window) |
| 67 | `studentRemarks` | `Phase19Repository` (R/W) | `observePhase19Data` | Realtime | 1 | 120 | 120 | **HIGH** (lazy on Remarks/Profile) |
| 68 | `studentRemarkCategories` | `Phase19Repository` (R/W) | `observePhase19Data` | Realtime | 1 | 2 | 2 | Low |
| 69 | `parentMeetings` | `Phase19Repository` (R/W) | `observePhase19Data` | Realtime | 1 | 15 | 15 | Medium (lazy on PTM) |
| 70 | `studentAuthorizedPickups` | `Phase19Repository` (R/W) | `observePhase19Data` (helper) | Realtime | 1 | 150 | 150 | **HIGH** (lazy on Gate/Profile) |
| 71 | `gatePasses` | `Phase19Repository` (R/W) | `observePhase19Data` (helper) | Realtime | 1 | 80 | 80 | Medium (today window on Home) |
| 72 | `visitorEntries` | `Phase19Repository` (R/W) | `observePhase19Data` (helper) | Realtime | 1 | 100 | 100 | Medium (today window on Home) |
| 73 | `schoolSignatures` | `SignatureRepository` (R/W) | `observeSignatureData` | Realtime | 1 | 6 | 6 | Low |
| 74 | `schoolSignaturePrintConfigs` | `SignatureRepository` (R/W) | `observeSignatureData` | Realtime | 1 | 2 | 2 | Low |

**Cold App Open Read Total (Owner, 500 students, 2 branches):** ~**13,000–14,000 doc reads** (over **55%** from just 2 issues: `marks`/`students` duplicated in `observeMultiSchoolPendingBundles` + `feeReceipts`/`teachers`/`cashBookEntries`/`studentFeeOverrides`/`teacherLeaves`/`teacherAttendance` listened to 2×–5× concurrently!).

---

## Part C — Every Kotlin File >= 1,000 Lines (58 Files) & Proposed Split

*(Task A1-1 splits `SchoolViewModel.kt` and `SchoolReportCardApp.kt`. The remaining 56 files are scheduled for A1-2+.)*

| # | Lines | File | Proposed Topic Split |
|---:|---:|---|---|
| 1 | 8,198 | `ui/SchoolViewModel.kt` | **Split in A1-1:** `SchoolUiState.kt`, `SchoolViewModelCore` (`SchoolViewModel.kt`), `SchoolViewModelSchoolsAndClasses.kt`, `SchoolViewModelStudentsAndMarks.kt`, `SchoolViewModelMembersAndOrg.kt`, `SchoolViewModelReportsAndBackup.kt`, `SchoolViewModelTimetableAndTeachers.kt`, `SchoolViewModelAttendance.kt`, `SchoolViewModelAdsAndBilling.kt`, `SchoolViewModelHelpers.kt` |
| 2 | 2,658 | `ui/Phase9StudentRegisterScreen.kt` | `StudentRegisterScreen.kt`, `StudentRegisterDialogs.kt`, `StudentRegisterRowAndFilters.kt` |
| 3 | 2,611 | `ui/AuthAndOnboardingScreens.kt` | `AuthSignInScreen.kt`, `OrgOnboardingScreens.kt`, `TeacherProfileOnboardingScreen.kt`, `PrivacyAndTermsScreen.kt` |
| 4 | 2,584 | `data/cloud/OrgAcademicRepository.kt` | `SchoolsCloudRepository.kt`, `StudentsAndMarksCloudRepository.kt`, `SafeRenamePropagationRepository.kt` |
| 5 | 2,577 | `ui/Phase12SalaryScreen.kt` | `SalaryScreen.kt`, `SalarySheetTab.kt`, `SalaryProfilesAndRulesTab.kt`, `SalaryAdvancesAndDialogs.kt` |
| 6 | 2,559 | `domain/Phase9ModelsAndEngine.kt` | `FeeModels.kt`, `FeeCollectionEngine.kt`, `FeeReportsAndDuesEngine.kt` |
| 7 | 2,546 | `ui/UnifiedStudentProfileScreen.kt` | `UnifiedStudentProfileScreen.kt`, `StudentProfileAcademicTabs.kt`, `StudentProfileFeesAndGateTabs.kt` |
| 8 | 2,488 | `domain/Phase14ModelsAndEngine.kt` | `SessionPromotionModelsAndEngine.kt`, `BulkStudentImportEngine.kt`, `BackupZipEngine.kt` |
| 9 | 2,355 | `ui/Phase18DiaryAndBirthdayScreens.kt` | `ClassDiaryScreen.kt`, `BirthdaysScreen.kt`, `DiaryAndBirthdayDialogs.kt` |
| 10 | 2,321 | `data/cloud/OrgCloudRepository.kt` | `OrgAuthAndMembershipRepository.kt`, `OrgMembersAndRolesRepository.kt`, `OrgLifecycleAndTeardownRepository.kt` |
| 11 | 2,295 | `ui/SettingsGroupScreens.kt` | `SettingsAcademicAndProfileGroups.kt`, `SettingsFeesAndExamsGroups.kt`, `SettingsDataAndAccountGroups.kt` |
| 12 | 2,252 | `ui/Phase17ResultAnalysisScreen.kt` | `ResultAnalysisScreen.kt`, `ResultAnalysisClassAndSubjectTabs.kt`, `ResultAnalysisStudentDetailTab.kt` |
| 13 | 2,247 | `domain/Phase11ModelsAndEngine.kt` | `ExamScheduleModelsAndEngine.kt`, `StockModelsAndEngine.kt`, `TransportModelsAndEngine.kt` |
| 14 | 2,186 | `ui/SchoolReportCardApp.kt` | **Split in A1-1:** `SchoolReportCardApp.kt` (entry & auth host), `WorkspaceShellScaffold.kt` (top bar, bottom nav, banners), `WorkspaceNavHost.kt` (all 47 route wirings), `WorkspaceDialogsHost.kt` (global dialogs & PDF previews) |
| 15 | 2,160 | `ui/Phase19RemarksAndPtmScreen.kt` | `StudentRemarksTab.kt`, `ParentMeetingsTab.kt`, `RemarksAndPtmDialogs.kt` |
| 16 | 2,152 | `ui/TimetableScreen.kt` | `TimetableScreen.kt`, `TimetableGridAndEditor.kt`, `TimetableCellDialogs.kt` |
| 17 | 2,093 | `ui/Phase9FeeCollectAndAccountTab.kt` | `FeeCollectTab.kt`, `StudentFeeAccountSheet.kt`, `FeePaymentReceiptDialog.kt` |
| 18 | 1,977 | `domain/Phase6ModelsAndEngine.kt` | `TimetableAutoGenerateEngine.kt`, `TeacherLeaveAndSubEngine.kt` |
| 19 | 1,947 | `ui/Phase10CashBookScreen.kt` | `CashBookScreen.kt`, `CashBookEntryDialogs.kt`, `CashBookDayClosingAndReportsTab.kt` |
| 20 | 1,944 | `ui/HomeDailyWorkComponents.kt` | `HomeDailyWorkCards.kt`, `HomeDailyWorkDetailSheets.kt` |
| 21 | 1,793 | `domain/Phase18DiaryAndBirthdayEngine.kt` | `ClassDiaryEngine.kt`, `BirthdayEngine.kt` |
| 22 | 1,783 | `ui/PhaseS1SignaturesScreen.kt` | `SignaturesManagementScreen.kt`, `SignatureCropAndUploadDialog.kt` |
| 23 | 1,773 | `ui/Phase13TodayHomeComponents.kt` | `TodayHomeHeroCards.kt`, `FirstTimeSetupGuideCard.kt` |
| 24 | 1,701 | `util/Phase9PdfGenerator.kt` | `FeeReceiptAndDuesPdfGenerator.kt`, `StudentAdmissionAndIdCardPdfGenerator.kt` |
| 25 | 1,680 | `ui/Phase19GateAndVisitorScreen.kt` | `GatePassTab.kt`, `VisitorRegisterTab.kt`, `AuthorizedPickupsDialog.kt` |
| 26 | 1,680 | `ui/Phase11ViewModelExtensions.kt` | `ExamsViewModelExtensions.kt`, `StockViewModelExtensions.kt`, `TransportViewModelExtensions.kt` |
| 27 | 1,632 | `ui/TimetableViewsAndPrint.kt` | `TimetableReadViews.kt`, `TimetablePrintPreviewDialog.kt` |
| 28 | 1,620 | `ui/Phase9FeeReportsAndQueueTab.kt` | `FeeReportsTab.kt`, `FeeSendQueueAndNoticeTab.kt` |
| 29 | 1,515 | `ui/Phase6LeaveAndSubsScreen.kt` | `TeacherLeavesTab.kt`, `SubstitutionsTab.kt` |
| 30 | 1,480 | `ui/Phase8AttendanceCalendarAndReports.kt` | `AttendanceCalendarTab.kt`, `AttendanceReportsTab.kt` |
| 31 | 1,461 | `ui/Phase11ExamsScreen.kt` | `ExamsScheduleAndRoomsTab.kt`, `ExamsSeatingAndDutiesTab.kt` |
| 32 | 1,461 | `domain/Phase10ModelsAndEngine.kt` | `CertificatesModelsAndEngine.kt`, `CashBookModelsAndEngine.kt`, `EnquiryModelsAndEngine.kt` |
| 33 | 1,443 | `domain/Phase17ResultAnalysisEngine.kt` | `ResultAnalysisModels.kt`, `ResultAnalysisEngine.kt` |
| 34 | 1,428 | `domain/Phase19RemarksPtmAndGateEngine.kt` | `RemarksAndPtmEngine.kt`, `GatePassAndVisitorEngine.kt` |
| 35 | 1,417 | `util/PdfReportGenerator.kt` | `ReportCardAnnualPdfGenerator.kt`, `ReportCardSlipPdfGenerator.kt` |
| 36 | 1,396 | `util/Phase11PdfGenerator.kt` | `ExamsPdfGenerator.kt`, `TransportAndStockPdfGenerator.kt` |
| 37 | 1,356 | `ui/Phase14SessionPromotionScreen.kt` | `SessionPromotionScreen.kt`, `PromotionReviewAndUndoDialogs.kt` |
| 38 | 1,340 | `domain/Phase8ModelsAndEngine.kt` | `SchoolCalendarEngine.kt`, `StudentAttendanceEngine.kt` |
| 39 | 1,322 | `ui/Phase8AttendanceDailyTab.kt` | `AttendanceDailyRollTab.kt`, `AttendanceConflictAndEditLogSheet.kt` |
| 40 | 1,291 | `domain/Phase7ModelsAndEngine.kt` | `TeacherScopeAndPendingMarksEngine.kt`, `TeacherAttendanceAndWorkloadEngine.kt` |
| 41 | 1,256 | `ui/MembersScreen.kt` | `MembersScreen.kt`, `MembersInvitesAndAuditTabs.kt` |
| 42 | 1,245 | `ui/TeachersAndAssignmentsScreen.kt` | `TeachersDirectoryTab.kt`, `TeacherEditorDialogs.kt` |
| 43 | 1,224 | `ui/CloudMigrationAndOrgDialogs.kt` | `CloudMigrationDialog.kt`, `DeleteOrganisationDialog.kt` |
| 44 | 1,202 | `ui/Phase10CertificatesScreen.kt` | `CertificatesScreen.kt`, `CertificateIssueDialog.kt` |
| 45 | 1,185 | `ui/SchoolsScreen.kt` | `SchoolsScreen.kt`, `SchoolAndClassEditorDialogs.kt` |
| 46 | 1,141 | `domain/HomeDailyWorkEngine.kt` | `HomeDailyWorkModels.kt`, `HomeDailyWorkEngine.kt` |
| 47 | 1,134 | `ui/Phase7WorkloadAndAttendanceScreens.kt` | `WorkloadReportScreen.kt`, `TeacherAttendanceScreen.kt` |
| 48 | 1,132 | `domain/Phase5TimetableModels.kt` | `TimetableModels.kt`, `TimetableEngine.kt` |
| 49 | 1,129 | `ui/AppNavigationRegistry.kt` | `AppNavigationModels.kt`, `AppNavigationRegistry.kt` |
| 50 | 1,129 | `domain/Phase12ModelsAndEngine.kt` | `SalaryModels.kt`, `StaffSalaryEngine.kt` |
| 51 | 1,108 | `ui/Phase9FeeStructureTab.kt` | `FeeStructureTab.kt`, `FeeStructureEditorDialogs.kt` |
| 52 | 1,064 | `domain/NameAliasAndSafeCrudEngine.kt` | `NameAliasResolver.kt`, `EntityDeletionAnalyzer.kt` |
| 53 | 1,063 | `ui/Phase10EnquiryScreen.kt` | `EnquiryScreen.kt`, `EnquiryEditorAndConvertDialogs.kt` |
| 54 | 1,055 | `ui/Phase11TransportStudentsTab.kt` | `TransportStudentsTab.kt`, `TransportBulkAssignDialogs.kt` |
| 55 | 1,047 | `ui/Phase9ViewModelExtensions.kt` | `FeesViewModelExtensions.kt`, `StudentRegisterViewModelExtensions.kt` |
| 56 | 1,043 | `ui/MarksEntryScreen.kt` | `MarksEntryScreen.kt`, `MarksEntryTableAndSummary.kt` |
| 57 | 1,039 | `ui/Phase19ViewModelExtensions.kt` | `RemarksPtmViewModelExtensions.kt`, `GateVisitorViewModelExtensions.kt` |
| 58 | 1,038 | `util/TimetablePdfGenerator.kt` | `ClassAndTeacherTimetablePdfGenerator.kt`, `MasterTimetablePdfGenerator.kt` |
| 59 | 1,021 | `data/cloud/Phase11Repository.kt` | `ExamsRepository.kt`, `StockRepository.kt`, `TransportRepository.kt` |
| 60 | 1,014 | `ui/FeeRegisterScreen.kt` | Keep (~1,014 lines; or extract `FeeRegisterFilterBar.kt`) |
| 61 | 1,014 | `data/cloud/Phase19Repository.kt` | `RemarksAndPtmRepository.kt`, `GateAndVisitorRepository.kt` |
| 62 | 1,010 | `util/StudentAttendancePdfGenerator.kt` | `DailyAndMonthlyAttendancePdfGenerator.kt`, `LowAttendancePdfGenerator.kt` |
| 63 | 1,000 | `domain/Phase13TodayHomeEngine.kt` | Keep (~1,000 lines; well-scoped single domain) |

---

## Part D — Naming Plan for All 87 `PhaseN...` Files & Classes (No Renames Executed in A1-1)

*All 87 files checked against existing filenames across `app/src/main/java/com/example/` for naming clashes.*

| # | Current File | Proposed Topic File Name | Current `Phase*` Class/Object Names -> Proposed Names | Clash Check |
|---:|---|---|---|---|
| 1 | `ads/Phase16AdMobController.kt` | `ads/AdMobController.kt` | `Phase16AdMobController` -> `AdMobController` | OK |
| 2 | `billing/Phase16PlayBillingManager.kt` | `billing/PlayBillingManager.kt` | `Phase16PlayBillingManager`, `Phase16PlayBillingCallbacks` -> `PlayBillingManager`, `PlayBillingCallbacks` | OK |
| 3 | `data/cloud/Phase4Repository.kt` | `data/cloud/TeachersAndSetupRepository.kt` | `Phase4Repository`, `CloudPhase4Snapshot` -> `TeachersAndSetupRepository`, `CloudTeachersSetupSnapshot` | OK |
| 4 | `data/cloud/Phase6Repository.kt` | `data/cloud/LeavesAndSubstitutionsRepository.kt` | `Phase6Repository`, `CloudPhase6Snapshot` -> `LeavesAndSubstitutionsRepository`, `CloudLeavesSubsSnapshot` | OK |
| 5 | `data/cloud/Phase7Repository.kt` | `data/cloud/TeacherAttendanceAndScopeRepository.kt` | `Phase7Repository`, `CloudPhase7Snapshot` -> `TeacherAttendanceAndScopeRepository`, `CloudTeacherAttendanceSnapshot` | OK |
| 6 | `data/cloud/Phase8Repository.kt` | `data/cloud/StudentAttendanceRepository.kt` | `Phase8Repository`, `CloudPhase8Snapshot` -> `StudentAttendanceRepository`, `CloudStudentAttendanceSnapshot` | OK |
| 7 | `data/cloud/Phase9Repository.kt` | `data/cloud/FeesRepository.kt` | `Phase9Repository`, `CloudPhase9Snapshot` -> `FeesRepository`, `CloudFeesSnapshot` | OK |
| 8 | `data/cloud/Phase10Repository.kt` | `data/cloud/CertificatesCashBookEnquiryRepository.kt` | `Phase10Repository`, `CloudPhase10Snapshot` -> `CertificatesCashBookEnquiryRepository` (or split into 3 repos) | OK |
| 9 | `data/cloud/Phase11Repository.kt` | `data/cloud/ExamsStockTransportRepository.kt` | `Phase11Repository`, `CloudPhase11Snapshot` -> split into `ExamsRepository`, `StockRepository`, `TransportRepository` | OK |
| 10 | `data/cloud/Phase12Repository.kt` | `data/cloud/SalaryRepository.kt` | `Phase12Repository`, `CloudPhase12Snapshot` -> `SalaryRepository`, `CloudSalarySnapshot` | OK |
| 11 | `data/cloud/Phase14Repository.kt` | `data/cloud/SessionPromotionAndBackupRepository.kt` | `Phase14Repository`, `CloudPhase14Snapshot` -> `SessionPromotionAndBackupRepository`, `CloudSessionBackupSnapshot` | OK |
| 12 | `data/cloud/Phase18Repository.kt` | `data/cloud/DiaryAndBirthdaysRepository.kt` | `Phase18Repository`, `CloudPhase18Snapshot` -> `DiaryAndBirthdaysRepository`, `CloudDiaryBirthdaysSnapshot` | OK |
| 13 | `data/cloud/Phase19Repository.kt` | `data/cloud/RemarksPtmGateRepository.kt` | `Phase19Repository`, `CloudPhase19Snapshot` -> `RemarksPtmGateRepository`, `CloudRemarksPtmGateSnapshot` | OK |
| 14 | `domain/Phase4Models.kt` | `domain/TeacherSetupModels.kt` | `Phase4Validator` -> `TeacherSetupValidator` | OK |
| 15 | `domain/Phase5TimetableModels.kt` | `domain/TimetableModelsAndEngine.kt` | *(no Phase classes)* | OK |
| 16 | `domain/Phase6ModelsAndEngine.kt` | `domain/AutoGenLeaveAndSubEngine.kt` | `Phase6DateUtils`, `LocalPendingPhase6Edit`, `Phase6ConflictNotice`, `Phase6ConflictDetectionResult` -> `LeaveSubDateUtils`, `LocalPendingLeaveSubEdit`, `LeaveSubConflictNotice`, `LeaveSubConflictDetectionResult` | OK |
| 17 | `domain/Phase7ModelsAndEngine.kt` | `domain/TeacherScopeWorkloadAttendanceEngine.kt` | `Phase7AccessEvaluator` -> `TeacherWorkloadAccessEvaluator` | OK |
| 18 | `domain/Phase8ModelsAndEngine.kt` | `domain/StudentAttendanceModelsAndEngine.kt` | *(no Phase classes)* | OK |
| 19 | `domain/Phase9ModelsAndEngine.kt` | `domain/FeeModelsAndEngine.kt` | `Phase9AccessEvaluator` -> `FeeAccessEvaluator` | OK |
| 20 | `domain/Phase10ModelsAndEngine.kt` | `domain/CertificatesCashBookEnquiryEngine.kt` | `Phase10AccessEvaluator` -> `OfficeOpsAccessEvaluator` | OK |
| 21 | `domain/Phase11ModelsAndEngine.kt` | `domain/ExamsStockTransportEngine.kt` | `Phase11AccessEvaluator` -> `CampusOpsAccessEvaluator` | OK |
| 22 | `domain/Phase12ModelsAndEngine.kt` | `domain/SalaryModelsAndEngine.kt` | `Phase12AccessEvaluator` -> `SalaryAccessEvaluator` | OK |
| 23 | `domain/Phase13TodayHomeEngine.kt` | `domain/TodayHomeEngine.kt` | `Phase13TodayHomeEngine` -> `TodayHomeEngine` | OK |
| 24 | `domain/Phase14ModelsAndEngine.kt` | `domain/SessionPromotionImportBackupEngine.kt` | `Phase14AccessEvaluator` -> `SessionBackupAccessEvaluator` | OK |
| 25 | `domain/Phase16AdsModelsAndEngine.kt` | `domain/AdsModelsAndPolicyEngine.kt` | `Phase16AdsPolicyEngine` -> `AdsPolicyEngine` | OK |
| 26 | `domain/Phase16BillingModels.kt` | `domain/BillingModels.kt` | `Phase16BillingConstants` -> `BillingConstants` | OK |
| 27 | `domain/Phase17ResultAnalysisEngine.kt` | `domain/ResultAnalysisEngine.kt` | `Phase17ResultAnalysisEngine` -> `ResultAnalysisEngine` | OK |
| 28 | `domain/Phase18DiaryAndBirthdayEngine.kt` | `domain/DiaryAndBirthdayEngine.kt` | `Phase18AccessEvaluator`, `Phase18DiaryAndBirthdayEngine` -> `DiaryBirthdayAccessEvaluator`, `DiaryAndBirthdayEngine` | OK |
| 29 | `domain/Phase19RemarksPtmAndGateEngine.kt` | `domain/RemarksPtmAndGateEngine.kt` | `Phase19AccessEvaluator`, `Phase19RemarksPtmAndGateEngine`, `Phase19TodayGateSummary` -> `RemarksGateAccessEvaluator`, `RemarksPtmAndGateEngine`, `TodayGateSummary` | OK |
| 30 | `ui/Phase6AutoGenerateDialogs.kt` | `ui/TimetableAutoGenerateDialogs.kt` | *(composables)* | OK |
| 31 | `ui/Phase6LeaveAndSubsScreen.kt` | `ui/LeaveAndSubstitutionsScreen.kt` | *(composables)* | OK |
| 32 | `ui/Phase7PendingMarksScreen.kt` | `ui/PendingMarksScreen.kt` | *(composable already named `PendingMarksScreen`)* | OK |
| 33 | `ui/Phase7TeacherHomeSection.kt` | `ui/TeacherHomeSection.kt` | *(composables)* | OK |
| 34 | `ui/Phase7WorkloadAndAttendanceScreens.kt` | `ui/WorkloadAndTeacherAttendanceScreens.kt` | *(composables)* | OK |
| 35 | `ui/Phase8AttendanceCalendarAndReports.kt` | `ui/AttendanceCalendarAndReportsTabs.kt` | *(composables)* | OK |
| 36 | `ui/Phase8AttendanceDailyTab.kt` | `ui/AttendanceDailyTab.kt` | *(composables)* | OK |
| 37 | `ui/Phase8HomeSummaryCards.kt` | `ui/AttendanceHomeSummaryCards.kt` | *(composables)* | OK |
| 38 | `ui/Phase8StudentAttendanceScreen.kt` | `ui/StudentAttendanceScreen.kt` | `Phase8StudentAttendanceScreen` -> `StudentAttendanceScreen` | OK |
| 39 | `ui/Phase9FeeCollectAndAccountTab.kt` | `ui/FeeCollectAndAccountTab.kt` | *(composables)* | OK |
| 40 | `ui/Phase9FeeManagementScreen.kt` | `ui/FeeManagementScreen.kt` | `Phase9FeeManagementScreen` -> `FeeManagementScreen` | OK |
| 41 | `ui/Phase9FeeReportsAndQueueTab.kt` | `ui/FeeReportsAndQueueTab.kt` | *(composables)* | OK |
| 42 | `ui/Phase9FeeStructureTab.kt` | `ui/FeeStructureTab.kt` | *(composables)* | OK |
| 43 | `ui/Phase9StudentRegisterScreen.kt` | `ui/StudentRegisterScreen.kt` | `Phase9StudentRegisterScreen` -> `StudentRegisterScreen` | OK |
| 44 | `ui/Phase9ViewModelExtensions.kt` | `ui/FeesAndRegisterViewModelExtensions.kt` | *(extensions on `SchoolViewModel`)* | OK |
| 45 | `ui/Phase10CashBookScreen.kt` | `ui/CashBookScreen.kt` | `Phase10CashBookScreen` -> `CashBookScreen` | OK |
| 46 | `ui/Phase10CertificatesScreen.kt` | `ui/CertificatesScreen.kt` | `Phase10CertificatesScreen` -> `CertificatesScreen` | OK |
| 47 | `ui/Phase10EnquiryScreen.kt` | `ui/EnquiryScreen.kt` | `Phase10EnquiryScreen` -> `EnquiryScreen` | OK |
| 48 | `ui/Phase10Labels.kt` | `ui/BilingualUiLabels.kt` | *(label helper — avoid generic `Labels.kt`)* | OK |
| 49 | `ui/Phase10ViewModelExtensions.kt` | `ui/CertificatesCashBookEnquiryViewModelExtensions.kt` | *(extensions)* | OK |
| 50 | `ui/Phase11ExamsScreen.kt` | `ui/ExamsScreen.kt` | `Phase11ExamsScreen` -> `ExamsScreen` | OK |
| 51 | `ui/Phase11StockScreen.kt` | `ui/StockScreen.kt` | `Phase11StockScreen` -> `StockScreen` | OK |
| 52 | `ui/Phase11TransportDuesTab.kt` | `ui/TransportDuesTab.kt` | *(composables)* | OK |
| 53 | `ui/Phase11TransportRouteEditorDialog.kt` | `ui/TransportRouteEditorDialog.kt` | *(composables)* | OK |
| 54 | `ui/Phase11TransportRoutesTab.kt` | `ui/TransportRoutesTab.kt` | *(composables)* | OK |
| 55 | `ui/Phase11TransportScreen.kt` | `ui/TransportScreen.kt` | `Phase11TransportScreen` -> `TransportScreen` | OK |
| 56 | `ui/Phase11TransportStudentsTab.kt` | `ui/TransportStudentsTab.kt` | *(composables)* | OK |
| 57 | `ui/Phase11TransportVehiclesDialogs.kt` | `ui/TransportVehiclesDialogs.kt` | *(composables)* | OK |
| 58 | `ui/Phase11TransportVehiclesTab.kt` | `ui/TransportVehiclesTab.kt` | *(composables)* | OK |
| 59 | `ui/Phase11ViewModelExtensions.kt` | `ui/ExamsStockTransportViewModelExtensions.kt` | *(extensions)* | OK |
| 60 | `ui/Phase12SalaryScreen.kt` | `ui/SalaryScreen.kt` | `Phase12SalaryScreen` -> `SalaryScreen` | OK |
| 61 | `ui/Phase12ViewModelExtensions.kt` | `ui/SalaryViewModelExtensions.kt` | *(extensions)* | OK |
| 62 | `ui/Phase13TodayHomeComponents.kt` | `ui/TodayHomeComponents.kt` | *(composables)* | OK |
| 63 | `ui/Phase14BackupExportScreen.kt` | `ui/BackupExportScreen.kt` | `Phase14BackupExportScreen` -> `BackupExportScreen` | OK |
| 64 | `ui/Phase14BulkImportScreen.kt` | `ui/BulkStudentImportScreen.kt` | `Phase14BulkImportScreen` -> `BulkStudentImportScreen` | OK |
| 65 | `ui/Phase14SessionPromotionScreen.kt` | `ui/SessionPromotionScreen.kt` | `Phase14SessionPromotionScreen` -> `SessionPromotionScreen` | OK |
| 66 | `ui/Phase14ViewModelExtensions.kt` | `ui/SessionPromotionImportBackupViewModelExtensions.kt` | *(extensions)* | OK |
| 67 | `ui/Phase16AdsComponents.kt` | `ui/AdsComponents.kt` | *(composables)* | OK |
| 68 | `ui/Phase16AdsState.kt` | `ui/AdsUiState.kt` | `Phase16AdsUiState` -> `AdsUiState` | OK |
| 69 | `ui/Phase16SchoolSubscriptionScreen.kt` | `ui/SchoolSubscriptionScreen.kt` | `Phase16SchoolSubscriptionScreen` -> `SchoolSubscriptionScreen` | OK |
| 70 | `ui/Phase17ResultAnalysisScreen.kt` | `ui/ResultAnalysisScreen.kt` | `Phase17ResultAnalysisScreen` -> `ResultAnalysisScreen` | OK |
| 71 | `ui/Phase17ViewModelExtensions.kt` | `ui/ResultAnalysisViewModelExtensions.kt` | *(extensions)* | OK |
| 72 | `ui/Phase18DiaryAndBirthdayScreens.kt` | `ui/DiaryAndBirthdayScreens.kt` | `Phase18ClassDiaryScreen`, `Phase18BirthdaysScreen` -> `ClassDiaryScreen`, `BirthdaysScreen` | OK |
| 73 | `ui/Phase18ViewModelExtensions.kt` | `ui/DiaryAndBirthdayViewModelExtensions.kt` | *(extensions)* | OK |
| 74 | `ui/Phase19GateAndVisitorScreen.kt` | `ui/GateAndVisitorScreen.kt` | `Phase19GateAndVisitorScreen` -> `GateAndVisitorScreen` | OK |
| 75 | `ui/Phase19RemarksAndPtmScreen.kt` | `ui/RemarksAndPtmScreen.kt` | `Phase19RemarksAndPtmScreen` -> `RemarksAndPtmScreen` | OK |
| 76 | `ui/Phase19ViewModelExtensions.kt` | `ui/RemarksPtmGateViewModelExtensions.kt` | *(extensions)* | OK |
| 77 | `ui/PhaseS1SignaturesScreen.kt` | `ui/SignaturesScreen.kt` | `PhaseS1SignaturesScreen` -> `SignaturesScreen` | OK |
| 78 | `ui/PhaseS1SignatureViewModelExtensions.kt` | `ui/SignatureViewModelExtensions.kt` | *(extensions)* | OK |
| 79 | `util/Phase7PdfGenerators.kt` | `util/TeacherWorkloadAndAttendancePdfGenerator.kt` | *(top-level PDF helpers)* | **CLASH AVOIDED**: `TeacherAttendancePdfGenerator.kt` already exists in `util/`; use `TeacherWorkloadAndAttendancePdfGenerator.kt` or merge carefully |
| 80 | `util/Phase9PdfGenerator.kt` | `util/FeeAndStudentPdfGenerator.kt` | `Phase9PdfGenerator` -> `FeeAndStudentPdfGenerator` | OK |
| 81 | `util/Phase10PdfGenerator.kt` | `util/CertificatesAndCashBookPdfGenerator.kt` | `Phase10PdfGenerator` -> `CertificatesAndCashBookPdfGenerator` | OK |
| 82 | `util/Phase11PdfGenerator.kt` | `util/ExamsStockTransportPdfGenerator.kt` | `Phase11PdfGenerator` -> `ExamsStockTransportPdfGenerator` | OK |
| 83 | `util/Phase12PdfGenerator.kt` | `util/SalaryPdfGenerator.kt` | `Phase12PdfGenerator` -> `SalaryPdfGenerator` | OK |
| 84 | `util/Phase14PdfGenerators.kt` | `util/SessionPromotionAndImportPdfGenerator.kt` | `Phase14PdfGenerators` -> `SessionPromotionAndImportPdfGenerator` | OK |
| 85 | `util/Phase17PdfGenerator.kt` | `util/ResultAnalysisPdfGenerator.kt` | `Phase17PdfGenerator` -> `ResultAnalysisPdfGenerator` | OK |
| 86 | `util/Phase18PdfGenerator.kt` | `util/DiaryAndBirthdayPdfGenerator.kt` | `Phase18PdfGenerator` -> `DiaryAndBirthdayPdfGenerator` | OK |
| 87 | `util/Phase19PdfGenerator.kt` | `util/RemarksPtmGatePdfGenerator.kt` | `Phase19PdfGenerator` -> `RemarksPtmGatePdfGenerator` | OK |

### Flagged Potential Name Clashes to Watch in Future Renaming (A1-2+)
1. **`util/Phase7PdfGenerators.kt` vs existing `util/TeacherAttendancePdfGenerator.kt` & `util/WorkloadReportPdfGenerator.kt`**: Do NOT rename `Phase7PdfGenerators.kt` to `TeacherAttendancePdfGenerator.kt` — it would collide with the existing file.
2. **`ui/Phase10Labels.kt`**: Avoid renaming to generic `Labels.kt` (too ambiguous); use `BilingualUiLabels.kt`.
3. **`domain/Phase5TimetableModels.kt` vs `util/TimetablePdfGenerator.kt` & `ui/TimetableScreen.kt`**: Distinct packages (`domain` vs `ui` vs `util`), no clash when named `domain/TimetableModelsAndEngine.kt`.
4. **Test imports**: Many unit tests in `app/src/test/java/com/example/` directly import `PhaseN*` classes (e.g., `Phase9AccessEvaluator`, `Phase11Repository`, `Phase16AdsUiState`). When renaming classes in A1-2+, either keep temporary `typealias` shims or update all test files in the same atomic commit.
