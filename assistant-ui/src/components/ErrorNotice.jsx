import { describeError } from '../errors';

/**
 * Renders an API failure as a readable message plus an actionable hint, instead of a raw
 * "Request failed with status 500".
 */
export default function ErrorNotice({ error, onRetry, retryLabel = 'Try again' }) {
  const info = describeError(error);
  if (!info) {
    return null;
  }

  return (
    <div className="status status--error" role="alert">
      <strong>{info.message}</strong>
      {info.details.length > 0 ? (
        <ul>
          {info.details.map((detail) => (
            <li key={detail}>{detail}</li>
          ))}
        </ul>
      ) : null}
      {info.hint ? <p className="status__hint">{info.hint}</p> : null}
      {onRetry ? (
        <button className="button button--small button--ghost" type="button" onClick={onRetry}>
          {retryLabel}
        </button>
      ) : null}
    </div>
  );
}
