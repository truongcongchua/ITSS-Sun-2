import { screen, within } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { GroupRole } from '@/api/types'
import { GROUP_ID, MINH, taskDetail } from '@/test/fixtures'
import { mockApi, renderApp, shellRoutes } from '@/test/renderApp'

afterEach(() => vi.unstubAllGlobals())

const submission = {
  id: 'sub-1',
  roundId: 'round-1',
  taskId: 'task-1',
  planRevisionId: 'plan-1',
  submissionNo: 1,
  submittedBy: MINH,
  resultNote: 'Đã xong giỏ hàng',
  evidence: [{ type: 'URL' as const, url: 'https://github.com/x/y/pull/9', label: 'PR #9' }],
  submittedAt: '2026-11-20T12:30:00Z',
  deadline: '2026-11-20T13:00:00Z',
  isOnTime: true,
  isReviewTarget: true,
  review: null,
  supportSubmissionId: null,
}

const open = async (review: unknown) => {
  mockApi([
    ['GET', '/tasks/task-1', taskDetail({ submissions: [{ ...submission, review } as never] })],
    ...shellRoutes(MINH, GroupRole.MEMBER),
  ])
  renderApp(`/groups/${GROUP_ID}/tasks/task-1`)
  const heading = await screen.findByRole('heading', { name: 'Lần nộp 1' })
  return heading.closest('li') as HTMLElement
}

describe('S05 — nhãn "bản TL sẽ xét"', () => {
  it('[UI-06] bản đang chờ duyệt có nhãn', async () => {
    const item = await open(null)
    expect(within(item).getByText('Bản TL sẽ xét')).toBeInTheDocument()
  })

  it('[UI-06] bản đã có quyết định của TL thì không còn "sẽ xét"', async () => {
    const item = await open({ id: 'rv-1', decision: 'ACCEPTED', reviewer: MINH, reviewedAt: '2026-11-20T15:01:00Z', issueDescription: null })
    expect(within(item).queryByText('Bản TL sẽ xét')).not.toBeInTheDocument()
  })
})
