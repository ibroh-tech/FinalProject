import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api';
import PageHeader from '../components/PageHeader';
import ErrorNotice from '../components/ErrorNotice';
import Loading from '../components/Loading';
import EmptyState from '../components/EmptyState';

function formatDate(value) {
  return value ? new Date(value).toLocaleString() : '—';
}

export default function ProjectsPage() {
  const navigate = useNavigate();
  const [projects, setProjects] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [creating, setCreating] = useState(false);
  const [createError, setCreateError] = useState('');

  async function loadProjects() {
    setLoading(true);
    setLoadError('');
    try {
      setProjects((await api.listProjects()) || []);
    } catch (error) {
      setLoadError(error);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadProjects();
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    if (!name.trim()) {
      setCreateError('Give the project a name first.');
      return;
    }
    if (name.trim().length < 3) {
      setCreateError('Use at least 3 characters for the project name.');
      return;
    }
    setCreating(true);
    setCreateError('');
    try {
      const project = await api.createProject({
        name: name.trim(),
        description: description.trim() || null,
      });
      navigate(`/projects/${project.id}/specification`);
    } catch (error) {
      setCreateError(error);
    } finally {
      setCreating(false);
    }
  }

  return (
    <div className="stack">
      <PageHeader
        eyebrow="Workspace"
        title="Projects"
        description="Create a project, upload an OpenAPI specification, then review, run and inspect AI-generated tests."
      />

      <div className="split">
        <section className="panel">
          <div className="panel__heading">
            <div>
              <h2>Your projects</h2>
              <p className="muted">{projects.length} project{projects.length === 1 ? '' : 's'}</p>
            </div>
            <button className="button button--ghost" type="button" onClick={loadProjects}>
              Refresh
            </button>
          </div>

          <ErrorNotice error={loadError} onRetry={loadProjects} />
          {loading ? <Loading label="Loading projects…" /> : null}
          {!loading && !loadError && projects.length === 0 ? (
            <EmptyState
              title="No projects yet"
              description="Create the first project using the form on the right."
            />
          ) : null}
          {!loading && projects.length > 0 ? (
            <div className="project-list">
              {projects.map((project) => (
                <Link
                  className="project-card"
                  key={project.id}
                  to={`/projects/${project.id}/specification`}
                >
                  <div className="project-card__top">
                    <h3>{project.name}</h3>
                    <span className="project-id">#{project.id}</span>
                  </div>
                  <p>{project.description || 'No description'}</p>
                  <small>Created {formatDate(project.createdAt)}</small>
                </Link>
              ))}
            </div>
          ) : null}
        </section>

        <section className="panel panel--accent">
          <h2>New project</h2>
          <p className="muted">
            A project owns one specification, its endpoints, generated tests and execution history.
          </p>
          <form className="form" onSubmit={handleCreate}>
            <label>
              Project name
              <input
                value={name}
                maxLength={120}
                onChange={(event) => setName(event.target.value)}
                placeholder="Sample API evaluation"
                required
              />
            </label>
            <label>
              Description <span className="optional">(optional)</span>
              <textarea
                value={description}
                maxLength={500}
                onChange={(event) => setDescription(event.target.value)}
                placeholder="What is this project testing?"
                rows={3}
              />
            </label>
            <ErrorNotice error={createError} />
            <button className="button" type="submit" disabled={creating}>
              {creating ? 'Creating…' : 'Create project'}
            </button>
          </form>
        </section>
      </div>
    </div>
  );
}
