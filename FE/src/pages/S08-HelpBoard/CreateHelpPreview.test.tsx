import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { GroupRole, type HelpRequestCard } from '@/api/types'
import { AN, GROUP_ID, MINH, taskDetail, taskSummary } from '@/test/fixtures'
import { apiError, mockApi, renderApp, shellRoutes, type ApiRoute } from '@/test/renderApp'

afterEach(() => vi.unstubAllGlobals())

const help = `/groups/${GROUP_ID}/help`
const page = <T,>(items: T[]) => ({ items, page: 0, size: 100, totalItems: items.length, totalPages: 1 })
const t1 = taskSummary({ id: 'task-1', title: 'Thiết kế API', taskStatus: 'IN_PROGRESS' })
const t2 = taskSummary({ id: 'task-2', title: 'Viết báo cáo', taskStatus: 'IN_PROGRESS', difficulty: 'EASY' })
const d1 = taskDetail({ ...t1, description: 'API cho module nhóm và task', expectedOutput: 'OpenAPI + 12 endpoint chạy được' })
const d2 = taskDetail({ ...t2, description: 'Báo cáo cuối kỳ 20 trang', expectedOutput: 'File PDF' })

const setup = (extra: ApiRoute[] = []) =>
  mockApi([
    ...extra,
    ['GET', `/groups/${GROUP_ID}/help-requests`, page([])],
    ['GET', `/groups/${GROUP_ID}/tasks`, page([t1, t2])],
    ['GET', '/tasks/task-1', d1],
    ['GET', '/tasks/task-2', d2],
    ...shellRoutes(MINH, GroupRole.LEAD),
  ])

const field = (dialog: HTMLElement, name: RegExp) => within(dialog).getByLabelText(name) as HTMLInputElement

describe('S08 — form đăng lấy từ task gốc (L1-3)', () => {
  it('[FE-03][S2-C2] điền sẵn tên, mô tả, đầu ra và cho xem deadline, độ khó, P_t của task gốc trước khi xác nhận đăng', async () => {
    const api = setup([['POST', `/groups/${GROUP_ID}/help-requests`, () => apiError(409, 'X', 'dừng ở đây')]])
    const user = userEvent.setup()
    renderApp(`${help}?create=1&taskId=task-1&supportRequestId=sr-1`)
    const dialog = await screen.findByRole('dialog')
    await waitFor(() => expect(field(dialog, /Tên phần việc/).value).toBe('Thiết kế API'))
    expect(field(dialog, /Phạm vi và tiêu chí/).value).toBe('API cho module nhóm và task')
    expect(field(dialog, /^Đầu ra cần bàn giao/).value).toBe('OpenAPI + 12 endpoint chạy được')
    const source = within(dialog).getByRole('group', { name: 'Lấy từ task gốc' })
    expect(source.querySelector('time[datetime="2026-11-20T13:00:00Z"]')).not.toBeNull()
    expect(within(source).getByText('Khó')).toBeInTheDocument()
    expect(within(source).getByText('10,0000 điểm %')).toBeInTheDocument()
    expect(within(source).getByText('An')).toBeInTheDocument()
    expect(api.writes('POST', `/groups/${GROUP_ID}/help-requests`)).toHaveLength(0) // chỉ đăng khi TL xác nhận

    await user.click(within(dialog).getByRole('checkbox'))
    await user.click(within(dialog).getByRole('button', { name: 'Đăng yêu cầu' }))
    await waitFor(() => expect(api.writes('POST', `/groups/${GROUP_ID}/help-requests`)).toHaveLength(1))
    expect(api.writes('POST', `/groups/${GROUP_ID}/help-requests`)[0]?.body).toMatchObject({
      taskId: 'task-1',
      supportRequestId: 'sr-1',
      title: 'Thiết kế API',
      description: 'API cho module nhóm và task',
      expectedOutput: 'OpenAPI + 12 endpoint chạy được',
    })
  })

  it('[FE-03][FE-16] đổi task: nội dung điền sẵn đổi theo, phần TL đã sửa được giữ; đề nghị riêng của task khác không bị gửi kèm', async () => {
    const api = setup([['POST', `/groups/${GROUP_ID}/help-requests`, () => apiError(409, 'X', 'dừng ở đây')]])
    const user = userEvent.setup()
    renderApp(`${help}?create=1&taskId=task-1&supportRequestId=sr-1`)
    const dialog = await screen.findByRole('dialog')
    await waitFor(() => expect(field(dialog, /Tên phần việc/).value).toBe('Thiết kế API'))
    await user.clear(field(dialog, /^Đầu ra cần bàn giao/))
    await user.type(field(dialog, /^Đầu ra cần bàn giao/), 'TL tự viết đầu ra')

    await user.selectOptions(field(dialog, /^Task/), 'task-2')
    await waitFor(() => expect(field(dialog, /Phạm vi và tiêu chí/).value).toBe('Báo cáo cuối kỳ 20 trang'))
    expect(field(dialog, /Tên phần việc/).value).toBe('Viết báo cáo')
    expect(field(dialog, /^Đầu ra cần bàn giao/).value).toBe('TL tự viết đầu ra')

    await user.click(within(dialog).getByRole('checkbox'))
    await user.click(within(dialog).getByRole('button', { name: 'Đăng yêu cầu' }))
    await waitFor(() => expect(api.writes('POST', `/groups/${GROUP_ID}/help-requests`)).toHaveLength(1))
    expect(api.writes('POST', `/groups/${GROUP_ID}/help-requests`)[0]?.body).toMatchObject({ taskId: 'task-2', supportRequestId: null })
  })

  it('[FE-16] task chọn sẵn đang chờ nghiệm thu: nói rõ vì sao không đăng được và dẫn về task', async () => {
    const submitted = taskDetail({ id: 'task-9', title: 'Đã nộp', taskStatus: 'SUBMITTED' })
    setup([['GET', '/tasks/task-9', submitted]])
    renderApp(`${help}?create=1&taskId=task-9`)
    const dialog = await screen.findByRole('dialog')
    expect(await within(dialog).findByText(/Task “Đã nộp” hiện chưa đăng được/)).toBeInTheDocument()
    expect(within(dialog).getByRole('link', { name: 'Mở task' })).toHaveAttribute('href', `/groups/${GROUP_ID}/tasks/task-9`)
  })

  it('[FE-08] đăng bị chặn vì kỳ đã chốt → có lối tới chốt deadline xử lý tiếp', async () => {
    setup([['POST', `/groups/${GROUP_ID}/help-requests`, () => apiError(409, 'CARRYOVER_REQUIRED', 'Kỳ checkpoint của task đã chốt.')]])
    const user = userEvent.setup()
    renderApp(`${help}?create=1&taskId=task-1`)
    const dialog = await screen.findByRole('dialog')
    await waitFor(() => expect(field(dialog, /Tên phần việc/).value).toBe('Thiết kế API'))
    await user.click(within(dialog).getByRole('checkbox'))
    await user.click(within(dialog).getByRole('button', { name: 'Đăng yêu cầu' }))
    expect(await within(dialog).findByRole('link', { name: 'Chốt deadline xử lý tiếp' })).toHaveAttribute('href', `/groups/${GROUP_ID}/tasks/task-1`)
  })

  it('[FE-03] chỉ mở form (nội dung điền sẵn) rồi `Hủy` thì đóng ngay, không bị hỏi "thay đổi chưa lưu"', async () => {
    setup()
    const user = userEvent.setup()
    const { router } = renderApp(`${help}?create=1&taskId=task-1`)
    const dialog = await screen.findByRole('dialog')
    await waitFor(() => expect(field(dialog, /Tên phần việc/).value).toBe('Thiết kế API'))
    await user.click(within(dialog).getByRole('button', { name: 'Hủy' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(router.state.location.search).toBe('')
  })

  it('[FE-14] thẻ yêu cầu đã hoàn tất trên Workspace không còn ghi "khi TL duyệt"', async () => {
    const card: HelpRequestCard = {
      id: 'hr-1',
      groupId: GROUP_ID,
      title: 'Yêu cầu xong',
      descriptionPreview: 'Hoàn thiện',
      expectedOutput: 'OpenAPI',
      task: { id: 'task-1', title: 'Thiết kế API' },
      postedBy: MINH,
      beneficiary: AN,
      deadline: '2026-11-27T13:00:00Z',
      difficulty: 'HARD',
      estimatedEffortMinutes: null,
      points: { pointUnits: 100000, percentLabel: '10,0000' },
      pointLabel: null,
      status: 'COMPLETED',
      statusLabel: 'Đã hoàn tất',
      myRoleInRequest: 'REQUESTER',
      myOfferStatus: null,
      workId: null,
      createdAt: '2026-11-21T03:00:00Z',
    }
    setup([['GET', `/groups/${GROUP_ID}/help-requests`, page([card])]])
    renderApp(help)
    expect(await screen.findByText('+10,0000 điểm % · đã ghi sau nghiệm thu')).toBeInTheDocument()
    expect(screen.queryByText(/khi TL duyệt/)).not.toBeInTheDocument()
  })
})
