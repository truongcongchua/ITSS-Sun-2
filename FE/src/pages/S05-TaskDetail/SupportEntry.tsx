import { useCurrentUser } from '@/app/auth/authContext'
import { useGroup } from '@/app/group/groupContext'
import { paths } from '@/app/routes'
import { hasStatus } from '@/api/errors'
import { useTaskSupportRequests } from '@/api/support'
import type { TaskDetail } from '@/api/types'
import { ButtonLink, Card, InlineError, StatusChip, useStatusChip } from '@/components'
import { useT } from '@/i18n'
import { useFormatters } from '@/lib/timeZoneContext'
import styles from './TaskDetail.module.css'

/** Solution 2 · L1-5: đang đăng tìm người (`OPEN`) — người thực hiện vẫn là người cũ, chưa chuyển điểm. */
export function HelpPublishedNotice({ task }: { task: TaskDetail }) {
  const t = useT()
  const { groupId } = useGroup()
  // đã có Helper thì khối "Nhận làm thay" đảm nhiệm
  if (!task.helpRequestId || task.supportWorkId || task.isHistorical) return null
  return (
    <Card as="section" accent="info" className={styles.block}>
      <p>{t('handoff.publishedBanner', { name: task.currentExecutor.name })}</p>
      <div className={styles.buttonRow}>
        <ButtonLink variant="secondary" to={paths.helpRequest(groupId, task.helpRequestId)}>
          {t('handoff.publishedLink')}
        </ButtonLink>
      </div>
    </Card>
  )
}

/**
 * Đề nghị hỗ trợ RIÊNG của task, ngay trong chi tiết task: TL đọc được khó khăn Member báo (§5 L1), người gửi theo dõi
 * phương án TL xử lý (§3, §4). Chỉ liệt kê trạng thái; nội dung mở ở S07. Thành viên không liên quan không gọi API.
 */
export function PrivateSupportSection({ task }: { task: TaskDetail }) {
  const t = useT()
  const f = useFormatters()
  const chip = useStatusChip()
  const me = useCurrentUser()
  const { groupId, isLeader } = useGroup()
  const mayRead = isLeader || me.userId === task.currentExecutor.userId || me.userId === task.originalAssignee.userId
  const query = useTaskSupportRequests(groupId, task.id, mayRead)
  if (!mayRead) return null
  if (query.isError) {
    if (hasStatus(query.error, 403, 404)) return null
    return <InlineError error={query.error} title={t('support.sectionLoadFailed')} onRetry={() => void query.refetch()} />
  }
  const items = query.data?.items ?? []
  if (items.length === 0) return null
  return (
    <Card as="section" aria-labelledby="private-support-title" className={styles.block}>
      <h2 id="private-support-title" className={styles.blockTitle}>
        {t(isLeader ? 'support.sectionLead' : 'support.sectionMine')}
      </h2>
      <p className={styles.muted}>{t('support.sectionPrivacy')}</p>
      <ul className={styles.stack}>
        {items.map((request) => (
          <li key={request.id} className={styles.roundItem}>
            <div className={styles.blockHead}>
              <strong>{request.sender.name}</strong>
              <StatusChip size="sm" {...chip('support', request.status)} />
            </div>
            <p className={styles.muted}>
              <time dateTime={request.createdAt}>{f.dateTime(request.createdAt)}</time>
            </p>
            <div className={styles.buttonRow}>
              <ButtonLink variant="secondary" to={paths.difficulty(groupId, request.id)} preventScrollReset>
                {t('support.openRequest')}
              </ButtonLink>
            </div>
          </li>
        ))}
      </ul>
    </Card>
  )
}
