import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { GroupRole, TaskAction, type SupportRequest, type SupportRequestSummary } from '@/api/types'
import { AN, GROUP_ID, MEMBERS, MINH, taskDetail } from '@/test/fixtures'
import { apiError, mockApi, renderApp, shellRoutes, type ApiRoute } from '@/test/renderApp'

afterEach(() => vi.unstubAllGlobals())

const LIST = `/groups/${GROUP_ID}/support-requests`
const summary = (overrides: Partial<SupportRequestSummary> = {}): SupportRequestSummary => ({
  id: 'sr-1',
  taskId: 'task-1',
  taskTitle: 'Thiết kế API',
  sender: AN,
  obstacleType: 'TECHNICAL',
  status: 'OPEN',
  createdAt: '2026-11-18T03:00:00Z',
  updatedAt: '2026-11-18T03:00:00Z',
  ...overrides,
})
const request = (overrides: Partial<SupportRequest> = {}): SupportRequest => ({
  ...summary(),
  groupId: GROUP_ID,
  roundId: 'round-1',
  description: 'Chưa kết nối được DB test',
  neededSupport: 'Cần người xem giúp cấu hình',
  impact: null,
  expectedDate: null,
  decision: null,
  leadResponse: null,
  reviewedBy: null,
  reviewedAt: null,
  publishedHelpRequestIds: [],
  version: 0,
  allowedActions: [],
  ...overrides,
})
const page = <T,>(items: T[]) => ({ items, page: 0, size: 20, totalItems: items.length, totalPages: items.length ? 1 : 0 })
const shell = (role: GroupRole): ApiRoute[] => [
  ['GET', `/groups/${GROUP_ID}/members`, { items: MEMBERS }],
  ...shellRoutes(role === GroupRole.LEAD ? MINH : AN, role),
]

describe('S07 — người gửi xem phương án TL xử lý (§3, §4)', () => {
  it('[FE-05] TL đã đăng lên Workspace: không còn báo "TL chưa phản hồi", nói rõ phương án và dẫn tới yêu cầu', async () => {
    mockApi([
      ['GET', '/support-requests/sr-1', request({ status: 'RESOLVED', decision: 'HELP_PUBLISHED', publishedHelpRequestIds: ['hr-1'] })],
      ...shell(GroupRole.MEMBER),
    ])
    renderApp(`/groups/${GROUP_ID}/difficulty/sr-1`)
    expect(await screen.findByText(/TL đã đưa task lên Workspace để tìm người làm thay/)).toBeInTheDocument()
    expect(screen.queryByText(/TL chưa phản hồi/)).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Xem yêu cầu hỗ trợ đã đăng' })).toHaveAttribute('href', `/groups/${GROUP_ID}/help/hr-1`)
  })

  it('[FE-04] đã có đề nghị chưa xử lý: không bắt nhập lại rồi mới báo 409, dẫn tới đề nghị đã gửi', async () => {
    const api = mockApi([['GET', '/tasks/task-1', taskDetail()], ['GET', LIST, page([summary()])], ...shell(GroupRole.MEMBER)])
    renderApp(`/groups/${GROUP_ID}/tasks/task-1/difficulty`)
    const dialog = await screen.findByRole('dialog', { name: 'Cần giúp đỡ' })
    expect(await within(dialog).findByRole('link', { name: 'Xem đề nghị đã gửi' })).toHaveAttribute('href', `/groups/${GROUP_ID}/difficulty/sr-1`)
    expect(within(dialog).queryByRole('button', { name: 'Gửi TL xem xét' })).not.toBeInTheDocument()
    expect(api.calls.find((c) => c.path === LIST)?.search.get('taskId')).toBe('task-1')
  })

  it('[FE-13] TL phản hồi gặp 409 (đề nghị vừa đổi) → tải lại bản mới', async () => {
    const state = { current: request({ allowedActions: ['DECIDE', 'PUBLISH_HELP'] }) }
    const api = mockApi([
      ['GET', '/support-requests/sr-1', () => state.current],
      [
        'POST',
        '/support-requests/sr-1/decision',
        () => {
          state.current = request({ allowedActions: ['DECIDE'], version: 4 })
          return apiError(409, 'VERSION_CONFLICT', 'Nội dung đã đổi.')
        },
      ],
      ...shell(GroupRole.LEAD),
    ])
    const user = userEvent.setup()
    renderApp(`/groups/${GROUP_ID}/difficulty/sr-1`)
    await user.type(await screen.findByLabelText(/Phản hồi cho người gửi/), 'Để mình hướng dẫn')
    await user.click(screen.getByRole('button', { name: 'Cần trao đổi thêm' }))
    await waitFor(() => expect(api.calls.filter((c) => c.method === 'GET' && c.path === '/support-requests/sr-1').length).toBeGreaterThan(1))
  })
})

describe('S05 — khó khăn báo riêng và trạng thái đăng Workspace (§5 L1)', () => {
  it('[FE-04] TL mở chi tiết task thấy đề nghị riêng (kể cả đã xử lý) và mở được nội dung', async () => {
    mockApi([
      ['GET', '/tasks/task-1', taskDetail({ allowedActions: [] })],
      ['GET', LIST, page([summary({ status: 'RESOLVED' })])],
      ...shell(GroupRole.LEAD),
    ])
    renderApp(`/groups/${GROUP_ID}/tasks/task-1`)
    const section = await screen.findByRole('region', { name: 'Khó khăn Member báo riêng' })
    expect(within(section).getByText('An')).toBeInTheDocument()
    expect(within(section).getByRole('link', { name: 'Xem nội dung và phản hồi' })).toHaveAttribute('href', `/groups/${GROUP_ID}/difficulty/sr-1`)
  })

  it('[FE-04] người gửi theo dõi đề nghị của mình ngay tại task; thành viên không liên quan không gọi API này', async () => {
    mockApi([
      ['GET', '/tasks/task-1', taskDetail({ allowedActions: [TaskAction.REPORT_DIFFICULTY] })],
      ['GET', LIST, page([summary()])],
      ...shell(GroupRole.MEMBER),
    ])
    renderApp(`/groups/${GROUP_ID}/tasks/task-1`)
    const section = await screen.findByRole('region', { name: 'Đề nghị hỗ trợ riêng của bạn' })
    expect(within(section).getByText('Đã gửi, chờ TL xem')).toBeInTheDocument()
    expect(within(section).getByRole('link', { name: 'Xem nội dung và phản hồi' })).toBeInTheDocument()
  })

  it('[FE-04] thành viên khác không gọi danh sách đề nghị riêng của task người khác', async () => {
    const api = mockApi([
      ['GET', '/tasks/task-1', taskDetail({ allowedActions: [] })],
      ['GET', `/groups/${GROUP_ID}/members`, { items: MEMBERS }],
      ...shellRoutes(MEMBERS[2]!, GroupRole.MEMBER),
    ])
    renderApp(`/groups/${GROUP_ID}/tasks/task-1`)
    await screen.findByRole('heading', { level: 1, name: 'Thiết kế API' })
    expect(api.calls.some((c) => c.path === LIST)).toBe(false)
  })

  it('[FE-09] task đang đăng tìm người: nói rõ người thực hiện chưa đổi và dẫn tới yêu cầu', async () => {
    mockApi([['GET', '/tasks/task-1', taskDetail({ allowedActions: [], helpRequestId: 'hr-1', hasOpenHelpRequest: true })], ...shell(GroupRole.MEMBER)])
    renderApp(`/groups/${GROUP_ID}/tasks/task-1`)
    expect(await screen.findByText(/Task đang được đăng trên Workspace/)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Xem yêu cầu hỗ trợ' })).toHaveAttribute('href', `/groups/${GROUP_ID}/help/hr-1`)
  })
})
