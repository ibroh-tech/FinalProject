import { ApiError } from './errors';

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081').replace(
  /\/$/,
  '',
);

async function request(path, options = {}) {
  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...options,
      headers: {
        'Content-Type': 'application/json',
        ...(options.headers || {}),
      },
    });
  } catch {
    throw new ApiError(
      `Could not reach the assistant API at ${API_BASE_URL}. Is the backend running?`,
      { hint: 'Start assistant-backend with ./mvnw spring-boot:run and reload this page.' },
    );
  }

  const text = await response.text();
  let payload = null;
  if (text) {
    try {
      payload = JSON.parse(text);
    } catch {
      payload = text;
    }
  }

  if (!response.ok) {
    const message =
      (payload && (payload.message || payload.error || payload.detail)) ||
      (typeof payload === 'string' ? payload : `Request failed with status ${response.status}`);
    throw new ApiError(message, {
      status: response.status,
      details: (payload && payload.details) || [],
    });
  }

  return payload;
}

export const api = {
  listProjects: () => request('/api/projects'),
  getProject: (projectId) => request(`/api/projects/${projectId}`),
  createProject: (project) =>
    request('/api/projects', {
      method: 'POST',
      body: JSON.stringify(project),
    }),
  uploadSpecification: (projectId, specification) =>
    request(`/api/projects/${projectId}/specification`, {
      method: 'POST',
      body: specification,
    }),
  listEndpoints: (projectId) => request(`/api/projects/${projectId}/endpoints`),
  generate: (projectId) =>
    request(`/api/projects/${projectId}/generate`, {
      method: 'POST',
    }),
  listTests: (projectId) => request(`/api/projects/${projectId}/tests`),
  reviewTest: (testId, reviewStatus) =>
    request(`/api/tests/${testId}/review`, {
      method: 'PUT',
      body: JSON.stringify({ reviewStatus }),
    }),
  execute: (projectId) =>
    request(`/api/projects/${projectId}/execute`, {
      method: 'POST',
    }),
  listResults: (projectId) => request(`/api/projects/${projectId}/results`),
  getEvaluation: (projectId) => request(`/api/projects/${projectId}/evaluation`),
};

export { API_BASE_URL };
