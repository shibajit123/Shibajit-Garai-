"use strict";

const express = require("express");
const { createRazorpayWebhookController } = require("../controllers/razorpayWebhookController");

/**
 * Mounts Razorpay webhook & digital receipt routes.
 * IMPORTANT: Mount this router BEFORE any global express.json() middleware,
 * or ensure /api/webhooks/razorpay receives raw bytes via express.raw().
 *
 * @param {import('pg').Pool} pgPool
 * @param {import('express').RequestHandler} requireAuthMiddleware
 */
function createRazorpayWebhookRouter(pgPool, requireAuthMiddleware) {
  const router = express.Router();
  const controller = createRazorpayWebhookController(pgPool);

  // Raw body required so HMAC-SHA256 matches exact bytes signed by Razorpay
  router.post(
    "/webhooks/razorpay",
    express.raw({ type: "application/json", limit: "256kb" }),
    controller.handleWebhook
  );

  // Authenticated digital receipt lookup
  router.get(
    "/payments/receipts/:receiptNumber",
    requireAuthMiddleware,
    controller.getDigitalReceipt
  );

  return router;
}

module.exports = {
  createRazorpayWebhookRouter,
};
