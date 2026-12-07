import { describe, it, expect } from 'vitest';
import { extractErrorMessage, parseJsonResponse } from './http';

describe('http response helpers', () => {
  it('returns null for 204 No Content when allowEmpty is true', async () => {
    const res = new Response(null, { status: 204 });
    await expect(parseJsonResponse(res, { allowEmpty: true })).resolves.toBeNull();
  });

  it('throws clear error for empty 200 response when allowEmpty is false', async () => {
    const res = new Response('', { status: 200 });
    await expect(
      parseJsonResponse(res, {
        allowEmpty: false,
        emptyErrorMessage: 'Server returned an empty response during sign in.',
      })
    ).rejects.toThrow('Server returned an empty response during sign in.');
  });

  it('returns null for empty 200 response when allowEmpty is true', async () => {
    const res = new Response('   ', { status: 200 });
    await expect(parseJsonResponse(res, { allowEmpty: true })).resolves.toBeNull();
  });

  it('throws meaningful error when server returns HTML instead of JSON', async () => {
    const res = new Response('<!doctype html><html></html>', {
      status: 200,
      headers: { 'Content-Type': 'text/html; charset=utf-8' },
    });
    await expect(parseJsonResponse(res)).rejects.toThrow(
      'Expected JSON response from server but received text/html (HTTP 200)'
    );
  });

  it('throws meaningful error when JSON is malformed', async () => {
    const res = new Response('{broken', {
      status: 200,
      headers: { 'Content-Type': 'application/json' },
    });
    await expect(parseJsonResponse(res)).rejects.toThrow('Server returned invalid JSON (HTTP 200).');
  });

  it('parses valid JSON response', async () => {
    const res = new Response(JSON.stringify({ ok: true, count: 3 }), {
      status: 200,
      headers: { 'Content-Type': 'application/json' },
    });
    await expect(parseJsonResponse<{ ok: boolean; count: number }>(res)).resolves.toEqual({
      ok: true,
      count: 3,
    });
  });

  it('extracts backend message from JSON, plain text, or HTTP status on non-2xx responses', async () => {
    const jsonErr = new Response(JSON.stringify({ message: 'Invalid credentials' }), {
      status: 401,
      headers: { 'Content-Type': 'application/json' },
    });
    await expect(extractErrorMessage(jsonErr, 'Login failed')).resolves.toBe('Invalid credentials');

    const textErr = new Response('Bad Gateway from upstream', {
      status: 502,
      headers: { 'Content-Type': 'text/plain' },
    });
    await expect(extractErrorMessage(textErr, 'Request failed')).resolves.toBe('Bad Gateway from upstream');

    const htmlErr = new Response('<html>502 Bad Gateway</html>', {
      status: 502,
      statusText: 'Bad Gateway',
      headers: { 'Content-Type': 'text/html' },
    });
    await expect(extractErrorMessage(htmlErr, 'Request failed')).resolves.toBe('Bad Gateway (HTTP 502)');

    const emptyErr = new Response('', { status: 500 });
    await expect(extractErrorMessage(emptyErr, 'Request failed')).resolves.toBe('Request failed (HTTP 500)');
  });
});
