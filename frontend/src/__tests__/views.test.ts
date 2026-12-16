import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { RouterLinkStub, flushPromises, mount } from '@vue/test-utils'
import StatusView from '../views/StatusView.vue'
import MonitorView from '../views/MonitorView.vue'
import AdminView from '../views/AdminView.vue'
import IncidentList from '../components/IncidentList.vue'
import { setToken } from '../lib/api'
import type { Monitor, MonitorStatus, StatusPage } from '../lib/types'

const global = { stubs: { RouterLink: RouterLinkStub } }

function respond(status: number, body?: unknown) {
  return new Response(body === undefined ? null : JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

const day = (date: string) => ({ date, uptime: 1, checks: 1440, incidents: 0 })

const api: MonitorStatus = {
  name: 'Public API',
  slug: 'public-api',
  state: 'UP',
  lastCheckedAt: new Date().toISOString(),
  uptime24h: 1,
  uptime30d: 0.9995,
  uptime90d: 0.9987,
  avgLatencyMs24h: 95,
  days: [day('2026-03-09'), day('2026-03-10')],
}

const page: StatusPage = {
  title: 'Acme status',
  overall: 'DEGRADED',
  generatedAt: new Date().toISOString(),
  monitors: [api, { ...api, name: 'Search', slug: 'search', state: 'DOWN' }],
  incidents: [
    {
      monitorName: 'Search',
      monitorSlug: 'search',
      startedAt: '2026-03-10T02:00:00Z',
      resolvedAt: null,
      durationSeconds: 2280,
      cause: 'unexpected status 404',
    },
  ],
}

const monitor: Monitor = {
  id: 7, name: 'Public API', slug: 'public-api', type: 'HTTP', target: 'https://api.example', intervalSeconds: 60,
  timeoutMs: 10000, expectedStatus: null, keyword: null, failureThreshold: 2, publicVisible: false, enabled: true,
  state: 'UP', consecutiveFailures: 0, lastCheckedAt: null, lastMessage: 'HTTP 200', createdAt: '2026-03-10T00:00:00Z',
}

describe('views', () => {
  const fetchMock = vi.fn()

  beforeEach(() => {
    vi.stubGlobal('fetch', fetchMock)
    localStorage.clear()
  })
  afterEach(() => {
    vi.unstubAllGlobals()
    fetchMock.mockReset()
  })

  describe('StatusView', () => {
    it('shows a placeholder, then the overall state, each service and incidents', async () => {
      fetchMock.mockResolvedValue(respond(200, page))
      const wrapper = mount(StatusView, { global })
      expect(wrapper.find('[aria-busy=true]').exists()).toBe(true)
      await flushPromises()
      expect(wrapper.find('h1').text()).toBe('Acme status')
      expect(wrapper.find('.banner.degraded').text()).toBe('Some systems are down')
      expect(wrapper.findAll('article.monitor')).toHaveLength(2)
      expect(wrapper.text()).toContain('99.87% uptime')
      expect(wrapper.text()).toContain('Ongoing for 38m')
      expect(document.title).toBe('Acme status')
      wrapper.unmount()
    })

    it('offers a retry when the first load fails', async () => {
      fetchMock.mockResolvedValueOnce(respond(503, { error: 'database unavailable' }))
      const wrapper = mount(StatusView, { global })
      await flushPromises()
      expect(wrapper.find('[role=alert]').text()).toContain('database unavailable')
      fetchMock.mockResolvedValueOnce(respond(200, page))
      await wrapper.find('[role=alert] button').trigger('click')
      await flushPromises()
      expect(wrapper.find('h1').text()).toBe('Acme status')
      wrapper.unmount()
    })

    it('points to the admin page when nothing is monitored', async () => {
      fetchMock.mockResolvedValue(respond(200, { ...page, overall: 'UNKNOWN', monitors: [], incidents: [] }))
      const wrapper = mount(StatusView, { global })
      await flushPromises()
      expect(wrapper.text()).toContain('Nothing is being monitored yet')
      expect(wrapper.findComponent(RouterLinkStub).props('to')).toBe('/admin')
      wrapper.unmount()
    })
  })

  describe('MonitorView', () => {
    it('says so when the service does not exist', async () => {
      fetchMock.mockResolvedValue(respond(404, { error: 'no monitor nope' }))
      const wrapper = mount(MonitorView, { props: { slug: 'nope' }, global })
      await flushPromises()
      expect(wrapper.find('h1').text()).toBe('Not found')
      expect(wrapper.text()).toContain('nope')
      wrapper.unmount()
    })

    it('shows uptime stats and the latest checks, newest first', async () => {
      fetchMock.mockResolvedValue(respond(200, {
        monitor: api,
        recent: [
          { at: '2026-03-10T02:58:00Z', up: false, latencyMs: null, message: 'timed out after 10000 ms' },
          { at: '2026-03-10T02:59:00Z', up: true, latencyMs: 101, message: 'HTTP 200' },
        ],
        incidents: [],
      }))
      const wrapper = mount(MonitorView, { props: { slug: 'public-api' }, global })
      await flushPromises()
      expect(wrapper.find('.stats').text()).toContain('99.95%')
      expect(wrapper.find('.stats').text()).toContain('95 ms')
      const checks = wrapper.findAll('.checks li')
      expect(checks[0].text()).toContain('101 ms')
      expect(checks[1].text()).toContain('timed out')
      wrapper.unmount()
    })
  })

  describe('AdminView', () => {
    it('asks for a token and explains a rejected one', async () => {
      fetchMock.mockResolvedValue(respond(401, { error: 'missing or wrong admin token' }))
      const wrapper = mount(AdminView, { global })
      await wrapper.find('#token').setValue('wrong')
      await wrapper.find('form').trigger('submit')
      await flushPromises()
      expect(wrapper.find('[role=alert]').text()).toBe('That token was not accepted.')
      expect(localStorage.getItem('pantau.token')).toBeNull()
    })

    it('lists monitors after signing in and reports a check', async () => {
      fetchMock.mockImplementation(async (path: string, init?: RequestInit) => {
        if (path === '/api/auth') return respond(200, { ok: true })
        if (path === '/api/monitors') return respond(200, [monitor])
        if (path === '/api/monitors/7/check' && init?.method === 'POST') {
          return respond(200, { up: true, latencyMs: 87, statusCode: 200, message: 'HTTP 200' })
        }
        return respond(404, {})
      })
      const wrapper = mount(AdminView, { global })
      await wrapper.find('#token').setValue(' secret ')
      await wrapper.find('form').trigger('submit')
      await flushPromises()
      expect(localStorage.getItem('pantau.token')).toBe('secret')
      expect(wrapper.find('.monitors').text()).toContain('Public API')
      expect(wrapper.find('.tag').text()).toBe('private')

      const checkNow = wrapper.findAll('.row-actions button').find((b) => b.text() === 'Check now')!
      await checkNow.trigger('click')
      await flushPromises()
      expect(wrapper.find('.notice').text()).toContain('Public API is up in 87 ms: HTTP 200')
    })

    it('sends a stale token back to the sign-in form', async () => {
      setToken('old')
      fetchMock.mockResolvedValue(respond(401, { error: 'missing or wrong admin token' }))
      const wrapper = mount(AdminView, { global })
      await flushPromises()
      expect(wrapper.find('#token').exists()).toBe(true)
      expect(wrapper.text()).toContain('no longer accepted')
    })

    it('shows the empty state with a way to add the first monitor', async () => {
      setToken('secret')
      fetchMock.mockResolvedValue(respond(200, []))
      const wrapper = mount(AdminView, { global })
      await flushPromises()
      expect(wrapper.text()).toContain('No monitors yet.')
      await wrapper.find('.empty button').trigger('click')
      expect(wrapper.find('#form-title').text()).toBe('New monitor')
    })
  })

  describe('IncidentList', () => {
    it('links each incident to its service and says how long it lasted', () => {
      const wrapper = mount(IncidentList, {
        props: { incidents: [{ ...page.incidents[0], resolvedAt: '2026-03-10T02:38:00Z' }], showMonitor: true },
        global,
      })
      expect(wrapper.findComponent(RouterLinkStub).props('to')).toBe('/m/search')
      expect(wrapper.text()).toContain('Resolved after 38m')
      expect(wrapper.find('li').classes()).not.toContain('open')
    })
  })
})
