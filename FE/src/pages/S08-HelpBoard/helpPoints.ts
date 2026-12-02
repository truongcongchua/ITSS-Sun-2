import { HelpRequestStatus, type PointAmount } from '@/api/types'
import type { TFunction } from '@/i18n'
import { formatPointsLabel } from '@/lib/format'

/** Nhãn P_t theo mốc của yêu cầu: chỉ khi còn hiệu lực mới là "khi TL duyệt"; đã nghiệm thu / đã đóng thì khác (§6.5). */
export function helpPointsLabel(t: TFunction, status: HelpRequestStatus, points: PointAmount): string {
  if (status === HelpRequestStatus.CANCELLED) return formatPointsLabel(points)
  const signed = formatPointsLabel(points, { signed: true })
  return status === HelpRequestStatus.COMPLETED
    ? t('helpBoard.pointsRecorded', { points: signed })
    : t('helpBoard.pointsAfterApproval', { points: signed })
}
