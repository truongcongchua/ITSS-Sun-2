import { act, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { GroupRole } from '@/api/types'
import { GROUP_ID, MINH, taskDetail, taskSummary } from '@/test/fixtures'
import { mockApi, renderApp, shellRoutes } from '@/test/renderApp'

afterEach(() => vi.unstubAllGlobals())

const help = `/groups/${GROUP_ID}/help`
const wanted = { id: 'task-wanted', title: 'Module giỏ hàng', taskStatus: 'IN_PROGRESS' as const, hasOpenHelpRequest: false }
const list = [taskSummary(wanted), taskSummary({ id: 'task-other', title: 'Module khác', taskStatus: 'IN_PROGRESS', hasOpenHelpRequest: false })]

describe('S08 — task chọn sẵn khi mở từ "Đưa lên Workspace" (UI-01)', () => {
  it('[UI-01] focus rời ô Task trước khi danh sách tải xong: task chọn sẵn không bị mất, form vẫn lấy nội dung từ task gốc', async () => {
    const api = mockApi([['GET', `/groups/${GROUP_ID}/help-requests`, { items: [], page: 0, size: 20, totalItems: 0, totalPages: 0 }], ...shellRoutes(MINH, GroupRole.LEAD)])
    const base = api.fetchMock.getMockImplementation()!
    let release: () => void = () => undefined
    const gate = new Promise<void>((resolve) => {
      release = resolve
    })
    const json = (body: unknown) => new Response(JSON.stringify(body), { status: 200, headers: { 'Content-Type': 'application/json' } })
    api.fetchMock.mockImplementation(async (input, init) => {
      const path = new URL(String(input), 'http://localhost').pathname.replace(/^\/api\/v1/, '')
      if (path === `/groups/${GROUP_ID}/tasks`) return gate.then(() => json({ items: list, page: 0, size: 100, totalItems: 2, totalPages: 1 }))
      if (path === '/tasks/task-wanted') return gate.then(() => json(taskDetail({ ...wanted, description: 'Phạm vi giỏ hàng' })))
      return base(input, init)
    })

    renderApp(`${help}?create=1&taskId=task-wanted`)
    const dialog = await screen.findByRole('dialog')
    const select = () => dialog.querySelector('select') as HTMLSelectElement
    // trình duyệt thật: hộp thoại focus ô Task rồi focus rời đi (StrictMode, Tab, bấm ô khác) khi chưa có lựa chọn nào
    await act(async () => {
      select().focus()
      dialog.querySelector('textarea')!.focus()
    })
    await act(async () => release())

    await screen.findByRole('option', { name: /Module khác/ })
    await waitFor(() => expect(select().value).toBe('task-wanted'))
    await waitFor(() => expect(screen.getByDisplayValue('Module giỏ hàng')).toBeInTheDocument())
  })
})
