import { useCallback, useEffect, useState } from 'react';
import { useOutletContext } from 'react-router-dom';
import { api } from '../api';
import PageHeader from '../components/PageHeader';
import Loading from '../components/Loading';
import ErrorNotice from '../components/ErrorNotice';
import EmptyState from '../components/EmptyState';

const APPROACH_ORDER = ['MANUAL', 'CLOUD_AI', 'LOCAL_AI'];
const APPROACH_LABELS = {
  MANUAL: 'Manual suite',
  CLOUD_AI: 'Gemini (cloud AI)',
  LOCAL_AI: 'Local model',
};

function approachLabel(approach) {
  return APPROACH_LABELS[approach] || approach;
}

function formatPercent(value) {
  return typeof value === 'number' && Number.isFinite(value) ? `${value}%` : 'n/a';
}

function formatDate(value) {
  return value ? new Date(value).toLocaleString() : '—';
}

function defectRate(report) {
  if (typeof report.defectsDetected !== 'number' || !report.defectsTotal) {
    return null;
  }
  return Math.round((100 * report.defectsDetected * 100) / report.defectsTotal) / 100;
}

function percentOf(covered, total) {
  if (typeof covered !== 'number' || typeof total !== 'number' || total === 0) {
    return null;
  }
  return Math.round((100 * covered * 100) / total) / 100;
}

function sortReports(reports) {
  return [...reports].sort(
    (first, second) =>
      APPROACH_ORDER.indexOf(first.approach) - APPROACH_ORDER.indexOf(second.approach),
  );
}

function MetricBar({ name, value, tone = 'accent' }) {
  const hasValue = typeof value === 'number' && Number.isFinite(value);
  const width = hasValue ? Math.max(0, Math.min(100, value)) : 0;
  return (
    <div className="bar-row">
      <span className="bar-row__label">{name}</span>
      <span className="bar-track">
        <span className={`bar-fill bar-fill--${tone}`} style={{ width: `${width}%` }} />
      </span>
      <span className="bar-row__value">{hasValue ? `${value}%` : 'n/a'}</span>
    </div>
  );
}

export default function EvaluationPage() {
  const { project } = useOutletContext();
  const [reports, setReports] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const loadEvaluation = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setReports(sortReports((await api.getEvaluation(project.id)) || []));
    } catch (loadError) {
      setError(loadError);
    } finally {
      setLoading(false);
    }
  }, [project.id]);

  useEffect(() => {
    loadEvaluation();
  }, [loadEvaluation]);

  const rows = [
    {
      name: 'Line coverage',
      render: (report) =>
        `${formatPercent(report.lineCoverage)} (${report.lineCovered}/${report.lineCovered + report.lineMissed})`,
    },
    {
      name: 'Branch coverage',
      render: (report) =>
        `${formatPercent(report.branchCoverage)} (${report.branchCovered}/${report.branchCovered + report.branchMissed})`,
    },
    {
      name: 'Mutation score (PIT)',
      render: (report) =>
        report.mutationScore == null
          ? 'n/a — not measured'
          : `${formatPercent(report.mutationScore)} (${report.mutationKilled}/${report.mutationTotal} killed)`,
    },
    {
      name: 'Defects detected',
      render: (report) =>
        report.defectsDetected == null
          ? 'n/a — no defect run'
          : `${report.defectsDetected}/${report.defectsTotal} (${formatPercent(defectRate(report))})`,
    },
    {
      name: 'Validity rate',
      render: (report) =>
        report.validityRate == null
          ? 'n/a — no generated tests'
          : `${formatPercent(report.validityRate)} (${report.validTests}/${report.generatedTests} valid)`,
    },
    {
      name: 'Recorded at',
      render: (report) => formatDate(report.createdAt),
    },
  ];

  const coverageTotal = (report) => report.lineCovered + report.lineMissed;
  const averageLine = percentOf(
    reports.reduce((sum, report) => sum + report.lineCovered, 0),
    reports.reduce((sum, report) => sum + coverageTotal(report), 0),
  );

  return (
    <div className="stack">
      <PageHeader
        eyebrow="Step 7"
        title="Evaluation"
        description="Coverage, mutation, defect detection and test validity per approach. Metrics that were not measured for an approach show n/a instead of a guessed value."
        actions={
          <button
            className="button button--secondary"
            type="button"
            onClick={loadEvaluation}
            disabled={loading}
          >
            {loading ? 'Refreshing…' : 'Refresh'}
          </button>
        }
      />

      {loading && reports.length === 0 ? <Loading label="Loading evaluation reports…" /> : null}
      <ErrorNotice error={error} onRetry={loadEvaluation} />

      {!loading && !error && reports.length === 0 ? (
        <EmptyState
          title="No evaluation reports yet"
          description="Run scripts/run-coverage.sh for coverage, then POST the PIT and defect numbers to /api/projects/{id}/evaluation. Reports are stored per approach."
        />
      ) : null}

      {reports.length > 0 ? (
        <>
          <section className="panel" aria-busy={loading}>
            <div className="panel__heading panel__heading--wrap">
              <div>
                <h2>Coverage and effectiveness</h2>
                <p className="muted">
                  Project #{project.id} · {reports.length} report
                  {reports.length === 1 ? '' : 's'} · average line coverage{' '}
                  {formatPercent(averageLine)}
                </p>
              </div>
            </div>

            <div className="chart-grid">
              <div className="chart">
                <h3>Coverage</h3>
                {reports.map((report) => (
                  <div className="chart__group" key={`coverage-${report.id}`}>
                    <p className="chart__title">{approachLabel(report.approach)}</p>
                    <MetricBar name="Line" value={report.lineCoverage} tone="accent" />
                    <MetricBar name="Branch" value={report.branchCoverage} tone="good" />
                  </div>
                ))}
              </div>

              <div className="chart">
                <h3>Mutation, defects and validity</h3>
                {reports.map((report) => (
                  <div className="chart__group" key={`effectiveness-${report.id}`}>
                    <p className="chart__title">{approachLabel(report.approach)}</p>
                    <MetricBar name="Mutation" value={report.mutationScore} tone="warn" />
                    <MetricBar name="Defects" value={defectRate(report)} tone="bad" />
                    <MetricBar name="Validity" value={report.validityRate} tone="good" />
                  </div>
                ))}
              </div>
            </div>
          </section>

          <section className="panel">
            <div className="panel__heading">
              <h2>Comparison table</h2>
            </div>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Metric</th>
                    {reports.map((report) => (
                      <th key={`head-${report.id}`}>{approachLabel(report.approach)}</th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {rows.map((row) => (
                    <tr key={row.name}>
                      <td>
                        <strong>{row.name}</strong>
                      </td>
                      {reports.map((report) => (
                        <td key={`${row.name}-${report.id}`}>{row.render(report)}</td>
                      ))}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <p className="muted small-note">
              Validity rate is the share of generated definitions that passed validation. The
              mutation score is PIT kills ÷ generated mutations. Defects detected counts the
              controlled defects in <code>docs/defects/</code> that the suite failed on.
            </p>
          </section>

          <section className="panel panel--soft">
            <h2>How these numbers are recorded</h2>
            <p className="muted">
              The dashboard only reads reports; measurement stays in the scripts and backend.
            </p>
            <ul className="plain-list">
              <li>
                Coverage: <code>scripts/run-coverage.sh</code> starts the sample API with the JaCoCo
                agent and posts both suites.
              </li>
              <li>
                Mutation: the PIT profile in <code>sample-api</code> reports kills per service class.
              </li>
              <li>
                Defects: <code>scripts/run-defects.sh</code> applies each patch, runs a suite and
                reverts it.
              </li>
            </ul>
            <pre>{`# store or replace one approach report
curl -X POST http://localhost:8081/api/projects/${project.id}/evaluation \\
  -H "Content-Type: application/json" \\
  -d '{"approach":"MANUAL",
       "lineCovered":327,"lineMissed":20,
       "branchCovered":37,"branchMissed":10,
       "mutationKilled":43,"mutationTotal":48,
       "defectsDetected":6,"defectsTotal":6}'`}</pre>
          </section>
        </>
      ) : null}
    </div>
  );
}
