import { useEffect, useState } from 'react';
import { Link, Outlet, useParams } from 'react-router-dom';
import { api } from '../api';
import PageHeader from '../components/PageHeader';
import ProjectNav from '../components/ProjectNav';
import Loading from '../components/Loading';
import StatusMessage from '../components/StatusMessage';

export default function ProjectLayout() {
  const { projectId } = useParams();
  const [project, setProject] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    api
      .getProject(projectId)
      .then((data) => {
        if (active) {
          setProject(data);
        }
      })
      .catch((loadError) => {
        if (active) {
          setError(loadError.message);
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
  }, [projectId]);

  if (loading) {
    return <Loading label="Loading project…" />;
  }

  if (error) {
    return (
      <div className="stack">
        <StatusMessage type="error">{error}</StatusMessage>
        <Link className="button button--secondary" to="/">
          Back to projects
        </Link>
      </div>
    );
  }

  return (
    <div className="stack">
      <div>
        <Link className="back-link" to="/">
          ← All projects
        </Link>
        <PageHeader
          eyebrow={`Project #${project.id}`}
          title={project.name}
          description={project.description || 'No project description.'}
        />
      </div>
      <ProjectNav />
      <Outlet context={{ project }} />
    </div>
  );
}
