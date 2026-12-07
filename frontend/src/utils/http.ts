export interface ParseJsonOptions {
  allowEmpty?: boolean;
  emptyErrorMessage?: string;
}

const readResponseBodyText = async (response: Response): Promise<string | null> => {
  if (typeof response.text === 'function') {
    return response.text();
  }
  return null;
};

const getContentType = (response: Response): string => {
  return response.headers?.get?.('content-type') ?? '';
};

const isJsonContentType = (contentType: string): boolean => {
  if (!contentType) {
    return true;
  }
  const normalized = contentType.toLowerCase();
  return normalized.includes('application/json') || normalized.includes('+json');
};

const extractMessageFromJson = (payload: unknown): string | null => {
  if (!payload || typeof payload !== 'object') {
    return null;
  }
  const record = payload as Record<string, unknown>;
  if (typeof record.message === 'string' && record.message.trim()) {
    return record.message.trim();
  }
  if (typeof record.error === 'string' && record.error.trim()) {
    return record.error.trim();
  }
  return null;
};

/**
 * Safely parses a Response body as JSON after checking HTTP status, empty body,
 * and Content-Type, avoiding raw "Unexpected end of JSON input" errors.
 */
export const parseJsonResponse = async <T = unknown>(
  response: Response,
  options: ParseJsonOptions = {}
): Promise<T> => {
  const {
    allowEmpty = true,
    emptyErrorMessage = 'Server returned an empty response. Please verify the API configuration.',
  } = options;

  if (response.status === 204 || response.status === 205) {
    if (!allowEmpty) {
      throw new Error(emptyErrorMessage);
    }
    return null as T;
  }

  const text = await readResponseBodyText(response);
  if (text === null) {
    if (typeof response.json === 'function') {
      return (await response.json()) as T;
    }
    if (!allowEmpty) {
      throw new Error(emptyErrorMessage);
    }
    return null as T;
  }

  const trimmed = text.trim();
  if (!trimmed) {
    if (!allowEmpty) {
      throw new Error(emptyErrorMessage);
    }
    return null as T;
  }

  const contentType = getContentType(response);
  const mediaType = contentType ? contentType.split(';')[0].trim().toLowerCase() : '';
  if (mediaType === 'text/html' || mediaType === 'application/xhtml+xml') {
    throw new Error(
      `Expected JSON response from server but received ${mediaType} (HTTP ${response.status}). Please verify API configuration.`
    );
  }

  try {
    return JSON.parse(trimmed) as T;
  } catch {
    if (contentType && !isJsonContentType(contentType)) {
      throw new Error(
        `Expected JSON response from server but received ${mediaType} (HTTP ${response.status}). Please verify API configuration.`
      );
    }
    throw new Error(`Server returned invalid JSON (HTTP ${response.status}).`);
  }
};

/**
 * Extracts a meaningful error message from a non-2xx Response without failing on
 * empty, plain-text, or HTML error bodies.
 */
export const extractErrorMessage = async (
  response: Response,
  fallbackMessage = 'Request failed'
): Promise<string> => {
  const text = await readResponseBodyText(response);

  if (text === null) {
    if (typeof response.json === 'function') {
      const payload = await response.json().catch(() => null);
      const message = extractMessageFromJson(payload);
      if (message) {
        return message;
      }
    }
  } else {
    const trimmed = text.trim();
    if (trimmed) {
      const contentType = getContentType(response);
      if (isJsonContentType(contentType) || trimmed.startsWith('{') || trimmed.startsWith('[')) {
        try {
          const parsed = JSON.parse(trimmed);
          const message = extractMessageFromJson(parsed);
          if (message) {
            return message;
          }
        } catch {
          // Fall through to plain-text / status fallback
        }
      } else if (!trimmed.startsWith('<') && trimmed.length <= 200) {
        return trimmed;
      }
    }
  }

  if (response.statusText && response.statusText.trim()) {
    return response.status ? `${response.statusText} (HTTP ${response.status})` : response.statusText;
  }
  if (response.status) {
    return `${fallbackMessage} (HTTP ${response.status})`;
  }
  return fallbackMessage;
};
