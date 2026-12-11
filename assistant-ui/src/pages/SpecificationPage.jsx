import { useState } from 'react';
import { Link, useOutletContext } from 'react-router-dom';
import { api } from '../api';
import PageHeader from '../components/PageHeader';
import StatusMessage from '../components/StatusMessage';

function readPreview(text) {
  const parsed = JSON.parse(text);
  const paths = parsed && parsed.paths ? Object.keys(parsed.paths) : [];
  return {
    title: parsed?.info?.title || 'Untitled specification',
    version: parsed?.info?.version || 'unknown version',
    pathCount: paths.length,
  };
}

export default function SpecificationPage() {
  const { project } = useOutletContext();
  const [fileName, setFileName] = useState('');
  const [specification, setSpecification] = useState('');
  const [preview, setPreview] = useState(null);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState('');
  const [uploaded, setUploaded] = useState(null);

  async function handleFile(event) {
    const file = event.target.files?.[0];
    setUploaded(null);
    setError('');
    if (!file) {
      setFileName('');
      setSpecification('');
      setPreview(null);
      return;
    }
    setFileName(file.name);
    try {
      const text = await file.text();
      const nextPreview = readPreview(text);
      setSpecification(text);
      setPreview(nextPreview);
    } catch {
      setSpecification('');
      setPreview(null);
      setError('That file is not valid JSON. Choose an OpenAPI JSON document.');
    }
  }

  async function upload(event) {
    event.preventDefault();
    if (!specification) {
      setError('Choose a JSON specification first.');
      return;
    }
    setUploading(true);
    setError('');
    try {
      const result = await api.uploadSpecification(project.id, specification);
      setUploaded(result);
    } catch (uploadError) {
      setError(uploadError.message);
    } finally {
      setUploading(false);
    }
  }

  return (
    <div className="stack">
      <PageHeader
        eyebrow="Step 1"
        title="Upload specification"
        description="Upload the OpenAPI JSON document the assistant should analyse. Uploading again replaces the current endpoint set."
      />

      <div className="split">
        <form className="panel" onSubmit={upload}>
          <h2>OpenAPI document</h2>
          <p className="muted">
            Use the generated <code>docs/openapi.json</code> or any OpenAPI 3.x JSON file.
          </p>
          <label className="file-picker">
            <span>{fileName || 'Choose an OpenAPI JSON file'}</span>
            <input type="file" accept=".json,application/json" onChange={handleFile} />
          </label>

          {preview ? (
            <div className="preview">
              <strong>{preview.title}</strong>
              <span>
                {preview.version} · {preview.pathCount} path{preview.pathCount === 1 ? '' : 's'}
              </span>
            </div>
          ) : null}

          {error ? <StatusMessage type="error">{error}</StatusMessage> : null}
          {uploaded ? (
            <StatusMessage type="success">
              Specification uploaded. The project now has {uploaded.endpointCount} endpoints.
            </StatusMessage>
          ) : null}

          <div className="button-row">
            <button className="button" type="submit" disabled={!specification || uploading}>
              {uploading ? 'Uploading…' : 'Upload specification'}
            </button>
            {uploaded ? (
              <Link
                className="button button--secondary"
                to={`/projects/${project.id}/endpoints`}
              >
                Browse endpoints
              </Link>
            ) : null}
          </div>
        </form>

        <aside className="panel panel--soft">
          <h2>Workflow</h2>
          <ol className="workflow-list">
            <li>Upload the OpenAPI JSON.</li>
            <li>Check the extracted endpoints.</li>
            <li>Generate one batch of tests per endpoint.</li>
            <li>Approve or reject each valid test.</li>
            <li>Execute approved tests against the sample API.</li>
            <li>Inspect the result table.</li>
          </ol>
          <p className="muted">
            The browser only calls the assistant REST API. Validation and execution stay in the
            backend.
          </p>
        </aside>
      </div>
    </div>
  );
}
