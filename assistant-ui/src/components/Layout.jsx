import { Link, Outlet } from 'react-router-dom';
import { API_BASE_URL } from '../api';

export default function Layout() {
  return (
    <div className="app-shell">
      <header className="app-header">
        <div className="app-header__inner">
          <Link className="brand" to="/">
            <span className="brand__mark">AT</span>
            <span>
              <strong>AI Testing Assistant</strong>
              <small>OpenAPI → tests → results</small>
            </span>
          </Link>
          <span className="api-label" title={API_BASE_URL}>
            API · {API_BASE_URL.replace(/^https?:\/\//, '')}
          </span>
        </div>
      </header>
      <main className="app-main">
        <Outlet />
      </main>
      <footer className="app-footer">
        Dissertation project · manual and Gemini-generated API tests
      </footer>
    </div>
  );
}
