import { isApiError } from '@/api/errors'
import { ErrorCode, TaskTimeliness, type TaskSummary } from '@/api/types'

/** Mã lỗi của server thuộc về ô "deadline xử lý tiếp". */
const DEADLINE_CODES = new Set<string>([
  ErrorCode.HANDOFF_DEADLINE_REQUIRED,
  ErrorCode.HANDOFF_DEADLINE_INVALID,
  ErrorCode.DEADLINE_CHANGE_NOT_ALLOWED,
  ErrorCode.DEADLINE_OUTSIDE_CYCLE,
  ErrorCode.DEADLINE_AFTER_GROUP_DEADLINE,
])

export const isDeadlineError = (error: unknown) => isApiError(error) && DEADLINE_CODES.has(error.code)

/**
 * Hạn của task đã qua mà kỳ còn mở (server tính `timeliness`/`needsCarryover`; FE không so với đồng hồ máy):
 * đăng yêu cầu phải kèm deadline xử lý tiếp (Solution 2 · L2-6).
 */
export const deadlinePassedInOpenCycle = (task: TaskSummary) => task.timeliness === TaskTimeliness.OVERDUE_NO_RESULT && !task.needsCarryover
