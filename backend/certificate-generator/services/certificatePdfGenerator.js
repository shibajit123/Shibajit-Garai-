'use strict';

const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const PDFDocument = require('pdfkit');
const QRCode = require('qrcode');

const ACADEMY_BRAND = {
  name: 'SUNSSHINE ACADEMY',
  tagline: 'WHERE AMBITION MEETS ACHIEVEMENT',
  motto: 'Shaping Minds, Building Futures',
  directorName: 'Shibajit Garai',
  directorTitle: 'Founder & Director',
  colors: {
    royalBlueDeep: '#0F2A6B',
    royalBlue: '#1D4ED8',
    sunriseOrange: '#F97316',
    goldenYellow: '#F59E0B',
    creamBg: '#FFFDF8',
    inkPrimary: '#0F172A',
    inkSecondary: '#475569',
    borderMuted: '#CBD5E1',
  },
};

/**
 * Validates and sanitizes certificate payload inputs.
 * Throws an Error with descriptive message if required fields are missing or invalid.
 */
function validateCertificateInput(input) {
  if (!input || typeof input !== 'object') {
    throw new Error('Certificate payload must be a valid JSON object.');
  }

  const cleanText = (val, fieldName, minLen = 1, maxLen = 120) => {
    if (typeof val !== 'string') {
      throw new Error(`${fieldName} is required and must be a string.`);
    }
    // Strip control characters to prevent PDF/header injection
    const sanitized = val.replace(/[\u0000-\u001F\u007F]/g, '').trim();
    if (sanitized.length < minLen || sanitized.length > maxLen) {
      throw new Error(`${fieldName} must be between ${minLen} and ${maxLen} characters.`);
    }
    return sanitized;
  };

  const studentName = cleanText(input.studentName, 'studentName', 2, 100);
  const studentId = cleanText(input.studentId, 'studentId', 3, 40);
  const courseName = cleanText(input.courseName, 'courseName', 2, 140);
  const issueDate = cleanText(
    input.issueDate || new Date().toISOString().slice(0, 10),
    'issueDate',
    4,
    40
  );

  const certificateNumber = input.certificateNumber
    ? cleanText(input.certificateNumber, 'certificateNumber', 4, 48)
    : `CERT-SUN-${new Date().getFullYear()}-${crypto.randomBytes(3).toString('hex').toUpperCase()}`;

  const grade = input.grade ? cleanText(String(input.grade), 'grade', 1, 16) : null;
  const scoreSummary = input.scoreSummary
    ? cleanText(String(input.scoreSummary), 'scoreSummary', 1, 40)
    : null;
  const directorName = input.directorName
    ? cleanText(input.directorName, 'directorName', 2, 80)
    : ACADEMY_BRAND.directorName;

  return {
    studentName,
    studentId,
    courseName,
    issueDate,
    certificateNumber,
    grade,
    scoreSummary,
    directorName,
  };
}

/**
 * Computes a deterministic HMAC-SHA256 verification digest using server-side secret.
 */
function computeVerificationSignature(certData, signingSecret) {
  const secret = signingSecret || process.env.CERTIFICATE_SIGNING_SECRET;
  if (!secret || secret.length < 16) {
    throw new Error(
      'CERTIFICATE_SIGNING_SECRET environment variable must be configured (min 16 chars).'
    );
  }
  const canonical = [
    certData.certificateNumber,
    certData.studentId,
    certData.studentName,
    certData.courseName,
    certData.issueDate,
  ].join('|');

  return crypto.createHmac('sha256', secret).update(canonical).digest('hex');
}

/**
 * Verifies a certificate signature in constant time to prevent timing attacks.
 */
function verifyCertificateSignature(certData, providedHash, signingSecret) {
  if (typeof providedHash !== 'string' || !/^[a-f0-9]{64}$/i.test(providedHash)) {
    return false;
  }
  const expected = computeVerificationSignature(certData, signingSecret);
  const a = Buffer.from(expected, 'hex');
  const b = Buffer.from(providedHash.toLowerCase(), 'hex');
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}

/**
 * Draws the geometric Sunsshine Academy vector crest (sunrise rays + open book emblem).
 */
function drawAcademyCrest(doc, cx, cy, radius) {
  const { royalBlueDeep, royalBlue, sunriseOrange, goldenYellow } = ACADEMY_BRAND.colors;

  doc.save();
  // Outer golden ring
  doc.circle(cx, cy, radius).lineWidth(2.2).strokeColor(goldenYellow).stroke();
  // Inner royal blue medallion
  doc.circle(cx, cy, radius - 4).fillColor(royalBlueDeep).fill();

  // Rising sun arc
  doc.circle(cx, cy - 2, radius * 0.34).fillColor(goldenYellow).fill();
  doc.circle(cx, cy - 2, radius * 0.24).fillColor(sunriseOrange).fill();

  // Sun rays
  doc.strokeColor(goldenYellow).lineWidth(1.5);
  for (let i = -3; i <= 3; i++) {
    const angle = (-Math.PI / 2) + (i * Math.PI) / 8;
    const x1 = cx + Math.cos(angle) * (radius * 0.44);
    const y1 = (cy - 2) + Math.sin(angle) * (radius * 0.44);
    const x2 = cx + Math.cos(angle) * (radius * 0.66);
    const y2 = (cy - 2) + Math.sin(angle) * (radius * 0.66);
    doc.moveTo(x1, y1).lineTo(x2, y2).stroke();
  }

  // Stylized open book base
  doc.fillColor('#FFFFFF')
    .moveTo(cx - radius * 0.56, cy + radius * 0.14)
    .quadraticCurveTo(cx - radius * 0.25, cy + radius * 0.04, cx, cy + radius * 0.24)
    .quadraticCurveTo(cx + radius * 0.25, cy + radius * 0.04, cx + radius * 0.56, cy + radius * 0.14)
    .lineTo(cx + radius * 0.48, cy + radius * 0.46)
    .quadraticCurveTo(cx + radius * 0.2, cy + radius * 0.36, cx, cy + radius * 0.50)
    .quadraticCurveTo(cx - radius * 0.2, cy + radius * 0.36, cx - radius * 0.48, cy + radius * 0.46)
    .closePath()
    .fill();

  // Accent ribbon bar beneath book
  doc.fillColor(royalBlue)
    .rect(cx - radius * 0.45, cy + radius * 0.52, radius * 0.9, 2.5)
    .fill();
  doc.restore();
}

/**
 * Generates a high-resolution, print-ready A4 Landscape PDF Certificate as a Buffer.
 * Includes Student Name, Student ID, Course Name, Issue Date, Founder Signature,
 * Certificate ID, and a scannable Verification QR Code.
 *
 * @param {object} rawInput
 * @param {object} [options]
 * @param {string} [options.signingSecret]
 * @param {string} [options.verifyBaseUrl]
 * @returns {Promise<{ pdfBuffer: Buffer, metadata: object }>}
 */
async function generateCertificatePdf(rawInput, options = {}) {
  const cert = validateCertificateInput(rawInput);
  const verificationHash = computeVerificationSignature(cert, options.signingSecret);
  const shortHash = verificationHash.slice(0, 16).toUpperCase();

  const baseUrl = (
    options.verifyBaseUrl ||
    process.env.VERIFY_BASE_URL ||
    'https://verify.sunsshineacademy.edu/cert'
  ).replace(/\/+$/, '');

  const verificationUrl =
    `${baseUrl}?certNo=${encodeURIComponent(cert.certificateNumber)}` +
    `&studentId=${encodeURIComponent(cert.studentId)}` +
    `&sig=${encodeURIComponent(verificationHash)}`;

  // Generate crisp PNG buffer for the verification QR code
  const qrPngBuffer = await QRCode.toBuffer(verificationUrl, {
    type: 'png',
    width: 240,
    margin: 1,
    errorCorrectionLevel: 'H',
    color: {
      dark: ACADEMY_BRAND.colors.royalBlueDeep,
      light: '#FFFFFF',
    },
  });

  const pdfBuffer = await new Promise((resolve, reject) => {
    const doc = new PDFDocument({
      size: 'A4',
      layout: 'landscape',
      margin: 0,
      info: {
        Title: `Sunsshine Academy Certificate - ${cert.studentName}`,
        Author: `${ACADEMY_BRAND.name} (${cert.directorName})`,
        Subject: `Course Completion Certificate - ${cert.courseName}`,
        Keywords: `Sunsshine Academy, Certificate, ${cert.studentId}, ${cert.certificateNumber}`,
        Creator: 'Sunsshine Academy Certificate Engine',
      },
    });

    const chunks = [];
    doc.on('data', (chunk) => chunks.push(chunk));
    doc.on('end', () => resolve(Buffer.concat(chunks)));
    doc.on('error', reject);

    const W = doc.page.width;   // 841.89 pt
    const H = doc.page.height;  // 595.28 pt
    const c = ACADEMY_BRAND.colors;

    // 1. Warm ivory parchment canvas
    doc.rect(0, 0, W, H).fill(c.creamBg);

    // 2. Royal Blue corner geometric ribbons (top-left & bottom-right)
    doc.save();
    doc.moveTo(0, 0).lineTo(220, 0).lineTo(0, 165).closePath().fill(c.royalBlueDeep);
    doc.moveTo(0, 0).lineTo(175, 0).lineTo(0, 130).closePath().fill(c.royalBlue);
    doc.moveTo(175, 0).lineTo(205, 0).lineTo(0, 152).lineTo(0, 130).closePath().fill(c.sunriseOrange);

    doc.moveTo(W, H).lineTo(W - 220, H).lineTo(W, H - 165).closePath().fill(c.royalBlueDeep);
    doc.moveTo(W, H).lineTo(W - 175, H).lineTo(W, H - 130).closePath().fill(c.royalBlue);
    doc.moveTo(W - 175, H).lineTo(W - 205, H).lineTo(W, H - 152).lineTo(W, H - 130).closePath().fill(c.goldenYellow);
    doc.restore();

    // 3. Luxury double frame (Royal Blue outer + Golden Yellow inner)
    doc.roundedRect(24, 24, W - 48, H - 48, 12)
      .lineWidth(3)
      .strokeColor(c.royalBlueDeep)
      .stroke();

    doc.roundedRect(34, 34, W - 68, H - 68, 8)
      .lineWidth(1.5)
      .strokeColor(c.goldenYellow)
      .stroke();

    // 4. Subtle central watermark circle
    doc.save();
    doc.opacity(0.04);
    doc.circle(W / 2, H / 2 + 12, 165).fill(c.royalBlue);
    doc.restore();

    // 5. Academy Official Logo & Header Branding
    const officialLogoPath = path.join(__dirname, '..', 'assets', 'sunsshine_logo.png');
    if (fs.existsSync(officialLogoPath)) {
      doc.image(officialLogoPath, W / 2 - 44, 52, { fit: [88, 68], align: 'center', valign: 'center' });
    } else {
      drawAcademyCrest(doc, W / 2, 86, 30);
    }

    doc.font('Helvetica-Bold')
      .fontSize(22)
      .fillColor(c.royalBlueDeep)
      .text(ACADEMY_BRAND.name, 60, 124, { width: W - 120, align: 'center', characterSpacing: 2.2 });

    doc.font('Helvetica-Bold')
      .fontSize(9.5)
      .fillColor(c.sunriseOrange)
      .text(ACADEMY_BRAND.tagline, 60, 150, { width: W - 120, align: 'center', characterSpacing: 1.8 });

    // 6. Certificate Main Title Banner
    const bannerW = 340;
    const bannerX = (W - bannerW) / 2;
    doc.roundedRect(bannerX, 174, bannerW, 30, 15)
      .fill(c.royalBlue);

    doc.font('Helvetica-Bold')
      .fontSize(12.5)
      .fillColor('#FFFFFF')
      .text('CERTIFICATE OF ACHIEVEMENT', bannerX, 182, {
        width: bannerW,
        align: 'center',
        characterSpacing: 1.6,
      });

    // 7. Recipient Section
    doc.font('Helvetica')
      .fontSize(12)
      .fillColor(c.inkSecondary)
      .text('This is proudly presented to', 60, 220, { width: W - 120, align: 'center' });

    doc.font('Helvetica-BoldOblique')
      .fontSize(34)
      .fillColor(c.royalBlueDeep)
      .text(cert.studentName, 60, 240, { width: W - 120, align: 'center' });

    // Golden underline beneath student name
    doc.moveTo(W / 2 - 180, 282)
      .lineTo(W / 2 + 180, 282)
      .lineWidth(1.5)
      .strokeColor(c.goldenYellow)
      .stroke();

    // Student ID & Certificate No Pill Row
    doc.font('Courier-Bold')
      .fontSize(11)
      .fillColor(c.royalBlue)
      .text(
        `STUDENT ID: ${cert.studentId}    |    CERTIFICATE NO: ${cert.certificateNumber}`,
        60,
        292,
        { width: W - 120, align: 'center' }
      );

    // 8. Course Completion Statement
    doc.font('Helvetica')
      .fontSize(12)
      .fillColor(c.inkPrimary)
      .text('for successfully completing the academic programme in', 80, 318, {
        width: W - 160,
        align: 'center',
      });

    doc.font('Helvetica-Bold')
      .fontSize(20)
      .fillColor(c.sunriseOrange)
      .text(cert.courseName, 80, 338, { width: W - 160, align: 'center' });

    // Optional Score / Grade Line
    if (cert.scoreSummary || cert.grade) {
      const performanceLine = [
        cert.scoreSummary ? `Assessment Score: ${cert.scoreSummary}` : null,
        cert.grade ? `Grade Achieved: ${cert.grade}` : null,
      ]
        .filter(Boolean)
        .join('   •   ');

      doc.font('Helvetica-Bold')
        .fontSize(11.5)
        .fillColor(c.inkSecondary)
        .text(performanceLine, 80, 368, { width: W - 160, align: 'center' });
    } else {
      doc.font('Helvetica-Oblique')
        .fontSize(11)
        .fillColor(c.inkSecondary)
        .text(
          'Demonstrating dedication, discipline, and academic excellence at Sunsshine Academy.',
          80,
          368,
          { width: W - 160, align: 'center' }
        );
    }

    // 9. Footer Columns: Issue Date (Left) | Director Signature (Center) | Verification QR (Right)
    const footerTop = 418;

    // Left Block — Issue Date & Seal
    doc.font('Helvetica-Bold')
      .fontSize(10)
      .fillColor(c.inkSecondary)
      .text('DATE OF ISSUE', 76, footerTop + 26, { width: 170, align: 'center' });

    doc.font('Helvetica-Bold')
      .fontSize(14)
      .fillColor(c.inkPrimary)
      .text(cert.issueDate, 76, footerTop + 44, { width: 170, align: 'center' });

    doc.moveTo(96, footerTop + 68).lineTo(226, footerTop + 68).lineWidth(1).strokeColor(c.borderMuted).stroke();

    doc.font('Helvetica')
      .fontSize(9)
      .fillColor(c.inkSecondary)
      .text(ACADEMY_BRAND.motto, 76, footerTop + 74, { width: 170, align: 'center' });

    // Center Block — Founder & Director Signature
    doc.font('Times-BoldItalic')
      .fontSize(22)
      .fillColor(c.royalBlueDeep)
      .text(cert.directorName, W / 2 - 115, footerTop + 26, { width: 230, align: 'center' });

    doc.moveTo(W / 2 - 105, footerTop + 60)
      .lineTo(W / 2 + 105, footerTop + 60)
      .lineWidth(1.2)
      .strokeColor(c.royalBlue)
      .stroke();

    doc.font('Helvetica-Bold')
      .fontSize(10.5)
      .fillColor(c.inkPrimary)
      .text(cert.directorName, W / 2 - 115, footerTop + 66, { width: 230, align: 'center' });

    doc.font('Helvetica')
      .fontSize(9.5)
      .fillColor(c.inkSecondary)
      .text(`${ACADEMY_BRAND.directorTitle}, ${ACADEMY_BRAND.name}`, W / 2 - 115, footerTop + 80, {
        width: 230,
        align: 'center',
      });

    // Right Block — Verification QR Card
    const qrBoxX = W - 210;
    const qrBoxY = footerTop - 6;
    doc.roundedRect(qrBoxX, qrBoxY, 134, 114, 10)
      .fillColor('#FFFFFF')
      .fill()
      .lineWidth(1.2)
      .strokeColor(c.goldenYellow)
      .stroke();

    doc.image(qrPngBuffer, qrBoxX + 28, qrBoxY + 8, { width: 78, height: 78 });

    doc.font('Helvetica-Bold')
      .fontSize(7.5)
      .fillColor(c.royalBlueDeep)
      .text('SCAN TO VERIFY', qrBoxX + 4, qrBoxY + 90, { width: 126, align: 'center' });

    doc.font('Courier')
      .fontSize(6.8)
      .fillColor(c.inkSecondary)
      .text(`HASH: ${shortHash}`, qrBoxX + 4, qrBoxY + 100, { width: 126, align: 'center' });

    // Bottom authenticity strip
    doc.font('Helvetica')
      .fontSize(7.5)
      .fillColor(c.inkSecondary)
      .text(
        `Digitally signed by Sunsshine Academy • Verify authenticity via QR or ${baseUrl}`,
        50,
        H - 49,
        { width: W - 100, align: 'center' }
      );

    doc.end();
  });

  return {
    pdfBuffer,
    metadata: {
      ...cert,
      verificationHash,
      verificationUrl,
      generatedAt: new Date().toISOString(),
    },
  };
}

/**
 * Generates and writes the certificate PDF safely inside an allowed output directory.
 * Prevents path traversal by stripping directory segments from the filename.
 */
async function generateCertificateToFile(rawInput, outputDir, options = {}) {
  const { pdfBuffer, metadata } = await generateCertificatePdf(rawInput, options);
  const safeBaseName = `${metadata.certificateNumber}_${metadata.studentId}`
    .replace(/[^a-zA-Z0-9_-]/g, '_');

  const resolvedDir = path.resolve(outputDir);
  await fs.promises.mkdir(resolvedDir, { recursive: true });

  const targetPath = path.resolve(resolvedDir, `${safeBaseName}.pdf`);
  if (!targetPath.startsWith(resolvedDir + path.sep)) {
    throw new Error('Unsafe output path detected.');
  }

  await fs.promises.writeFile(targetPath, pdfBuffer);
  return { filePath: targetPath, metadata };
}

module.exports = {
  generateCertificatePdf,
  generateCertificateToFile,
  computeVerificationSignature,
  verifyCertificateSignature,
  validateCertificateInput,
};
