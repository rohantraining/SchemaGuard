import test from 'node:test';
import assert from 'node:assert/strict';
import { analyze, extract, demoRequest } from '../src/demo-api.js';

test('drop with a matched consumer has high risk', () => {
  const report = analyze({ sql: 'ALTER TABLE orders DROP COLUMN total;', dependencies: [
    { table: 'orders', column: 'total', consumer: 'BillingService' }
  ] });
  assert.equal(report.score, 90);
  assert.equal(report.findings[0].operation, 'DROP_COLUMN');
  assert.deepEqual(report.findings[0].consumers, ['BillingService']);
  assert.equal(report.findings[0].rolloutSteps.length, 3);
});
test('unsupported SQL is flagged and required columns are medium risk', () => {
  const report = analyze({ sql: 'ALTER TABLE users ADD COLUMN name text NOT NULL; CREATE TABLE x (id int);' });
  assert.equal(report.findings[0].severity, 'MEDIUM');
  assert.equal(report.warnings.length, 1);
  assert.equal(report.score, 50);
});
test('imports only explicit projections', () => {
  const result = extract({ query: 'SELECT id, total FROM public.orders WHERE id = 1;', consumer: 'Billing' });
  assert.equal(result.dependencies.length, 2);
  assert.equal(result.dependencies[1].table, 'public.orders');
  assert.throws(() => extract({ query: 'SELECT * FROM orders', consumer: 'Billing' }));
});
test('browser history persists through requests', async () => {
  const storage = new Map();
  globalThis.localStorage = { getItem: k => storage.get(k) ?? null, setItem: (k, v) => storage.set(k, v) };
  const response = await demoRequest('/api/analyze', { body: JSON.stringify({ sql: 'ALTER TABLE users ADD COLUMN name text;' }) });
  assert.equal(response.status, 200);
  const history = await (await demoRequest('/api/reports')).json();
  assert.equal(history.length, 1);
  assert.equal(history[0].report.risk, 'LOW');
});

