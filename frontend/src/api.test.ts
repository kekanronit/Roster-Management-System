import { afterEach, describe, expect, it, vi } from 'vitest'
import { request } from './api'

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('API request errors', () => {
  it('preserves a plain-text server error as an ApiError message', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        new Response('Invalid CORS request', {
          status: 403,
          headers: { 'Content-Type': 'text/plain' },
        }),
      ),
    )

    await expect(request('/rosters/2026/12')).rejects.toMatchObject({
      name: 'ApiError',
      message: 'Invalid CORS request',
      status: 403,
    })
  })
})
