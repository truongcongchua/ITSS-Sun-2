import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { GroupRole, type HelpRequestDetail, type SupportOffer, type SupportWorkSummary } from '@/api/types'
import { AN, BINH, CHI, GROUP_ID, MINH } from '@/test/fixtures'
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
  deadline: '2026-11-27T13:00:00Z',
  difficulty: 'HARD',
  estimatedEffortMinutes: null,
  points: { pointUnits: 100000, percentLabel: '10,0000' },
  pointLabel: 'Khó · +10,0000 điểm % khi TL duyệt',
  status: 'OPEN',
  statusLabel: 'Đang tìm người nhận làm thay toàn bộ task',
  myRoleInRequest: 'VIEWER',
  myOfferStatus: null,
  workId: null,
  createdAt: '2026-11-21T03:00:00Z',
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
  message: 'Mình rảnh tối nay',
  status: 'PENDING',
  needsReconfirmation: false,
  createdAt: '2026-11-21T04:00:00Z',
  decidedAt: null,
  decidedBy: null,
  ...overrides,
})
const work: SupportWorkSummary = {
  id: 'work-1',
  helpRequestId: 'hr-1',
  title: 'Thiết kế API (toàn bộ task)',
  helper: BINH,
  requester: MINH,
  status: 'IN_PROGRESS',
  helpRequestStatus: 'IN_PROGRESS',
  statusLabel: 'Đang thực hiện',
  points: { pointUnits: 100000, percentLabel: '10,0000' },
  pointRecorded: false,
  contributionStatus: null,
  updatedAt: '2026-11-21T05:00:00Z',
}
const setup = (role: GroupRole, routes: ApiRoute[]) => mockApi([...routes, ...shellRoutes(role === GroupRole.LEAD ? MINH : AN, role)])

describe('S09 — TL xem người đề nghị (L2)', () => {
  it('[FE-02][S2-C6] mỗi đề nghị có trạng thái; đề nghị đã rút không có nút `Chấp thuận`/`Không chọn`', async () => {
    setup(GroupRole.LEAD, [
      [
        'GET',
        '/help-requests/hr-1',
        detail({
          allowedActions: ['ACCEPT_OFFER', 'DECLINE_OFFER', 'CANCEL'],
          myRoleInRequest: 'REQUESTER',
          // đúng hình dạng BE: `offers` gồm MỌI đề nghị, kể cả đã rút
          offers: [offer({ id: 'off-w', helper: CHI, status: 'WITHDRAWN', message: 'Thôi mình bận' }), offer()],
        }),
      ],
    ])
    renderApp(PATH)
    const withdrawn = (await screen.findByText('Chi')).closest('li') as HTMLElement
    expect(within(withdrawn).getByText('Đã rút đề nghị')).toBeInTheDocument()
    expect(within(withdrawn).queryByRole('button')).not.toBeInTheDocument()
    expect(screen.getAllByRole('button', { name: 'Chấp thuận' })).toHaveLength(1)
    expect(screen.getAllByRole('button', { name: 'Không chọn' })).toHaveLength(1)
    const pending = screen.getByText('Bình').closest('li') as HTMLElement
    expect(within(pending).getByText('Đang chờ chấp thuận')).toBeInTheDocument()
  })


  it('[FE-08] chấp thuận bị chặn vì deadline cũ đã qua (`CARRYOVER_REQUIRED`) → có lối tới chốt deadline xử lý tiếp', async () => {
    setup(GroupRole.LEAD, [
      ['GET', '/help-requests/hr-1', detail({ allowedActions: ['ACCEPT_OFFER'], myRoleInRequest: 'REQUESTER', offers: [offer()] })],
      ['POST', '/help-requests/hr-1/accept-offer', () => apiError(409, 'CARRYOVER_REQUIRED', 'Kỳ checkpoint của task đã chốt.')],
    ])
    const user = userEvent.setup()
    renderApp(PATH)
    await user.click(await screen.findByRole('button', { name: 'Chấp thuận' }))
    await user.click(within(await screen.findByRole('alertdialog')).getByRole('button', { name: 'Chấp thuận' }))
    expect(await screen.findByText('Kỳ checkpoint của task đã chốt.')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Chốt deadline xử lý tiếp' })).toHaveAttribute('href', `/groups/${GROUP_ID}/tasks/task-1`)
  })

  it('[FE-09] đã có người nhận: thấy ai đang làm thay và `Chưa tính điểm — chờ nghiệm thu`', async () => {
    setup(GroupRole.MEMBER, [
      ['GET', '/help-requests/hr-1', detail({ status: 'IN_PROGRESS', statusLabel: 'Đang được thực hiện', myRoleInRequest: 'BENEFICIARY', work, workId: 'work-1', allowedActions: ['OPEN_WORK'] })],
    ])
    renderApp(PATH)
    const term = await screen.findByText('Người đang làm thay')
    expect((term.parentElement as HTMLElement).textContent).toContain('Bình')
    expect(screen.getByText('Chưa tính điểm — chờ nghiệm thu')).toBeInTheDocument()
  })
})

describe('S09 — đọc kỹ trước khi đề nghị (M2)', () => {
  it('[FE-06][S2-C5] trang chi tiết nêu điều kiện `Chỉ nhận điểm sau khi TL nghiệm thu` kể cả khi chưa mở hộp thoại', async () => {
    setup(GroupRole.MEMBER, [['GET', '/help-requests/hr-1', detail({ points: null, pointExplanation: null })]])
    renderApp(PATH)
    expect(await screen.findByText('Chỉ nhận điểm sau khi TL nghiệm thu')).toBeInTheDocument()
  })

  it('[FE-06][S2-C5] hộp xác nhận hiện đúng phạm vi, đầu ra, độ khó, người cần hỗ trợ trước khi gửi', async () => {
    setup(GroupRole.MEMBER, [['GET', '/help-requests/hr-1', detail()]])
    const user = userEvent.setup()
    renderApp(PATH)
    await user.click(await screen.findByRole('button', { name: 'Mình có thể hỗ trợ' }))
    const dialog = await screen.findByRole('dialog')
    expect(within(dialog).getByText('Hoàn thiện 12 endpoint nhóm/task, kèm OpenAPI')).toBeInTheDocument()
    expect(within(dialog).getByText('OpenAPI + 12 endpoint chạy được')).toBeInTheDocument()
    expect(within(dialog).getByText('Khó')).toBeInTheDocument()
    expect(within(dialog).getByText('An')).toBeInTheDocument()
  })

  it('[FE-06][S2-C9] phạm vi đổi trong lúc đang xem (409) → phải đọc và đánh dấu xác nhận lại', async () => {
    const state = { current: detail() }
    const api = setup(GroupRole.MEMBER, [
      ['GET', '/help-requests/hr-1', () => state.current],
      [
        'POST',
        '/help-requests/hr-1/offers',
        () => {
          state.current = detail({ version: 3, description: 'Phạm vi MỚI: thêm 5 endpoint nữa' })
          return apiError(409, 'VERSION_CONFLICT', 'Nội dung đã đổi.')
        },
      ],
    ])
    const user = userEvent.setup()
    renderApp(PATH)
    await user.click(await screen.findByRole('button', { name: 'Mình có thể hỗ trợ' }))
    const dialog = await screen.findByRole('dialog')
    await user.click(within(dialog).getByRole('checkbox'))
    await user.click(within(dialog).getByRole('button', { name: 'Gửi đề nghị' }))
    await within(dialog).findByText('Phạm vi MỚI: thêm 5 endpoint nữa')
    expect(within(dialog).getByRole('checkbox')).not.toBeChecked()
    await user.click(within(dialog).getByRole('button', { name: 'Gửi đề nghị' }))
    expect(api.writes('POST', '/help-requests/hr-1/offers')).toHaveLength(1)
  })
})

describe('S09 — phản hồi trạng thái', () => {
  it('[FE-17][S2-C4] gửi đề nghị đúng lúc yêu cầu đã có người (server đổi trạng thái): hộp thoại không biến mất, báo rõ lý do', async () => {
    const state = { current: detail() }
    setup(GroupRole.MEMBER, [
      ['GET', '/help-requests/hr-1', () => state.current],
      [
        'POST',
        '/help-requests/hr-1/offers',
        () => {
          // đúng như BE: sau khi đã có người, người xem không còn OFFER_HELP
          state.current = detail({ status: 'IN_PROGRESS', statusLabel: 'Đang được thực hiện', allowedActions: [], version: 3 })
          return apiError(409, 'HELP_ALREADY_MATCHED', 'Công việc đã có người hỗ trợ.')
        },
      ],
    ])
    const user = userEvent.setup()
    renderApp(PATH)
    await user.click(await screen.findByRole('button', { name: 'Mình có thể hỗ trợ' }))
    const dialog = await screen.findByRole('dialog')
    await user.click(within(dialog).getByRole('checkbox'))
    await user.click(within(dialog).getByRole('button', { name: 'Gửi đề nghị' }))
    expect(await screen.findByText('Đang được thực hiện')).toBeInTheDocument() // trang đã tải trạng thái mới
    const still = screen.getByRole('dialog')
    expect(within(still).getByText('Yêu cầu đã có người hỗ trợ')).toBeInTheDocument()
    expect(within(still).getByRole('link', { name: 'Về bảng hỗ trợ' })).toBeInTheDocument()
    expect(within(still).queryByRole('button', { name: 'Gửi đề nghị' })).not.toBeInTheDocument()
  })

  it('[FE-13] yêu cầu bị TL đóng: không nói nhầm là "đã có người hỗ trợ khác"', async () => {
    setup(GroupRole.MEMBER, [
      ['GET', '/help-requests/hr-1', detail({ status: 'CANCELLED', statusLabel: 'Đã đóng', allowedActions: [], myOffer: offer({ helper: AN, status: 'NOT_SELECTED' }) })],
    ])
    renderApp(PATH)
    expect(await screen.findByText('TL đã đóng yêu cầu này. Cảm ơn bạn đã sẵn sàng giúp!')).toBeInTheDocument()
    expect(screen.queryByText(/đã có người hỗ trợ khác/)).not.toBeInTheDocument()
  })

  it('[FE-13] rút đề nghị gặp 409 (TL vừa chọn) → tải lại trạng thái mới', async () => {
    const state = { current: detail({ allowedActions: ['WITHDRAW_OFFER'], myOffer: offer({ helper: AN }) }) }
    setup(GroupRole.MEMBER, [
      ['GET', '/help-requests/hr-1', () => state.current],
      [
        'POST',
        '/support-offers/off-1/withdraw',
        () => {
          state.current = detail({ status: 'IN_PROGRESS', allowedActions: ['OPEN_WORK'], myOffer: offer({ helper: AN, status: 'ACCEPTED' }) })
          return apiError(409, 'OFFER_NOT_PENDING', 'Đề nghị không còn ở trạng thái chờ.')
        },
      ],
    ])
    renderApp(PATH)
    await userEvent.setup().click(await screen.findByRole('button', { name: 'Rút đề nghị' }))
    expect(await screen.findByText('Đề nghị của bạn đã được chấp thuận.')).toBeInTheDocument()
    await waitFor(() => expect(screen.queryByRole('button', { name: 'Rút đề nghị' })).not.toBeInTheDocument())
  })

  it('[FE-14] đã nghiệm thu: điểm không còn ghi "khi TL duyệt"', async () => {
    setup(GroupRole.MEMBER, [['GET', '/help-requests/hr-1', detail({ status: 'COMPLETED', statusLabel: 'Đã hoàn tất', allowedActions: [] })]])
    renderApp(PATH)
    expect(await screen.findByText('+10,0000 điểm % · đã ghi sau nghiệm thu')).toBeInTheDocument()
    expect(screen.queryByText(/khi TL duyệt/)).not.toBeInTheDocument()
  })
})
