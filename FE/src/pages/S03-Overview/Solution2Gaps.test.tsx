import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { GroupRole, type LeadPanel, type MemberTaskBoardRow, type ReviewQueueItem, type ReviewQueueResponse } from '@/api/types'
import { AN, BINH, GROUP_ID, MINH, boardRow, cycle, dashboard, memberBoard } from '@/test/fixtures'
import { mockApi, renderApp, shellRoutes, type ApiRoute } from '@/test/renderApp'

afterEach(() => vi.unstubAllGlobals())

const dash = `/groups/${GROUP_ID}/dashboard`

const leadPanel: LeadPanel = {
  pendingPlans: { count: 0, items: [] },
  privateSupportRequests: { count: 0, items: [] },
  reviewCycle: {
    cycleId: 'cyc-3',
    phase: 'AWAITING_LEAD_REVIEW',
    asOf: '2026-11-20T15:00:01Z',
    isAtCutoff: true,
    members: { total: 5, reported: 5, notResponded: 0 },
    tasks: { total: 2, accepted: 0, submittedPendingReview: 2, late: 0, needsRework: 0, noResult: 0, carryoverRequired: 0 },
    openRisks: 0,
    openPrivateSupportRequests: 0,
    openHelpRequests: 0,
    notRespondedMembers: [],
    headline: 'Kỳ 3 đã chốt.',
  },
  awaitingReviewCount: 2,
  carryoverRequiredCount: 0,
}

/** Đúng hình dạng BE: `assignee` là người thực hiện TRONG KỲ (đã là Helper), `handedOverTo = null`; bàn giao nằm ở `takeover`. */
const item = (taskId: string, roundId: string, title: string, assignee: typeof AN, original: typeof AN = assignee): ReviewQueueItem => ({
  row: {
    taskId,
    roundId,
    roundNo: 1,
    title,
    assignee,
    handedOverTo: null,
    deadline: '2026-11-20T13:00:00Z',
    difficulty: 'HARD',
    taskStatus: 'SUBMITTED',
    timeliness: 'ON_TIME_PENDING_REVIEW',
    timelinessLabel: 'Nộp đúng hạn — chờ TL duyệt',
    isLate: false,
    submittedAt: '2026-11-20T12:30:00Z',
    review: null,
    completedAt: null,
    acceptedAt: null,
    completedLate: false,
    reported: true,
    declaredResult: 'RESULT_SUBMITTED',
    riskLevel: 'ON_TRACK',
    reportNote: null,
    carryover: { required: false, reason: null, targetRoundId: null },
    originalAssignee: original,
    currentExecutor: assignee,
    points: { pointUnits: 100000, percentLabel: '10,0000' },
    takeover: original.userId !== assignee.userId,
    takeoverLabel: original.userId !== assignee.userId ? 'Nhận làm thay' : null,
    supportWorkId: original.userId !== assignee.userId ? 'work-1' : null,
  },
  submission: {
    id: `sub-${taskId}`,
    roundId,
    taskId,
    planRevisionId: 'plan-1',
    submissionNo: 1,
    submittedBy: assignee,
    resultNote: 'Xong',
    evidence: [{ type: 'URL', url: `https://github.com/x/y/pull/${taskId}`, label: `PR ${title}` }],
    submittedAt: '2026-11-20T12:30:00Z',
    deadline: '2026-11-20T13:00:00Z',
    isOnTime: true,
    isReviewTarget: true,
    review: null,
    supportSubmissionId: null,
  },
  canReviewNow: true,
})

const queue: ReviewQueueResponse = {
  cycle: cycle(3),
  serverTime: '2026-11-20T15:05:00Z',
  canReviewNow: true,
  awaitingReview: [item('task-help', 'round-h', 'Task làm thay', BINH, AN), item('task-own', 'round-o', 'Task tự làm', AN)],
  carryoverRequired: [],
  reviewed: [],
}

describe('S03 — hàng đợi duyệt của Solution 1 (Solution 2 · L3)', () => {
  it('[FE-01][R2-8][S2-D2] task nhận làm thay trong HÀNG ĐỢI có nhãn `Nhận làm thay`, Helper hiện tại, Member gốc, minh chứng, P_t — lấy từ dòng hàng đợi, không gọi chi tiết task', async () => {
    const api = mockApi([
      ['GET', dash, dashboard(GroupRole.LEAD, { leadPanel })],
      ['GET', `/groups/${GROUP_ID}/checkpoint-cycles/cyc-3/review-queue`, queue],
      ...shellRoutes(MINH, GroupRole.LEAD),
    ])
    renderApp(`/groups/${GROUP_ID}`)
    const takeover = (await screen.findByRole('link', { name: 'Task làm thay' })).closest('li') as HTMLElement
    const box = await within(takeover).findByTestId('queue-handoff')
    expect(within(box).getByText('Nhận làm thay')).toBeInTheDocument()
    expect(within(box).getByText('Người làm thay: Bình · Người phụ trách gốc: An')).toBeInTheDocument()
    expect(within(box).getByText('10,0000 điểm %')).toBeInTheDocument()
    expect(within(box).getByText('Chưa tính điểm — chờ nghiệm thu')).toBeInTheDocument()
    expect(within(takeover).getByRole('link', { name: 'PR Task làm thay' })).toBeInTheDocument()
    const own = screen.getByRole('link', { name: 'Task tự làm' }).closest('li') as HTMLElement
    expect(within(own).queryByTestId('queue-handoff')).not.toBeInTheDocument()
    expect(api.calls.some((c) => c.path.startsWith('/tasks/'))).toBe(false)
  })
})

describe('S03 — bảng task theo Member: lối đi tiếp (Solution 2 · L1)', () => {
  async function openBoard(rows: MemberTaskBoardRow[]) {
    const routes: ApiRoute[] = [
      ['GET', dash, dashboard(GroupRole.LEAD)],
      ['GET', `${dash}/members/${BINH.userId}`, { cycle: cycle(3), progress: dashboard().memberProgress[1], tasks: [] }],
      ['GET', `${dash}/members/${BINH.userId}/tasks`, memberBoard(rows)],
      ...shellRoutes(MINH, GroupRole.LEAD),
    ]
    mockApi(routes)
    const user = userEvent.setup()
    renderApp(`/groups/${GROUP_ID}`)
    const members = (await screen.findByRole('heading', { name: 'Tiến độ thành viên' })).closest('section') as HTMLElement
    await user.click(within(members).getByRole('button', { name: /Bình/ }))
    const sheet = await screen.findByRole('dialog', { name: 'Task của Bình' })
    await within(sheet).findByTestId('member-task-board')
    return sheet
  }
  const rowOf = (sheet: HTMLElement, name: string) => within(sheet).getByRole('link', { name }).closest('li') as HTMLElement

  it('[FE-08] task đã đưa lên Workspace: hiện trạng thái đang tìm/đang làm và mở được yêu cầu (kể cả khi đã có người nhận)', async () => {
    const sheet = await openBoard([
      boardRow('ACTIVE', { id: 't-pub', title: 'Task đã đăng' }, {
        helpRequestId: 'hr-9',
        helpRequestStatus: 'IN_PROGRESS',
        canPublishToWorkspace: false,
        publishBlockedCode: 'HELP_REQUEST_ALREADY_OPEN',
        publishBlockedMessage: 'Task này đã có yêu cầu hỗ trợ còn hiệu lực.',
      }),
    ])
    const row = rowOf(sheet, 'Task đã đăng')
    expect(within(row).getByText('Đang thực hiện', { selector: '[data-testid="board-help-status"] *' })).toBeInTheDocument()
    expect(within(row).getByRole('link', { name: 'Mở yêu cầu trên Workspace' })).toHaveAttribute('href', `/groups/${GROUP_ID}/help/hr-9`)
  })

  it('[FE-08] bị chặn vì kỳ đã chốt / bản nộp chờ duyệt: có lối đi tới đúng việc cần làm trên task', async () => {
    const sheet = await openBoard([
      boardRow('OVERDUE', { id: 't-carry', title: 'Task cần chuyển kỳ' }, {
        canPublishToWorkspace: false,
        publishBlockedCode: 'CARRYOVER_REQUIRED',
        publishBlockedMessage: 'Kỳ checkpoint của task đã chốt.',
      }),
      boardRow('AWAITING_REVIEW', { id: 't-await', title: 'Task chờ duyệt' }, {
        canPublishToWorkspace: false,
        publishBlockedCode: 'TASK_AWAITING_REVIEW',
        publishBlockedMessage: 'Task có kết quả đang chờ TL duyệt.',
      }),
    ])
    expect(within(rowOf(sheet, 'Task cần chuyển kỳ')).getByRole('link', { name: 'Chốt deadline xử lý tiếp' })).toHaveAttribute('href', `/groups/${GROUP_ID}/tasks/t-carry`)
    expect(within(rowOf(sheet, 'Task chờ duyệt')).getByRole('link', { name: 'Nghiệm thu bản đã nộp' })).toHaveAttribute('href', `/groups/${GROUP_ID}/tasks/t-await`)
  })
})

describe('S03 — dữ liệu mới từ server', () => {
  it('[R2-5] khối "Hỗ trợ đang mở" dùng nhãn trạng thái của server (tạm ngưng nhận đề nghị)', async () => {
    const paused = 'Tạm ngưng nhận đề nghị — chờ TL cập nhật'
    mockApi([
      [
        'GET',
        dash,
        dashboard(GroupRole.MEMBER, {
          openHelp: [
            {
              id: 'hr-1',
              groupId: GROUP_ID,
              title: 'Phần việc quá hạn',
              descriptionPreview: 'x',
              expectedOutput: null,
              task: { id: 'task-1', title: 'Thiết kế API' },
              postedBy: MINH,
              beneficiary: BINH,
              deadline: '2026-11-18T13:00:00Z',
              difficulty: 'HARD',
              estimatedEffortMinutes: null,
              points: null,
              pointLabel: null,
              status: 'OPEN',
              statusLabel: paused,
              myRoleInRequest: 'VIEWER',
              myOfferStatus: null,
              workId: null,
              createdAt: '2026-11-17T03:00:00Z',
            },
          ],
        }),
      ],
      ...shellRoutes(AN, GroupRole.MEMBER),
    ])
    renderApp(`/groups/${GROUP_ID}`)
    expect(await screen.findByText(paused)).toBeInTheDocument()
    expect(screen.queryByText('Đang nhận đề nghị')).not.toBeInTheDocument()
  })

  it('[R2-8] sheet task của thành viên (người xem không phải TL) dùng `takeover` để gắn nhãn `Nhận làm thay`', async () => {
    const row = { ...item('task-help', 'round-h', 'Task làm thay', BINH, AN).row }
    mockApi([
      ['GET', dash, dashboard(GroupRole.MEMBER)],
      ['GET', `${dash}/members/${BINH.userId}`, { cycle: cycle(3), progress: dashboard().memberProgress[1], tasks: [row] }],
      ...shellRoutes(AN, GroupRole.MEMBER),
    ])
    const user = userEvent.setup()
    renderApp(`/groups/${GROUP_ID}`)
    const members = (await screen.findByRole('heading', { name: 'Tiến độ thành viên' })).closest('section') as HTMLElement
    await user.click(within(members).getByRole('button', { name: /Bình/ }))
    const sheet = await screen.findByRole('dialog', { name: 'Task của Bình' })
    const li = (await within(sheet).findByRole('link', { name: 'Task làm thay' })).closest('li') as HTMLElement
    expect(within(li).getByText('Nhận làm thay')).toBeInTheDocument()
  })
})

describe('S03 — checkpoint dùng lịch chung (§7)', () => {
  it('[FE-11] nhãn giờ nhắc lấy từ dữ liệu kỳ (reminderAt/closesAt), không ghi cứng', async () => {
    const base = dashboard(GroupRole.MEMBER)
    const closesAt = base.nextCheckpoint!.cycle.closesAt
    const reminderAt = new Date(Date.parse(closesAt) - 6 * 3600_000).toISOString()
    mockApi([
      ['GET', dash, { ...base, nextCheckpoint: { ...base.nextCheckpoint!, cycle: { ...base.nextCheckpoint!.cycle, reminderAt } } }],
      ...shellRoutes(AN, GroupRole.MEMBER),
    ])
    renderApp(`/groups/${GROUP_ID}`)
    expect(await screen.findByText('Nhắc trước 6 giờ')).toBeInTheDocument()
    expect(screen.queryByText('Nhắc trước 7 giờ')).not.toBeInTheDocument()
  })
})
