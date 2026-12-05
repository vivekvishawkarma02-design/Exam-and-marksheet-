# School Report Card

Offline-first multi-school report card, academics, attendance, fee, payroll, transport, and campus operations web application built with **React**, **TypeScript**, **Vite**, **Tailwind CSS**, **Firebase Authentication**, and **Cloud Firestore**.

Rewritten from the original Android Kotlin / Jetpack Compose application while preserving multi-tenant Cloud Firestore schemas, security rules, 23-module role-based access control, and core domain logic.

## Core Modules & Features

- **Multi-Tenant Authentication & Organisation Setup**
  - Google Sign-In via Firebase Authentication (`signInWithPopup`)
  - Create Organisation (atomic setup of `orgCodes`, `organisations`, `members`, `schools`, `users`, and `auditLog`)
  - Join Organisation via Org Code request approval or one-time Invite Code redemption
  - Multi-organisation and multi-school switcher with offline persistence (`persistentLocalCache`)
- **Home & Setup**
  - Role-aware Today Dashboard, instant student search, KPI cards, pinned shortcuts, 8-step setup checklist, and sample data seeder
- **Students & Campus Operations**
  - Student Register & Unified Profile modal (photo compression, CSV export, editing, deletion)
  - Admission Enquiry (WhatsApp link + one-click convert to student admission)
  - Bulk CSV Import with header mapping & validation
  - Numbered Certificates (`TC`, `BONAFIDE`, `CHARACTER`, cancellation, A4 PDF)
  - Sensitive Student Remarks & Parent-Teacher Meeting (PTM) Log
  - Gate Pass, Visitor Register, Authorized Pickups & Gate Pass PDF
  - Student Birthdays (Today + Next 7 Days, Feb 29 leap-year handling, WhatsApp wishes)
  - Session & Class Promotion (33% pass rule, alumni marking, atomic batch transition)
- **Academics & Assessment**
  - Unified Marks Entry (`10/30/60` Internal / UT / Exam = 100/term, 200/year, `AB` support, Class Grid & One-Student modes, CSV import/export, Edit Log, Undo, teacher subject & exam-open enforcement)
  - Pending Marks Tracker
  - Co-Scholastic Grades (5 CBSE areas across Term 1 & Term 2) & Term Attendance/Remarks
  - A4 Landscape (UT1/UT2/H.Y., 1 or 2 slips per page) and A4 Portrait Annual Report Card PDFs + Batch ZIP export (`jsPDF` + `JSZip`)
  - Result Analysis (Class Overview, Toppers with 3 tie-break rules, Subject-Wise weakest-first, Weak Students, Term I vs Term II Progress, Missing Marks, CSV export)
  - Student Attendance (Daily P/A/L/LT/H, School Calendar, Low Attendance `<75%`, auto-fill report card attendance)
  - Timetable & Teacher Leaves / Substitutions (Class/Teacher/Master/Free Periods views, hard cross-school teacher overlap checks, soft consecutive/preference warnings, Auto-Generate, ranked substitute suggestions)
  - Staff Attendance, Workload Report, Exams & Seating & Admit Cards, Class Diary, Teachers & Period Structure & Class Assignments
- **Finance & Operations**
  - Fee Management (Collect Fees checkout with concessions & sequential receipts, Fee Structure, Dues Queue + WhatsApp reminders)
  - Fee Receipt Register (Receipt PDF + Cancel with reason)
  - Unified Cash Book (auto-merges active Fee Receipts IN + Paid Salaries OUT + manual entries)
  - Staff Salary & Payroll (attendance-linked deductions, advance recovery, month lock, Mark Paid, Payslip PDF)
  - Transport Routes & Student Enrollment
  - Stock & Inventory (optional catalogue stock tracking & stock-in log)
- **Manage & Administration**
  - Members & 23-Module RBAC matrix, Role Presets, multi-school scoping, Join Requests, One-time Invite Codes, Owner Audit Log
  - Multi-school Branches, Logos, Custom Classes & Class Groups
  - Settings (Pass %, Report Card toggles, Light/Dark mode, `हिन्दी / EN` bilingual toggle, Principal Signature upload, Legal pages)
  - Full Organisation Backup ZIP Export (`JSZip` multi-CSV archive + JSON snapshot)

## Stubbed / Web-Adapted Features

- **Google Play Billing & Subscriptions (`Plan & Billing Status`)**: Preserved as an informational web placeholder; native Play Billing purchases remain mobile-only (`TODO` for web Stripe/Razorpay integration if web checkout is added later).
- **AdMob Banner / Rewarded Ads**: Omitted on web; export workflows run directly in browser without native ad SDK dependencies.
- **Excel `.xlsx` Workbook Import**: Web bulk import accepts `.csv` files (replacing Android Apache POI binary `.xlsx` parsing).

## Development

```bash
npm install
npm run dev      # Starts Vite dev server on http://0.0.0.0:3000
npm run test     # Runs Vitest domain & calculation unit tests
npm run build    # Type-checks and builds production bundle into dist/
npm run lint     # Runs ESLint and Firestore security rules checks
```
