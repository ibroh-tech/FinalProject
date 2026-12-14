import { useEffect, useState } from 'react';
import { Link, useOutletContext } from 'react-router-dom';
import { api } from '../api';
import PageHeader from '../components/PageHeader';
import Loading from '../components/Loading';
import StatusMessage from '../components/StatusMessage';
import ErrorNotice from '../components/ErrorNotice';

export default function RunPage() {
  const { project } = useOutletContext();
  const [tests, setTests] = useState([]);
  const [loading, setLoading] = useState(true);
  const [running, setRunning] = useState(false);
  const [summary, setSummary] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    api
      .listTests(project.id)
      .then((data) => {
        if (active) {
          setTests(data || []);
        }
      })
      .catch((loadError) => {
        if (active) {
          setError(loadError);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [project.id]);

  const approved = tests.filter((test) => test.reviewStatus === 'APPROVED').length;

  async function runTests() {
    setRunning(true);
    setError('');
    setSummary(null);
    try {
      setSummary(await api.execute(project.id));
    } catch (runError) {
      setError(runError);
    } finally {
      setRunning(false);
    }
  }

  return (
    <div className="stack">
      <PageHeader
        eyebrow="Step 5"
        title="Run approved tests"
        description="The execution engine resets the sample API database, sends each approved test with REST Assured and records the result."
      />

      <div className="split">
        <section className="panel" aria-busy={running}>
          <h2>Ready to execute</h2>
          {loading ? <Loading label="Checking approved tests…" /> : null}
          {!loading ? (
            <p>
              <strong>{approved}</strong> approved test{approved === 1 ? '' : 's'} out of{' '}
              <strong>{tests.length}</strong> generated definitions.
            </p>
          ) : null}
          {approved === 0 && !loading ? (
            <StatusMessage type="info">
              Approve at least one valid test before running the suite.{' '}
              <Link to={`/projects/${project.id}/tests`}>Go to review</Link>
            </StatusMessage>
          ) : null}
          <button
            className="button"
            type="button"
            onClick={runTests}
            disabled={running || loading || approved === 0}
          >
            {running ? 'Running tests…' : 'Run approved tests'}
          </button>
          <ErrorNotice error={error} />
          {summary ? (
            <div className="result-block">
              <h3>Execution complete</h3>
              <div className="stat-grid stat-grid--four">
                <div className="stat stat--good">
                  <span>{summary.passed}</span>
                  <small>passed</small>
                </div>
                <div className="stat stat--bad">
                  <span>{summary.failed}</span>
                  <small>failed</small>
                </div>
                <div className="stat stat--warn">
                  <span>{summary.error}</span>
                  <small>errors</small>
                </div>
                <div className="stat">
                  <span>{summary.total}</span>
                  <small>executed</small>
                </div>
              </div>
              <p className="muted">
                {summary.invalid} invalid · {summary.skipped} skipped · run{' '}
                <code>{summary.runId}</code>
              </p>
              <Link className="button" to={`/projects/${project.id}/results`}>
                View results →
              </Link>
            </div>
          ) : null}
        </section>

        <aside className="panel panel--soft">
          <h2>Before you run</h2>
          <ul className="plain-list">
            <li>Only approved VALID tests are executed.</li>
            <li>The sample API must be running on port 8080.</li>
            <li>The sample API database is reset before the run.</li>
            <li>Expected and actual status codes are compared.</li>
          </ul>
        </aside>
      </div>
    </div>
  );
}
