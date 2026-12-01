import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { GroupRole, SupportWorkAction, type SupportWork, type TaskHistoryEntry } from '@/api/types'
import { AN, BINH, GROUP_ID, MEMBERS, MINH, taskDetail } from '@/test/fixtures'
import { apiError, mockApi, renderApp, shellRoutes, type ApiRoute } from '@/test/renderApp'
import { WORK_ID, supportWork } from './support/workFixtures'

afterEach(() => vi.unstubAllGlobals())

const PAGE = `/groups/${GROUP_ID}/tasks/task-1`
const RESOLVE = `/support-works/${WORK_ID}/resolve-discussion`
const handed = taskDetail({
  originalAssignee: AN,
  currentExecutor: BINH,
  taskStatus: 'IN_PROGRESS',
  submissions: [],
  allowedActions: [],
  supportWorkId: WORK_ID,
  lastSupportWorkId: WORK_ID,
})
const setup = (role: GroupRole, work: SupportWork, extra: ApiRoute[] = []) =>
  mockApi([
    ...extra,
    ['GET', '/tasks/task-1', handed],
    ['GET', `/support-works/${WORK_ID}`, work],
    ['GET', `/groups/${GROUP_ID}/members`, { items: MEMBERS }],
    ...shellRoutes(role === GroupRole.LEAD ? MINH : BINH, role),
  ])
const NOTE = 'Bình không phản hồi một tuần'

describe('S05 — TL kết thúc bàn giao (§6.8)', () => {
  it('[R2-4] ghi chú bắt buộc, có bước xác nhận; mặc định trả task về người gốc (Idempotency-Key + version)', async () => {
    const api = setup(GroupRole.LEAD, supportWork({ allowedActions: [SupportWorkAction.END_HANDOFF] }), [['POST', RESOLVE, supportWork()]])
    const user = userEvent.setup()
    renderApp(PAGE)
    await user.click(await screen.findByRole('button', { name: 'Kết thúc bàn giao' }))
    const dialog = await screen.findByRole('dialog', { name: 'Kết thúc bàn giao?' })
    expect(within(dialog).getByText(/Điểm đã xác nhận không thay đổi/)).toBeInTheDocument()
    await user.click(within(dialog).getByRole('button', { name: 'Xác nhận kết thúc' }))
    expect(await within(dialog).findByText('Ghi chú cần từ 5 đến 1000 ký tự')).toBeInTheDocument()
    expect(api.writes('POST', RESOLVE)).toHaveLength(0)

    await user.type(within(dialog).getByLabelText(/Lý do/), NOTE)
    await user.dblClick(within(dialog).getByRole('button', { name: 'Xác nhận kết thúc' }))
    await waitFor(() => expect(api.writes('POST', RESOLVE)).toHaveLength(1))
    const call = api.writes('POST', RESOLVE)[0]
    expect(call?.body).toEqual({ resolution: 'CANCEL_REQUEST', note: NOTE, version: 1 })
    expect(call?.headers.get('Idempotency-Key')).toBeTruthy()
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  })

  it('[R2-4] chọn đăng lại gửi REOPEN_REQUEST; bị chặn vì có bản nộp chờ duyệt thì giữ nội dung và báo rõ', async () => {
    const api = setup(GroupRole.LEAD, supportWork({ status: 'REVISION_REQUESTED', allowedActions: [SupportWorkAction.END_HANDOFF] }), [
      ['POST', RESOLVE, () => apiError(409, 'TASK_AWAITING_REVIEW', 'Task có kết quả đang chờ TL duyệt; hãy kiểm tra kết quả đó trước.')],
    ])
    const user = userEvent.setup()
    renderApp(PAGE)
    await user.click(await screen.findByRole('button', { name: 'Kết thúc bàn giao' }))
    const dialog = await screen.findByRole('dialog')
    await user.click(within(dialog).getByRole('radio', { name: /Mở lại yêu cầu công khai/ }))
    await user.type(within(dialog).getByLabelText(/Lý do/), NOTE)
    await user.click(within(dialog).getByRole('button', { name: 'Xác nhận kết thúc' }))
    expect(await within(dialog).findByText(/hãy kiểm tra kết quả đó trước/)).toBeInTheDocument()
    expect(api.writes('POST', RESOLVE)[0]?.body).toMatchObject({ resolution: 'REOPEN_REQUEST' })
    expect(within(dialog).getByLabelText(/Lý do/)).toHaveValue(NOTE)
  })

  it('[R2-4] Helper gửi đề nghị riêng: TL mở được đề nghị đó; đóng yêu cầu qua khung quyết định cũng phải xác nhận', async () => {
    const api = setup(
      GroupRole.LEAD,
      supportWork({ allowedActions: [SupportWorkAction.RESOLVE_DISCUSSION, SupportWorkAction.END_HANDOFF], helperSupportRequestId: 'sr-helper' }),
      [['POST', RESOLVE, supportWork()]],
    )
    const user = userEvent.setup()
    renderApp(PAGE)
    expect(await screen.findByRole('link', { name: 'Xem đề nghị riêng của người làm thay' })).toHaveAttribute('href', `/groups/${GROUP_ID}/difficulty/sr-helper`)
    expect(screen.queryByRole('button', { name: 'Kết thúc bàn giao' })).not.toBeInTheDocument()
    await user.click(screen.getByRole('radio', { name: /Đóng yêu cầu/ }))
    await user.type(screen.getByLabelText(/Ghi chú cho hai bên/), NOTE)
    await user.click(screen.getByRole('button', { name: 'Lưu quyết định' }))
    const confirm = await screen.findByRole('alertdialog')
    expect(api.writes('POST', RESOLVE)).toHaveLength(0)
    await user.click(within(confirm).getByRole('button', { name: 'Xác nhận kết thúc' }))
    await waitFor(() => expect(api.writes('POST', RESOLVE)).toHaveLength(1))
    expect(api.writes('POST', RESOLVE)[0]?.body).toMatchObject({ resolution: 'CANCEL_REQUEST', note: NOTE })
  })

  it('[R2-4] người làm thay không có nút kết thúc bàn giao', async () => {
    setup(GroupRole.MEMBER, supportWork({ allowedActions: [SupportWorkAction.REPORT_UNABLE] }))
    renderApp(PAGE)
    await screen.findByTestId('handoff-section')
    expect(screen.queryByRole('button', { name: 'Kết thúc bàn giao' })).not.toBeInTheDocument()
  })

  it('[R2-7] `Deadline` là hạn hiện hành; hạn đã đồng ý lúc nhận được ghi riêng khi khác', async () => {
    setup(GroupRole.MEMBER, supportWork({ deadlineSnapshot: '2026-11-27T13:00:00Z', currentDeadline: '2026-12-04T13:00:00Z' }))
    renderApp(PAGE)
    const section = await screen.findByTestId('handoff-section')
    const value = (label: string) => within(section).getByText(label).parentElement!.querySelector('time')?.getAttribute('datetime')
    expect(value('Hạn chót')).toBe('2026-12-04T13:00:00Z')
    expect(value('Hạn đã đồng ý lúc nhận')).toBe('2026-11-27T13:00:00Z')
  })
})

describe('S05 — lịch sử task có sự kiện bàn giao và điểm', () => {
  it('[R2-10] SUPPORT_HANDOFF / POINTS_AWARDED / POINTS_REVERSED hiện nguyên văn câu của server, không lộ khóa i18n', async () => {
    const entry = (id: string, kind: TaskHistoryEntry['kind'], summary: string): TaskHistoryEntry => ({
      id,
      at: '2026-11-21T05:00:00Z',
      actor: MINH,
      kind,
      roundNo: 1,
      summary,
      refId: 'ref-1',
    })
    const items = [
      entry('h1', 'SUPPORT_HANDOFF', 'Minh bàn giao task cho Bình (làm thay An)'),
      entry('h2', 'POINTS_AWARDED', 'Ghi +10,0000 điểm % cho Bình'),
      entry('h3', 'POINTS_REVERSED', 'Đảo +10,0000 điểm % của Bình'),
    ]
    setup(GroupRole.LEAD, supportWork({ allowedActions: [] }), [['GET', '/tasks/task-1/history', { items, page: 0, size: 20, totalItems: 3, totalPages: 1 }]])
    const user = userEvent.setup()
    renderApp(PAGE)
    await user.click(await screen.findByRole('button', { name: 'Xem lịch sử' }))
    const history = document.getElementById('history') as HTMLElement
    for (const item of items) expect(await within(history).findByText(item.summary)).toBeInTheDocument()
    expect(history.textContent).not.toMatch(/taskDetail\.|SUPPORT_HANDOFF|POINTS_/)
  })
})
