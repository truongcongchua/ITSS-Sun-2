import type { UseFormRegisterReturn } from 'react-hook-form'
import type { CycleRef } from '@/api/types'
import { useGroup } from '@/app/group/groupContext'
import { FormField, Input } from '@/components'
import { useT } from '@/i18n'
import { formatCalendarDate } from '@/lib/zonedTime'
import styles from './HelpBoard.module.css'

/** Ngày + giờ "deadline xử lý tiếp" theo múi giờ nhóm; ràng buộc (tương lai, trong kỳ, hạn nhóm) do server kiểm. */
export function HandoffDeadlineFields({
  date,
  time,
  error,
  required,
  cycle,
}: {
  date: UseFormRegisterReturn
  time: UseFormRegisterReturn
  error?: string
  required?: boolean
  cycle?: CycleRef
}) {
  const t = useT()
  const { group, timeZone } = useGroup()
  return (
    <div className={styles.deadline}>
      <FormField label={t('helpBoard.deadlineDate')} required={required} error={error}>
        <Input type="date" {...date} />
      </FormField>
      <FormField label={t('helpBoard.deadlineTime')} required={required}>
        <Input type="time" {...time} />
      </FormField>
      <p className={styles.deadlineHint}>
        {t('helpBoard.deadlineHint', { zone: timeZone, cycle: cycle?.label ?? '—', group: formatCalendarDate(group.deadline) })}
      </p>
    </div>
  )
}
