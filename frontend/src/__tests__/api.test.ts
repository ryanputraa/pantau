import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError, api, setToken } from '../lib/api'

function respond(status: number, body?: unknown) {
  return new Response(body === undefined ? null : JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

describe('api', () => {
  const fetchMock = vi.fn()

  beforeEach(() => {
    vi.stubGlobal('fetch', fetchMock)
    localStorage.clear()
  })
  afterEach(() => {
    vi.unstubAllGlobals()
    fetchMock.mockReset()
  })

  it('sends the admin token only on admin calls', async () => {
    setToken('secret')
    fetchMock.mockImplementation(async () => respond(200, []))
    await api.monitors()
    await api.status()
    const adminHeaders = fetchMock.mock.calls[0][1].headers as Headers
    const publicHeaders = fetchMock.mock.calls[1][1].headers as Headers
    expect(adminHeaders.get('Authorization')).toBe('Bearer secret')
    expect(publicHeaders.get('Authorization')).toBeNull()
  })

  it('posts JSON when creating a monitor', async () => {
    fetchMock.mockResolvedValue(respond(201, { id: 1 }))
    await api.createMonitor({ name: 'Site', type: 'HTTP', target: 'https://example.com' })
    const [path, init] = fetchMock.mock.calls[0]
    expect(path).toBe('/api/monitors')
    expect(init.method).toBe('POST')
    expect((init.headers as Headers).get('Content-Type')).toBe('application/json')
    expect(JSON.parse(init.body)).toEqual({ name: 'Site', type: 'HTTP', target: 'https://example.com' })
  })

  it('turns error responses into ApiError with field messages', async () => {
    fetchMock.mockResolvedValue(respond(400, { error: 'invalid monitor', fields: { target: 'use a full URL' } }))
    const error = await api.createMonitor({ name: 'x', type: 'HTTP', target: 'x' }).catch((e) => e)
    expect(error).toBeInstanceOf(ApiError)
    expect(error.status).toBe(400)
    expect(error.fields).toEqual({ target: 'use a full URL' })
  })

  it('handles empty 204 responses', async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 204 }))
    await expect(api.deleteMonitor(3)).resolves.toBeUndefined()
    expect(fetchMock.mock.calls[0][0]).toBe('/api/monitors/3')
  })

  it('escapes slugs in the path', async () => {
    fetchMock.mockResolvedValue(respond(200, {}))
    await api.monitorDetail('a/b')
    expect(fetchMock.mock.calls[0][0]).toBe('/api/status/a%2Fb')
  })
})
