import { NavLink } from 'react-router-dom';

const STEPS = [
  { to: 'specification', label: 'Specification' },
  { to: 'endpoints', label: 'Endpoints' },
  { to: 'generate', label: 'Generate' },
  { to: 'tests', label: 'Review' },
  { to: 'run', label: 'Run' },
  { to: 'results', label: 'Results' },
  { to: 'evaluation', label: 'Evaluation' },
];

export default function ProjectNav() {
  return (
    <nav className="project-nav" aria-label="Project workflow">
      {STEPS.map((step, index) => (
        <NavLink
          key={step.to}
          to={step.to}
          className={({ isActive }) =>
            `project-nav__step${isActive ? ' project-nav__step--active' : ''}`
          }
        >
          <span className="project-nav__number">{index + 1}</span>
          {step.label}
        </NavLink>
      ))}
    </nav>
  );
}
