import { DEFAULT_SUBJECTS_BY_GROUP } from '@lib/calc';
import type {
  ClassGroup,
  CoScholasticAreaCode,
  DayCode,
  PeriodSlot,
  SchoolClass,
} from './types';

export const DEFAULT_SESSION = '2026-27';
export const DEFAULT_SESSIONS = ['2025-26', '2026-27', '2027-28'];

export const WORKING_DAYS_DEFAULT: DayCode[] = ['MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT'];

export const DAY_LABELS: Record<DayCode, { en: string; short: string; hi: string }> = {
  MON: { en: 'Monday', short: 'Mon', hi: 'सोमवार' },
  TUE: { en: 'Tuesday', short: 'Tue', hi: 'मंगलवार' },
  WED: { en: 'Wednesday', short: 'Wed', hi: 'बुधवार' },
  THU: { en: 'Thursday', short: 'Thu', hi: 'गुरुवार' },
  FRI: { en: 'Friday', short: 'Fri', hi: 'शुक्रवार' },
  SAT: { en: 'Saturday', short: 'Sat', hi: 'शनिवार' },
  SUN: { en: 'Sunday', short: 'Sun', hi: 'रविवार' },
};

export const ACADEMIC_MONTHS = [
  'APR',
  'MAY',
  'JUN',
  'JUL',
  'AUG',
  'SEP',
  'OCT',
  'NOV',
  'DEC',
  'JAN',
  'FEB',
  'MAR',
] as const;

export const CO_SCHOLASTIC_AREAS: ReadonlyArray<{
  code: CoScholasticAreaCode;
  label: string;
  hindiLabel: string;
}> = [
  { code: 'SKILL', label: 'Skill Subject', hindiLabel: 'कौशल विषय' },
  { code: 'WORK_EDU', label: 'Work Education', hindiLabel: 'कार्य शिक्षा' },
  { code: 'ART_EDU', label: 'Art Education', hindiLabel: 'कला शिक्षा' },
  { code: 'HEALTH_PE', label: 'Health & Physical Education', hindiLabel: 'स्वास्थ्य व शारीरिक शिक्षा' },
  { code: 'DISCIPLINE', label: 'Discipline', hindiLabel: 'अनुशासन' },
];

export const CO_SCHOLASTIC_GRADES = ['A', 'B', 'C'] as const;

export function createDefaultClassGroups(): ClassGroup[] {
  return [
    {
      id: 'grp_pre_primary',
      name: 'Nursery – UKG',
      subjects: [...DEFAULT_SUBJECTS_BY_GROUP.PRE_PRIMARY],
    },
    {
      id: 'grp_primary',
      name: 'Classes 1st – 5th',
      subjects: [...DEFAULT_SUBJECTS_BY_GROUP.PRIMARY],
    },
    {
      id: 'grp_middle',
      name: 'Classes 6th – 8th',
      subjects: [...DEFAULT_SUBJECTS_BY_GROUP.MIDDLE],
    },
  ];
}

export function createDefaultClasses(): SchoolClass[] {
  const pre = ['NURSERY', 'LKG', 'UKG'];
  const pri = ['1ST', '2ND', '3RD', '4TH', '5TH'];
  const mid = ['6TH', '7TH', '8TH'];
  return [
    ...pre.map((name, i) => ({
      id: `cls_${i + 1}`,
      name,
      groupId: 'grp_pre_primary',
      sections: ['A'],
    })),
    ...pri.map((name, i) => ({
      id: `cls_${i + 4}`,
      name,
      groupId: 'grp_primary',
      sections: ['A'],
    })),
    ...mid.map((name, i) => ({
      id: `cls_${i + 9}`,
      name,
      groupId: 'grp_middle',
      sections: ['A'],
    })),
  ];
}

export function createDefaultPeriodSlots(): PeriodSlot[] {
  return [
    { slotId: 'p1', label: 'Period 1', startTime: '08:00', endTime: '08:40', startMinutes: 480, endMinutes: 520, isBreak: false, periodNumber: 1 },
    { slotId: 'p2', label: 'Period 2', startTime: '08:40', endTime: '09:20', startMinutes: 520, endMinutes: 560, isBreak: false, periodNumber: 2 },
    { slotId: 'p3', label: 'Period 3', startTime: '09:20', endTime: '10:00', startMinutes: 560, endMinutes: 600, isBreak: false, periodNumber: 3 },
    { slotId: 'p4', label: 'Period 4', startTime: '10:00', endTime: '10:40', startMinutes: 600, endMinutes: 640, isBreak: false, periodNumber: 4 },
    { slotId: 'brk', label: 'Recess', startTime: '10:40', endTime: '11:05', startMinutes: 640, endMinutes: 665, isBreak: true, periodNumber: 0 },
    { slotId: 'p5', label: 'Period 5', startTime: '11:05', endTime: '11:45', startMinutes: 665, endMinutes: 705, isBreak: false, periodNumber: 5 },
    { slotId: 'p6', label: 'Period 6', startTime: '11:45', endTime: '12:25', startMinutes: 705, endMinutes: 745, isBreak: false, periodNumber: 6 },
    { slotId: 'p7', label: 'Period 7', startTime: '12:25', endTime: '13:05', startMinutes: 745, endMinutes: 785, isBreak: false, periodNumber: 7 },
  ];
}

export const DEFAULT_EXPENSE_CATEGORIES = [
  'Stationery & Printing',
  'Electricity & Water',
  'Building & Maintenance',
  'Transport Fuel & Repair',
  'Staff Welfare & Tea',
  'Cleaning & Security',
  'Events & Functions',
  'Misc Expense',
];

export const DEFAULT_INCOME_CATEGORIES = [
  'Admission Form / Registration',
  'Books & Uniform Sales',
  'TC / Certificate Fee',
  'Donation / Grant',
  'Fine / Misc Income',
];

export const DEFAULT_ENQUIRY_SOURCES = [
  'Walk-in',
  'Parent Referral',
  'Banner / Pamphlet',
  'Phone Call',
  'WhatsApp / Social',
  'Other',
];

export const DEFAULT_REMARK_CATEGORIES = [
  'Academic',
  'Behaviour',
  'Homework',
  'Uniform & Discipline',
  'Appreciation',
  'Health / Care',
];

export const DEFAULT_TRANSPORT_EXPENSE_CATEGORIES = [
  'Diesel / Fuel',
  'Driver / Helper Allowance',
  'Repair & Servicing',
  'Tyre & Spare Parts',
  'Toll & Parking',
  'Vehicle Rent',
];

export function t(isHindi: boolean, hi: string, en: string): string {
  return isHindi ? hi : en;
}

export function todayIsoDate(): string {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function currentYearMonth(): string {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  return `${y}-${m}`;
}

export function dateToEpochDay(dateIso: string): number {
  const [y, m, d] = dateIso.split('-').map(Number);
  if (!y || !m || !d) return Math.floor(Date.now() / 86400000);
  return Math.floor(Date.UTC(y, m - 1, d) / 86400000);
}

export function normalizeIndianPhone(raw: string): string {
  const digits = raw.replace(/\D/g, '');
  if (digits.length === 10) return `+91${digits}`;
  if (digits.length === 11 && digits.startsWith('0')) return `+91${digits.slice(1)}`;
  if (digits.length === 12 && digits.startsWith('91')) return `+${digits}`;
  return digits.length >= 10 ? `+${digits}` : raw.trim();
}

export function buildWhatsAppUrl(rawMobile: string, text: string): string {
  const normalized = normalizeIndianPhone(rawMobile).replace(/\D/g, '');
  const encoded = encodeURIComponent(text);
  return normalized
    ? `https://wa.me/${normalized}?text=${encoded}`
    : `https://wa.me/?text=${encoded}`;
}

export function parseTimeToMinutes(hhmm: string): number {
  const [h, m] = hhmm.split(':').map(Number);
  if (!Number.isFinite(h) || !Number.isFinite(m)) return 0;
  return Math.max(0, Math.min(1440, h * 60 + m));
}

export function getDayCodeFromDate(dateIso: string): DayCode {
  const parts = dateIso.split('-').map(Number);
  if (parts.length !== 3) return 'MON';
  const dt = new Date(parts[0], parts[1] - 1, parts[2]);
  const map: DayCode[] = ['SUN', 'MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT'];
  return map[dt.getDay()] ?? 'MON';
}
