import { useEffect, useRef, useState } from 'react'
import { useController, useForm, useWatch } from 'react-hook-form'
import { useNavigate } from 'react-router'
import { useCreateHelpRequest } from '@/api/help'
import { applyFieldErrors, isApiError } from '@/api/errors'
import { useTask, useTaskPages } from '@/api/tasks'
import { TaskStatus, type TaskSummary } from '@/api/types'
import { paths } from '@/app/routes'
import { Button, ButtonLink, FormField, InlineError, Input, MetaList, Modal, PointsText, Select, Textarea, UnsavedChangesGuard, useToast } from '@/components'
import { useT } from '@/i18n'
import { useFormatters } from '@/lib/timeZoneContext'
import { zonedTimeToIso } from '@/lib/zonedTime'
import { BlockedNextStep } from './BlockedNextStep'
import { deadlinePassedInOpenCycle, isDeadlineError } from './handoffDeadline'
import { HandoffDeadlineFields } from './HandoffDeadlineFields'
import styles from './HelpBoard.module.css'

interface Values {
  taskId: string
  title: string
  description: string
  expectedOutput: string
  effort: string
  skillNotes: string
  privacyChecked: boolean
  deadlineDate: string
  deadlineTime: string
}

/** Chỉ task chưa nộp hoặc đang cần sửa/cập nhật mới có thể đăng (server kiểm tra lại). */
const POSTABLE = new Set<TaskStatus>([TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.FIX_REQUIRED, TaskStatus.UPDATE_REQUIRED])

/** Trường công khai được điền sẵn từ task gốc (không lấy gì từ đề nghị riêng). */
const SOURCE_FIELDS = ['title', 'description', 'expectedOutput'] as const

/** Lý do nhìn thấy trước vì sao task đã chọn chưa đăng được. */
function blockedReason(task: TaskSummary) {
  if (task.taskStatus === TaskStatus.DONE) return 'helpBoard.reasonDone' as const
  if (task.taskStatus === TaskStatus.SUBMITTED) return 'helpBoard.reasonSubmitted' as const
  if (task.hasOpenHelpRequest) return 'helpBoard.reasonPublished' as const
  if (task.needsCarryover) return 'helpBoard.reasonCarryover' as const
  return null
}

/** S08 (chỉ TL): `+ Đăng yêu cầu` cho TOÀN BỘ task. Điểm P_t, deadline, độ khó do server điền. */
export function CreateHelpDialog({
  groupId,
  initialTaskId,
  supportRequestId,
  onClose,
}: {
  groupId: string
  initialTaskId?: string
  supportRequestId?: string
  onClose: () => void
}) {
  const t = useT()
  const f = useFormatters()
  const toast = useToast()
  const navigate = useNavigate()
  const create = useCreateHelpRequest(groupId)
  // T-03: chỉ tải task CHƯA hoàn thành (server lọc), cho phép tải thêm trang, và luôn tra riêng task được chọn sẵn theo id
  // — nhóm lớn không còn làm task muộn/quá hạn "biến mất" khỏi danh sách chọn.
  const [pageCount, setPageCount] = useState(1)
  const pages = useTaskPages(groupId, { size: 100, completion: 'UNFINISHED' }, pageCount)
  const lastPage = pages[pages.length - 1]?.data
  const hasMore = !!lastPage && lastPage.page + 1 < lastPage.totalPages
  const loadingMore = pages.some((p) => p.isFetching)
  const tasksFailed = pages.some((p) => p.isError)
  const preselected = useTask(initialTaskId ?? '')
  const loaded = pages.flatMap((p) => p.data?.items ?? [])
  const merged = preselected.data && !loaded.some((item) => item.id === preselected.data.id) ? [preselected.data, ...loaded] : loaded
  const options = merged.filter((task) => POSTABLE.has(task.taskStatus) && !task.hasOpenHelpRequest)
  const form = useForm<Values>({
    defaultValues: {
      taskId: initialTaskId ?? '',
      title: '',
      description: '',
      expectedOutput: '',
      effort: '',
      skillNotes: '',
      privacyChecked: false,
      deadlineDate: '',
      deadlineTime: '20:00',
    },
  })
  const [createdId, setCreatedId] = useState<string | null>(null)
  const errors = form.formState.errors
  // UI-01: select CÓ ĐIỀU KHIỂN. Với `register`, mỗi lần ô mất focus giá trị bị đọc lại từ DOM; khi danh sách chưa tải xong
  // DOM đang rỗng nên task chọn sẵn từ "Đưa lên Workspace" bị xóa mất.
  const { field: taskField } = useController({ control: form.control, name: 'taskId', rules: { required: t('helpBoard.errTask') } })
  const taskId = useWatch({ control: form.control, name: 'taskId' })
  const task = options.find((item) => item.id === taskId)
  const chosen = merged.find((item) => item.id === taskId)
  const reason = chosen ? blockedReason(chosen) : null
  // L2-6: hạn đã qua mà kỳ còn mở → TL phải chốt deadline xử lý tiếp ngay khi đăng, nếu không yêu cầu không nhận đề nghị
  const needsDeadline = !!task && deadlinePassedInOpenCycle(task)

  // Solution 2 · L1-3: form lấy từ task gốc. Chỉ ghi đè ô còn trống hoặc còn nguyên nội dung điền sẵn trước đó.
  const source = useTask(taskId)
  const detail = source.data?.id === taskId ? source.data : undefined
  const prefilled = useRef({ title: '', description: '', expectedOutput: '' })
  useEffect(() => {
    const next = { title: detail?.title ?? '', description: detail?.description ?? '', expectedOutput: detail?.expectedOutput ?? '' }
    for (const key of SOURCE_FIELDS) {
      const current = form.getValues(key)
      if (current === '' || current === prefilled.current[key]) form.setValue(key, next[key])
    }
    prefilled.current = next
  }, [detail, form])

  useEffect(() => {
    if (createdId) navigate(paths.helpRequest(groupId, createdId))
  }, [createdId, groupId, navigate])

  const submit = form.handleSubmit((values) => {
    if (create.isPending) return
    if (!task) return form.setError('taskId', { message: t('helpBoard.errTask') })
    const deadline = needsDeadline ? zonedTimeToIso(values.deadlineDate, values.deadlineTime, f.timeZone) : null
    if (needsDeadline && !deadline) return form.setError('deadlineDate', { message: t('helpBoard.errDeadline') })
    create.mutate(
      {
        taskId: task.id,
        beneficiaryId: task.currentExecutor.userId,
        // đề nghị riêng chỉ thuộc đúng task được mở form; chọn task khác thì không gửi kèm
        supportRequestId: task.id === initialTaskId ? (supportRequestId ?? null) : null,
        title: values.title.trim(),
        description: values.description.trim(),
        expectedOutput: values.expectedOutput.trim() || null,
        estimatedEffortMinutes: values.effort ? Number(values.effort) : null,
        skillNotes: values.skillNotes.trim() || null,
        privacyChecked: true,
        ...(deadline ? { deadline } : {}),
      },
      {
        onSuccess: (request) => {
          toast.success(t('helpBoard.posted'))
          setCreatedId(request.id)
        },
        onError: (error) => {
          if (needsDeadline && isDeadlineError(error) && isApiError(error)) form.setError('deadlineDate', { message: error.message })
          else applyFieldErrors(error, form.setError)
        },
      },
    )
  })

  return (
    <Modal
      open
      size="lg"
      onClose={onClose}
      title={t('helpBoard.createTitle')}
      description={t('helpBoard.createDescription')}
      footer={
        <>
          <Button variant="secondary" onClick={onClose}>
            {t('common.cancel')}
          </Button>
          <Button type="submit" form="help-form" loading={create.isPending}>
            {t('helpBoard.post')}
          </Button>
        </>
      }
    >
      <UnsavedChangesGuard when={form.formState.isDirty && !createdId} />
      <form id="help-form" noValidate onSubmit={(event) => void submit(event)} className={styles.stack}>
        <FormField label={t('fields.task')} required error={errors.taskId?.message} hint={tasksFailed ? t('helpBoard.tasksFailed') : undefined}>
          <Select {...taskField}>
            <option value="">{t('helpBoard.chooseTask')}</option>
            {options.map((item) => (
              <option key={item.id} value={item.id}>
                {item.title} — {item.currentExecutor.name}
              </option>
            ))}
          </Select>
        </FormField>
        {hasMore ? (
          <Button variant="ghost" loading={loadingMore} onClick={() => setPageCount((count) => count + 1)}>
            {t('helpBoard.loadMoreTasks')}
          </Button>
        ) : null}
        {chosen && reason ? (
          <div className={styles.stack}>
            <InlineError tone="warning" message={t('helpBoard.notPostable', { task: chosen.title, reason: t(reason) })} />
            <ButtonLink variant="secondary" to={paths.task(groupId, chosen.id)}>
              {t('helpBoard.openTask')}
            </ButtonLink>
          </div>
        ) : null}
        {task ? (
          <p className={styles.preview} role="status">
            {task.points
              ? t('helpBoard.preview', { points: f.pointsLabel(task.points.amount), task: task.title, name: task.currentExecutor.name })
              : t('helpBoard.previewNoPoints', { name: task.currentExecutor.name })}
          </p>
        ) : null}
        {task ? (
          <div role="group" aria-labelledby="help-source-title" className={styles.source}>
            <h3 id="help-source-title" className={styles.sourceTitle}>
              {t('helpBoard.sourceTitle')}
            </h3>
            <MetaList
              items={[
                { label: t('fields.task'), value: task.title },
                { label: t('helpBoard.executor'), value: task.currentExecutor.name },
                { label: t('fields.deadline'), value: task.deadline ? <time dateTime={task.deadline}>{f.dateTime(task.deadline)}</time> : null },
                { label: t('fields.difficulty'), value: task.difficulty ? t(`status.difficulty.${task.difficulty}`) : null },
                { label: t('fields.points'), value: task.points ? <PointsText>{f.pointsLabel(task.points.amount)}</PointsText> : t('helpDetail.noPoints') },
              ]}
            />
            <p>{source.isError ? t('helpBoard.sourceFailed') : t('helpBoard.sourceHint')}</p>
          </div>
        ) : null}
        {needsDeadline ? (
          <HandoffDeadlineFields
            // UI-02: rule ngay trên ô để một lần bấm Đăng thấy đủ mọi lỗi bắt buộc
            date={form.register('deadlineDate', { validate: (value) => !needsDeadline || !!value || t('helpBoard.errDeadline') })}
            time={form.register('deadlineTime')}
            error={errors.deadlineDate?.message}
            required
            cycle={task?.cycle}
          />
        ) : null}
        <FormField label={t('helpBoard.fieldTitle')} required error={errors.title?.message}>
          <Input {...form.register('title', { required: t('helpBoard.errTitle'), minLength: { value: 3, message: t('helpBoard.errTitle') }, maxLength: { value: 120, message: t('helpBoard.errTitle') } })} />
        </FormField>
        <FormField label={t('helpBoard.fieldDescription')} required hint={t('helpBoard.descriptionHint')} error={errors.description?.message}>
          <Textarea rows={4} {...form.register('description', { required: t('helpBoard.errDescription'), minLength: { value: 10, message: t('helpBoard.errDescription') }, maxLength: { value: 2000, message: t('helpBoard.errDescription') } })} />
        </FormField>
        <FormField label={t('helpBoard.fieldOutput')} hint={t('helpBoard.outputHint')} error={errors.expectedOutput?.message}>
          <Textarea rows={2} {...form.register('expectedOutput')} />
        </FormField>
        <FormField label={t('helpBoard.fieldEffort')} hint={t('helpBoard.effortHint')} error={errors.effort?.message}>
          <Input type="number" inputMode="numeric" min={1} max={100000} {...form.register('effort', { min: { value: 1, message: t('helpBoard.errEffort') }, max: { value: 100000, message: t('helpBoard.errEffort') } })} />
        </FormField>
        <FormField label={t('helpBoard.fieldSkills')} error={errors.skillNotes?.message}>
          <Textarea rows={2} {...form.register('skillNotes', { maxLength: { value: 1000, message: t('helpBoard.errSkills') } })} />
        </FormField>
        <label className={styles.check}>
          <input type="checkbox" {...form.register('privacyChecked', { validate: (value) => value || t('helpBoard.errPrivacy') })} />
          <span>{t('helpBoard.privacy')}</span>
        </label>
        {errors.privacyChecked ? <p role="alert" className={styles.error}>{errors.privacyChecked.message}</p> : null}
        {create.isError && !(needsDeadline && isDeadlineError(create.error)) && !(isApiError(create.error) && create.error.fieldErrors.length > 0) ? (
          <InlineError error={create.error} title={t('helpBoard.postFailed')} />
        ) : null}
        {create.isError && taskId ? <BlockedNextStep groupId={groupId} taskId={taskId} code={isApiError(create.error) ? create.error.code : null} /> : null}
      </form>
    </Modal>
  )
}
