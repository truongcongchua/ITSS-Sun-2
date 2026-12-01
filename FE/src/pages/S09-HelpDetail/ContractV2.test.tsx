import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { GroupRole, type HelpRequestDetail, type ReasonRef, type SupportOffer } from '@/api/types'
import { AN, BINH, GROUP_ID, MINH, taskDetail } from '@/test/fixtures'
import { apiError, mockApi, renderApp, shellRoutes, type ApiRoute } from '@/test/renderApp'

afterEach(() => vi.unstubAllGlobals())

const PATH = `/groups/${GROUP_ID}/help/hr-1`
const detail = (overrides: Partial<HelpRequestDetail> = {}): HelpRequestDetail => ({
  id: 'hr-1',
  groupId: GROUP_ID,
  title: 'Thiết kế API (toàn bộ task)',
  descriptionPreview: 'Hoàn thiện 12 endpoint',
  expectedOutput: 'OpenAPI + 12 endpoint chạy được',
  task: { id: 'task-1', title: 'Thiết kế API' },
  postedBy: MINH,
  beneficiary: AN,
  deadline: '2026-11-18T13:00:00Z',
  difficulty: 'HARD',
  estimatedEffortMinutes: 120,
  points: null,
  pointLabel: null,
  status: 'OPEN',
  statusLabel: 'Đang tìm người nhận làm thay toàn bộ task',
  myRoleInRequest: 'VIEWER',
  myOfferStatus: null,
  workId: null,
  createdAt: '2026-11-17T03:00:00Z',
  description: 'Hoàn thiện 12 endpoint nhóm/task, kèm OpenAPI',
  skillNotes: null,
  supportRequestId: null,
  resultApprover: MINH,
  myOffer: null,
  offers: [],
  work: null,
  myImpact: null,
  pointExplanation: null,
  offerBlockedReason: null,
  acceptBlockedReason: null,
  allowedActions: ['OFFER_HELP'],
  version: 2,
  ...overrides,
})
const offer = (overrides: Partial<SupportOffer> = {}): SupportOffer => ({
  id: 'off-1',
  helpRequestId: 'hr-1',
  helper: BINH,
  message: null,
  status: 'PENDING',
  needsReconfirmation: false,
  createdAt: '2026-11-17T04:00:00Z',
  decidedAt: null,
  decidedBy: null,
  ...overrides,
})
const lead = (overrides: Partial<HelpRequestDetail> = {}) =>
  detail({ myRoleInRequest: 'REQUESTER', allowedActions: ['ACCEPT_OFFER', 'DECLINE_OFFER', 'EDIT', 'CANCEL'], offers: [offer()], ...overrides })
const passed: ReasonRef = { code: 'HANDOFF_DEADLINE_REQUIRED', message: 'Deadline của task đã qua. TL cần chốt deadline xử lý tiếp trên yêu cầu hỗ trợ.' }
const overdueTask = taskDetail({ timeliness: 'OVERDUE_NO_RESULT', needsCarryover: false, taskStatus: 'IN_PROGRESS' })

/** Trình xem mặc định: TL = Minh; thành viên = Bình (không liên quan tới yêu cầu). */
const setup = (role: GroupRole, routes: ApiRoute[]) => mockApi([...routes, ...shellRoutes(role === GroupRole.LEAD ? MINH : BINH, role)])
const setDeadline = (dialog: HTMLElement, date: string, time: string) => {
  fireEvent.change(within(dialog).getByLabelText(/^Ngày deadline xử lý tiếp/), { target: { value: date } })
  fireEvent.change(within(dialog).getByLabelText(/^Giờ deadline xử lý tiếp/), { target: { value: time } })
}

describe('S09 — sửa yêu cầu và chốt deadline xử lý tiếp', () => {
  it('[R2-1] yêu cầu bị tạm ngưng vì quá hạn: TL cập nhật deadline ngay từ lý do, PATCH kèm version', async () => {
    const api = setup(GroupRole.LEAD, [
      ['GET', '/help-requests/hr-1', lead({ offerBlockedReason: passed, acceptBlockedReason: passed })],
      ['GET', '/tasks/task-1', overdueTask],
      ['PATCH', '/help-requests/hr-1', () => lead({ version: 3, deadline: '2026-11-19T13:00:00Z' })],
    ])
    const user = userEvent.setup()
    renderApp(PATH)
    await user.click(await screen.findByRole('button', { name: 'Cập nhật deadline xử lý tiếp' }))
    const dialog = await screen.findByRole('dialog', { name: 'Sửa yêu cầu hỗ trợ' })
    expect((within(dialog).getByLabelText(/Tên phần việc/) as HTMLInputElement).value).toBe('Thiết kế API (toàn bộ task)')
    await user.click(within(dialog).getByRole('button', { name: 'Lưu thay đổi' }))
    expect(await within(dialog).findByText('Chọn ngày và giờ deadline xử lý tiếp')).toBeInTheDocument()
    setDeadline(dialog, '2026-11-19', '20:00')
    await user.click(within(dialog).getByRole('button', { name: 'Lưu thay đổi' }))
    await waitFor(() => expect(api.writes('PATCH', '/help-requests/hr-1')).toHaveLength(1))
    expect(api.writes('PATCH', '/help-requests/hr-1')[0].body).toMatchObject({
      title: 'Thiết kế API (toàn bộ task)',
      description: 'Hoàn thiện 12 endpoint nhóm/task, kèm OpenAPI',
      deadline: '2026-11-19T13:00:00.000Z',
      version: 2,
    })
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  })

  it('[R2-1] sửa nội dung khi chưa quá hạn: không có ô hạn mới, PATCH không gửi `deadline`; lỗi hiện trong hộp', async () => {
    const api = setup(GroupRole.LEAD, [
      ['GET', '/help-requests/hr-1', lead()],
      ['GET', '/tasks/task-1', taskDetail({ timeliness: 'NOT_DUE', taskStatus: 'IN_PROGRESS' })],
      ['PATCH', '/help-requests/hr-1', () => apiError(409, 'HELP_REQUEST_NOT_OPEN', 'Yêu cầu không còn mở nên không sửa được.')],
    ])
    const user = userEvent.setup()
    renderApp(PATH)
    await user.click(await screen.findByRole('button', { name: 'Sửa yêu cầu' }))
    const dialog = await screen.findByRole('dialog', { name: 'Sửa yêu cầu hỗ trợ' })
    expect(within(dialog).queryByLabelText(/deadline xử lý tiếp/)).not.toBeInTheDocument()
    expect(within(dialog).getByText(/người đã đề nghị phải xác nhận lại/)).toBeInTheDocument()
    await user.click(within(dialog).getByRole('button', { name: 'Lưu thay đổi' }))
    await waitFor(() => expect(api.writes('PATCH', '/help-requests/hr-1')).toHaveLength(1))
    expect(api.writes('PATCH', '/help-requests/hr-1')[0].body).not.toHaveProperty('deadline')
    expect(await within(dialog).findByText('Yêu cầu không còn mở nên không sửa được.')).toBeInTheDocument()
  })

  it('[R2-1] không có quyền `EDIT` thì không có nút sửa', async () => {
    setup(GroupRole.MEMBER, [['GET', '/help-requests/hr-1', detail()]])
    renderApp(PATH)
    await screen.findByRole('button', { name: 'Mình có thể hỗ trợ' })
    expect(screen.queryByRole('button', { name: 'Sửa yêu cầu' })).not.toBeInTheDocument()
  })
})

describe('S09 — `Không chọn` là thao tác thật', () => {
  it('[R2-2] đề nghị vừa được xử lý ở nơi khác (OFFER_NOT_PENDING) → báo rõ và tải lại', async () => {
    const state = { current: lead() }
    setup(GroupRole.LEAD, [
      ['GET', '/help-requests/hr-1', () => state.current],
      [
        'POST',
        '/support-offers/off-1/decline',
        () => {
          state.current = lead({ allowedActions: ['CANCEL'], offers: [offer({ status: 'WITHDRAWN' })] })
          return apiError(409, 'OFFER_NOT_PENDING', 'Đề nghị không còn ở trạng thái chờ.')
        },
      ],
    ])
    renderApp(PATH)
    await userEvent.setup().click(await screen.findByRole('button', { name: 'Không chọn' }))
    expect(await screen.findByText('Đề nghị không còn ở trạng thái chờ.')).toBeInTheDocument()
    expect(await screen.findByText('Đã rút đề nghị')).toBeInTheDocument()
  })

  it('[R2-2] người chưa được chọn khi yêu cầu còn mở: lời lịch sự và được đề nghị lại', async () => {
    setup(GroupRole.MEMBER, [['GET', '/help-requests/hr-1', detail({ myOffer: offer({ status: 'NOT_SELECTED' }), myOfferStatus: 'NOT_SELECTED' })]])
    renderApp(PATH)
    expect(await screen.findByText(/Lần này TL chưa chọn đề nghị của bạn/)).toBeInTheDocument()
    expect(screen.queryByText(/đã có người hỗ trợ khác/)).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Mình có thể hỗ trợ' })).toBeEnabled()
  })
})

describe('S09 — lý do bị chặn do server trả', () => {
  it('[R2-6] gửi đề nghị đúng lúc yêu cầu bị chặn (CARRYOVER_REQUIRED): hộp thoại ở lại, nói rõ lý do, không gửi tiếp được', async () => {
    const message = 'Kỳ checkpoint của task đã chốt.'
    const state = { current: detail() }
    setup(GroupRole.MEMBER, [
      ['GET', '/help-requests/hr-1', () => state.current],
      [
        'POST',
        '/help-requests/hr-1/offers',
        () => {
          state.current = detail({ allowedActions: [], offerBlockedReason: { code: 'CARRYOVER_REQUIRED', message } })
          return apiError(409, 'CARRYOVER_REQUIRED', message)
        },
      ],
    ])
    const user = userEvent.setup()
    renderApp(PATH)
    await user.click(await screen.findByRole('button', { name: 'Mình có thể hỗ trợ' }))
    const dialog = await screen.findByRole('dialog')
    await user.click(within(dialog).getByRole('checkbox'))
    await user.click(within(dialog).getByRole('button', { name: 'Gửi đề nghị' }))
    expect(await within(dialog).findByRole('link', { name: 'Về bảng hỗ trợ' })).toBeInTheDocument()
    expect(within(dialog).getByText(message)).toBeInTheDocument()
    expect(within(dialog).queryByRole('button', { name: 'Gửi đề nghị' })).not.toBeInTheDocument()
  })

  it('[R2-6] xác nhận lại gặp TASK_ALREADY_DONE: thông điệp chỉ hiện một lần sau khi tải lại', async () => {
    const message = 'Task đã được chấp nhận, không nhận thêm đề nghị.'
    const mine = offer({ needsReconfirmation: true })
    const state = { current: detail({ allowedActions: ['WITHDRAW_OFFER', 'RECONFIRM_OFFER'], myOffer: mine, myOfferStatus: 'PENDING' }) }
    setup(GroupRole.MEMBER, [
      ['GET', '/help-requests/hr-1', () => state.current],
      [
        'POST',
        '/support-offers/off-1/reconfirm',
        () => {
          state.current = detail({ allowedActions: ['WITHDRAW_OFFER'], myOffer: mine, myOfferStatus: 'PENDING', offerBlockedReason: { code: 'TASK_ALREADY_DONE', message } })
          return apiError(409, 'TASK_ALREADY_DONE', message)
        },
      ],
    ])
    renderApp(PATH)
    await userEvent.setup().click(await screen.findByRole('button', { name: 'Xác nhận lại đề nghị' }))
    await waitFor(() => expect(screen.getByRole('button', { name: 'Xác nhận lại đề nghị' })).toBeDisabled())
    await waitFor(() => expect(screen.getAllByText(message)).toHaveLength(1))
  })

  it('[R2-5] thành viên: thấy vì sao tạm ngưng nhận đề nghị, nút đề nghị bị tắt', async () => {
    setup(GroupRole.MEMBER, [['GET', '/help-requests/hr-1', detail({ allowedActions: [], offerBlockedReason: passed })]])
    renderApp(PATH)
    const button = await screen.findByRole('button', { name: 'Mình có thể hỗ trợ' })
    expect(button).toBeDisabled()
    expect(button).toHaveAccessibleDescription(passed.message)
  })

  it('[R2-5] đã đề nghị mà yêu cầu bị tạm ngưng: không xác nhận lại được, vẫn rút được', async () => {
    setup(GroupRole.MEMBER, [
      [
        'GET',
        '/help-requests/hr-1',
        detail({ allowedActions: ['WITHDRAW_OFFER'], offerBlockedReason: passed, myOffer: offer({ needsReconfirmation: true }), myOfferStatus: 'PENDING' }),
      ],
    ])
    renderApp(PATH)
    expect(await screen.findByRole('button', { name: 'Xác nhận lại đề nghị' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Rút đề nghị' })).toBeEnabled()
    expect(screen.getByText(passed.message)).toBeInTheDocument()
  })

  it('[R2-5][R2-6] TL: chưa chấp thuận được thì nút bị tắt kèm lý do + bước tiếp; `Không chọn` vẫn dùng được', async () => {
    const message = 'Người phụ trách đã gửi báo cáo checkpoint cho task này nên chưa đổi được người thực hiện trong kỳ đang mở.'
    setup(GroupRole.LEAD, [['GET', '/help-requests/hr-1', lead({ acceptBlockedReason: { code: 'CHECKPOINT_ALREADY_REPORTED', message } })]])
    renderApp(PATH)
    const accept = await screen.findByRole('button', { name: 'Chấp thuận' })
    expect(accept).toBeDisabled()
    expect(accept).toHaveAccessibleDescription(message)
    expect(screen.getByRole('button', { name: 'Không chọn' })).toBeEnabled()
    expect(screen.getByRole('link', { name: 'Mở task (chuyển kỳ sau giờ chốt)' })).toHaveAttribute('href', `/groups/${GROUP_ID}/tasks/task-1`)
  })

  it.each([
    ['TASK_CHANGED_SINCE_PUBLISH', 'Mở task đã thay đổi'],
    ['TASK_ALREADY_DONE', 'Mở task'],
    ['TASK_NOT_TRANSFERABLE', 'Mở task'],
    ['TASK_AWAITING_REVIEW', 'Nghiệm thu bản đã nộp'],
    ['CARRYOVER_REQUIRED', 'Chốt deadline xử lý tiếp'],
  ])('[R2-6] chấp thuận gặp %s → thông điệp của server và đúng bước tiếp theo', async (code, next) => {
    setup(GroupRole.LEAD, [
      ['GET', '/help-requests/hr-1', lead()],
      ['POST', '/help-requests/hr-1/accept-offer', () => apiError(409, code, `Thông điệp ${code}`)],
    ])
    const user = userEvent.setup()
    renderApp(PATH)
    await user.click(await screen.findByRole('button', { name: 'Chấp thuận' }))
    await user.click(within(await screen.findByRole('alertdialog')).getByRole('button', { name: 'Chấp thuận' }))
    expect(await screen.findByText(`Thông điệp ${code}`)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: next })).toHaveAttribute('href', `/groups/${GROUP_ID}/tasks/task-1`)
  })

  it('[R2-6] chấp thuận gặp HANDOFF_DEADLINE_REQUIRED → mở được hộp cập nhật deadline', async () => {
    setup(GroupRole.LEAD, [
      ['GET', '/help-requests/hr-1', lead()],
      ['GET', '/tasks/task-1', overdueTask],
      ['POST', '/help-requests/hr-1/accept-offer', () => apiError(409, 'HANDOFF_DEADLINE_REQUIRED', passed.message)],
    ])
    const user = userEvent.setup()
    renderApp(PATH)
    await user.click(await screen.findByRole('button', { name: 'Chấp thuận' }))
    await user.click(within(await screen.findByRole('alertdialog')).getByRole('button', { name: 'Chấp thuận' }))
    await user.click(await screen.findByRole('button', { name: 'Cập nhật deadline xử lý tiếp' }))
    expect(await screen.findByRole('dialog', { name: 'Sửa yêu cầu hỗ trợ' })).toBeInTheDocument()
  })
})
