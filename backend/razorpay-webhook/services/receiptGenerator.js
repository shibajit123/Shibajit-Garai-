"use strict";

const crypto = require("node:crypto");

const ACADEMY_NAME = "SUNSSHINE ACADEMY";
const ACADEMY_TAGLINE = "WHERE AMBITION MEETS ACHIEVEMENT";
const DIRECTOR_NAME = "Shibajit Garai";
const ACADEMY_UPI = "9432868734@kotakbank";

function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function generateReceiptNumber(invoiceId) {
  const now = new Date();
  const y = now.getUTCFullYear();
  const m = String(now.getUTCMonth() + 1).padStart(2, "0");
  const suffix = crypto.randomBytes(3).toString("hex").toUpperCase();
  return `SSA-RCP-${y}${m}-${invoiceId}-${suffix}`;
}

function computeVerificationHash({
  receiptNumber,
  razorpayPaymentId,
  studentCode,
  amountPaise,
}) {
  const signingKey =
    process.env.RECEIPT_SIGNING_SECRET || process.env.RAZORPAY_WEBHOOK_SECRET || "";
  const canonical = `${receiptNumber}|${razorpayPaymentId}|${studentCode}|${amountPaise}`;
  return crypto.createHmac("sha256", signingKey).update(canonical).digest("hex");
}

/**
 * Builds a tamper-evident digital receipt object and safe HTML snapshot.
 * Never stores card numbers, CVV, or UPI PINs.
 */
function buildDigitalReceipt({
  invoice,
  razorpayPaymentId,
  razorpayOrderId,
  paymentMethod,
  amountPaise,
  issuedAt = new Date(),
}) {
  const receiptNumber = generateReceiptNumber(invoice.id);
  const amountInr = (amountPaise / 100).toFixed(2);
  const verificationHash = computeVerificationHash({
    receiptNumber,
    razorpayPaymentId,
    studentCode: invoice.student_code,
    amountPaise,
  });

  const receiptData = {
    receiptNumber,
    academyName: ACADEMY_NAME,
    tagline: ACADEMY_TAGLINE,
    directorName: DIRECTOR_NAME,
    officialUpiId: ACADEMY_UPI,
    invoiceCode: invoice.invoice_code,
    studentCode: invoice.student_code,
    studentName: invoice.student_name,
    courseName: invoice.course_name,
    feeType: invoice.fee_type,
    monthLabel: invoice.month_label,
    amountPaise,
    amountInr,
    currency: invoice.currency || "INR",
    paymentMethod,
    razorpayPaymentId,
    razorpayOrderId,
    verificationHash,
    issuedAt: issuedAt.toISOString(),
  };

  const printableHtml = `<!DOCTYPE html>
<html lang="en">
<head><meta charset="utf-8" /><title>Receipt ${escapeHtml(receiptNumber)}</title></head>
<body style="font-family:sans-serif;max-width:640px;margin:24px auto;padding:24px;border:2px solid #1E3A8A;border-radius:12px;">
  <h1 style="margin:0;color:#1E3A8A;">${escapeHtml(ACADEMY_NAME)}</h1>
  <p style="margin:4px 0 16px;color:#FF6B1A;font-weight:700;">${escapeHtml(ACADEMY_TAGLINE)}</p>
  <hr />
  <p><strong>Receipt No:</strong> ${escapeHtml(receiptNumber)}</p>
  <p><strong>Student:</strong> ${escapeHtml(invoice.student_name)} (${escapeHtml(invoice.student_code)})</p>
  <p><strong>Programme:</strong> ${escapeHtml(invoice.course_name)} — ${escapeHtml(invoice.month_label)}</p>
  <p><strong>Amount Paid:</strong> INR ${escapeHtml(amountInr)}</p>
  <p><strong>Payment Method:</strong> ${escapeHtml(paymentMethod)}</p>
  <p><strong>Razorpay Payment ID:</strong> ${escapeHtml(razorpayPaymentId)}</p>
  <p><strong>Date (UTC):</strong> ${escapeHtml(issuedAt.toISOString())}</p>
  <p style="font-size:12px;color:#475569;"><strong>Verification Hash:</strong> ${escapeHtml(verificationHash.slice(0, 24))}...</p>
  <p style="margin-top:24px;"><strong>Authorized By:</strong> ${escapeHtml(DIRECTOR_NAME)}, Founder &amp; Director</p>
</body>
</html>`;

  return {
    receiptNumber,
    verificationHash,
    receiptData,
    printableHtml,
  };
}

module.exports = {
  buildDigitalReceipt,
};
