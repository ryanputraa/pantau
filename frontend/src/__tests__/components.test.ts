import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import UptimeBars from '../components/UptimeBars.vue'
import MonitorForm from '../components/MonitorForm.vue'
import LatencyChart from '../components/LatencyChart.vue'
import type { MonitorRequest } from '../lib/types'

describe('UptimeBars', () => {
  it('draws one bar per day, colored by uptime', () => {
    const wrapper = mount(UptimeBars, {
      props: {
        days: [
          { date: '2026-03-08', uptime: null, checks: 0, incidents: 0 },
          { date: '2026-03-09', uptime: 1, checks: 1440, incidents: 0 },
          { date: '2026-03-10', uptime: 0.95, checks: 1440, incidents: 2 },
        ],
      },
    })
    const bars = wrapper.findAll('.bar')
    expect(bars).toHaveLength(3)
    expect(bars[0].classes()).toContain('none')
    expect(bars[1].classes()).toContain('good')
    expect(bars[2].classes()).toEqual(expect.arrayContaining(['bad', 'incident']))
    expect(bars[0].attributes('title')).toContain('no data')
    expect(bars[2].attributes('title')).toContain('95.00% up (1440 checks)')
    expect(bars[2].attributes('title')).toContain('2 incidents')
  })
})

describe('MonitorForm', () => {
  it('emits numbers and drops blank optional fields', async () => {
    const wrapper = mount(MonitorForm)
    await wrapper.find('input[name=name]').setValue('Shop')
    await wrapper.find('input[name=target]').setValue(' https://shop.example ')
    await wrapper.find('input[name=intervalSeconds]').setValue('30')
    await wrapper.find('input[name=keyword]').setValue('Add to cart')
    await wrapper.find('form').trigger('submit')
    const [payload] = wrapper.emitted('submit')![0] as [MonitorRequest]
    expect(payload).toMatchObject({
      name: 'Shop',
      type: 'HTTP',
      target: 'https://shop.example',
      intervalSeconds: 30,
      timeoutMs: 10000,
      failureThreshold: 2,
      keyword: 'Add to cart',
      expectedStatus: null,
      slug: null,
      publicVisible: true,
    })
  })

  it('hides HTTP-only fields for TCP and never sends them', async () => {
    const wrapper = mount(MonitorForm)
    await wrapper.find('input[name=keyword]').setValue('left over')
    await wrapper.find('select[name=type]').setValue('TCP')
    expect(wrapper.find('input[name=keyword]').exists()).toBe(false)
    await wrapper.find('input[name=name]').setValue('DB')
    await wrapper.find('input[name=target]').setValue('db:5432')
    await wrapper.find('form').trigger('submit')
    const [payload] = wrapper.emitted('submit')![0] as [MonitorRequest]
    expect(payload.keyword).toBeNull()
    expect(payload.type).toBe('TCP')
  })

  it('fills in an existing monitor and shows field errors', () => {
    const wrapper = mount(MonitorForm, {
      props: {
        monitor: {
          id: 1, name: 'API', slug: 'api', type: 'HTTP', target: 'https://api.example', intervalSeconds: 120,
          timeoutMs: 5000, expectedStatus: '200', keyword: null, failureThreshold: 3, publicVisible: false,
          enabled: true, state: 'UP', consecutiveFailures: 0, lastCheckedAt: null, lastMessage: null,
          createdAt: '2026-03-10T00:00:00Z',
        },
        errors: { target: 'use a full http:// or https:// URL' },
      },
    })
    expect((wrapper.find('input[name=intervalSeconds]').element as HTMLInputElement).value).toBe('120')
    expect((wrapper.find('input[name=publicVisible]').element as HTMLInputElement).checked).toBe(false)
    expect(wrapper.text()).toContain('use a full http:// or https:// URL')
    expect(wrapper.find('button[type=submit]').text()).toBe('Save changes')
  })
})

describe('LatencyChart', () => {
  it('breaks the line at failed checks and marks them', () => {
    const wrapper = mount(LatencyChart, {
      props: {
        checks: [
          { at: '1', up: true, latencyMs: 100, message: null },
          { at: '2', up: true, latencyMs: 200, message: null },
          { at: '3', up: false, latencyMs: null, message: 'down' },
          { at: '4', up: true, latencyMs: 50, message: null },
        ],
      },
    })
    const d = wrapper.find('path').attributes('d')!
    expect(d.match(/M/g)).toHaveLength(2)
    expect(wrapper.findAll('line.fail')).toHaveLength(1)
    expect(wrapper.text()).toContain('Peak 200 ms over the last 4 checks')
  })
})
