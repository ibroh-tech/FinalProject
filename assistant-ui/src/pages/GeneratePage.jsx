import { useState } from 'react';
import { Link, useOutletContext } from 'react-router-dom';
import { api } from '../api';
import PageHeader from '../components/PageHeader';
import StatusMessage from '../components/StatusMessage';
import ErrorNotice from '../components/ErrorNotice';
import { describeGenerationFailure } from '../errors';

function failureHints(failures) {
  return [...new Set((failures || []).map(describeGenerationFailure).filter(Boolean))];
}

export default function GeneratePage() {
  const { project } = useOutletContext();
  const [summary, setSummary] = useState(null);
  const [generating, setGenerating] = useState(false);
  const [error, setError] = useState('');

  async function generate() {
    setGenerating(true);
    setError('');
    setSummary(null);
    try {
      setSummary(await api.generate(project.id));
    } catch (generateError) {
      setError(generateError);
    } finally {
      setGenerating(false);
    }
  }

  return (
    <div className="stack">
      <PageHeader
        eyebrow="Step 3"
        title="Generate tests"
        description="Ask Gemini to propose tests for every extracted endpoint. This can take a minute on the free tier."
      />

      <div className="split">
        <section className="panel" aria-busy={generating}>
          <h2>Run generation</h2>
          <p className="muted">
            The backend sends one prompt per endpoint, validates every returned definition, and
            stores invalid or duplicate definitions with a reason. Nothing is executed here.
          </p>
          <button className="button" type="button" onClick={generate} disabled={generating}>
            {generating ? 'Generating… please wait' : 'Generate tests for this project'}
          </button>
          <ErrorNotice error={error} />
          {summary ? (
            <div className="result-block">
              <h3>Generation summary</h3>
              <div className="stat-grid stat-grid--four">
                <div className="stat">
                  <span>{summary.endpointCount}</span>
                  <small>endpoints</small>
                </div>
                <div className="stat">
                  <span>{summary.generatedCount}</span>
                  <small>definitions</small>
                </div>
                <div className="stat stat--good">
                  <span>{summary.validCount}</span>
                  <small>valid</small>
                </div>
                <div className="stat stat--bad">
                  <span>{summary.invalidCount}</span>
                  <small>invalid</small>
                </div>
              </div>
              {summary.failures?.length ? (
                <StatusMessage type="error">
                  <strong>{summary.failures.length} endpoint generation(s) failed.</strong>
                  <ul>
                    {summary.failures.map((failure, index) => (
                      <li key={`${index}-${failure}`}>{failure}</li>
                    ))}
                  </ul>
                  {failureHints(summary.failures).map((hint) => (
                    <p className="status__hint" key={hint}>
                      {hint}
                    </p>
                  ))}
                </StatusMessage>
              ) : (
                <StatusMessage type="success">
                  All endpoints generated without a transport failure.
                </StatusMessage>
              )}
              <Link className="button" to={`/projects/${project.id}/tests`}>
                Review generated tests →
              </Link>
            </div>
          ) : null}
        </section>

        <aside className="panel panel--soft">
          <h2>What happens next</h2>
          <p>
            Generation only creates test definitions. A human must approve each valid test before
            it can be executed.
          </p>
          <p className="muted">
            If an endpoint fails because of a rate limit or transient provider error, the failure is
            listed above and the existing tests are kept.
          </p>
        </aside>
      </div>
    </div>
  );
}
