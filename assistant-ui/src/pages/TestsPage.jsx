import { useEffect, useMemo, useState } from 'react';
import { Link, useOutletContext } from 'react-router-dom';
import { api } from '../api';
import PageHeader from '../components/PageHeader';
import MethodBadge from '../components/MethodBadge';
import Loading from '../components/Loading';
import StatusMessage from '../components/StatusMessage';
import ErrorNotice from '../components/ErrorNotice';
import EmptyState from '../components/EmptyState';

const FILTERS = ['ALL', 'PENDING', 'APPROVED', 'REJECTED'];

function badgeClass(value) {
  return `badge badge--${(value || '').toLowerCase()}`;
}

export default function TestsPage() {
  const { project } = useOutletContext();
  const [tests, setTests] = useState([]);
  const [filter, setFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [reviewingId, setReviewingId] = useState(null);

  async function loadTests() {
    setLoading(true);
    setError('');
    try {
      setTests((await api.listTests(project.id)) || []);
    } catch (loadError) {
      setError(loadError);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadTests();
  }, [project.id]);

  const counts = useMemo(
    () =>
      tests.reduce(
        (accumulator, test) => {
          accumulator.all += 1;
          accumulator[test.reviewStatus] = (accumulator[test.reviewStatus] || 0) + 1;
          return accumulator;
        },
        { all: 0, PENDING: 0, APPROVED: 0, REJECTED: 0 },
      ),
    [tests],
  );

  const visibleTests = useMemo(
    () => (filter === 'ALL' ? tests : tests.filter((test) => test.reviewStatus === filter)),
    [tests, filter],
  );

  async function review(test, reviewStatus) {
    setReviewingId(test.id);
    setError('');
    setNotice('');
    try {
      const updated = await api.reviewTest(test.id, reviewStatus);
      setTests((current) => current.map((item) => (item.id === updated.id ? updated : item)));
      setNotice(`${updated.testName} ${reviewStatus.toLowerCase()}.`);
    } catch (reviewError) {
      setError(reviewError);
    } finally {
      setReviewingId(null);
    }
  }

  return (
    <div className="stack">
      <PageHeader
        eyebrow="Step 4"
        title="Review tests"
        description="Approve only the tests you trust. Invalid definitions cannot be approved; every decision is stored by the backend."
        actions={
          <Link className="button button--secondary" to={`/projects/${project.id}/run`}>
            Run approved tests →
          </Link>
        }
      />

      {loading ? <Loading label="Loading tests…" /> : null}
      <ErrorNotice error={error} onRetry={loadTests} />
      {notice ? <StatusMessage type="success">{notice}</StatusMessage> : null}
      {!loading && !error && tests.length === 0 ? (
        <EmptyState
          title="No tests yet"
          description="Generate tests for this project first."
          actionLabel="Generate tests"
          actionTo={`/projects/${project.id}/generate`}
        />
      ) : null}

      {tests.length > 0 ? (
        <section className="panel" aria-busy={loading}>
          <div className="panel__heading panel__heading--wrap">
            <div>
              <h2>Test definitions</h2>
              <p className="muted">
                {counts.APPROVED} approved · {counts.PENDING} pending · {counts.REJECTED} rejected
              </p>
            </div>
            <div className="filter-row" role="group" aria-label="Filter tests">
              {FILTERS.map((option) => (
                <button
                  key={option}
                  className={`filter${filter === option ? ' filter--active' : ''}`}
                  type="button"
                  onClick={() => setFilter(option)}
                >
                  {option === 'ALL' ? 'All' : option.toLowerCase()} (
                  {option === 'ALL' ? counts.all : counts[option] || 0})
                </button>
              ))}
            </div>
          </div>

          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Test</th>
                  <th>Request</th>
                  <th>Validation</th>
                  <th>Review</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {visibleTests.map((test) => (
                  <tr key={test.id}>
                    <td>
                      <strong>{test.testName}</strong>
                      <div className="row-meta">
                        <span className={badgeClass(test.category)}>{test.category}</span>
                        <span className="muted">#{test.id}</span>
                      </div>
                      <details>
                        <summary>Definition JSON</summary>
                        <pre>{JSON.stringify(test.definition, null, 2)}</pre>
                      </details>
                    </td>
                    <td>
                      <MethodBadge method={test.method} />
                      <code>{test.endpoint}</code>
                    </td>
                    <td>
                      <span className={badgeClass(test.validationStatus)}>
                        {test.validationStatus}
                      </span>
                      {test.validationReason ? (
                        <p className="small-error">{test.validationReason}</p>
                      ) : null}
                    </td>
                    <td>
                      <span className={badgeClass(test.reviewStatus)}>{test.reviewStatus}</span>
                    </td>
                    <td>
                      {test.reviewStatus === 'PENDING' ? (
                        <div className="button-row button-row--compact">
                          <button
                            className="button button--small"
                            type="button"
                            disabled={reviewingId === test.id || test.validationStatus !== 'VALID'}
                            title={
                              test.validationStatus !== 'VALID'
                                ? 'Only VALID tests can be approved'
                                : 'Approve this test'
                            }
                            onClick={() => review(test, 'APPROVED')}
                          >
                            Approve
                          </button>
                          <button
                            className="button button--small button--danger"
                            type="button"
                            disabled={reviewingId === test.id}
                            onClick={() => review(test, 'REJECTED')}
                          >
                            Reject
                          </button>
                        </div>
                      ) : (
                        <span className="muted">Reviewed</span>
                      )}
                    </td>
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
