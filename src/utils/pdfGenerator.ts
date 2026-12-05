import { jsPDF } from 'jspdf';
import JSZip from 'jszip';
import {
  calculateAttendance,
  calculateStudentPerformance,
  calculateUnitTestReport,
  GRADING_SCALE_ROWS,
} from '@lib/calc';
import { CO_SCHOLASTIC_AREAS } from '../domain/defaults';
import { buildSubjectMarksInput, getSubjectsForClass } from '../domain/engines';
import type {
  CoScholasticEntry,
  ExamSchedule,
  FeeReceipt,
  GatePass,
  MarkEntryDoc,
  SalaryMonthlyRecord,
  School,
  SchoolCertificate,
  SchoolSignature,
  Student,
  TermInfo,
} from '../domain/types';

export type SlipKind = 'UT1' | 'UT2' | 'HALF_YEARLY' | 'PAIR_UT_HY';

function addLogoIfPresent(doc: jsPDF, b64: string | undefined, x: number, y: number, w: number, h: number) {
  if (!b64 || !b64.startsWith('data:image')) return;
  try {
    const fmt = b64.includes('image/png') ? 'PNG' : 'JPEG';
    doc.addImage(b64, fmt, x, y, w, h);
  } catch {
    // Skip invalid image safely
  }
}

function drawReportHeader(
  doc: jsPDF,
  school: School,
  title: string,
  session: string,
  x: number,
  y: number,
  width: number
) {
  doc.setDrawColor(14, 74, 111);
  doc.setLineWidth(0.5);
  doc.rect(x, y, width, 20);
  addLogoIfPresent(doc, school.logoBase64, x + 2, y + 2, 16, 16);

  doc.setTextColor(14, 74, 111);
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(12);
  doc.text(school.name.toUpperCase(), x + width / 2, y + 6.5, { align: 'center' });

  doc.setFont('helvetica', 'normal');
  doc.setFontSize(7.5);
  doc.setTextColor(70, 80, 95);
  const metaLine = [school.address, school.mobile ? `Ph: ${school.mobile}` : '']
    .filter(Boolean)
    .join(' · ');
  doc.text(metaLine, x + width / 2, y + 11.2, { align: 'center' });

  doc.setFont('helvetica', 'bold');
  doc.setFontSize(9);
  doc.setTextColor(13, 110, 117);
  doc.text(`${title}  (${session})`, x + width / 2, y + 16.8, { align: 'center' });
}

export function buildAnnualReportPdf(params: {
  school: School;
  student: Student;
  session: string;
  marks: MarkEntryDoc[];
  coScholastic: CoScholasticEntry[];
  termInfo: TermInfo[];
  classRank?: number;
  showClassRank?: boolean;
  showPhotoAndAdm?: boolean;
  passPercent?: number;
  signatures?: SchoolSignature[];
}): jsPDF {
  const {
    school,
    student,
    session,
    marks,
    coScholastic,
    termInfo,
    classRank,
    showClassRank = true,
    showPhotoAndAdm = true,
    passPercent = 33,
    signatures = [],
  } = params;

  const doc = new jsPDF({ orientation: 'portrait', unit: 'mm', format: 'a4' });
  const pageW = 210;
  const margin = 10;
  const innerW = pageW - margin * 2;

  // Outer card frame
  doc.setDrawColor(14, 74, 111);
  doc.setLineWidth(0.7);
  doc.rect(margin - 2, 8, innerW + 4, 281);

  drawReportHeader(doc, school, 'ANNUAL PROGRESS REPORT CARD', session, margin, 11, innerW);

  // Student info box
  let y = 34;
  doc.setDrawColor(180, 195, 210);
  doc.setLineWidth(0.3);
  doc.rect(margin, y, innerW, 24);
  if (showPhotoAndAdm && student.photoBase64) {
    addLogoIfPresent(doc, student.photoBase64, margin + innerW - 22, y + 2, 19, 20);
  }

  doc.setFontSize(8.5);
  doc.setTextColor(20, 30, 45);
  const col1 = margin + 3;
  const col2 = margin + 96;
  doc.setFont('helvetica', 'bold');
  doc.text(`Student Name: ${student.name}`, col1, y + 5.5);
  doc.setFont('helvetica', 'normal');
  doc.text(`Father's Name: ${student.fatherName || '-'}`, col1, y + 11);
  doc.text(`Mother's Name: ${student.motherName || '-'}`, col1, y + 16.5);
  doc.text(`Date of Birth: ${student.dob || '-'}`, col1, y + 21.5);

  doc.text(`Class & Section: ${student.className} - ${student.section}`, col2, y + 5.5);
  doc.text(`Roll No: ${student.rollNo}`, col2, y + 11);
  if (showPhotoAndAdm) {
    doc.text(`Admission No: ${student.admNo}`, col2, y + 16.5);
  }
  doc.text(`Mobile: ${student.mobile || '-'}`, col2, y + 21.5);

  // Calculate performance
  const subjects = getSubjectsForClass(school, student.className);
  const stMarks = marks.filter((m) => m.studentId === student.id);
  const perf = calculateStudentPerformance(
    student.id,
    buildSubjectMarksInput(subjects, stMarks),
    passPercent
  );

  // Scholastic Table
  y += 28;
  const cols = [40, 13, 13, 13, 15, 11, 13, 13, 13, 15, 11, 16, 14];
  const headers = [
    'Subject',
    'IA(10)',
    'UT1(30)',
    'HY(60)',
    'T1(100)',
    'Gr',
    'IA(10)',
    'UT2(30)',
    'Yr(60)',
    'T2(100)',
    'Gr',
    'Grand(200)',
    'Gr',
  ];

  // Band header
  doc.setFillColor(14, 74, 111);
  doc.setTextColor(255, 255, 255);
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(7);
  doc.rect(margin, y, innerW, 6, 'F');
  doc.text('TERM-I (100)', margin + 68, y + 4.2, { align: 'center' });
  doc.text('TERM-II (100)', margin + 132, y + 4.2, { align: 'center' });
  doc.text('ANNUAL', margin + 175, y + 4.2, { align: 'center' });
  y += 6;

  doc.setFillColor(232, 240, 248);
  doc.setTextColor(14, 74, 111);
  doc.rect(margin, y, innerW, 6.5, 'F');
  let cx = margin;
  headers.forEach((h, idx) => {
    doc.text(h, cx + cols[idx] / 2, y + 4.4, { align: idx === 0 ? 'center' : 'center' });
    doc.setDrawColor(190, 205, 220);
    doc.rect(cx, y, cols[idx], 6.5);
    cx += cols[idx];
  });
  y += 6.5;

  doc.setFont('helvetica', 'normal');
  doc.setTextColor(20, 30, 45);
  doc.setFontSize(7.5);

  for (const s of perf.subjects) {
    const rowH = 6.2;
    const vals = [
      s.subject.slice(0, 22),
      s.term1.iaDisplay,
      s.term1.utDisplay,
      s.term1.examDisplay,
      s.term1.hasAnyEntry ? String(s.term1.total) : '-',
      s.term1.grade,
      s.term2.iaDisplay,
      s.term2.utDisplay,
      s.term2.examDisplay,
      s.term2.hasAnyEntry ? String(s.term2.total) : '-',
      s.term2.grade,
      s.hasAnyEntry ? String(s.grandTotal) : '-',
      s.grandGrade,
    ];
    let rx = margin;
    vals.forEach((v, idx) => {
      doc.rect(rx, y, cols[idx], rowH);
      doc.text(v, idx === 0 ? rx + 2 : rx + cols[idx] / 2, y + 4.3, {
        align: idx === 0 ? 'left' : 'center',
      });
      rx += cols[idx];
    });
    y += rowH;
  }

  // Summary row
  doc.setFont('helvetica', 'bold');
  doc.setFillColor(242, 246, 250);
  doc.rect(margin, y, innerW, 7, 'F');
  doc.rect(margin, y, innerW, 7);
  doc.text(
    `Term-I: ${perf.term1Total}/${perf.term1Max} (${perf.term1Percentage}%)   |   Term-II: ${perf.term2Total}/${perf.term2Max} (${perf.term2Percentage}%)   |   Annual: ${perf.overallTotal}/${perf.overallMax} (${perf.overallPercentage}%)   |   Result: ${perf.overallResult}${showClassRank && classRank ? `   |   Rank: #${classRank}` : ''}`,
    margin + innerW / 2,
    y + 4.7,
    { align: 'center' }
  );
  y += 11;

  // Co-Scholastic + Attendance side by side
  const stCo = coScholastic.filter((c) => c.studentId === student.id);
  const t1Info = termInfo.find((t) => t.studentId === student.id && t.termNo === 1);
  const t2Info = termInfo.find((t) => t.studentId === student.id && t.termNo === 2);
  const att = calculateAttendance(
    t1Info?.daysPresent ?? 0,
    t1Info?.workingDays ?? 0,
    t2Info?.daysPresent ?? 0,
    t2Info?.workingDays ?? 0
  );

  const halfW = (innerW - 4) / 2;
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(8);
  doc.setTextColor(14, 74, 111);
  doc.text('CO-SCHOLASTIC AREAS (3-Point Scale)', margin, y);
  doc.text('ATTENDANCE & TERM REMARKS', margin + halfW + 4, y);
  y += 2;

  // Co-Scholastic box
  doc.setFontSize(7.5);
  doc.setTextColor(20, 30, 45);
  CO_SCHOLASTIC_AREAS.forEach((area, idx) => {
    const ry = y + idx * 5.8;
    const g1 = stCo.find((c) => c.termNo === 1 && c.areaCode === area.code)?.grade || '-';
    const g2 = stCo.find((c) => c.termNo === 2 && c.areaCode === area.code)?.grade || '-';
    doc.rect(margin, ry, halfW, 5.8);
    doc.setFont('helvetica', 'normal');
    doc.text(area.label, margin + 2, ry + 4);
    doc.setFont('helvetica', 'bold');
    doc.text(`T1: ${g1}  T2: ${g2}`, margin + halfW - 3, ry + 4, { align: 'right' });
  });

  // Attendance & remarks box
  const attX = margin + halfW + 4;
  doc.rect(attX, y, halfW, 29);
  doc.setFont('helvetica', 'normal');
  doc.text(`Term-I Attendance: ${att.term1Label}`, attX + 3, y + 5);
  doc.text(`Term-II Attendance: ${att.term2Label}`, attX + 3, y + 10.5);
  doc.text(`Total Attendance: ${att.grandTotalLabel}`, attX + 3, y + 16);
  doc.text(`Promoted To: ${t2Info?.promotedTo || '-'}`, attX + 3, y + 21.5);
  doc.text(`Remarks: ${(t2Info?.remarks || t1Info?.remarks || '-').slice(0, 46)}`, attX + 3, y + 26.8);

  y += 35;

  // Signatures strip
  const principalSig = signatures.find((s) => s.slot === 'PRINCIPAL' && s.active);
  const sealSig = signatures.find((s) => s.slot === 'SCHOOL_SEAL' && s.active);
  const classTeacherName =
    school.classTeacherNamesBySection?.[`${student.className}|${student.section}`] || '';

  doc.setDrawColor(160, 175, 190);
  doc.rect(margin, y, innerW, 24);
  if (principalSig) {
    addLogoIfPresent(doc, principalSig.imageBase64, margin + innerW - 42, y + 2, 34, 13);
  }
  if (sealSig) {
    addLogoIfPresent(doc, sealSig.imageBase64, margin + innerW / 2 - 10, y + 1, 20, 18);
  }
  doc.setFontSize(8);
  doc.setFont('helvetica', 'bold');
  doc.text(
    school.printClassTeacherNameOnReports && classTeacherName
      ? `Class Teacher (${classTeacherName})`
      : 'Class Teacher',
    margin + 25,
    y + 20,
    { align: 'center' }
  );
  doc.text('School Seal', margin + innerW / 2, y + 20, { align: 'center' });
  doc.text('Principal / Director', margin + innerW - 26, y + 20, { align: 'center' });

  y += 28;

  // Grading scale legend
  doc.setFontSize(7);
  doc.setFont('helvetica', 'bold');
  doc.text('8-Point CBSE Grading Scale:', margin, y);
  doc.setFont('helvetica', 'normal');
  const legend = GRADING_SCALE_ROWS.map((r) => `${r.range}: ${r.grade}`).join('  |  ');
  doc.text(legend, margin, y + 4.2, { maxWidth: innerW });

  return doc;
}

export function buildLandscapeSlipPdf(params: {
  school: School;
  students: Student[];
  session: string;
  marks: MarkEntryDoc[];
  slipKind: SlipKind;
  perPage: 1 | 2;
  passPercent?: number;
}): jsPDF {
  const { school, students, session, marks, slipKind, perPage, passPercent = 33 } = params;
  const doc = new jsPDF({ orientation: 'landscape', unit: 'mm', format: 'a4' });
  const pageW = 297;
  const pageH = 210;

  const drawSingleSlip = (student: Student, offsetX: number, slotW: number) => {
    const x = offsetX + 6;
    const w = slotW - 12;
    let y = 10;

    doc.setDrawColor(14, 74, 111);
    doc.setLineWidth(0.5);
    doc.rect(x - 2, y - 2, w + 4, pageH - 16);

    const titleMap: Record<SlipKind, string> = {
      UT1: 'UNIT TEST - I MARK SLIP',
      UT2: 'UNIT TEST - II MARK SLIP',
      HALF_YEARLY: 'HALF-YEARLY PROGRESS SLIP',
      PAIR_UT_HY: 'UT-I & HALF-YEARLY SLIP',
    };
    drawReportHeader(doc, school, titleMap[slipKind], session, x, y, w);
    y += 23;

    doc.setFontSize(8.5);
    doc.setTextColor(20, 30, 45);
    doc.setFont('helvetica', 'bold');
    doc.text(`${student.name} (Roll ${student.rollNo})`, x + 2, y);
    doc.setFont('helvetica', 'normal');
    doc.text(`Class: ${student.className}-${student.section}  |  Adm: ${student.admNo}`, x + w - 2, y, {
      align: 'right',
    });
    y += 5;

    const subjects = getSubjectsForClass(school, student.className);
    const stMarks = marks.filter((m) => m.studentId === student.id);

    if (slipKind === 'UT1' || slipKind === 'UT2') {
      const comp = slipKind === 'UT1' ? 'T1_UT' : 'T2_UT';
      const utRep = calculateUnitTestReport(
        subjects.map((sub) => ({
          subject: sub,
          raw: stMarks.find((m) => m.subjectName === sub && m.componentKey === comp)?.rawValue ?? '',
        })),
        passPercent
      );

      const cw = [w * 0.45, w * 0.2, w * 0.18, w * 0.17];
      doc.setFillColor(232, 240, 248);
      doc.setFont('helvetica', 'bold');
      doc.setFontSize(8);
      doc.rect(x, y, w, 6.5, 'FD');
      doc.text('Subject', x + 2, y + 4.5);
      doc.text('Max', x + cw[0] + cw[1] / 2, y + 4.5, { align: 'center' });
      doc.text('Obtained', x + cw[0] + cw[1] + cw[2] / 2, y + 4.5, { align: 'center' });
      doc.text('Grade', x + cw[0] + cw[1] + cw[2] + cw[3] / 2, y + 4.5, { align: 'center' });
      y += 6.5;

      doc.setFont('helvetica', 'normal');
      for (const r of utRep.rows) {
        doc.rect(x, y, w, 6.5);
        doc.text(r.subject, x + 2, y + 4.5);
        doc.text(String(r.maxMarks), x + cw[0] + cw[1] / 2, y + 4.5, { align: 'center' });
        doc.text(r.displayValue, x + cw[0] + cw[1] + cw[2] / 2, y + 4.5, { align: 'center' });
        doc.text(r.grade, x + cw[0] + cw[1] + cw[2] + cw[3] / 2, y + 4.5, { align: 'center' });
        y += 6.5;
      }

      y += 4;
      doc.setFont('helvetica', 'bold');
      doc.text(
        `Total: ${utRep.totalObtained}/${utRep.totalMax} (${utRep.percentage}%)  |  Grade: ${utRep.grade}  |  Result: ${utRep.resultStatus}`,
        x + 2,
        y
      );
    } else {
      const perf = calculateStudentPerformance(
        student.id,
        buildSubjectMarksInput(subjects, stMarks),
        passPercent
      );
      doc.setFillColor(232, 240, 248);
      doc.setFont('helvetica', 'bold');
      doc.setFontSize(7.5);
      doc.rect(x, y, w, 6.5, 'FD');
      doc.text('Subject', x + 2, y + 4.3);
      doc.text('IA(10)', x + w * 0.44, y + 4.3, { align: 'center' });
      doc.text('UT1(30)', x + w * 0.58, y + 4.3, { align: 'center' });
      doc.text('HY(60)', x + w * 0.72, y + 4.3, { align: 'center' });
      doc.text('Total(100)', x + w * 0.87, y + 4.3, { align: 'center' });
      doc.text('Gr', x + w * 0.96, y + 4.3, { align: 'center' });
      y += 6.5;

      doc.setFont('helvetica', 'normal');
      for (const sub of perf.subjects) {
        doc.rect(x, y, w, 6.3);
        doc.text(sub.subject.slice(0, 24), x + 2, y + 4.3);
        doc.text(sub.term1.iaDisplay, x + w * 0.44, y + 4.3, { align: 'center' });
        doc.text(sub.term1.utDisplay, x + w * 0.58, y + 4.3, { align: 'center' });
        doc.text(sub.term1.examDisplay, x + w * 0.72, y + 4.3, { align: 'center' });
        doc.text(sub.term1.hasAnyEntry ? String(sub.term1.total) : '-', x + w * 0.87, y + 4.3, {
          align: 'center',
        });
        doc.text(sub.term1.grade, x + w * 0.96, y + 4.3, { align: 'center' });
        y += 6.3;
      }

      y += 4;
      doc.setFont('helvetica', 'bold');
      doc.text(
        `Term-I Total: ${perf.term1Total}/${perf.term1Max} (${perf.term1Percentage}%)  |  Result: ${perf.term1Result}`,
        x + 2,
        y
      );
    }

    doc.setFont('helvetica', 'bold');
    doc.setFontSize(8);
    doc.text('Class Teacher', x + 18, pageH - 16, { align: 'center' });
    doc.text('Principal', x + w - 18, pageH - 16, { align: 'center' });
  };

  if (perPage === 1) {
    students.forEach((st, idx) => {
      if (idx > 0) doc.addPage();
      drawSingleSlip(st, 0, pageW);
    });
  } else {
    for (let i = 0; i < students.length; i += 2) {
      if (i > 0) doc.addPage();
      drawSingleSlip(students[i], 0, pageW / 2);
      if (students[i + 1]) {
        drawSingleSlip(students[i + 1], pageW / 2, pageW / 2);
      }
    }
  }
  return doc;
}

export async function exportAnnualReportsZip(params: {
  school: School;
  students: Student[];
  session: string;
  marks: MarkEntryDoc[];
  coScholastic: CoScholasticEntry[];
  termInfo: TermInfo[];
  showClassRank: boolean;
  showPhotoAndAdm: boolean;
  passPercent: number;
  signatures: SchoolSignature[];
}): Promise<Blob> {
  const zip = new JSZip();
  for (const st of params.students) {
    const pdf = buildAnnualReportPdf({
      ...params,
      student: st,
    });
    const arr = pdf.output('arraybuffer');
    const safeName = `${st.rollNo}_${st.name.replace(/[^a-zA-Z0-9_-]/g, '_')}.pdf`;
    zip.file(safeName, arr);
  }
  return zip.generateAsync({ type: 'blob' });
}

export function buildFeeReceiptPdf(school: School, receipt: FeeReceipt): jsPDF {
  const doc = new jsPDF({ orientation: 'portrait', unit: 'mm', format: 'a5' });
  const w = 128;
  const x = 10;
  let y = 10;
  drawReportHeader(doc, school, 'FEE PAYMENT RECEIPT', receipt.session, x, y, w);
  y += 24;

  doc.setFontSize(8.5);
  doc.setTextColor(20, 30, 45);
  doc.setFont('helvetica', 'bold');
  doc.text(`Receipt No: ${receipt.receiptNumber}`, x, y);
  doc.text(`Date: ${receipt.receiptDateIso}`, x + w, y, { align: 'right' });
  y += 5;
  doc.setFont('helvetica', 'normal');
  doc.text(`Student: ${receipt.studentName} (${receipt.className}-${receipt.section})`, x, y);
  doc.text(`Roll: ${receipt.rollNo} | Adm: ${receipt.studentAdmNo}`, x + w, y, { align: 'right' });
  y += 5;
  doc.text(`Father: ${receipt.fatherName || '-'}  |  Mode: ${receipt.paymentMode}`, x, y);
  y += 6;

  doc.setFillColor(232, 240, 248);
  doc.rect(x, y, w, 6.5, 'FD');
  doc.setFont('helvetica', 'bold');
  doc.text('Fee Head / Particulars', x + 2, y + 4.4);
  doc.text('Amount (Rs.)', x + w - 2, y + 4.4, { align: 'right' });
  y += 6.5;

  doc.setFont('helvetica', 'normal');
  for (const item of receipt.lineItems) {
    doc.rect(x, y, w, 6);
    doc.text(item.label, x + 2, y + 4.2);
    doc.text(String(item.amountRs), x + w - 2, y + 4.2, { align: 'right' });
    y += 6;
  }

  y += 4;
  doc.setFont('helvetica', 'bold');
  doc.text(`Total: Rs. ${receipt.totalBeforeConcession}`, x + w, y, { align: 'right' });
  y += 5;
  if (receipt.concessionAmount > 0) {
    doc.text(`Concession: -Rs. ${receipt.concessionAmount}`, x + w, y, { align: 'right' });
    y += 5;
  }
  doc.text(`Paid Amount: Rs. ${receipt.amountPaid}`, x + w, y, { align: 'right' });
  y += 5;
  if (receipt.balanceDueOnReceipt > 0) {
    doc.text(`Balance on Receipt: Rs. ${receipt.balanceDueOnReceipt}`, x + w, y, { align: 'right' });
    y += 5;
  }
  if (receipt.status === 'CANCELLED') {
    doc.setTextColor(190, 20, 40);
    doc.text(`CANCELLED: ${receipt.cancelReason}`, x, y + 4);
  }
  doc.setTextColor(30, 40, 50);
  doc.setFont('helvetica', 'normal');
  doc.text(`Received By: ${receipt.receivedByName}`, x, 195);
  doc.text('Authorised Signatory', x + w, 195, { align: 'right' });
  return doc;
}

export function buildCertificatePdf(school: School, cert: SchoolCertificate): jsPDF {
  const doc = new jsPDF({ orientation: 'portrait', unit: 'mm', format: 'a4' });
  const x = 16;
  const w = 178;
  doc.setDrawColor(14, 74, 111);
  doc.setLineWidth(0.9);
  doc.rect(12, 12, 186, 273);
  drawReportHeader(
    doc,
    school,
    cert.certificateType === 'TC'
      ? 'TRANSFER CERTIFICATE (T.C.)'
      : cert.certificateType === 'BONAFIDE'
      ? 'BONAFIDE STUDENT CERTIFICATE'
      : 'CHARACTER CERTIFICATE',
    cert.session,
    x,
    18,
    w
  );

  let y = 46;
  doc.setFontSize(10);
  doc.setTextColor(20, 30, 45);
  doc.setFont('helvetica', 'bold');
  doc.text(`Certificate No: ${cert.certificateNumber}`, x, y);
  doc.text(`Issue Date: ${cert.issueDateIso}`, x + w, y, { align: 'right' });
  y += 14;

  const lines: Array<[string, string]> = [
    ['Student Name', cert.studentName],
    ['Admission No', cert.studentAdmNo],
    ["Father's Name", cert.fatherName],
    ["Mother's Name", cert.motherName],
    ['Date of Birth', cert.dob],
    ['Class & Section', `${cert.className} - ${cert.section} (Roll ${cert.rollNo})`],
    ['Address', cert.address || '-'],
    ['Conduct & Character', cert.conduct],
    ['Promotion Status', cert.promotionStatus || '-'],
    ['Fee Dues Status', cert.feeDuesStatus || 'Cleared'],
    ['Reason for Leaving', cert.reasonForLeaving || '-'],
    ['Remarks', cert.remarks || '-'],
  ];

  doc.setFontSize(10);
  for (const [k, v] of lines) {
    doc.setFont('helvetica', 'bold');
    doc.text(`${k}:`, x, y);
    doc.setFont('helvetica', 'normal');
    doc.text(v || '-', x + 55, y, { maxWidth: w - 55 });
    y += 10;
  }

  if (cert.status === 'CANCELLED') {
    doc.setFont('helvetica', 'bold');
    doc.setTextColor(190, 20, 40);
    doc.text(`CANCELLED (${cert.cancelReason})`, x, y + 6);
  }

  doc.setTextColor(20, 30, 45);
  doc.setFont('helvetica', 'bold');
  doc.text(`Issued By: ${cert.issuedByName}`, x, 268);
  doc.text('Principal Signature & Seal', x + w, 268, { align: 'right' });
  return doc;
}

export function buildAdmitCardPdf(
  school: School,
  student: Student,
  exam: ExamSchedule,
  roomName?: string,
  seatNo?: number
): jsPDF {
  const doc = new jsPDF({ orientation: 'portrait', unit: 'mm', format: 'a5' });
  const x = 10;
  const w = 128;
  drawReportHeader(doc, school, `ADMIT CARD · ${exam.title}`, exam.session, x, 10, w);

  let y = 36;
  doc.setFontSize(8.5);
  doc.text(`Student: ${student.name}   |   Adm No: ${student.admNo}`, x, y);
  y += 5;
  doc.text(`Class: ${student.className}-${student.section}  |  Roll No: ${student.rollNo}`, x, y);
  if (roomName) {
    doc.text(`Room: ${roomName} (Seat ${seatNo ?? '-'})`, x + w, y, { align: 'right' });
  }
  y += 8;

  doc.setFillColor(232, 240, 248);
  doc.setFont('helvetica', 'bold');
  doc.rect(x, y, w, 6.5, 'FD');
  doc.text('Date', x + 2, y + 4.4);
  doc.text('Time', x + 32, y + 4.4);
  doc.text('Subject', x + 70, y + 4.4);
  y += 6.5;

  doc.setFont('helvetica', 'normal');
  const classEntries = exam.entries.filter((e) => e.className === student.className);
  for (const e of classEntries) {
    doc.rect(x, y, w, 6);
    doc.text(e.dateIso, x + 2, y + 4.2);
    doc.text(`${e.startTime}-${e.endTime}`, x + 32, y + 4.2);
    doc.text(e.subjectName, x + 70, y + 4.2);
    y += 6;
  }

  if (exam.admitCardInstructions) {
    y += 6;
    doc.setFontSize(7.5);
    doc.text(`Instructions: ${exam.admitCardInstructions}`, x, y, { maxWidth: w });
  }

  doc.setFontSize(8);
  doc.text('Controller of Exams', x + w, 195, { align: 'right' });
  return doc;
}

export function buildSalarySlipPdf(school: School, record: SalaryMonthlyRecord): jsPDF {
  const doc = new jsPDF({ orientation: 'portrait', unit: 'mm', format: 'a5' });
  const x = 10;
  const w = 128;
  drawReportHeader(doc, school, `PAYSLIP (${record.yearMonth})`, record.yearMonth, x, 10, w);

  let y = 36;
  doc.setFontSize(8.5);
  doc.text(`Staff: ${record.staffName} (${record.designation})`, x, y);
  y += 5;
  doc.text(
    `Working: ${record.workingDaysInMonth}  |  Present: ${record.presentDays}  |  Absent: ${record.absentDays}  |  Unpaid: ${record.unpaidAbsenceDays}`,
    x,
    y
  );
  y += 8;

  const rows: Array<[string, string]> = [
    ['Basic Salary', `Rs. ${record.basicSalaryRs}`],
    ['Allowances', `Rs. ${record.totalAllowancesRs}`],
    ['Gross Earnings', `Rs. ${record.grossEarningsRs}`],
    ['Attendance Deduction', `-Rs. ${record.attendanceDeductionRs}`],
    ['Fixed Deductions', `-Rs. ${record.totalFixedDeductionsRs}`],
    ['Advance Recovery', `-Rs. ${record.advanceDeductionRs}`],
    ['Manual Adjustment', `Rs. ${record.manualAdjustmentRs}`],
    ['Net Payable', `Rs. ${record.netPayableRs}`],
    ['Status', `${record.status} (${record.paidDateIso || '-'})`],
  ];

  for (const [k, v] of rows) {
    doc.rect(x, y, w, 6.5);
    doc.setFont('helvetica', k === 'Net Payable' ? 'bold' : 'normal');
    doc.text(k, x + 2, y + 4.4);
    doc.text(v, x + w - 2, y + 4.4, { align: 'right' });
    y += 6.5;
  }

  doc.text('Authorised Signatory', x + w, 195, { align: 'right' });
  return doc;
}

export function buildGatePassPdf(school: School, pass: GatePass): jsPDF {
  const doc = new jsPDF({ orientation: 'portrait', unit: 'mm', format: 'a5' });
  const x = 10;
  const w = 128;
  drawReportHeader(doc, school, 'STUDENT EARLY LEAVE GATE PASS', pass.session, x, 10, w);

  let y = 38;
  doc.setFontSize(9);
  doc.text(`Pass No: ${pass.passNumber}`, x, y);
  doc.text(`Date: ${pass.dateIso} ${pass.leaveTime}`, x + w, y, { align: 'right' });
  y += 8;
  const rows: Array<[string, string]> = [
    ['Student', `${pass.studentName} (${pass.className}-${pass.section}, Roll ${pass.rollNo})`],
    ['Admission No', pass.studentAdmNo],
    ['Reason', pass.reason],
    ['Pickup Person', `${pass.pickupPersonName} (${pass.pickupRelation})`],
    ['Pickup Mobile', pass.pickupMobile || '-'],
    ['One-Time Pickup', pass.isOneTimePickup ? `Yes (Phone confirmed)` : 'Authorized Pickup'],
    ['Approved By', pass.approvedByName],
    ['Issued By', pass.createdByName],
  ];
  for (const [k, v] of rows) {
    doc.setFont('helvetica', 'bold');
    doc.text(`${k}:`, x, y);
    doc.setFont('helvetica', 'normal');
    doc.text(v, x + 36, y, { maxWidth: w - 36 });
    y += 8;
  }
  doc.text('Gate Security / Parent Signature', x + w, 195, { align: 'right' });
  return doc;
}
