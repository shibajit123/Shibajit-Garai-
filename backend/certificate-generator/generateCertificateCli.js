'use strict';

/**
 * CLI script to generate a Sunsshine Academy PDF Certificate with embedded Verification QR code.
 *
 * Usage:
 *   CERTIFICATE_SIGNING_SECRET="your-secret-min-16-chars" node generateCertificateCli.js \
 *     --studentName "Aarav Chatterjee" \
 *     --studentId "SUN-2026-0101" \
 *     --courseName "Pure Science + Python & Robotics" \
 *     --issueDate "10 Dec 2026" \
 *     --scoreSummary "74 / 80 (92.5%)" \
 *     --grade "A+" \
 *     --outDir "./output"
 */

const path = require('path');
const { generateCertificateToFile } = require('./services/certificatePdfGenerator');

function parseArgs(argv) {
  const parsed = {};
  for (let i = 2; i < argv.length; i++) {
    const arg = argv[i];
    if (arg.startsWith('--') && i + 1 < argv.length) {
      parsed[arg.slice(2)] = argv[i + 1];
      i++;
    }
  }
  return parsed;
}

async function main() {
  const args = parseArgs(process.argv);
  const outDir = args.outDir || path.join(__dirname, 'output');

  const payload = {
    studentName: args.studentName || 'Aarav Chatterjee',
    studentId: args.studentId || 'SUN-2026-0101',
    courseName: args.courseName || 'Classes 11–12 Pure Science & Robotics AI',
    issueDate: args.issueDate || '10 Dec 2026',
    certificateNumber: args.certificateNumber || undefined,
    scoreSummary: args.scoreSummary || '74 / 80 (92.5%)',
    grade: args.grade || 'A+',
  };

  const { filePath, metadata } = await generateCertificateToFile(payload, outDir);
  console.log('Sunsshine Academy Certificate generated successfully:');
  console.log(`  File:         ${filePath}`);
  console.log(`  Certificate:  ${metadata.certificateNumber}`);
  console.log(`  Student:      ${metadata.studentName} (${metadata.studentId})`);
  console.log(`  Course:       ${metadata.courseName}`);
  console.log(`  Issue Date:   ${metadata.issueDate}`);
  console.log(`  Verify URL:   ${metadata.verificationUrl}`);
}

main().catch((err) => {
  console.error('Certificate generation failed:', err.message);
  process.exit(1);
});
