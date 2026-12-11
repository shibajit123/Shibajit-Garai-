'use strict';

const express = require('express');
const certificateRoutes = require('./routes/certificateRoutes');

const app = express();
app.disable('x-powered-by');
app.use(express.json({ limit: '64kb' }));

app.get('/health', (_req, res) => {
  res.status(200).json({ status: 'ok', service: 'sunsshine-certificate-generator' });
});

app.use('/api/certificates', certificateRoutes);

const port = Number(process.env.PORT) || 4100;
if (require.main === module) {
  app.listen(port, () => {
    console.log(`Sunsshine Academy Certificate PDF service listening on port ${port}`);
  });
}

module.exports = app;
