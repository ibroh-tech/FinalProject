import { useEffect, useMemo, useState } from 'react';
import { Link, useOutletContext } from 'react-router-dom';
import { api } from '../api';
import PageHeader from '../components/PageHeader';
import MethodBadge from '../components/MethodBadge';
import Loading from '../components/Loading';
import StatusMessage from '../components/StatusMessage';
import EmptyState from '../components/EmptyState';

function badgeClass(value) {
  return `badge badge--${(value || '').toLowerCase()}`;
}

function resultSummary(results) {
  return results.reduce(
    (accumulator, item) => {
      accumulator.total += 1;
      accumulator[item.result] = (accumulator[item.result] || 0) + 1;
      return accumulator;
    },
    { total: 0 },
  );
}

export default function ResultsPage() {
  const { project } = useOutletContext();
  const [results, setResults] = useState([]);
  const [selectedRun, setSelectedRun] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  async function loadResults() {
    setLoading(true);
    setError('');
    try {
      const data = (await api.listResults(project.id)) || [];
      setResults(data);
      const latest = data.length ? data[data.length - 1].runId : '';
      setSelectedRun((current) => current || latest);
    } catch (loadError) {
      setError(loadError.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadResults();
  }, [project.id]);

  const runs = useMemo(() => {
    const map = new Map();
    results.forEach((item) => {
      if (!map.has(item.runId)) {
        map.set(item.runId, []);
      }
      map.get(item.runId).push(item);
    });
    return [...map.entries()].reverse();
  }, [results]);

  const currentResults = useMemo(
    () => (selectedRun ? results.filter((item) => item.runId === selectedRun) : []),
    [results, selectedRun],
  );
  const summary = resultSummary(currentResults);

  return (
    <div className="stack">
      <PageHeader
        eyebrow="Step 6"
        title="Results"
        description="Execution history for this project. The latest run is selected first; older runs remain available."
        actions={
          <Link className="button button--secondary" to={`/projects/${project.id}/run`}>
            Run again →
          </Link>
        }
      />

      {loading ? <Loading label="Loading results…" /> : null}
      {error ? <StatusMessage type="error">{error}</StatusMessage> : null}
      {!loading && !error && results.length === 0 ? (
        <EmptyState
          title="No execution results yet"
          description="Approve at least one test and run the suite."
          actionLabel="Go to run"
          actionTo={`/projects/${project.id}/run`}
        />
      ) : null}

      {results.length > 0 ? (
        <section className="panel">
          <div className="panel__heading panel__heading--wrap">
            <div>
              <h2>Latest execution</h2>
              <p className="muted">
                {summary.total || 0} executed · {summary.PASSED || 0} passed ·{' '}
                {summary.FAILED || 0} failed · {summary.ERROR || 0} errors
              </p>
            </div>
            <div className="run-picker">
              <label>
                Run
                <select
                  value={selectedRun}
                  onChange={(event) => setSelectedRun(event.target.value)}
                >
                  {runs.map(([runId]) => (
                    <option key={runId} value={runId}>
                      {runId.slice(0, 8)}…
                    </option>
                  ))}
                </select>
              </label>
              <button className="button button--ghost" type="button" onClick={loadResults}>
                Refresh
              </button>
            </div>
          </div>

          <div className="stat-grid stat-grid--four">
            <div className="stat stat--good">
              <span>{summary.PASSED || 0}</span>
              <small>passed</small>
            </div>
            <div className="stat stat--bad">
              <span>{summary.FAILED || 0}</span>
              <small>failed</small>
            </div>
            <div className="stat stat--warn">
              <span>{summary.ERROR || 0}</span>
              <small>errors</small>
            </div>
            <div className="stat">
              <span>{summary.INVALID || 0}</span>
              <small>invalid</small>
            </div>
          </div>

          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Result</th>
                  <th>Test</th>
                  <th>Request</th>
                  <th>Status</th>
                  <th>Duration</th>
                </tr>
              </thead>
              <tbody>
                {currentResults.map((item) => (
                  <tr key={item.executionId}>
                    <td>
                      <span className={badgeClass(item.result)}>{item.result}</span>
                    </td>
                    <td>
                      <strong>{item.testName}</strong>
                      {item.errorMessage ? (
                        <p className="small-error">{item.errorMessage}</p>
                      ) : null}
                    </td>
                    <td>
                      <MethodBadge method={item.method} />
                      <code>{item.endpoint}</code>
                    </td>
                    <td>
                      <span className="status-code">{item.expectedStatus}</span>
                      <span className="muted"> → </span>
                      <span className="status-code">{item.actualStatus ?? '—'}</span>
                    </td>
                    <td>{item.durationMs} ms</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      ) : null}
    </div>
  );
}
