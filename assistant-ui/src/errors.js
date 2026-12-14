const API_HINTS = {
  400: 'Check the submitted values and try again.',
  404: 'The project or test no longer exists. Go back to the project list and reload it.',
  409: 'The backend rejected this change because of the current state. Refresh the page first.',
  429: 'The Gemini free-tier rate limit was reached. Wait about a minute, then retry with fewer endpoints.',
  500: 'The assistant backend failed unexpectedly. Check its log and that PostgreSQL is running.',
  502: 'The AI provider is unavailable right now. Check network access and the Gemini configuration.',
  503: 'A dependency is unavailable. Start PostgreSQL, the sample API and the assistant backend, then retry.',
};

export class ApiError extends Error {
  constructor(message, { status = 0, details = [], hint = '' } = {}) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.details = details;
    this.hint = hint;
  }
}

export function describeError(error) {
  if (!error) {
    return null;
  }
  if (typeof error === 'string') {
    return { message: error, hint: '', details: [], status: 0 };
  }
  const status = error.status || 0;
  return {
    message: error.message || 'Something went wrong.',
    hint: error.hint || API_HINTS[status] || '',
    details: Array.isArray(error.details) ? error.details : [],
    status,
  };
}

export function describeGenerationFailure(failure) {
  const text = (failure || '').toLowerCase();
  if (text.includes('rate limit') || text.includes('429')) {
    return 'Gemini rate limit reached. Wait a minute, then generate again for the remaining endpoints.';
  }
  if (text.includes('api_key')) {
    return 'GEMINI_API_KEY is not configured. Set the environment variable and restart the backend.';
  }
  if (text.includes('503') || text.includes('unavailable') || text.includes('failed after')) {
    return 'The AI provider was unavailable. Check network access and retry.';
  }
  if (
    text.includes('invalid json') ||
    text.includes('not valid json') ||
    text.includes('did not contain text')
  ) {
    return 'The AI response could not be parsed, so this endpoint produced no tests. Retry this endpoint.';
  }
  return '';
}
