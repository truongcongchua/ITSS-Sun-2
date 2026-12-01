import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { GroupRole, type NotificationItem, type NotificationType, type ScreenTarget, type SupportRequest } from '@/api/types'
import { AN, BINH, GROUP_ID } from '@/test/fixtures'
import { mockApi, renderApp, shellRoutes } from '@/test/renderApp'

afterEach(() => vi.unstubAllGlobals())

const notice = (type: NotificationType, title: string, target: ScreenTarget): NotificationItem => ({
  id: 'n-1',
  type,
  priority: 'RELEVANT_CHANGE',
  groupId: GROUP_ID,
  groupName: 'Bài tập lớn CSDL',
  title,
  message: title,
  subjectLabel: null,
  entityType: 'TASK',
  entityId: 'task-1',
  cycleId: null,
  target,
  isRead: false,
  readAt: null,
  createdAt: '2026-11-20T08:00:00Z',
})

describe('S13 — thông báo của bàn giao', () => {
  it.each([
    ['RISK_RELEVANT', 'Task của bạn đã có người nhận làm thay', { screen: 'S05', params: { groupId: GROUP_ID, taskId: 'task-1' } }, 'Xem task', `/groups/${GROUP_ID}/tasks/task-1`],
    ['HELP_PUBLISHED', 'Yêu cầu hỗ trợ đã thay đổi', { screen: 'S09', params: { groupId: GROUP_ID, helpRequestId: 'hr-1' } }, 'Xem yêu cầu', `/groups/${GROUP_ID}/help/hr-1`],
    ['SUPPORT_NOT_SELECTED', 'Cảm ơn bạn đã sẵn lòng hỗ trợ', { screen: 'S09', params: { groupId: GROUP_ID, helpRequestId: 'hr-1' } }, 'Xem yêu cầu', `/groups/${GROUP_ID}/help/hr-1`],
    ['SUPPORT_DECISION', 'TL đã phản hồi đề nghị của bạn', { screen: 'S07', params: { groupId: GROUP_ID, supportRequestId: 'sr-1', taskId: 'task-1' } }, 'Xem phản hồi', `/groups/${GROUP_ID}/difficulty/sr-1`],
  ] as const)('[R2-11] %s: tiêu đề của server, CTA đúng loại, mở tới đúng đích', async (type, title, target, cta, path) => {
    const item = notice(type, title, target as ScreenTarget)
    mockApi([
      ['GET', '/notifications', { items: [item], page: 0, size: 20, totalItems: 1, totalPages: 1 }],
      ['POST', '/notifications/n-1/open', { notification: item, available: true, target: item.target, unavailableMessage: null, fallback: null }],
      ...shellRoutes(AN, GroupRole.MEMBER),
    ])
    const { router } = renderApp('/notifications')
    const button = await screen.findByRole('button', { name: new RegExp(title) })
    expect(within(button).getByText(cta)).toBeInTheDocument()
    await userEvent.setup().click(button)
    await waitFor(() => expect(router.state.location.pathname).toBe(path))
  })

  it('[R2-11] người làm thay xem quyết định "đăng lại": không bị nói là vẫn đang thực hiện task', async () => {
    const request: SupportRequest = {
      id: 'sr-1',
      taskId: 'task-1',
      taskTitle: 'Thiết kế API',
      sender: BINH,
      obstacleType: 'TIME',
      status: 'RESOLVED',
      createdAt: '2026-11-18T03:00:00Z',
      updatedAt: '2026-11-18T03:00:00Z',
      groupId: GROUP_ID,
      roundId: 'round-1',
      description: 'Mình không kịp làm tiếp',
      neededSupport: 'Cần người khác làm',
      impact: null,
      expectedDate: null,
      decision: 'HELP_PUBLISHED',
      leadResponse: 'Mình đăng lại cho người khác',
      reviewedBy: null,
      reviewedAt: null,
      publishedHelpRequestIds: [],
      version: 2,
      allowedActions: [],
    }
    mockApi([['GET', '/support-requests/sr-1', request], ...shellRoutes(BINH, GroupRole.MEMBER)])
    renderApp(`/groups/${GROUP_ID}/difficulty/sr-1`)
    expect(await screen.findByText(/TL đã đưa task lên Workspace để tìm người làm thay/)).toBeInTheDocument()
    expect(screen.queryByText(/Bạn vẫn là người thực hiện/)).not.toBeInTheDocument()
  })
})
