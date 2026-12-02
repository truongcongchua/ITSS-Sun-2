import { paths } from '@/app/routes'
import { ButtonLink } from '@/components'
import { useT } from '@/i18n'

/** Mã chặn → việc TL làm tiếp trên chính task. `HANDOFF_DEADLINE_REQUIRED` xử lý ngay trên yêu cầu (hộp sửa). */
const NEXT_STEPS = {
  CARRYOVER_REQUIRED: 'handoff.nextCarryover',
  TASK_AWAITING_REVIEW: 'handoff.nextReview',
  INDEPENDENT_REVIEWER_REQUIRED: 'handoff.nextReviewer',
  CHECKPOINT_ALREADY_REPORTED: 'handoff.nextAfterCutoff',
  TASK_CHANGED_SINCE_PUBLISH: 'handoff.nextChanged',
  TASK_ALREADY_DONE: 'handoff.nextOpenTask',
  TASK_NOT_TRANSFERABLE: 'handoff.nextOpenTask',
} as const

/** Server chặn đăng/chấp thuận vì còn một bước phải làm trên chính task: dẫn TL tới đó (Solution 2 · L1-4, L2-6). */
export function BlockedNextStep({ groupId, taskId, code }: { groupId: string; taskId: string; code: string | null | undefined }) {
  const t = useT()
  const key = NEXT_STEPS[code as keyof typeof NEXT_STEPS]
  if (!key) return null
  return (
    <ButtonLink variant="secondary" to={paths.task(groupId, taskId)}>
      {t(key)}
    </ButtonLink>
  )
}
