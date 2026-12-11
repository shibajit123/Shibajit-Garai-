'use strict';

const crypto = require('crypto');
const express = require('express');
const {
  generateCertificatePdf,
  verifyCertificateSignature,
  validateCertificateInput,
} = require('../services/certificatePdfGenerator');

const router = express.Router();

/**
 * Constant-time admin API key guard for server-to-server certificate generation requests.
 */
function requireCertificateApiKey(req, res, next) {
  const configuredKey = process.env.CERT_API_KEY;
  if (!configuredKey || configuredKey.length < 16) {
    return res.status(500).json({ error: 'Certificate signing API is not configured.' });
  }
  const providedKey = req.get('x-api-key') || '';
  const a = Buffer.from(configuredKey, 'utf8');
  const b = Buffer.from(providedKey, 'utf8');
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) {
    return res.status(401).json({ error: 'Unauthorized certificate generation request.' });
  }
  return next();
}

/**
 * POST /api/certificates/generate
 * Body: { studentName, studentId, courseName, issueDate?, certificateNumber?, grade?, scoreSummary? }
 * Returns: binary application/pdf stream with Verification Hash header.
 */
router.post('/generate', requireCertificateApiKey, async (req, res) => {
  try {
    const { pdfBuffer, metadata } = await generateCertificatePdf(req.body);
    const safeFileName = `${metadata.certificateNumber}_${metadata.studentId}`
      .replace(/[^a-zA-Z0-9_-]/g, '_');

    res.setHeader('Content-Type', 'application/pdf');
    res.setHeader('Content-Disposition', `attachment; filename="${safeFileName}.pdf"`);
    res.setHeader('X-Certificate-Number', metadata.certificateNumber);
    res.setHeader('X-Verification-Hash', metadata.verificationHash);
    res.setHeader('Cache-Control', 'no-store');
    return res.status(200).send(pdfBuffer);
  } catch (err) {
    const isValidation = /must be|is required/i.test(err.message);
    return res.status(isValidation ? 400 : 500).json({
      error: isValidation ? err.message : 'Failed to generate certificate PDF.',
    });
  }
});

/**
 * POST /api/certificates/verify
 * Verifies the authenticity of a scanned QR certificate payload using HMAC-SHA256.
 */
router.post('/verify', (req, res) => {
  try {
    const { verificationHash, ...payload } = req.body || {};
    const validated = validateCertificateInput(payload);
    const isAuthentic = verifyCertificateSignature(validated, verificationHash);

    return res.status(200).json({
      valid: isAuthentic,
      certificateNumber: validated.certificateNumber,
      studentName: validated.studentName,
      studentId: validated.studentId,
      courseName: validated.courseName,
      issueDate: validated.issueDate,
    });
  } catch (err) {
    return res.status(400).json({ valid: false, error: err.message });
  }
});

module.exports = router;
