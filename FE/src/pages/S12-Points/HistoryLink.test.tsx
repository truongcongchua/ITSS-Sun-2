import { screen, within } from '@testing-library/react'
import { QueryClient } from '@tanstack/react-query'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { invalidateTaskData } from '@/api/tasks'
import { GroupRole, type PointHistoryItem } from '@/api/types'
import { AN, BINH, GROUP_ID } from '@/test/fixtures'
import { mockApi, renderApp, shellRoutes } from '@/test/renderApp'

afterEach(() => vi.unstubAllGlobals())

/** Đúng hình dạng BE: sự kiện phân công KHÔNG có `workId` (chỉ khoản đã ghi mới nối được tới contribution). */
const assignmentOut: PointHistoryItem = {
  id: 'asg-1',
  group: 'ASSIGNMENT',
  kind: 'ASSIGNMENT_OUT',
  occurredAt: '2026-11-21T05:00:00Z',
  task: { id: 'task-1', title: 'Thiết kế API' },
  delta: null,
  runningTotal: null,
  source: null,
  approvedBy: null,
  label: 'Quyền nhận 10,0000 điểm % của task Thiết kế API đã chuyển cho An (chưa phải điểm đã ghi)',
  reason: null,
  ledgerEntryId: null,
  workId: null,
}

describe('S12 — lịch sử task đã chuyển đi / nhận thêm (M3, §8.14)', () => {
  it('[FE-07][S2-D11] sự kiện chuyển/nhận mở được task để xem lịch sử bàn giao', async () => {
    mockApi([
      ['GET', `/groups/${GROUP_ID}/points/me/ledger`, { items: [assignmentOut], page: 0, size: 10, totalItems: 1, totalPages: 1 }],
      ...shellRoutes(BINH, GroupRole.MEMBER),
    ])
    renderApp(`/groups/${GROUP_ID}/points?tab=history`)
    expect(await screen.findByText(assignmentOut.label)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Mở task' })).toHaveAttribute('href', `/groups/${GROUP_ID}/tasks/task-1`)
  })
})

describe('S12 — task đã chuyển đi: đã ghi điểm hay chưa (§6.5)', () => {
  const row = (taskId: string, title: string, recorded: boolean) => ({
    taskId,
    title,
    difficulty: 'HARD',
    points: { pointUnits: 100000, percentLabel: '10,0000' },
    originalAssignee: BINH,
    currentRecipient: AN,
    source: 'OWN',
    cycle: null,
    deadline: null,
    status: 'TRANSFERRED_OUT',
    statusLabel: 'Đã chuyển đi',
    transferredTo: AN,
    heldForRequest: false,
    helpRequestId: 'hr-1',
    workId: 'work-1',
    recorded,
  })

  it('[R2-9][UI-05] phân biệt "đã ghi cho người nhận" với "chưa ghi điểm"', async () => {
    const zero = { pointUnits: 0, percentLabel: '0,0000' }
    mockApi([
      [
        'GET',
        `/groups/${GROUP_ID}/points/me`,
        {
          policyActive: true,
          statusLabel: null,
          memberCount: 5,
          initialPoints: zero,
          confirmedPoints: zero,
          pendingPoints: zero,
          potentialPoints: zero,
          transferredOut: { points: zero, taskCount: 2 },
          takenOver: { points: zero, taskCount: 0 },
          pendingTransfer: { heldPoints: zero, openRequestCount: 0 },
          unallocatedReservePoints: zero,
          goalCompletionPercentLabel: null,
        },
      ],
      [
        'GET',
        `/groups/${GROUP_ID}/points/me/tasks`,
        { items: [row('t-done', 'Task đã nghiệm thu', true), row('t-open', 'Task đang làm', false)], page: 0, size: 10, totalItems: 2, totalPages: 1 },
      ],
      ['GET', `/groups/${GROUP_ID}/points/me/simulation-candidates`, { transferable: [], takeable: [] }],
      ...shellRoutes(BINH, GroupRole.MEMBER),
    ])
    renderApp(`/groups/${GROUP_ID}/points`)
    const done = (await screen.findByRole('link', { name: 'Task đã nghiệm thu' })).closest('li') as HTMLElement
    expect(within(done).getByText('Đã chuyển cho An · đã nghiệm thu, điểm ghi cho An')).toBeInTheDocument()
    const open = screen.getByRole('link', { name: 'Task đang làm' }).closest('li') as HTMLElement
    expect(within(open).getByText('Đã chuyển cho An · chưa ghi điểm, chờ nghiệm thu')).toBeInTheDocument()
    // [UI-05] task đã chuyển đi không được mô tả là "Tự làm"
    for (const card of [done, open]) {
      expect(within(card).queryByText('Tự làm')).not.toBeInTheDocument()
      expect(within(card).getByText('Phần của bạn, đã chuyển đi')).toBeInTheDocument()
    }
  })
})

describe('cache sau khi duyệt / chuyển kỳ', () => {
  it('[FE-12] ghi vào task làm cũ cả yêu cầu hỗ trợ trên Workspace (COMPLETED, deadline mới)', () => {
    const client = new QueryClient()
    client.setQueryData(['help', 'detail', 'hr-1'], { status: 'SUBMITTED' })
    client.setQueryData(['help', 'list', GROUP_ID, {}], { items: [] })
    invalidateTaskData(client, GROUP_ID, 'task-1')
    expect(client.getQueryState(['help', 'detail', 'hr-1'])?.isInvalidated).toBe(true)
    expect(client.getQueryState(['help', 'list', GROUP_ID, {}])?.isInvalidated).toBe(true)
  })
})
