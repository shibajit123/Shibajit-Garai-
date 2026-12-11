"use strict";

const crypto = require("node:crypto");
const { buildDigitalReceipt } = require("../services/receiptGenerator");

const ALLOWED_METHODS = new Set([
  "upi",
  "card",
  "netbanking",
  "wallet",
  "emi",
  "bank_transfer",
]);

/**
 * Constant-time verification of Razorpay's HMAC-SHA256 webhook signature.
 * Must be computed over the raw request body Buffer before JSON parsing.
 */
function verifyRazorpaySignature(rawBodyBuffer, receivedSignature, webhookSecret) {
  if (!Buffer.isBuffer(rawBodyBuffer) || rawBodyBuffer.length === 0) {
    return false;
  }
  if (typeof receivedSignature !== "string" || !/^[0-9a-f]{64}$/i.test(receivedSignature)) {
    return false;
  }
  if (typeof webhookSecret !== "string" || webhookSecret.length === 0) {
    return false;
  }

  const expectedHex = crypto
    .createHmac("sha256", webhookSecret)
    .update(rawBodyBuffer)
    .digest("hex");

  const expectedBuf = Buffer.from(expectedHex, "hex");
  const receivedBuf = Buffer.from(receivedSignature.toLowerCase(), "hex");
  if (expectedBuf.length !== receivedBuf.length) {
    return false;
  }
  return crypto.timingSafeEqual(expectedBuf, receivedBuf);
}

/**
 * Factory creating Express controller handlers bound to a pg Pool instance.
 * @param {import('pg').Pool} pgPool
 */
function createRazorpayWebhookController(pgPool) {
  async function handleWebhook(req, res) {
    const webhookSecret = process.env.RAZORPAY_WEBHOOK_SECRET;
    if (!webhookSecret) {
      console.error("[RazorpayWebhook] RAZORPAY_WEBHOOK_SECRET is not configured.");
      return res.status(500).json({ error: "Payment webhook configuration missing" });
    }

    const signature = req.header("x-razorpay-signature");
    const eventId = req.header("x-razorpay-event-id") || null;

    if (!verifyRazorpaySignature(req.body, signature, webhookSecret)) {
      return res.status(401).json({ error: "Invalid Razorpay webhook signature" });
    }

    let payload;
    try {
      payload = JSON.parse(req.body.toString("utf8"));
    } catch {
      return res.status(400).json({ error: "Malformed JSON payload" });
    }

    const eventType = payload?.event;
    if (eventType !== "payment.captured" && eventType !== "order.paid" && eventType !== "payment.failed") {
      return res.status(200).json({ status: "ignored", event: eventType || "unknown" });
    }

    const paymentEntity = payload?.payload?.payment?.entity;
    const orderEntity = payload?.payload?.order?.entity;

    const razorpayPaymentId = paymentEntity?.id;
    const razorpayOrderId = paymentEntity?.order_id || orderEntity?.id;
    const amountPaise = Number(paymentEntity?.amount ?? orderEntity?.amount_paid ?? 0);
    const currency = String(paymentEntity?.currency || "INR").toUpperCase();
    const rawMethod = String(paymentEntity?.method || "upi").toLowerCase();
    const paymentMethod = ALLOWED_METHODS.has(rawMethod) ? rawMethod : "upi";

    // Only store non-sensitive display identifiers (never store card PAN, CVV, or UPI PIN)
    const safeSource =
      typeof paymentEntity?.vpa === "string"
        ? paymentEntity.vpa.slice(0, 120)
        : paymentEntity?.card?.last4
          ? `CARD-****${String(paymentEntity.card.last4).slice(0, 4)}`
          : paymentEntity?.bank
            ? String(paymentEntity.bank).slice(0, 60)
            : null;

    if (
      typeof razorpayPaymentId !== "string" ||
      typeof razorpayOrderId !== "string" ||
      !Number.isInteger(amountPaise) ||
      amountPaise <= 0
    ) {
      return res.status(400).json({ error: "Incomplete payment webhook payload" });
    }

    const client = await pgPool.connect();
    try {
      await client.query("BEGIN");

      // Idempotency check: if this Razorpay payment was already processed, return existing receipt
      const existingTx = await client.query(
        `SELECT pt.id, dr.receipt_number, dr.verification_hash
         FROM payment_transactions pt
         LEFT JOIN digital_receipts dr ON dr.transaction_id = pt.id
         WHERE pt.razorpay_payment_id = $1`,
        [razorpayPaymentId]
      );

      if (existingTx.rowCount > 0) {
        await client.query("COMMIT");
        return res.status(200).json({
          status: "already_processed",
          receiptNumber: existingTx.rows[0].receipt_number || null,
        });
      }

      // Lock the target invoice row for update
      const invoiceResult = await client.query(
        `SELECT id, invoice_code, student_id, student_code, student_name, course_name,
                fee_type, month_label, amount_paise, currency, status
         FROM fee_invoices
         WHERE razorpay_order_id = $1
         FOR UPDATE`,
        [razorpayOrderId]
      );

      if (invoiceResult.rowCount === 0) {
        await client.query("ROLLBACK");
        return res.status(404).json({ error: "Matching fee invoice not found" });
      }

      const invoice = invoiceResult.rows[0];

      if (eventType === "payment.failed") {
        await client.query(
          `INSERT INTO payment_transactions
             (invoice_id, razorpay_payment_id, razorpay_order_id, razorpay_event_id,
              amount_paise, currency, payment_method, vpa_or_masked_source, status)
           VALUES ($1, $2, $3, $4, $5, $6, $7, $8, 'FAILED')
           ON CONFLICT (razorpay_payment_id) DO NOTHING`,
          [
            invoice.id,
            razorpayPaymentId,
            razorpayOrderId,
            eventId,
            amountPaise,
            currency,
            paymentMethod,
            safeSource,
          ]
        );
        if (invoice.status === "PENDING") {
          await client.query(
            `UPDATE fee_invoices SET status = 'FAILED', updated_at = NOW() WHERE id = $1`,
            [invoice.id]
          );
        }
        await client.query("COMMIT");
        return res.status(200).json({ status: "recorded_failure" });
      }

      // Enforce exact amount & currency match before marking invoice PAID
      if (amountPaise !== invoice.amount_paise || currency !== invoice.currency) {
        await client.query("ROLLBACK");
        return res.status(422).json({
          error: "Payment amount or currency does not match fee invoice",
        });
      }

      const txInsert = await client.query(
        `INSERT INTO payment_transactions
           (invoice_id, razorpay_payment_id, razorpay_order_id, razorpay_event_id,
            amount_paise, currency, payment_method, vpa_or_masked_source, status)
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8, 'CAPTURED')
         RETURNING id, verified_at`,
        [
          invoice.id,
          razorpayPaymentId,
          razorpayOrderId,
          eventId,
          amountPaise,
          currency,
          paymentMethod,
          safeSource,
        ]
      );

      await client.query(
        `UPDATE fee_invoices
         SET status = 'PAID', paid_at = NOW(), updated_at = NOW()
         WHERE id = $1`,
        [invoice.id]
      );

      const receipt = buildDigitalReceipt({
        invoice,
        razorpayPaymentId,
        razorpayOrderId,
        paymentMethod,
        amountPaise,
        issuedAt: txInsert.rows[0].verified_at,
      });

      await client.query(
        `INSERT INTO digital_receipts
           (receipt_number, invoice_id, transaction_id, student_code, student_name,
            amount_paise, payment_method, verification_hash, receipt_payload)
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9::jsonb)`,
        [
          receipt.receiptNumber,
          invoice.id,
          txInsert.rows[0].id,
          invoice.student_code,
          invoice.student_name,
          amountPaise,
          paymentMethod,
          receipt.verificationHash,
          JSON.stringify(receipt.receiptData),
        ]
      );

      await client.query("COMMIT");

      return res.status(200).json({
        status: "processed",
        receiptNumber: receipt.receiptNumber,
        verificationHash: receipt.verificationHash,
      });
    } catch (error) {
      await client.query("ROLLBACK");
      console.error("[RazorpayWebhook] Transaction failed:", error.message);
      return res.status(500).json({ error: "Failed to process fee payment webhook" });
    } finally {
      client.release();
    }
  }

  /**
   * Authenticated receipt retrieval endpoint (expects req.authUser from auth middleware).
   */
  async function getDigitalReceipt(req, res) {
    if (!req.authUser) {
      return res.status(401).json({ error: "Authentication required" });
    }

    const receiptNumber = String(req.params.receiptNumber || "").trim();
    if (!/^[A-Z0-9\-]{6,64}$/.test(receiptNumber)) {
      return res.status(400).json({ error: "Invalid receipt number format" });
    }

    try {
      const result = await pgPool.query(
        `SELECT dr.receipt_number, dr.verification_hash, dr.receipt_payload, dr.issued_at,
                fi.student_id
         FROM digital_receipts dr
         JOIN fee_invoices fi ON fi.id = dr.invoice_id
         WHERE dr.receipt_number = $1`,
        [receiptNumber]
      );

      if (result.rowCount === 0) {
        return res.status(404).json({ error: "Receipt not found" });
      }

      const row = result.rows[0];
      const isAuthorized =
        req.authUser.role === "CEO" ||
        req.authUser.studentId === row.student_id ||
        (Array.isArray(req.authUser.linkedStudentIds) &&
          req.authUser.linkedStudentIds.includes(row.student_id));

      if (!isAuthorized) {
        return res.status(403).json({ error: "Forbidden: receipt belongs to another student" });
      }

      return res.status(200).json({
        receiptNumber: row.receipt_number,
        verificationHash: row.verification_hash,
        issuedAt: row.issued_at,
        receipt: row.receipt_payload,
      });
    } catch (error) {
      console.error("[RazorpayWebhook] Failed to load receipt:", error.message);
      return res.status(500).json({ error: "Failed to retrieve digital receipt" });
    }
  }

  return {
    handleWebhook,
    getDigitalReceipt,
    verifyRazorpaySignature,
  };
}

module.exports = {
  createRazorpayWebhookController,
  verifyRazorpaySignature,
};
