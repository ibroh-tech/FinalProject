import { useEffect, useState } from 'react';
import { Link, useOutletContext } from 'react-router-dom';
import { api } from '../api';
import PageHeader from '../components/PageHeader';
import MethodBadge from '../components/MethodBadge';
import Loading from '../components/Loading';
import StatusMessage from '../components/StatusMessage';
import EmptyState from '../components/EmptyState';

export default function EndpointsPage() {
  const { project } = useOutletContext();
  const [endpoints, setEndpoints] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  async function loadEndpoints() {
    setLoading(true);
    setError('');
    try {
      setEndpoints((await api.listEndpoints(project.id)) || []);
    } catch (loadError) {
      setError(loadError.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadEndpoints();
  }, [project.id]);

  return (
    <div className="stack">
      <PageHeader
        eyebrow="Step 2"
        title="Endpoints"
        description="These are the operations extracted from the uploaded OpenAPI specification."
        actions={
          <button className="button button--ghost" type="button" onClick={loadEndpoints}>
            Refresh
          </button>
        }
      />

      {loading ? <Loading label="Loading endpoints…" /> : null}
      {error ? <StatusMessage type="error">{error}</StatusMessage> : null}
      {!loading && !error && endpoints.length === 0 ? (
        <EmptyState
          title="No endpoints yet"
          description="Upload an OpenAPI specification before generating tests."
          actionLabel="Upload specification"
          actionTo={`/projects/${project.id}/specification`}
        />
      ) : null}

      {!loading && endpoints.length > 0 ? (
        <section className="panel">
          <div className="panel__heading">
            <div>
              <h2>{endpoints.length} operations</h2>
              <p className="muted">Method, path and documented response codes.</p>
            </div>
            <Link className="button button--secondary" to={`/projects/${project.id}/generate`}>
              Generate tests →
            </Link>
          </div>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Method</th>
                  <th>Path</th>
                  <th>Required fields</th>
                  <th>Parameters</th>
                  <th>Responses</th>
                </tr>
              </thead>
              <tbody>
                {endpoints.map((endpoint) => (
                  <tr key={`${endpoint.method}-${endpoint.path}`}>
                    <td>
                      <MethodBadge method={endpoint.method} />
                    </td>
                    <td>
                      <code>{endpoint.path}</code>
                    </td>
                    <td>{endpoint.requiredFields?.join(', ') || '—'}</td>
                    <td>
                      {endpoint.parameters?.length
                        ? endpoint.parameters
                            .map(
                              (parameter) =>
                                `${parameter.name} (${parameter.location}${
                                  parameter.required ? ', required' : ''
                                })`,
                            )
                            .join(', ')
                        : '—'}
                    </td>
                    <td>
                      {endpoint.responseStatuses?.length
                        ? endpoint.responseStatuses.join(' · ')
                        : '—'}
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
