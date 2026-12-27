import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { request, standalone } from './api.js';
import './style.css';

const examples = {
  'Column removal': {
    sql: 'ALTER TABLE orders DROP COLUMN total;\nALTER TABLE users ADD COLUMN nickname text;',
    deps: [
      { table: 'orders', column: 'total', consumer: 'GET /orders' },
      { table: 'orders', column: 'total', consumer: 'BillingService' }
    ]
  },
  'Column rename': {
    sql: 'ALTER TABLE customers RENAME COLUMN name TO display_name;',
    deps: [{ table: 'customers', column: 'name', consumer: 'CustomerProfile' }]
  },
  'New constraint': {
    sql: 'ALTER TABLE users ALTER COLUMN email SET NOT NULL;',
    deps: [{ table: 'users', column: 'email', consumer: 'RegistrationService' }]
  }
};
const copyDeps = value => value.map(d => ({ ...d }));

function ReportView({ report, onExport }) {
  return <section className="panel report">
    <div className="panel-head"><div><div className="eyebrow">ANALYSIS REPORT</div><h2>Migration impact</h2></div>
      <button className="secondary" onClick={onExport}>Export JSON</button></div>
    <div className="metrics">
      <div><span>Risk level</span><strong className={'risk ' + report.risk}>{report.risk}</strong></div>
      <div><span>Risk score</span><strong>{report.score}<small> / 100</small></strong></div>
      <div><span>Findings</span><strong>{report.findings.length}</strong></div>
      <div><span>Matched consumers</span><strong>{new Set(report.findings.flatMap(f => f.consumers)).size}</strong></div>
    </div>
    {report.warnings.length > 0 && <div className="warning" role="status"><b>Manual review required</b>
      <ul>{report.warnings.map((w, i) => <li key={i}>{w}</li>)}</ul></div>}
    {report.findings.length === 0 && <p>No supported changes found. Check any warnings before proceeding.</p>}
    {report.findings.map((f, i) => <article className="finding" key={i}>
      <div className="panel-head"><div><div className="eyebrow">{f.operation.replaceAll('_', ' ')}</div>
        <h3>{f.table}.{f.column}</h3></div><span className={'risk ' + f.severity}>{f.severity}</span></div>
      <div className="impact"><span className="node">{f.table}.{f.column}</span><span aria-hidden="true">→</span>
        <div className="nodes">{f.consumers.length ? f.consumers.map(c => <span className="node consumer" key={c}>{c}</span>)
          : <span className="muted">No declared consumers matched</span>}</div></div>
      <p>{f.recommendation}</p>
      <details><summary>Suggested rollout steps</summary>
        <ol>{(f.rolloutSteps || []).map((s, j) => <li key={j}>{s}</li>)}</ol></details>
    </article>)}
    <p className="muted">Scores are heuristic. Consumer matches cover only the references you supplied. Validate rollout steps in a staging environment.</p>
  </section>;
}

function App() {
  const initial = examples['Column removal'];
  const [sql, setSql] = useState(initial.sql);
  const [deps, setDeps] = useState(() => copyDeps(initial.deps));
  const [report, setReport] = useState(null);
  const [history, setHistory] = useState([]);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [tab, setTab] = useState('workbench');
  const [storage, setStorage] = useState('Checking');
  const [query, setQuery] = useState('SELECT id, total FROM orders;');
  const [consumer, setConsumer] = useState('BillingService');
  const [importMessage, setImportMessage] = useState('');

  async function refreshHistory() {
    const res = await request('/api/reports');
    if (!res.ok) throw new Error('Report history is unavailable.');
    setHistory(await res.json());
  }
  useEffect(() => {
    refreshHistory().catch(e => setError(e.message));
    request('/api/workspace').then(r => { if (!r.ok) throw new Error(); return r.json(); })
      .then(data => setStorage(data.storage)).catch(() => setStorage('Unavailable'));
  }, []);

  async function importQuery() {
    setImportMessage('');
    try {
      const res = await request('/api/dependencies/extract', { method: 'POST',
        headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ query, consumer }) });
      if (!res.ok) throw new Error('Use a single SELECT with explicit columns and a consumer name.');
      const result = await res.json();
      setDeps(current => {
        const next = [...current];
        for (const dep of result.dependencies) {
          if (!next.some(d => ['table', 'column', 'consumer'].every(k => d[k].toLowerCase() === dep[k].toLowerCase()))) next.push(dep);
        }
        return next;
      });
      setReport(null);
      setImportMessage('References imported. ' + result.notes.join(' '));
    } catch (e) { setImportMessage(e.message); }
  }

  function loadExample(name) {
    setSql(examples[name].sql); setDeps(copyDeps(examples[name].deps));
    setReport(null); setError('');
  }
  function editDep(index, field, value) {
    setReport(null);
    setDeps(current => current.map((d, i) => i === index ? { ...d, [field]: value } : d));
  }
  async function analyze() {
    setError(''); setReport(null); setBusy(true);
    try {
      const res = await request('/api/analyze', { method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ sql, dependencies: deps }) });
      if (!res.ok) throw new Error('Analysis failed (' + res.status + '). Check the SQL, dependency fields and backend.');
      setReport(await res.json());
      refreshHistory().catch(e => setError(e.message));
    } catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  function exportReport() {
    const url = URL.createObjectURL(new Blob([JSON.stringify(report, null, 2)], { type: 'application/json' }));
    const link = document.createElement('a'); link.href = url; link.download = 'schemaguard-report.json';
    link.click(); URL.revokeObjectURL(url);
  }
  return <div className="shell">
    <header className="topbar"><div className="brand"><span className="mark">SG</span><div><b>SchemaGuard</b><small>Migration intelligence</small></div></div>
      <nav aria-label="Main navigation">
        <button className={tab === 'workbench' ? 'active' : 'navbtn'} onClick={() => { if (tab === 'report') setReport(null); setTab('workbench'); setError(''); }}>Workbench</button>
        <button className={tab === 'history' || tab === 'report' ? 'active' : 'navbtn'} onClick={() => { setTab('history'); setError(''); refreshHistory().catch(e => setError(e.message)); }}>Report history</button>
      </nav></header>
    <main>
      {standalone && <p className="warning">GitHub Pages demo · Analysis runs in your browser. History stays in this browser. The full Spring Boot and PostgreSQL application is available from the repository.</p>}
      {tab === 'workbench' ? <>
        <div className="intro"><div className="eyebrow">POSTGRESQL WORKBENCH</div><h1>Migration analysis</h1>
          <p>Assess schema changes, trace consumer impact and plan a staged rollout.</p>
          <div className="status-line"><span>Analysis · On demand</span><span>Report storage · {storage}</span></div></div>
        <div className="panel"><div className="panel-head"><div><div className="eyebrow">INPUT</div><h2>Migration SQL</h2></div>
          <label className="sample">Load example <select defaultValue="" onChange={e => { if (e.target.value) loadExample(e.target.value); e.target.value = ''; }}>
            <option value="">Choose scenario</option>{Object.keys(examples).map(n => <option key={n}>{n}</option>)}</select></label></div>
          <textarea aria-label="Migration SQL" value={sql} onChange={e => { setSql(e.target.value); setReport(null); }} rows={5} spellCheck={false} />
        </div>
        <div className="panel"><div className="panel-head"><div><div className="eyebrow">DEPENDENCIES</div><h2>Declared consumers</h2></div>
          <button className="secondary" onClick={() => { setReport(null); setDeps(d => [...d, { table: '', column: '', consumer: '' }]); }}>+ Add reference</button></div>
          <p className="muted">Map each consumer to a table and column.</p>
          <div className="dep-grid dep-label"><span>Table</span><span>Column</span><span>Consumer</span><span /></div>
          {deps.map((d, i) => <div className="dep-grid" key={i}>
            {['table', 'column', 'consumer'].map(field => <input key={field} aria-label={field + ' reference ' + (i + 1)}
              placeholder={field} value={d[field]} onChange={e => editDep(i, field, e.target.value)} />)}
            <button className="remove" aria-label={'Remove reference ' + (i + 1)} onClick={() => { setReport(null); setDeps(ds => ds.filter((_, j) => i !== j)); }}>×</button>
          </div>)}
          <details className="import-box"><summary>Import references from a SQL query</summary>
            <p className="muted">Supports one table and explicit SELECT columns. WHERE references need manual entry. The query is never executed.</p>
            <label>Consumer name<input value={consumer} onChange={e => setConsumer(e.target.value)} /></label>
            <label>SELECT query<textarea value={query} onChange={e => setQuery(e.target.value)} rows={3} /></label>
            <button className="secondary" onClick={importQuery}>Import references</button>
            {importMessage && <p role="status">{importMessage}</p>}
          </details>
        </div>
        <div className="actions"><button className="primary" disabled={busy || !sql.trim()} onClick={analyze}>{busy ? 'Analyzing…' : 'Analyze migration'}</button></div>
        {error && <p className="warning" role="alert">{error}</p>}
        {report && <ReportView report={report} onExport={exportReport} />}
      </> : tab === 'report' ? <>
        <div className="actions"><button className="secondary" onClick={() => setTab('history')}>← Back to history</button></div>
        {report && <ReportView report={report} onExport={exportReport} />}
      </> : <>
        <div className="intro"><div className="eyebrow">WORKSPACE</div><h1>Report history</h1>
          <p>Recent analyses from this workspace.</p></div>
        {error && <p className="warning" role="alert">{error}</p>}
        <div className="panel">{history.length === 0 ? <p>No reports yet. Run an analysis in the workbench.</p> :
          history.map(entry => <div className="history-row" key={entry.id}><div><b>{new Date(entry.createdAt).toLocaleString()}</b>
            <p className="muted">{entry.report.findings.length} findings · Score {entry.report.score}/100</p></div>
            <span className={'risk ' + entry.report.risk}>{entry.report.risk}</span>
            <button className="secondary" onClick={() => { setReport(entry.report); setTab('report'); setError(''); }}>View</button></div>)}</div>
      </>}
    </main>
  </div>;
}
createRoot(document.getElementById('root')).render(<App />);

