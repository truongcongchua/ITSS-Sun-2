import { Link } from 'react-router'
import { CheckpointTaskResult, TaskStatus, TaskTimeliness, type CycleTaskRow, type LeadPanel, type ReviewQueueItem } from '@/api/types'
import { useReviewQueue } from '@/api/tasks'
import { paths } from '@/app/routes'
import { InlineError, LoadingSkeleton, PointsText, StatusChip, useStatusChip } from '@/components'
import { useT } from '@/i18n'
import { useFormatters } from '@/lib/timeZoneContext'
import { Section } from './blocks'
import styles from './Overview.module.css'

/** Solution 2 · L3: ngay trong hàng đợi — nhãn `Nhận làm thay`, Helper hiện tại, Member gốc, P_t. */
function TakeoverInfo({ row }: { row: CycleTaskRow }) {
  const t = useT()
  const f = useFormatters()
  if (!row.takeover) return null
  return (
    <div className={styles.queueHandoff} data-testid="queue-handoff">
      <StatusChip tone="info" size="sm" icon="users" label={t('handoff.badge')} />
      <p>{t('handoff.queueLine', { helper: row.currentExecutor.name, original: row.originalAssignee.name })}</p>
      {row.points ? (
        // mọi dòng ở hàng đợi đều chưa được nghiệm thu
        <p>
          <PointsText>{f.pointsLabel(row.points)}</PointsText>
          {' · '}
          <span>{t('handoff.pendingNoPoints')}</span>
        </p>
      ) : null}
    </div>
  )
}

function resultState(row: CycleTaskRow, t: ReturnType<typeof useT>) {
  if (row.taskStatus === TaskStatus.DONE) return { label: t('overview.resultAccepted'), tone: 'success' as const }
  if (row.taskStatus === TaskStatus.SUBMITTED) return { label: t('overview.resultPendingReview'), tone: 'pending' as const }
  if (row.taskStatus === TaskStatus.FIX_REQUIRED || row.taskStatus === TaskStatus.UPDATE_REQUIRED) {
    return { label: t('overview.resultNeedsWork'), tone: 'warning' as const }
  }
  if (row.declaredResult === CheckpointTaskResult.RESULT_MISSING || row.timeliness === TaskTimeliness.OVERDUE_NO_RESULT) {
    return { label: t('overview.resultMissing'), tone: 'warning' as const }
  }
  if (row.declaredResult === CheckpointTaskResult.RESULT_SUBMITTED) {
    return { label: t('overview.resultDeclared'), tone: 'info' as const }
  }
  return { label: t('overview.resultMissing'), tone: 'muted' as const }
}

function QueueList({ groupId, items }: { groupId: string; items: ReviewQueueItem[] }) {
  const chip = useStatusChip()
  const t = useT()
  const f = useFormatters()
  return (
    <ul className={styles.stack}>
      {items.map(({ row, submission }) => (
        <li key={`${row.taskId}-${row.roundId}`} className={styles.queueItem}>
          <Link to={paths.task(groupId, row.taskId) + '?roundId=' + encodeURIComponent(row.roundId)} className={styles.actionLink}>
            {row.title}
          </Link>
          <p className={styles.muted}>{row.assignee.name} · {f.dateTime(row.deadline)}</p>
          <TakeoverInfo row={row} />
          {submission?.resultNote ? <p>{submission.resultNote}</p> : null}
          {submission ? <p className={styles.muted}>{t('overview.leadResultSubmittedAt', { at: f.dateTime(submission.submittedAt) })}</p> : null}
          {submission?.evidence.map((e) => <a key={e.url} href={e.url} target="_blank" rel="noreferrer">{e.label || e.url}</a>)}
          {row.reportNote ? <p>{row.reportNote}</p> : null}
          {row.expectedCompletionAt ? <p>{t('workflow.proposed', { at: f.dateTime(row.expectedCompletionAt) })}</p> : null}
          <div className={styles.queueStatuses}>
            <StatusChip
              tone={row.reported ? 'success' : 'warning'}
              size="sm"
              label={row.reported ? t('overview.reportPresent') : t('overview.reportMissing')}
            />
            <StatusChip {...resultState(row, t)} size="sm" />
          </div>
          <StatusChip tone={chip('timeliness', row.timeliness).tone} size="sm" label={row.timelinessLabel} />
        </li>
      ))}
    </ul>
  )
}

/** Khu dành cho TL: hàng đợi kế hoạch chờ duyệt, đề nghị hỗ trợ riêng, kiểm tra kỳ sau checkpoint (spec S03 #5). */
export function LeadBlock({ groupId, panel }: { groupId: string; panel: LeadPanel }) {
  const t = useT()
  const f = useFormatters()
  const chip = useStatusChip()
  const review = panel.reviewCycle
  const queue = useReviewQueue(groupId, review?.cycleId, !!review)

  return (
    <Section id="ov-lead" title={t('overview.leadTitle')}>
      <div className={styles.leadGrid}>
        <div>
          <h3 className={styles.subTitle}>
            {t('overview.leadPlans')} ({panel.pendingPlans.count})
          </h3>
          {panel.pendingPlans.items.length === 0 ? (
            <p className={styles.muted}>{t('overview.leadPlansEmpty')}</p>
          ) : (
            <ul className={styles.stack}>
              {panel.pendingPlans.items.map((plan) => (
                <li key={plan.planId} className={styles.queueItem}>
                  <Link to={`${paths.task(groupId, plan.taskId)}?planId=${encodeURIComponent(plan.planId)}`} className={styles.actionLink}>
                    {plan.taskTitle}
                  </Link>
                  <StatusChip
                    tone={plan.isChange ? 'warning' : 'pending'}
                    size="sm"
                    label={plan.isChange ? t('overview.leadPlanChange') : t('overview.leadPlanNew')}
                  />
                  <p className={styles.muted}>{t('overview.leadPlanBy', { name: plan.assignee.name, time: f.dateTime(plan.submittedAt) })}</p>
                </li>
              ))}
            </ul>
          )}
        </div>

        <div>
          <h3 className={styles.subTitle}>
            {t('overview.leadSupport')} ({panel.privateSupportRequests.count})
          </h3>
          {panel.privateSupportRequests.items.length === 0 ? (
            <p className={styles.muted}>{t('overview.leadSupportEmpty')}</p>
          ) : (
            <ul className={styles.stack}>
              {panel.privateSupportRequests.items.map((request) => (
                <li key={request.id} className={styles.queueItem}>
                  <Link to={paths.difficulty(groupId, request.id)} preventScrollReset className={styles.actionLink}>
                    {t('overview.leadSupportFrom', { name: request.sender.name, task: request.taskTitle })}
                  </Link>
                  <p className={styles.muted}>{f.relative(request.createdAt)}</p>
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>

      {review ? (
        <div className={styles.reviewBox}>
          <h3 className={styles.subTitle}>{t('overview.leadReview')}</h3>
          <StatusChip tone={chip('cyclePhase', review.phase).tone} size="sm" label={chip('cyclePhase', review.phase).label} />
          <p>{review.headline}</p>
          {review.notRespondedMembers.length > 0 ? (
            <p className={styles.muted}>
              {t('overview.leadNotResponded', { names: review.notRespondedMembers.map((member) => member.name).join(', ') })}
            </p>
          ) : null}
          {queue.isPending ? <LoadingSkeleton variant="text" lines={2} /> : null}
          {queue.isError ? <InlineError error={queue.error} onRetry={() => void queue.refetch()} /> : null}
          {queue.data ? (
            <>
              {!queue.data.canReviewNow ? <p className={styles.muted}>{t('overview.leadReviewNotYet')}</p> : null}
              {queue.data.awaitingReview.length > 0 ? (
                <>
                  <h4>{t('overview.leadReviewAwaiting')}</h4>
                  <QueueList groupId={groupId} items={queue.data.awaitingReview} />
                </>
              ) : null}
              {queue.data.carryoverRequired.length > 0 ? (
                <>
                  <h4>{t('overview.leadReviewCarryover')}</h4>
                  <QueueList groupId={groupId} items={queue.data.carryoverRequired} />
                </>
              ) : null}
              {queue.data.awaitingReview.length === 0 && queue.data.carryoverRequired.length === 0 ? (
                <p className={styles.muted}>{t('overview.leadReviewNone')}</p>
              ) : null}
            </>
          ) : null}
        </div>
      ) : null}
    </Section>
  )
}
