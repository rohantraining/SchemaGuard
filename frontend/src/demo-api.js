// Browser-only implementation for the GitHub Pages demonstration.
const ident = '[a-z_][a-z_0-9]*';
const alter = new RegExp('^ALTER\\s+TABLE\\s+(?:IF\\s+EXISTS\\s+)?(' + ident + '(?:\\.' + ident + ')?)\\s+([\\s\\S]+)$', 'i');
const rules = [
  ['DROP_COLUMN', new RegExp('^DROP\\s+COLUMN\\s+(?:IF\\s+EXISTS\\s+)?(' + ident + ')(?:\\s+(?:CASCADE|RESTRICT))?$', 'i'), 'HIGH', 'Migrate consumers away from the column, verify usage has ceased, then drop it.'],
  ['RENAME_COLUMN', new RegExp('^RENAME\\s+COLUMN\\s+(' + ident + ')\\s+TO\\s+(' + ident + ')$', 'i'), 'HIGH', 'Add the replacement column, dual-write and backfill, switch reads, then retire the old column.'],
  ['ALTER_TYPE', new RegExp('^ALTER\\s+COLUMN\\s+(' + ident + ')\\s+(?:SET\\s+DATA\\s+)?TYPE\\s+[\\s\\S]+$', 'i'), 'HIGH', 'Check type compatibility and table rewrite cost. Consider a parallel column and staged backfill.'],
  ['SET_NOT_NULL', new RegExp('^ALTER\\s+COLUMN\\s+(' + ident + ')\\s+SET\\s+NOT\\s+NULL$', 'i'), 'MEDIUM', 'Update writers, backfill existing nulls, and validate before enforcing the constraint.'],
  ['ADD_COLUMN', new RegExp('^ADD\\s+COLUMN\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?(' + ident + ')\\s+[\\s\\S]+$', 'i'), 'LOW', 'Check defaults, nullability and lock behavior against the target PostgreSQL version.']
];
const rollout = {
  DROP_COLUMN: ['Identify and migrate all readers and writers.', 'Verify the old column is no longer used and retain a recovery plan.', 'Drop the column in a separate deployment.'],
  RENAME_COLUMN: ['Evaluate adding a parallel column with the desired name or type.', 'Backfill in batches and reconcile values while keeping writes synchronized.', 'Switch readers and writers after validation.', 'Retire the old column after the rollback window.'],
  SET_NOT_NULL: ['Update writers to supply non-null values.', 'Backfill existing nulls and verify the data.', 'Enforce the constraint after validation.'],
  ADD_COLUMN: ['Check defaults, existing rows and writer compatibility.', 'Evaluate lock duration on representative data.', 'Deploy and verify application behavior.']
};
const abbreviate = s => s.length > 100 ? s.slice(0, 100) + '…' : s;

export function analyze({ sql, dependencies = [] }) {
  if (typeof sql !== 'string' || !sql.trim() || sql.length > 100000 ||
      !Array.isArray(dependencies) || dependencies.length > 1000 ||
      dependencies.some(d => !d || ['table', 'column', 'consumer'].some(k => typeof d[k] !== 'string' || !d[k].trim())))
    throw new Error('Invalid analysis input');
  const findings = [], warnings = [];
  for (const raw of sql.replace(/^\s*--[^\r\n]*/gm, '').split(';')) {
    const statement = raw.trim();
    if (!statement) continue;
    const match = statement.match(alter);
    if (!match) { warnings.push('Unsupported statement: ' + abbreviate(statement)); continue; }
    const table = match[1].toLowerCase(), action = match[2].trim();
    if (action.includes(',')) { warnings.push('Comma-containing ALTER requires manual review: ' + abbreviate(action)); continue; }
    let found = false;
    for (const [operation, pattern, level, recommendation] of rules) {
      const m = action.match(pattern);
      if (!m) continue;
      const column = m[1].toLowerCase();
      const severity = operation === 'ADD_COLUMN' && /\bNOT\s+NULL\b/i.test(action) ? 'MEDIUM' : level;
      const consumers = [...new Set(dependencies.filter(d => d.table.toLowerCase() === table && d.column.toLowerCase() === column).map(d => d.consumer))].sort();
      findings.push({ operation, table, column, severity, consumers, recommendation,
        rolloutSteps: [...(rollout[operation] || rollout.RENAME_COLUMN)] });
      found = true; break;
    }
    if (!found) warnings.push('Unsupported ALTER action: ' + abbreviate(action));
  }
  let score = Math.max(0, ...findings.map(f => ({ HIGH: 75, MEDIUM: 45, LOW: 15 })[f.severity]));
  if (findings.some(f => f.severity === 'HIGH' && f.consumers.length)) score = 90;
  if (warnings.length) score = Math.max(score, 50);
  return { risk: score >= 70 ? 'HIGH' : score >= 40 ? 'MEDIUM' : score ? 'LOW' : 'NONE', score, findings, warnings };
}

export function extract({ query, consumer }) {
  if (typeof query !== 'string' || query.length > 10000 || typeof consumer !== 'string' || !consumer.trim() || consumer.length > 200)
    throw new Error('Invalid query');
  const pattern = new RegExp('^\\s*SELECT\\s+(' + ident + '(?:\\s*,\\s*' + ident + ')*)\\s+FROM\\s+(' + ident + '(?:\\.' + ident + ')?)(?:\\s+WHERE\\s+([^;]+))?\\s*;?\\s*$', 'i');
  const m = query.match(pattern);
  if (!m || (m[3] && /\b(SELECT|JOIN|UNION|INTERSECT|EXCEPT)\b/i.test(m[3]))) throw new Error('Unsupported query');
  return { dependencies: [...new Set(m[1].split(',').map(s => s.trim().toLowerCase()))]
    .map(column => ({ table: m[2].toLowerCase(), column, consumer: consumer.trim() })),
    notes: [m[3] ? 'Only projected columns were imported. WHERE references require manual entry.' : 'Only projected columns were imported.'] };
}

const key = 'schemaguard-demo-history-v1';
export async function demoRequest(path, options = {}) {
  try {
    const body = options.body ? JSON.parse(options.body) : {};
    let value;
    if (path === '/api/workspace') value = { storage: 'BROWSER', analysisMode: 'ON_DEMAND' };
    else if (path === '/api/reports') value = JSON.parse(localStorage.getItem(key) || '[]');
    else if (path === '/api/dependencies/extract') value = extract(body);
    else if (path === '/api/analyze') {
      value = analyze(body);
      const history = JSON.parse(localStorage.getItem(key) || '[]');
      history.unshift({ id: crypto.randomUUID(), createdAt: new Date().toISOString(), report: value });
      localStorage.setItem(key, JSON.stringify(history.slice(0, 50)));
    } else throw new Error('Unknown request');
    return new Response(JSON.stringify(value), { status: 200, headers: { 'Content-Type': 'application/json' } });
  } catch {
    return new Response(JSON.stringify({ error: 'Invalid input or browser storage unavailable' }), { status: 400 });
  }
}

