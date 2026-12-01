import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { GroupRole, type TaskSummary } from '@/api/types'
import { GROUP_ID, MINH, taskDetail, taskSummary } from '@/test/fixtures'
import { apiError, mockApi, renderApp, shellRoutes, type ApiRoute } from '@/test/renderApp'

afterEach(() => vi.unstubAllGlobals())

const help = `/groups/${GROUP_ID}/help`
const POST = `/groups/${GROUP_ID}/help-requests`
const page = <T,>(items: T[]) => ({ items, page: 0, size: 100, totalItems: items.length, totalPages: 1 })

/** Hạn của task đã qua (server: OVERDUE_NO_RESULT) mà kỳ còn mở (`needsCarryover = false`). */
const overdue: Partial<TaskSummary> = { taskStatus: 'IN_PROGRESS', timeliness: 'OVERDUE_NO_RESULT', deadline: '2026-11-18T13:00:00Z', needsCarryover: false }

const setup = (task: Partial<TaskSummary>, extra: ApiRoute[] = []) => {
  const row = taskSummary({ id: 'task-1', title: 'Thiết kế API', ...task })
  return mockApi([
    ...extra,
    ['GET', `/groups/${GROUP_ID}/help-requests`, page([])],
    ['GET', `/groups/${GROUP_ID}/tasks`, page([row])],
    ['GET', '/tasks/task-1', taskDetail(row)],
    ...shellRoutes(MINH, GroupRole.LEAD),
  ])
}
async function openDialog() {
  const user = userEvent.setup()
  renderApp(`${help}?create=1&taskId=task-1`)
  const dialog = await screen.findByRole('dialog')
  await waitFor(() => expect((within(dialog).getByLabelText(/Tên phần việc/) as HTMLInputElement).value).toBe('Thiết kế API'))
  await user.click(within(dialog).getByRole('checkbox'))
  const submit = () => user.click(within(dialog).getByRole('button', { name: 'Đăng yêu cầu' }))
  return { user, dialog, submit }
}
const setDeadline = (dialog: HTMLElement, date: string, time: string) => {
  fireEvent.change(within(dialog).getByLabelText(/^Ngày deadline xử lý tiếp/), { target: { value: date } })
  fireEvent.change(within(dialog).getByLabelText(/^Giờ deadline xử lý tiếp/), { target: { value: time } })
}

describe('S08 — đăng task đã quá hạn phải chốt deadline xử lý tiếp (L2-6)', () => {
  it('[R2-1] bắt buộc nhập hạn mới; gửi đúng thời điểm theo múi giờ nhóm', async () => {
    const api = setup(overdue, [['POST', POST, () => apiError(409, 'X', 'dừng ở đây')]])
    const { dialog, submit } = await openDialog()
    await submit()
    expect(await within(dialog).findByText('Chọn ngày và giờ deadline xử lý tiếp')).toBeInTheDocument()
    expect(api.writes('POST', POST)).toHaveLength(0)

    setDeadline(dialog, '2026-11-19', '20:00')
    await submit()
    await waitFor(() => expect(api.writes('POST', POST)).toHaveLength(1))
    // 20:00 giờ Việt Nam = 13:00Z
    expect(api.writes('POST', POST)[0]?.body).toMatchObject({ deadline: '2026-11-19T13:00:00.000Z' })
    expect(within(dialog).getByText(/Giờ theo múi giờ nhóm \(Asia\/Ho_Chi_Minh\)/)).toBeInTheDocument()
  })

  it('[UI-02] bấm Đăng một lần là thấy đủ lỗi bắt buộc: cả ô hạn mới lẫn xác nhận riêng tư', async () => {
    const api = setup(overdue)
    const user = userEvent.setup()
    renderApp(`${help}?create=1&taskId=task-1`)
    const dialog = await screen.findByRole('dialog')
    await waitFor(() => expect((within(dialog).getByLabelText(/Tên phần việc/) as HTMLInputElement).value).toBe('Thiết kế API'))
    await user.click(within(dialog).getByRole('button', { name: 'Đăng yêu cầu' }))
    expect(await within(dialog).findByText('Hãy xác nhận đã kiểm tra nội dung')).toBeInTheDocument()
    expect(within(dialog).getByText('Chọn ngày và giờ deadline xử lý tiếp')).toBeInTheDocument()
    expect(api.writes('POST', POST)).toHaveLength(0)
  })

  it('[R2-1] task chưa quá hạn: không có ô hạn mới và không gửi `deadline`', async () => {
    const api = setup({ taskStatus: 'IN_PROGRESS', timeliness: 'NOT_DUE' }, [['POST', POST, () => apiError(409, 'X', 'dừng ở đây')]])
    const { dialog, submit } = await openDialog()
    expect(within(dialog).queryByLabelText(/deadline xử lý tiếp/)).not.toBeInTheDocument()
    await submit()
    await waitFor(() => expect(api.writes('POST', POST)).toHaveLength(1))
    expect(api.writes('POST', POST)[0]?.body).not.toHaveProperty('deadline')
  })

  it.each([
    ['HANDOFF_DEADLINE_INVALID', 422, 'Deadline xử lý tiếp phải ở tương lai.'],
    ['DEADLINE_OUTSIDE_CYCLE', 422, 'Deadline xử lý tiếp phải nằm trong kỳ hiện tại.'],
    ['DEADLINE_AFTER_GROUP_DEADLINE', 422, 'Deadline vượt hạn nhóm.'],
    ['DEADLINE_CHANGE_NOT_ALLOWED', 409, 'Deadline của task chưa qua.'],
  ])('[R2-1] lỗi %s hiện ngay tại ô deadline xử lý tiếp', async (code, status, message) => {
    setup(overdue, [['POST', POST, () => apiError(status, code, message)]])
    const { dialog, submit } = await openDialog()
    setDeadline(dialog, '2026-11-19', '20:00')
    await submit()
    const date = within(dialog).getByLabelText(/^Ngày deadline xử lý tiếp/)
    await waitFor(() => expect(date).toHaveAttribute('aria-invalid', 'true'))
    expect(date).toHaveAccessibleDescription(expect.stringContaining(message))
  })
})

describe('S08 — tab đã có người nhận (M1, L2-4)', () => {
  it('[R2-3] mọi thành viên xem được yêu cầu đã có người qua `tab=ASSIGNED`', async () => {
    const api = mockApi([['GET', `/groups/${GROUP_ID}/help-requests`, page([])], ...shellRoutes(MINH, GroupRole.LEAD)])
    renderApp(help)
    await userEvent.setup().click(await screen.findByRole('tab', { name: 'Đã có người nhận' }))
    await waitFor(() => expect(api.calls.some((c) => c.search.get('tab') === 'ASSIGNED')).toBe(true))
    expect(await screen.findByText('Chưa có yêu cầu nào đã có người nhận')).toBeInTheDocument()
  })
})
