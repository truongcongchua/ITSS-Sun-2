import { useForm } from 'react-hook-form'
import { useUpdateHelpRequest } from '@/api/help'
import { applyFieldErrors, hasStatus, isApiError } from '@/api/errors'
import { useTask } from '@/api/tasks'
import { ErrorCode, type HelpRequestDetail } from '@/api/types'
import { useGroup } from '@/app/group/groupContext'
import { Button, FormField, InlineError, Input, Modal, Textarea, UnsavedChangesGuard, useToast } from '@/components'
import { useT } from '@/i18n'
import { zonedTimeToIso } from '@/lib/zonedTime'
import { deadlinePassedInOpenCycle, isDeadlineError } from '@/pages/S08-HelpBoard/handoffDeadline'
import { HandoffDeadlineFields } from '@/pages/S08-HelpBoard/HandoffDeadlineFields'
import styles from './HelpDetail.module.css'

interface Values {
  title: string
  description: string
  expectedOutput: string
  effort: string
  skillNotes: string
  deadlineDate: string
  deadlineTime: string
}

/**
 * TL sửa yêu cầu còn `OPEN` (`PATCH /help-requests/{id}`): nội dung công khai và — khi hạn của task đã qua mà kỳ còn mở —
 * deadline xử lý tiếp. Đổi điều người đề nghị đã đồng ý thì họ phải xác nhận lại (server làm).
 */
export function EditHelpDialog({
  data,
  groupId,
  onClose,
  onReload,
}: {
  data: HelpRequestDetail
  groupId: string
  onClose: () => void
  onReload: () => void
}) {
  const t = useT()
  const toast = useToast()
  const { timeZone } = useGroup()
  const update = useUpdateHelpRequest(groupId, data.id)
  const task = useTask(data.task.id)
  // yêu cầu đang bị chặn vì hạn đã qua → bắt buộc; task đã quá hạn nhưng yêu cầu đã có hạn mới → được đổi, không bắt buộc
  const required = [data.offerBlockedReason, data.acceptBlockedReason].some((reason) => reason?.code === ErrorCode.HANDOFF_DEADLINE_REQUIRED)
  const showDeadline = required || (!!task.data && deadlinePassedInOpenCycle(task.data))
  const form = useForm<Values>({
    defaultValues: {
      title: data.title,
      description: data.description,
      expectedOutput: data.expectedOutput ?? '',
      effort: data.estimatedEffortMinutes ? String(data.estimatedEffortMinutes) : '',
      skillNotes: data.skillNotes ?? '',
      deadlineDate: '',
      deadlineTime: '20:00',
    },
  })
  const errors = form.formState.errors

  const submit = form.handleSubmit((values) => {
    if (update.isPending) return
    const deadline = showDeadline && values.deadlineDate ? zonedTimeToIso(values.deadlineDate, values.deadlineTime, timeZone) : null
    if (showDeadline && !deadline && (required || values.deadlineDate)) {
      form.setError('deadlineDate', { message: t('helpBoard.errDeadline') })
      return
    }
    update.mutate(
      {
        title: values.title.trim(),
        description: values.description.trim(),
        expectedOutput: values.expectedOutput.trim() || null,
        estimatedEffortMinutes: values.effort ? Number(values.effort) : null,
        skillNotes: values.skillNotes.trim(),
        version: data.version,
        ...(deadline ? { deadline } : {}),
      },
      {
        onSuccess: () => {
          toast.success(t('helpDetail.updated'))
          onClose()
        },
        onError: (error) => {
          if (isDeadlineError(error) && showDeadline && isApiError(error)) form.setError('deadlineDate', { message: error.message })
          else applyFieldErrors(error, form.setError)
          if (hasStatus(error, 409)) onReload()
        },
      },
    )
  })

  const generalError = update.isError && !(showDeadline && isDeadlineError(update.error)) && !(isApiError(update.error) && update.error.fieldErrors.length > 0)

  return (
    <Modal
      open
      size="lg"
      onClose={onClose}
      title={t('helpDetail.editTitle')}
      description={t('helpDetail.editDescription')}
      footer={
        <>
          <Button variant="secondary" onClick={onClose}>
            {t('common.cancel')}
          </Button>
          <Button type="submit" form="help-edit-form" loading={update.isPending}>
            {t('helpDetail.editSave')}
          </Button>
        </>
      }
    >
      <UnsavedChangesGuard when={form.formState.isDirty && !update.isSuccess} />
      <form id="help-edit-form" noValidate onSubmit={(event) => void submit(event)} className={styles.stack}>
        <FormField label={t('helpBoard.fieldTitle')} required error={errors.title?.message}>
          <Input {...form.register('title', { required: t('helpBoard.errTitle'), minLength: { value: 3, message: t('helpBoard.errTitle') }, maxLength: { value: 120, message: t('helpBoard.errTitle') } })} />
        </FormField>
        <FormField label={t('helpBoard.fieldDescription')} required hint={t('helpBoard.descriptionHint')} error={errors.description?.message}>
          <Textarea rows={4} {...form.register('description', { required: t('helpBoard.errDescription'), minLength: { value: 10, message: t('helpBoard.errDescription') }, maxLength: { value: 2000, message: t('helpBoard.errDescription') } })} />
        </FormField>
        <FormField label={t('helpBoard.fieldOutput')} error={errors.expectedOutput?.message}>
          <Textarea rows={2} {...form.register('expectedOutput')} />
        </FormField>
        <FormField label={t('helpBoard.fieldEffort')} hint={t('helpBoard.effortHint')} error={errors.effort?.message}>
          <Input type="number" inputMode="numeric" min={1} max={100000} {...form.register('effort', { min: { value: 1, message: t('helpBoard.errEffort') }, max: { value: 100000, message: t('helpBoard.errEffort') } })} />
        </FormField>
        <FormField label={t('helpBoard.fieldSkills')} error={errors.skillNotes?.message}>
          <Textarea rows={2} {...form.register('skillNotes', { maxLength: { value: 1000, message: t('helpBoard.errSkills') } })} />
        </FormField>
        {showDeadline ? (
          <HandoffDeadlineFields
            date={form.register('deadlineDate')}
            time={form.register('deadlineTime')}
            error={errors.deadlineDate?.message}
            required={required}
            cycle={task.data?.cycle}
          />
        ) : null}
        {generalError ? <InlineError error={update.error} title={t('helpDetail.editFailed')} /> : null}
      </form>
    </Modal>
  )
}
