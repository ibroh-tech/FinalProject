import { Link } from 'react-router-dom';

export default function EmptyState({ title, description, actionLabel, actionTo }) {
  return (
    <div className="empty-state">
      <h3>{title}</h3>
      {description ? <p>{description}</p> : null}
      {actionLabel && actionTo ? (
        <Link className="button button--secondary" to={actionTo}>
          {actionLabel}
        </Link>
      ) : null}
    </div>
  );
}
