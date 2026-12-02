package app.hanare.help;

import app.hanare.common.ApiException;
import app.hanare.common.DbTime;
import app.hanare.points.Err;
import app.hanare.points.TaskReader;
import app.hanare.points.TaskReader.BudgetFacts;
import app.hanare.points.TaskReader.SubmissionFacts;
import app.hanare.points.TaskReader.TaskFacts;
import app.hanare.task.TaskDeadline;
import app.hanare.task.TaskWritePolicy;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Điều kiện và tác động lên task của việc nhờ làm thay (spec 12.8.4, Solution 2 §5): đăng được / còn nhận đề nghị / chấp
 * thuận được; revision hiệu lực {@code TL_SUPPORT_HANDOFF}, đổi người có quyền nhận điểm (assignment mới, cũ → SUPERSEDED).
 * Ghi bằng SQL của gói help, giữ nguyên bất biến DB; luôn gọi trong transaction của thao tác nghiệp vụ.
 */
@Component
public class HandoffService {

	private final JdbcClient jdbc;
	private final TaskReader tasks;
	private final HelpNotices notices;
	private final java.time.Clock clock;

	public HandoffService(JdbcClient jdbc, TaskReader tasks, HelpNotices notices, java.time.Clock clock) {
		this.jdbc = jdbc;
		this.tasks = tasks;
		this.notices = notices;
		this.clock = clock;
	}

	/**
	 * Task đăng lên Workspace được không: chưa được chấp nhận, đã có kế hoạch hiệu lực, không còn bản nộp chờ TL duyệt,
	 * không có bản sửa kế hoạch đang xử lý, kỳ còn mở. KHÔNG xét báo cáo checkpoint: đăng chỉ mở đề nghị, không đổi gì
	 * của kỳ đã báo cáo (L1-2).
	 */
	public void requirePublishable(TaskFacts f) {
		if (f.archived()) {
			throw ApiException.notFound("Không tìm thấy task.");
		}
		Optional<SubmissionFacts> sub = tasks.latestSubmission(f.roundId());
		if ("ACCEPTED".equals(f.roundState()) || sub.map(s -> "ACCEPTED".equals(s.decision())).orElse(false)) {
			throw Err.conflict("TASK_ALREADY_DONE", "Task đã được chấp nhận, không thể nhờ làm thay.");
		}
		if (!f.hasEffectivePlan()) {
			throw Err.conflict("TASK_NOT_TRANSFERABLE", "Task chưa có kế hoạch được duyệt nên chưa thể nhờ làm thay.");
		}
		if (sub.map(s -> s.decision() == null).orElse(false)) {
			throw Err.conflict("TASK_AWAITING_REVIEW", "Task có kết quả đang chờ TL duyệt; hãy kiểm tra kết quả đó trước.");
		}
		if (tasks.inFlightRevision(f.roundId()).isPresent()) {
			throw Err.conflict("TASK_NOT_TRANSFERABLE", "Task đang có bản sửa kế hoạch chưa được xử lý.");
		}
		// T-07: kỳ của task đã chốt mà chưa chuyển kỳ → nói rõ bước cần làm thay vì "vòng đã nộp/đã khóa" chung chung
		if (periodClosed(f)) {
			throw carryoverRequired();
		}
		if (!"ACTIVE".equals(f.roundState()) || sub.isPresent()
				|| !("OPEN".equals(f.cycleStatus()) || "SCHEDULED".equals(f.cycleStatus()))) {
			throw ApiException.invalidState("Vòng đã nộp hoặc đã khóa.");
		}
	}

	/** Đổi người thực hiện ngay được không (chấp thuận): thêm điều kiện chưa có báo cáo checkpoint đã gửi cho vòng này. */
	public void requireTransferable(TaskFacts f) {
		requirePublishable(f);
		if (TaskWritePolicy.reported(jdbc, f.roundId())) {
			throw checkpointAlreadyReported();
		}
	}

	/** §4.7: báo cáo đã gửi khóa đổi người thực hiện trong kỳ đang mở; nói đúng bước tiếp theo. */
	static ApiException checkpointAlreadyReported() {
		return Err.conflict("CHECKPOINT_ALREADY_REPORTED",
				"Người phụ trách đã gửi báo cáo checkpoint cho task này nên chưa đổi được người thực hiện trong kỳ đang mở. "
						+ "Sau giờ chốt, TL chốt deadline xử lý tiếp (chuyển kỳ) rồi thực hiện bàn giao.");
	}

	private static ApiException carryoverRequired() {
		return Err.conflict("CARRYOVER_REQUIRED",
				"Kỳ checkpoint của task đã chốt. TL cần chốt deadline xử lý tiếp (chuyển kỳ) cho task này rồi mới đăng lên "
						+ "Workspace hoặc chấp thuận người hỗ trợ.");
	}

	private boolean periodClosed(TaskFacts f) {
		return f.cycleClosesAt() != null && clock.instant().isAfter(f.cycleClosesAt());
	}

	private static ApiException deadlineRequired() {
		return Err.conflict("HANDOFF_DEADLINE_REQUIRED",
				"Deadline của task đã qua. TL cần chốt deadline xử lý tiếp trên yêu cầu hỗ trợ, sau đó người đề nghị xác nhận lại.");
	}

	/**
	 * M1: yêu cầu OPEN chỉ nhận đề nghị mới khi người đề nghị còn có thể làm được: task chưa nộp/chưa DONE, kỳ còn mở,
	 * deadline trên yêu cầu chưa qua và người được hỗ trợ vẫn là người thực hiện.
	 */
	public Optional<ApiException> offerBlocker(UUID projectId, UUID taskId, UUID beneficiary, Instant requestDeadline) {
		TaskFacts f = tasks.facts(projectId, taskId).orElse(null);
		if (f == null || f.archived()) {
			return Optional.of(Err.conflict("HELP_REQUEST_NOT_OPEN", "Task của yêu cầu không còn."));
		}
		Optional<SubmissionFacts> sub = tasks.latestSubmission(f.roundId());
		if ("ACCEPTED".equals(f.roundState()) || sub.map(s -> "ACCEPTED".equals(s.decision())).orElse(false)) {
			return Optional.of(Err.conflict("TASK_ALREADY_DONE", "Task đã được chấp nhận, không nhận thêm đề nghị."));
		}
		if (sub.map(s -> s.decision() == null).orElse(false)) {
			return Optional.of(Err.conflict("TASK_AWAITING_REVIEW", "Task có kết quả đang chờ TL duyệt nên tạm ngưng nhận đề nghị."));
		}
		if (periodClosed(f)) {
			return Optional.of(carryoverRequired());
		}
		if (clock.instant().isAfter(requestDeadline)) {
			return Optional.of(deadlineRequired());
		}
		if (!beneficiary.equals(tasks.executorOf(f))) {
			return Optional.of(Err.conflict("TASK_NOT_TRANSFERABLE", "Người thực hiện task đã thay đổi kể từ khi đăng yêu cầu."));
		}
		return Optional.empty();
	}

	/** L2-1 / L2-6: deadline và độ khó trên yêu cầu (điều Helper đã đồng ý) còn hợp lệ và khớp task. */
	public void requireAgreedTerms(TaskFacts f, Instant agreedDeadline, String agreedDifficulty) {
		Instant now = clock.instant();
		if (now.isAfter(agreedDeadline)) {
			throw deadlineRequired();
		}
		boolean replacesPassedDeadline = f.deadline() != null && now.isAfter(f.deadline());
		if (!Objects.equals(agreedDifficulty, f.difficulty())
				|| (!replacesPassedDeadline && !sameInstant(agreedDeadline, f.deadline()))) {
			throw Err.conflict("TASK_CHANGED_SINCE_PUBLISH",
					"Task đã đổi so với yêu cầu đang đăng. Hãy hủy yêu cầu rồi đăng lại để người đề nghị đồng ý nội dung mới.");
		}
	}

	/** Lý do chưa chấp thuận được (để hiển thị trước khi TL bấm) — cùng điều kiện với accept-offer. */
	public Optional<ApiException> acceptBlocker(UUID projectId, UUID taskId, UUID beneficiary, Instant agreedDeadline,
			String agreedDifficulty) {
		try {
			TaskFacts f = tasks.facts(projectId, taskId).orElseThrow(() -> ApiException.notFound("Không tìm thấy task."));
			requireTransferable(f);
			if (!beneficiary.equals(tasks.executorOf(f))) {
				throw Err.conflict("TASK_NOT_TRANSFERABLE", "Người thực hiện task đã thay đổi kể từ khi đăng yêu cầu.");
			}
			requireAgreedTerms(f, agreedDeadline, agreedDifficulty);
			return Optional.empty();
		}
		catch (ApiException e) {
			return Optional.of(e);
		}
	}

	/** L2-6: deadline xử lý tiếp TL chốt trên yêu cầu khi hạn cũ đã qua mà kỳ hiện tại còn mở. */
	public Instant checkNextDeadline(TaskFacts f, Instant requested) {
		Instant now = clock.instant();
		if (periodClosed(f)) {
			throw carryoverRequired();
		}
		if (f.deadline() == null || !now.isAfter(f.deadline())) {
			throw Err.conflict("DEADLINE_CHANGE_NOT_ALLOWED",
					"Deadline của task chưa qua; muốn đổi hạn, người phụ trách gửi đề xuất thay đổi kế hoạch.");
		}
		if (!requested.isAfter(now)) {
			throw Err.unprocessable("HANDOFF_DEADLINE_INVALID", "Deadline xử lý tiếp phải ở tương lai.");
		}
		if (!requested.isAfter(f.cyclePeriodStart()) || requested.isAfter(f.cycleClosesAt())) {
			throw ApiException.of(HttpStatus.UNPROCESSABLE_ENTITY, "DEADLINE_OUTSIDE_CYCLE",
					"Deadline xử lý tiếp phải nằm trong kỳ hiện tại; muốn sang kỳ sau, chờ giờ chốt rồi chuyển kỳ.");
		}
		if (requested.isAfter(new TaskDeadline(jdbc).groupLimit(f.projectId()))) {
			throw ApiException.of(HttpStatus.UNPROCESSABLE_ENTITY, "DEADLINE_AFTER_GROUP_DEADLINE", "Deadline vượt hạn nhóm.");
		}
		return requested.truncatedTo(ChronoUnit.MILLIS);
	}

	static boolean sameInstant(Instant a, Instant b) {
		return a == null || b == null ? a == b : a.truncatedTo(ChronoUnit.MILLIS).equals(b.truncatedTo(ChronoUnit.MILLIS));
	}

	/**
	 * L2-1: bản kế hoạch mới được duyệt khi task đã đăng lên Workspace. Yêu cầu đang mở lấy hạn/độ khó mới và buộc mọi đề
	 * nghị xác nhận lại; yêu cầu đã có Helper chỉ cập nhật hạn hiện hành (phạm vi đã đồng ý giữ nguyên ở support_works).
	 */
	public void onPlanChanged(UUID taskId, UUID roundId, app.hanare.task.TaskReader.Plan before,
			app.hanare.task.TaskReader.Plan after) {
		if (before == null || (Objects.equals(before.title(), after.title())
				&& Objects.equals(before.description(), after.description())
				&& Objects.equals(before.expectedOutput(), after.expectedOutput())
				&& sameInstant(before.deadline(), after.deadline())
				&& Objects.equals(before.difficulty(), after.difficulty()))) {
			return;
		}
		Instant now = clock.instant();
		jdbc.sql("""
				UPDATE help_requests SET deadline = :dl, updated_at = :at, version = version + 1
				 WHERE task_id = :t AND status IN ('MATCHED', 'IN_PROGRESS', 'SUBMITTED') AND deadline <> :dl
				""").param("dl", DbTime.toDb(after.deadline())).param("at", DbTime.toDb(now)).param("t", taskId).update();
		jdbc.sql("""
				UPDATE help_requests SET deadline = :dl, difficulty = :df, round_id = :r,
				       expected_output = CASE WHEN expected_output = :old THEN :new ELSE expected_output END,
				       updated_at = :at, version = version + 1
				 WHERE task_id = :t AND status = 'OPEN'
				RETURNING id
				""").param("dl", DbTime.toDb(after.deadline())).param("df", after.difficulty()).param("r", roundId)
				.param("old", before.expectedOutput())
				.param("new", after.expectedOutput() == null ? before.expectedOutput() : after.expectedOutput())
				.param("at", DbTime.toDb(now)).param("t", taskId).query(UUID.class).list()
				.forEach(notices::requireReconfirmation);
	}

	/**
	 * Tạo revision hiệu lực mới {@code TL_SUPPORT_HANDOFF} của vòng hiện tại (cùng phạm vi/độ khó, người thực hiện mới;
	 * {@code deadline} khác null khi TL đã chốt hạn xử lý tiếp) và đặt làm {@code effective_plan_id}. Snapshot kỳ đã chốt
	 * không bị đụng tới.
	 */
	public UUID handoffRevision(TaskFacts f, UUID newAssignee, UUID byUser, Instant now, String note, Instant deadline) {
		// Unsent items are not obligations after handoff. Submitted items are protected by requireTransferable.
		jdbc.sql("DELETE FROM checkpoint_report_items i USING checkpoint_reports rep WHERE i.report_id=rep.id AND i.round_id=:r AND rep.status='DRAFT'")
				.param("r",f.roundId()).update();
		UUID revisionId = jdbc.sql("""
				INSERT INTO task_plan_revisions (project_id, round_id, revision_no, base_revision_id, proposed_cycle_id,
				    assignee_id, title, description, expected_output, start_at, deadline, difficulty, status, created_by,
				    submitted_by, submitted_at, reviewed_by, reviewed_at, review_note, approval_source)
				SELECT p.project_id, p.round_id,
				       (SELECT MAX(x.revision_no) + 1 FROM task_plan_revisions x WHERE x.round_id = p.round_id),
				       p.id, p.proposed_cycle_id, :assignee, p.title, p.description, p.expected_output, p.start_at,
				       COALESCE(CAST(:dl AS timestamptz), p.deadline), p.difficulty, 'APPROVED', :by, :by, :at, :by, :at, :note,
				       'TL_SUPPORT_HANDOFF'
				  FROM task_plan_revisions p WHERE p.id = :base
				RETURNING id
				""").param("assignee", newAssignee).param("by", byUser).param("at", DbTime.toDb(now)).param("note", note)
				.param("dl", DbTime.toDb(deadline)).param("base", f.effectivePlanId()).query(UUID.class).single();
		jdbc.sql("UPDATE task_review_rounds SET effective_plan_id = :plan, version = version + 1 WHERE id = :r")
				.param("plan", revisionId).param("r", f.roundId()).update();
		jdbc.sql("UPDATE checkpoint_task_snapshots SET assignee_id=:a, approved_plan_id=:p WHERE round_id=:r AND frozen_at IS NULL")
				.param("a",newAssignee).param("p",revisionId).param("r",f.roundId()).update();
		return revisionId;
	}

	/**
	 * Báo cáo đã gửi gắn với ảnh chụp (kỳ, vòng, người báo cáo) chưa đóng băng: đổi người thực hiện lúc này sẽ viết lại
	 * báo cáo của người đó (DB chặn bằng khóa ngoại).
	 */
	public boolean reportedInOpenPeriod(UUID roundId) {
		return jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM checkpoint_report_items i
				  JOIN checkpoint_reports rep ON rep.id = i.report_id AND rep.status = 'SUBMITTED'
				  JOIN checkpoint_task_snapshots s ON s.id = i.snapshot_id AND s.frozen_at IS NULL
				 WHERE i.round_id = :r)
				""").param("r", roundId).query(Boolean.class).single();
	}

	/** Chuyển quyền nhận 100% P_t: assignment CURRENT cũ → SUPERSEDED, tạo assignment mới cho {@code newRecipient}. */
	public UUID swapAssignment(UUID projectId, BudgetFacts b, UUID newRecipient, UUID helpRequestId, UUID workId,
			UUID confirmedBy, Instant now) {
		jdbc.sql("UPDATE task_point_assignments SET status = 'SUPERSEDED' WHERE id = :id").param("id", b.assignmentId())
				.update();
		return jdbc.sql("""
				INSERT INTO task_point_assignments (project_id, budget_id, recipient_id, previous_assignment_id,
				    help_request_id, support_work_id, confirmed_by, agreed_at)
				VALUES (:p, :b, :r, :prev, :h, :w, :c, :at) RETURNING id
				""").param("p", projectId).param("b", b.budgetId()).param("r", newRecipient).param("prev", b.assignmentId())
				.param("h", helpRequestId).param("w", workId).param("c", confirmedBy).param("at", DbTime.toDb(now))
				.query(UUID.class).single();
	}
}
