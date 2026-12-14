import { BrowserRouter, Link, Navigate, Route, Routes } from 'react-router-dom';
import Layout from './components/Layout';
import ProjectsPage from './pages/ProjectsPage';
import ProjectLayout from './pages/ProjectLayout';
import SpecificationPage from './pages/SpecificationPage';
import EndpointsPage from './pages/EndpointsPage';
import GeneratePage from './pages/GeneratePage';
import TestsPage from './pages/TestsPage';
import RunPage from './pages/RunPage';
import ResultsPage from './pages/ResultsPage';
import EvaluationPage from './pages/EvaluationPage';

function NotFound() {
  return (
    <div className="panel">
      <h1>Page not found</h1>
      <p className="muted">The page you requested does not exist.</p>
      <Link className="button" to="/">
        Back to projects
      </Link>
    </div>
  );
}

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<Layout />}>
          <Route index element={<ProjectsPage />} />
          <Route path="projects/:projectId" element={<ProjectLayout />}>
            <Route index element={<Navigate to="specification" replace />} />
            <Route path="specification" element={<SpecificationPage />} />
            <Route path="endpoints" element={<EndpointsPage />} />
            <Route path="generate" element={<GeneratePage />} />
            <Route path="tests" element={<TestsPage />} />
            <Route path="run" element={<RunPage />} />
            <Route path="results" element={<ResultsPage />} />
            <Route path="evaluation" element={<EvaluationPage />} />
          </Route>
          <Route path="*" element={<NotFound />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}
