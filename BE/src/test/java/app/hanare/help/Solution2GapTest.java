package app.hanare.help;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import app.hanare.notification.NotificationEvent;
import app.hanare.notification.NotificationType;
import app.hanare.points.RecordingNotifications;
import app.hanare.schedule.CheckpointJob;
import app.hanare.testsupport.DbFixtures.TaskRef;
import app.hanare.testsupport.DbFixtures.UserRef;
import app.hanare.testsupport.HanareTest;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;

/**
 * Hồi quy cho các thiếu sót Solution 2 mà bộ test trước chưa bắt. Tên test mang mã: {@code auNN} (kiểm toán), {@code beNN}
 * (rà soát BE), {@code fe4} (yêu cầu nối FE). Mốc của world(): kỳ 1 chốt 20/11 15:00Z; a1/a2 hạn 19/11 15:00Z; a3 hạn = giờ chốt.
 */
@HanareTest
@Import(RecordingNotifications.Config.class)
class Solution2GapTest extends HelpTestBase {

	@Autowired
	CheckpointJob job;

	// ------------------------------------------------------------------------------------------------ helpers

	private String planOf(World w, UserRef viewer, String task) throws Exception {
		return at(getOk(viewer, "/api/v1/tasks/" + w.t(task).taskId()), "$.effectivePlan.id");
	}

	private static String popup(String planId) {
		return "{\"planRevisionId\":\"" + planId + "\",\"resultNote\":\"Đã hoàn thiện toàn bộ phần việc theo kế hoạch\","
				+ "\"evidence\":[{\"type\":\"URL\",\"url\":\"https://example.test/ket-qua\",\"label\":\"Kết quả\"}]}";
	}

	private void submitOwn(World w, UserRef user, String task) throws Exception {
		postIdem(user, "/api/v1/task-rounds/" + w.t(task).roundId() + "/submissions", popup(planOf(w, user, task)), 201);
	}

	private static String supportJson(String description) {
		return "{\"obstacleType\":\"TIME\",\"description\":\"" + description + "\",\"neededSupport\":\"Cần người hỗ trợ phần này\"}";
	}

	private String supportPath(World w, String task) {
		return "/api/v1/tasks/" + w.t(task).taskId() + "/support-requests";
	}

	private MvcResult detail(UserRef viewer, UUID requestId) throws Exception {
		return getOk(viewer, "/api/v1/help-requests/" + requestId);
	}

	private MvcResult work(UserRef viewer, UUID workId) throws Exception {
		return getOk(viewer, "/api/v1/support-works/" + workId);
	}

	private long workVersion(UserRef viewer, UUID workId) throws Exception {
		return ((Number) at(work(viewer, workId), "$.version")).longValue();
	}

	private void unable(UserRef helper, UUID workId, String reason) throws Exception {
		postJson(helper, "/api/v1/support-works/" + workId + "/unable",
				"{\"reason\":\"" + reason + "\",\"version\":" + workVersion(helper, workId) + "}", 200);
	}

	private MvcResult resolve(World w, UUID workId, String resolution, String note, int status) throws Exception {
		return postIdem(w.lead(), "/api/v1/support-works/" + workId + "/resolve-discussion",
				"{\"resolution\":\"" + resolution + "\",\"note\":\"" + note + "\",\"version\":" + workVersion(w.lead(), workId) + "}",
				status);
	}

	private void reconfirm(UserRef helper, UUID offerId, long requestVersion) throws Exception {
		postJson(helper, "/api/v1/support-offers/" + offerId + "/reconfirm", "{\"helpRequestVersion\":" + requestVersion + "}", 200);
	}

	private long confirmedUnits(World w, UserRef u) {
		return count("SELECT COALESCE(SUM(delta_units),0) FROM point_ledger_entries WHERE project_id = :p1 AND recipient_id = :p2",
				w.pid(), u.id());
	}

	private long potentialUnits(World w, UserRef u) throws Exception {
		return ((Number) at(getOk(u, groupPath(w, "/points/me")), "$.potentialPoints.pointUnits")).longValue();
	}

	private MvcResult review(UserRef reviewer, UUID submissionId, String decision, int status) throws Exception {
		return postIdem(reviewer, "/api/v1/task-submissions/" + submissionId + "/review",
				"{\"decision\":\"" + decision + "\",\"issueDescription\":\"Cần bổ sung phần kiểm thử còn thiếu\"}", status);
	}

	private MvcResult carryover(World w, UUID roundId, String deadline) throws Exception {
		return postIdem(w.lead(), "/api/v1/task-rounds/" + roundId + "/carryover",
				"{\"targetCycleId\":\"" + w.cycle2().id() + "\",\"deadline\":\"" + deadline + "\"}", 201);
	}

	private List<String> strings(MvcResult r, String path) throws Exception {
		return JsonPath.read(body(r), path);
	}

	/** Gửi báo cáo checkpoint kỳ 1 của {@code member}: mọi task chưa có kết quả đều khai "chưa nộp, cần TL hỗ trợ". */
	private void submitReport(World w, UserRef member) throws Exception {
		String report = groupPath(w, "/checkpoint-cycles/" + w.cycle().id() + "/my-report");
		MvcResult view = getOk(member, report);
		List<Map<String, Object>> rows = at(view, "$.items");
		List<Map<String, Object>> items = new ArrayList<>();
		for (Map<String, Object> row : rows) {
			items.add(app.hanare.task.J.o("taskId", row.get("taskId"), "roundId", row.get("roundId"), "planRevisionId",
					row.get("currentPlanRevisionId"), "declaredResult", "RESULT_MISSING", "riskLevel", "NEEDS_LEAD_HELP", "note",
					"Chưa kịp hoàn thành", "expectedCompletionAt", "2026-11-24T10:00:00Z"));
		}
		String json = JsonMapper.builder().build().writeValueAsString(app.hanare.task.J.o("version", null, "items", items));
		postIdem(member, report + "/submit", json, 200);
	}

	/** Thông báo gửi cho {@code user} dẫn về đúng task (đích S05). */
	private List<NotificationEvent> taskNotices(UserRef user, UUID taskId) {
		return notes.all().stream()
				.filter(e -> e.recipientIds().contains(user.id()) && "S05".equals(NotificationType.valueOf(e.eventType()).screen())
						&& taskId.toString().equals(String.valueOf(e.payload().get("taskId"))))
				.toList();
	}

	// ------------------------------------------------------------------------------------------------ AU-01 / AU-02 điểm

	@Test
	void au01_policyActivatedAfterPublishingPricesTheOpenRequestAndTheHelperIsStillTheOnePaid() throws Exception {
		World w = world(); // chưa khóa phương án điểm
		MvcResult pub = publish(w, "a3", w.a());
		UUID req = uuid(pub, "$.id");
		UUID offerId = uuid(offer(w.b(), req, version(pub), 201), "$.id");
		activate(w);

		// yêu cầu đang mở nay có đúng P_t; đề nghị gửi khi chưa có điểm phải được xác nhận lại
		MvcResult priced = detail(w.lead(), req);
		assertThat((Integer) at(priced, "$.points.pointUnits")).isEqualTo(100_000);
		assertThat((Boolean) at(priced, "$.offers[0].needsReconfirmation")).isTrue();
		assertThat(reservationState(w.t("a3").taskId())).isEqualTo("HELD");
		assertThat(errorCode(accept(w, req, offerId, version(priced), 409))).isEqualTo("OFFER_NEEDS_RECONFIRMATION");
		reconfirm(w.b(), offerId, version(priced));
		MvcResult acc = accept(w, req, offerId, version(priced), 200);
		assertThat(currentRecipient(w.t("a3").taskId())).isEqualTo(w.b().id());

		UUID sub = uuid(helperSubmit(w.b(), uuid(acc, "$.work.id"), 201), "$.submission.taskSubmissionId");
		clock.set(w.cycle().closesAt().plusSeconds(60));
		review(w.lead(), sub, "ACCEPTED", 200);
		assertThat(confirmedUnits(w, w.b())).isEqualTo(100_000);
		assertThat(confirmedUnits(w, w.a())).isZero();
		assertQuotaInvariant(w);
	}

	@Test
	void au01_additionalPricingOfAHandedOverTaskUsesTheOriginalMembersReserve() throws Exception {
		World w = world();
		String reserve = "{\"confirmedWithMembers\":true,\"reserves\":[{\"userId\":\"" + w.a().id() + "\",\"reservePointUnits\":50000}]}";
		postIdem(w.lead(), groupPath(w, "/point-policy/activate"), reserve, 201);
		TaskRef extra = fx.approvedTask(w.pid(), w.lead().id(), w.a().id(), w.cycle(), "EASY", w.cycle().closesAt());
		w.tasks().put("extra", extra);
		publishAndAccept(w, "extra", w.a(), w.b());

		postIdem(w.lead(), groupPath(w, "/point-policy/activate"), "{\"confirmedWithMembers\":true}", 201);
		assertThat(count("SELECT COUNT(*) FROM task_point_budgets b JOIN member_point_budgets m ON m.id = b.origin_member_budget_id "
				+ "WHERE b.task_id = :p1 AND m.member_id = :p2", extra.taskId(), w.a().id())).isEqualTo(1);
		assertThat(currentRecipient(extra.taskId())).isEqualTo(w.b().id());
		assertQuotaInvariant(w);
	}

	@Test
	void au02_policyActivatedAfterTheHandoffKeepsTheOriginalMembersShareAndMovesThePriceToTheHelper() throws Exception {
		World w = world();
		MvcResult acc = publishAndAccept(w, "a3", w.a(), w.b());
		activate(w);

		UUID taskId = w.t("a3").taskId();
		// quỹ thuộc phần phân công GỐC của A (Dễ/TB/Khó = 1/2/3 trên 20% → a3 = 10%), quyền nhận thuộc B
		assertThat(count("SELECT COUNT(*) FROM task_point_budgets b JOIN member_point_budgets m ON m.id = b.origin_member_budget_id "
				+ "WHERE b.task_id = :p1 AND m.member_id = :p2 AND b.point_units = 100000", taskId, w.a().id())).isEqualTo(1);
		assertThat(currentRecipient(taskId)).isEqualTo(w.b().id());
		assertThat(potentialUnits(w, w.a())).isEqualTo(100_000);
		assertThat(potentialUnits(w, w.b())).isEqualTo(300_000);
		assertThat((String) at(getOk(w.b(), "/api/v1/tasks/" + taskId), "$.points.originalAssignee.userId"))
				.isEqualTo(w.a().id().toString());
		UUID workId = uuid(acc, "$.work.id");
		assertThat((Integer) at(work(w.b(), workId), "$.points.pointUnits")).isEqualTo(100_000);

		UUID sub = uuid(helperSubmit(w.b(), workId, 201), "$.submission.taskSubmissionId");
		clock.set(w.cycle().closesAt().plusSeconds(60));
		review(w.lead(), sub, "ACCEPTED", 200);
		assertThat(confirmedUnits(w, w.b())).isEqualTo(100_000);
		assertThat(confirmedUnits(w, w.a())).isZero();
		assertThat((Boolean) at(work(w.b(), workId), "$.pointRecorded")).isTrue();
		assertQuotaInvariant(w);
	}

	// ------------------------------------------------------------------------------------------------ AU-03 đổi nội dung

	@Test
	void au03_planChangeApprovedWhileTheRequestIsOpenForcesHelpersToAgreeAgain() throws Exception {
		World w = world();
		activate(w);
		MvcResult pub = publish(w, "a1", w.a());
		UUID req = uuid(pub, "$.id");
		UUID offerId = uuid(offer(w.b(), req, version(pub), 201), "$.id");
		notes.clear();

		String deadline = "2026-11-18T10:00:00Z";
		MvcResult change = postJson(w.a(), "/api/v1/tasks/" + w.t("a1").taskId() + "/plan-revisions",
				"{\"changeReason\":\"Phạm vi rộng hơn dự kiến\",\"description\":\"Phạm vi mới rộng hơn nhiều\",\"deadline\":\"" + deadline
						+ "\",\"submitNow\":true}", 201);
		postJson(w.lead(), "/api/v1/plans/" + uuid(change, "$.plan.id") + "/review",
				"{\"decision\":\"APPROVED\",\"version\":" + ((Number) at(change, "$.plan.version")).longValue() + "}", 200);

		assertThat(errorCode(accept(w, req, offerId, version(pub), 409))).isEqualTo("VERSION_CONFLICT");
		MvcResult fresh = detail(w.lead(), req);
		assertThat((String) at(fresh, "$.deadline")).isEqualTo(deadline);
		assertThat((Boolean) at(fresh, "$.offers[0].needsReconfirmation")).isTrue();
		assertThat(errorCode(accept(w, req, offerId, version(fresh), 409))).isEqualTo("OFFER_NEEDS_RECONFIRMATION");
		// người đã đề nghị được báo để xác nhận lại
		assertThat(notes.all()).anySatisfy(e -> {
			assertThat(e.recipientIds()).contains(w.b().id());
			assertThat(e.entityId()).isEqualTo(req);
		});
		reconfirm(w.b(), offerId, version(fresh));
		MvcResult acc = accept(w, req, offerId, version(fresh), 200);
		assertThat((String) at(acc, "$.work.deadlineSnapshot")).isEqualTo(deadline);
		assertQuotaInvariant(w);
	}

	@Test
	void au03_aRequestThatNoLongerMatchesTheTaskCannotBeAccepted() throws Exception {
		World w = world();
		activate(w);
		MvcResult pub = publish(w, "a3", w.a());
		UUID req = uuid(pub, "$.id");
		UUID offerId = uuid(offer(w.b(), req, version(pub), 201), "$.id");
		// dữ liệu cũ/đường khác làm lệch: hạn trên yêu cầu không còn là hạn của task
		jdbc.sql("UPDATE help_requests SET deadline = deadline - interval '1 hour' WHERE id = :h").param("h", req).update();
		assertThat(errorCode(accept(w, req, offerId, version(pub), 409))).isEqualTo("TASK_CHANGED_SINCE_PUBLISH");
		assertThat(effectiveAssignee(w.t("a3").roundId())).isEqualTo(w.a().id());
	}

	@Test
	void au03_renamingTheRequestAlsoNeedsReconfirmationAndTellsTheHelper() throws Exception {
		World w = world();
		MvcResult pub = publish(w, "a3", w.a());
		UUID req = uuid(pub, "$.id");
		offer(w.b(), req, version(pub), 201);
		notes.clear();
		patchJson(w.lead(), "/api/v1/help-requests/" + req, "{\"title\":\"Tên phần việc đã đổi\",\"version\":" + version(pub) + "}", 200);
		assertThat((Boolean) at(detail(w.lead(), req), "$.offers[0].needsReconfirmation")).isTrue();
		assertThat(notes.all()).anySatisfy(e -> assertThat(e.recipientIds()).containsExactly(w.b().id()));
	}

	// ------------------------------------------------------------------------------------------------ AU-04 riêng tư

	@Test
	void au04_leadResolutionNoteNeverReachesPeopleOutsideTheHandoff() throws Exception {
		World w = world();
		activate(w);
		String helperSecret = "Gia đình có chuyện riêng của Helper";
		String leadSecret = "Trao đổi kín giữa TL và Helper";
		MvcResult acc = publishAndAccept(w, "a3", w.a(), w.b());
		UUID workId = uuid(acc, "$.work.id");
		unable(w.b(), workId, helperSecret);
		resolve(w, workId, "CANCEL_REQUEST", leadSecret, 200);

		UUID taskId = w.t("a3").taskId();
		for (UserRef viewer : List.of(w.a(), w.c(), w.d())) {
			for (String path : List.of("/api/v1/tasks/" + taskId, "/api/v1/tasks/" + taskId + "/history", groupPath(w, "/dashboard"),
					"/api/v1/notifications", groupPath(w, "/help-requests?tab=COMPLETED"))) {
				assertThat(body(getOk(viewer, path))).as("%s đọc %s", viewer.name(), path).doesNotContain(leadSecret, helperSecret);
			}
		}
		assertThat(notes.allText()).doesNotContain(leadSecret, helperSecret);
		for (UserRef party : List.of(w.b(), w.lead())) {
			assertThat(body(work(party, workId))).contains(helperSecret, leadSecret);
		}
	}

	@Test
	void au04_legacyReturnRevisionsThatCopiedThePrivateNoteAreRedactedOnRead() throws Exception {
		World w = world();
		TaskRef a3 = w.t("a3");
		UUID legacy = jdbc.sql("""
				INSERT INTO task_plan_revisions (project_id, round_id, revision_no, base_revision_id, proposed_cycle_id, assignee_id,
				    title, description, expected_output, start_at, deadline, difficulty, status, created_by, submitted_by,
				    submitted_at, reviewed_by, reviewed_at, review_note, approval_source)
				SELECT project_id, round_id, 2, id, proposed_cycle_id, assignee_id, title, description, expected_output, start_at,
				       deadline, difficulty, 'APPROVED', created_by, created_by, now(), created_by, now(),
				       'Hoàn trả người thực hiện: bí mật cũ của Helper', 'TL_SUPPORT_HANDOFF'
				  FROM task_plan_revisions WHERE id = :p RETURNING id
				""").param("p", a3.planId()).query(UUID.class).single();
		jdbc.sql("UPDATE task_review_rounds SET effective_plan_id = :n WHERE id = :r").param("n", legacy).param("r", a3.roundId()).update();
		assertThat(body(getOk(w.c(), "/api/v1/tasks/" + a3.taskId()))).doesNotContain("bí mật cũ");
	}

	// ------------------------------------------------------------------------------------------------ AU-05 Cần giúp đỡ

	@Test
	void au05_privateHelpStaysAvailableAfterReportCutoffAndReworkAndPublishingExplainsTheNextStep() throws Exception {
		World w = world();
		activate(w);
		submitReport(w, w.a());
		String task = "/api/v1/tasks/" + w.t("a2").taskId();
		assertThat(strings(getOk(w.a(), task), "$.allowedActions")).contains("REPORT_DIFFICULTY")
				.doesNotContain("UPDATE_PROGRESS", "PROPOSE_CHANGE", "START");
		MvcResult report = getOk(w.a(), groupPath(w, "/checkpoint-cycles/" + w.cycle().id() + "/my-report"));
		List<Boolean> can = JsonPath.read(body(report), "$.items[?(@.taskId=='" + w.t("a2").taskId() + "')].canReportDifficulty");
		assertThat(can).containsExactly(true);
		postJson(w.a(), supportPath(w, "a2"), supportJson("Vẫn đang kẹt sau khi đã gửi báo cáo"), 201);

		// TL đăng được ngay (không đụng báo cáo đã gửi); bàn giao thì phải đợi qua giờ chốt — thông báo nói đúng bước tiếp theo
		MvcResult pub = publish(w, "a2", w.a());
		UUID req = uuid(pub, "$.id");
		UUID offerId = uuid(offer(w.b(), req, version(pub), 201), "$.id");
		assertThat((String) at(detail(w.lead(), req), "$.acceptBlockedReason.code")).isEqualTo("CHECKPOINT_ALREADY_REPORTED");
		assertThat(errorCode(accept(w, req, offerId, version(pub), 409))).isEqualTo("CHECKPOINT_ALREADY_REPORTED");

		clock.set(w.cycle().closesAt().plusSeconds(60));
		// đã qua giờ chốt, chưa chuyển kỳ: vẫn gửi riêng được; chấp thuận thì cần chuyển kỳ trước
		postJson(w.a(), supportPath(w, "a1"), supportJson("Quá giờ chốt vẫn cần người giúp"), 201);
		MvcResult blocked = accept(w, req, offerId, version(pub), 409);
		assertThat(errorCode(blocked)).isEqualTo("CARRYOVER_REQUIRED");
		assertThat((String) at(blocked, "$.message")).contains("chấp thuận");
		carryover(w, w.t("a2").roundId(), "2026-11-26T10:00:00Z");
		MvcResult fresh = detail(w.lead(), req);
		reconfirm(w.b(), offerId, version(fresh));
		accept(w, req, offerId, version(fresh), 200);
		assertQuotaInvariant(w);
	}

	@Test
	void au05_privateHelpIsAvailableWhileAReturnedResultWaitsForCarryover() throws Exception {
		World w = world();
		submitOwn(w, w.a(), "a2");
		UUID sub = latestSubmission(w.t("a2").roundId());
		assertThat(errorCode(postJson(w.a(), supportPath(w, "a2"), supportJson("Đang chờ TL duyệt kết quả"), 409))).isEqualTo("INVALID_STATE");
		clock.set(w.cycle().closesAt().plusSeconds(60));
		review(w.lead(), sub, "FIX_REQUIRED", 200);
		postJson(w.a(), supportPath(w, "a2"), supportJson("Không biết sửa theo yêu cầu thế nào"), 201);
	}

	// ------------------------------------------------------------------------------------------------ AU-06 / §6.8

	@Test
	void au06_leadCanEndTheHandoffOfASilentHelperWithAReasonButNeverOverAPendingResult() throws Exception {
		World w = world();
		activate(w);
		MvcResult acc = publishAndAccept(w, "a3", w.a(), w.b());
		UUID workId = uuid(acc, "$.work.id");
		MvcResult leadView = work(w.lead(), workId);
		assertThat(strings(leadView, "$.allowedActions")).contains("END_HANDOFF").doesNotContain("RESOLVE_DISCUSSION");
		assertThat(strings(work(w.b(), workId), "$.allowedActions")).doesNotContain("END_HANDOFF");
		assertThat(errorCode(resolve(w, workId, "RESUME", "Không có gì để trao đổi", 409))).isEqualTo("WORK_INVALID_STATE");
		assertThat(errorCode(resolve(w, workId, "REOPEN_REQUEST", "ngắn", 400))).isEqualTo("VALIDATION_FAILED");

		UUID sub = uuid(helperSubmit(w.b(), workId, 201), "$.submission.taskSubmissionId");
		assertThat(errorCode(resolve(w, workId, "REOPEN_REQUEST", "Muốn đổi người khi đang chờ duyệt", 409))).isEqualTo("WORK_INVALID_STATE");
		clock.set(w.cycle().closesAt().plusSeconds(60));
		review(w.lead(), sub, "FIX_REQUIRED", 200);
		// Helper bị yêu cầu sửa rồi mất liên lạc
		resolve(w, workId, "REOPEN_REQUEST", "Helper không phản hồi sau nhiều lần liên hệ", 200);
		assertThat(currentRecipient(w.t("a3").taskId())).isEqualTo(w.a().id());
		assertThat(count("SELECT COUNT(*) FROM support_works WHERE project_id = :p1", w.pid())).isEqualTo(1); // không tự giao cho ai
		assertThat(count("SELECT COUNT(*) FROM point_ledger_entries WHERE project_id = :p1", w.pid())).isZero();
		assertQuotaInvariant(w);
	}

	@Test
	void au06_helperAskingForHelpGivesTheLeadAPathToHandOverAgainRepeatedlyAndPayOnce() throws Exception {
		World w = world();
		activate(w);
		UUID taskId = w.t("a3").taskId();
		MvcResult acc = publishAndAccept(w, "a3", w.a(), w.b());
		UUID workB = uuid(acc, "$.work.id");

		// B bấm "Cần giúp đỡ" trên task đã nhận
		UUID sr = uuid(postJson(w.b(), supportPath(w, "a3"), supportJson("Không thể tiếp tục được nữa"), 201), "$.id");
		MvcResult leadView = work(w.lead(), workB);
		assertThat(strings(leadView, "$.allowedActions")).contains("RESOLVE_DISCUSSION", "END_HANDOFF");
		assertThat((String) at(leadView, "$.helperSupportRequestId")).isEqualTo(sr.toString());
		assertThat((Object) at(work(w.a(), workB), "$.helperSupportRequestId")).isNull();
		assertThat(strings(getOk(w.lead(), "/api/v1/support-requests/" + sr), "$.allowedActions")).containsExactly("DECIDE");

		MvcResult reopened = resolve(w, workB, "REOPEN_REQUEST", "Tìm người khác làm tiếp", 200);
		UUID second = uuid(reopened, "$.successorHelpRequestId");
		assertThat((String) at(reopened, "$.status")).isEqualTo("NEEDS_DISCUSSION");
		assertThat((String) at(reopened, "$.helpRequestStatus")).isEqualTo("CANCELLED");
		assertThat(currentRecipient(taskId)).isEqualTo(w.a().id());
		assertThat(effectiveAssignee(w.t("a3").roundId())).isEqualTo(w.a().id());
		assertThat((String) at(getOk(w.b(), "/api/v1/support-requests/" + sr), "$.status")).isEqualTo("RESOLVED");
		assertThat((Integer) at(getOk(w.b(), groupPath(w, "/help-requests?tab=MY_WORK")), "$.totalItems")).isZero();

		// lần hai: C nhận rồi cũng cần giúp, TL đóng; lần ba: D nhận và hoàn thành
		MvcResult d2 = detail(w.lead(), second);
		UUID offerC = uuid(offer(w.c(), second, version(d2), 201), "$.id");
		UUID workC = uuid(accept(w, second, offerC, version(d2), 200), "$.work.id");
		postJson(w.c(), supportPath(w, "a3"), supportJson("Lịch thi dồn nên không kịp"), 201);
		resolve(w, workC, "CANCEL_REQUEST", "Hoàn trả cho người gốc", 200);
		assertThat(currentRecipient(taskId)).isEqualTo(w.a().id());

		MvcResult accD = publishAndAccept(w, "a3", w.a(), w.d());
		UUID sub = uuid(helperSubmit(w.d(), uuid(accD, "$.work.id"), 201), "$.submission.taskSubmissionId");
		clock.set(w.cycle().closesAt().plusSeconds(60));
		review(w.lead(), sub, "ACCEPTED", 200);
		assertThat(confirmedUnits(w, w.d())).isEqualTo(100_000);
		assertThat(count("SELECT COUNT(*) FROM point_ledger_entries WHERE project_id = :p1", w.pid())).isEqualTo(1);
		assertQuotaInvariant(w);
	}

	@Test
	void au06_helperWhoLeftTheGroupCanBeReplacedByAnExplicitLeadDecision() throws Exception {
		World w = world();
		activate(w);
		MvcResult acc = publishAndAccept(w, "a3", w.a(), w.b());
		UUID workId = uuid(acc, "$.work.id");
		jdbc.sql("UPDATE project_members SET left_at = now() WHERE project_id = :p AND user_id = :u").param("p", w.pid()).param("u", w.b().id()).update();
		assertThat(strings(work(w.lead(), workId), "$.allowedActions")).contains("RESOLVE_DISCUSSION");
		resolve(w, workId, "CANCEL_REQUEST", "Helper đã rời nhóm", 200);
		assertThat(currentRecipient(w.t("a3").taskId())).isEqualTo(w.a().id());
		assertQuotaInvariant(w);
	}

	// ------------------------------------------------------------------------------------------------ AU-07 / AU-09

	@Test
	void au07_reviewQueueRowsPreviewAndSubmissionsIdentifyAReplacement() throws Exception {
		World w = world();
		activate(w);
		MvcResult acc = publishAndAccept(w, "a3", w.a(), w.b());
		UUID workId = uuid(acc, "$.work.id");
		MvcResult submitted = helperSubmit(w.b(), workId, 201);
		UUID sub = uuid(submitted, "$.submission.taskSubmissionId");
		submitOwn(w, w.a(), "a2");
		clock.set(w.cycle().closesAt().plusSeconds(60));
		job.runOnce(clock.instant());

		MvcResult queue = getOk(w.lead(), groupPath(w, "/checkpoint-cycles/" + w.cycle().id() + "/review-queue"));
		String row = "$.awaitingReview[?(@.row.taskId=='" + w.t("a3").taskId() + "')].row";
		assertThat(strings(queue, row + ".originalAssignee.userId")).containsExactly(w.a().id().toString());
		assertThat(strings(queue, row + ".currentExecutor.userId")).containsExactly(w.b().id().toString());
		assertThat(strings(queue, row + ".supportWorkId")).containsExactly(workId.toString());
		assertThat(strings(queue, row + ".takeoverLabel")).containsExactly("Nhận làm thay");
		List<Integer> units = JsonPath.read(body(queue), row + ".points.pointUnits");
		assertThat(units).containsExactly(100_000);
		List<Boolean> normal = JsonPath.read(body(queue), "$.awaitingReview[?(@.row.taskId=='" + w.t("a2").taskId() + "')].row.takeover");
		assertThat(normal).containsExactly(false);

		MvcResult preview = getOk(w.lead(), "/api/v1/task-submissions/" + sub + "/review-preview");
		assertThat((String) at(preview, "$.supportWork.id")).isEqualTo(workId.toString());
		assertThat((String) at(preview, "$.supportWork.helper.userId")).isEqualTo(w.b().id().toString());
		assertThat((String) at(preview, "$.submission.supportSubmissionId")).isEqualTo((String) at(submitted, "$.submission.id"));
		assertThat((Object) at(getOk(w.c(), "/api/v1/task-submissions/" + sub + "/review-preview"), "$.supportWork")).isNull();
		MvcResult done = review(w.lead(), sub, "ACCEPTED", 200);
		assertThat((String) at(done, "$.supportWork.status")).isEqualTo("APPROVED");
	}

	@Test
	void au09_resultOnTheLeadsOwnHandedOverTaskIsReviewedByTheRecordedIndependentApprover() throws Exception {
		World w = world();
		activate(w);
		MvcResult acc = publishAndAccept(w, "l1", w.lead(), w.b());
		UUID workId = uuid(acc, "$.work.id");
		UUID sub = uuid(helperSubmit(w.b(), workId, 201), "$.submission.taskSubmissionId");
		clock.set(w.cycle().closesAt().plusSeconds(60));

		assertThat((String) at(getOk(w.d(), "/api/v1/task-submissions/" + sub + "/review-preview"), "$.authorizedReviewer.userId"))
				.isEqualTo(w.d().id().toString());
		assertThat(strings(work(w.d(), workId), "$.allowedActions")).contains("REVIEW_RESULT");
		assertThat(errorCode(review(w.lead(), sub, "ACCEPTED", 403))).isEqualTo("NOT_AUTHORIZED_REVIEWER");
		review(w.d(), sub, "ACCEPTED", 200);
		assertThat(confirmedUnits(w, w.b())).isPositive();
		assertThat(confirmedUnits(w, w.lead())).isZero();
		assertQuotaInvariant(w);
	}

	// ------------------------------------------------------------------------------------------------ AU-08 deadline đã qua

	@Test
	void au08_overdueTaskIsHandedOverOnlyAfterTheLeadSetsTheNextDeadlineAndHelperAgrees() throws Exception {
		World w = world();
		activate(w);
		MvcResult pub = publish(w, "a2", w.a());
		UUID req = uuid(pub, "$.id");
		UUID offerId = uuid(offer(w.b(), req, version(pub), 201), "$.id");
		clock.set(Instant.parse("2026-11-19T16:00:00Z")); // sau hạn a2, kỳ 1 còn mở

		assertThat((String) at(detail(w.lead(), req), "$.acceptBlockedReason.code")).isEqualTo("HANDOFF_DEADLINE_REQUIRED");
		assertThat(errorCode(accept(w, req, offerId, version(pub), 409))).isEqualTo("HANDOFF_DEADLINE_REQUIRED");
		assertThat(errorCode(offer(w.c(), req, version(pub), 409))).isEqualTo("HANDOFF_DEADLINE_REQUIRED");
		String path = "/api/v1/help-requests/" + req;
		assertThat(errorCode(patchJson(w.lead(), path, "{\"deadline\":\"2026-11-19T10:00:00Z\",\"version\":" + version(pub) + "}", 422)))
				.isEqualTo("HANDOFF_DEADLINE_INVALID");
		assertThat(errorCode(patchJson(w.lead(), path, "{\"deadline\":\"2026-11-22T10:00:00Z\",\"version\":" + version(pub) + "}", 422)))
				.isEqualTo("DEADLINE_OUTSIDE_CYCLE");

		String next = "2026-11-20T10:00:00Z";
		MvcResult patched = patchJson(w.lead(), path, "{\"deadline\":\"" + next + "\",\"version\":" + version(pub) + "}", 200);
		assertThat((String) at(patched, "$.deadline")).isEqualTo(next);
		assertThat(errorCode(accept(w, req, offerId, version(patched), 409))).isEqualTo("OFFER_NEEDS_RECONFIRMATION");
		reconfirm(w.b(), offerId, version(patched));
		MvcResult acc = accept(w, req, offerId, version(patched), 200);

		assertThat((String) at(acc, "$.work.deadlineSnapshot")).isEqualTo(next);
		MvcResult task = getOk(w.b(), "/api/v1/tasks/" + w.t("a2").taskId());
		assertThat((String) at(task, "$.deadline")).isEqualTo(next);
		assertThat((String) at(task, "$.originalDeadline")).isEqualTo(w.t("a2").deadline().toString());
		assertThat((String) at(task, "$.timeliness")).isEqualTo("NOT_DUE");
		// lịch sử không bị sửa ngược: bản kế hoạch gốc giữ nguyên hạn cũ
		assertThat(count("SELECT COUNT(*) FROM task_plan_revisions WHERE id = :p1 AND deadline < '2026-11-19T15:00:01Z'",
				w.t("a2").planId())).isEqualTo(1);
		assertQuotaInvariant(w);
	}

	@Test
	void au08_leadMaySetTheNextDeadlineWhilePublishingButNeverMoveADeadlineThatHasNotPassed() throws Exception {
		World w = world();
		String path = groupPath(w, "/help-requests");
		String early = publishJson(w, "a3", w.a(), null).replace("\"privacyChecked\"", "\"deadline\":\"2026-11-18T10:00:00Z\",\"privacyChecked\"");
		assertThat(errorCode(postIdem(w.lead(), path, early, 409))).isEqualTo("DEADLINE_CHANGE_NOT_ALLOWED");

		clock.set(Instant.parse("2026-11-19T16:00:00Z"));
		String late = publishJson(w, "a2", w.a(), null).replace("\"privacyChecked\"", "\"deadline\":\"2026-11-20T10:00:00Z\",\"privacyChecked\"");
		MvcResult pub = postIdem(w.lead(), path, late, 201);
		assertThat((String) at(pub, "$.deadline")).isEqualTo("2026-11-20T10:00:00Z");
		UUID offerId = uuid(offer(w.b(), uuid(pub, "$.id"), version(pub), 201), "$.id");
		accept(w, uuid(pub, "$.id"), offerId, version(pub), 200);
		assertThat((String) at(getOk(w.b(), "/api/v1/tasks/" + w.t("a2").taskId()), "$.deadline")).isEqualTo("2026-11-20T10:00:00Z");
	}

	// ------------------------------------------------------------------------------------------------ AU-10 lịch sử

	@Test
	void au10_taskHistoryRecordsHandoffReturnAndPointChangesWithoutPrivateText() throws Exception {
		World w = world();
		activate(w);
		MvcResult acc = publishAndAccept(w, "a3", w.a(), w.b());
		UUID workB = uuid(acc, "$.work.id");
		String history = "/api/v1/tasks/" + w.t("a3").taskId() + "/history?size=50";
		MvcResult h1 = getOk(w.a(), history);
		assertThat(strings(h1, "$.items[?(@.kind=='SUPPORT_HANDOFF')].refId")).containsExactly(workB.toString());

		unable(w.b(), workB, "Không làm tiếp được");
		resolve(w, workB, "CANCEL_REQUEST", "Trả lại người gốc", 200);
		assertThat(strings(getOk(w.b(), history), "$.items[?(@.kind=='SUPPORT_HANDOFF')].summary")).hasSize(2);

		MvcResult acc2 = publishAndAccept(w, "a3", w.a(), w.c());
		UUID sub = uuid(helperSubmit(w.c(), uuid(acc2, "$.work.id"), 201), "$.submission.taskSubmissionId");
		clock.set(w.cycle().closesAt().plusSeconds(60));
		MvcResult done = review(w.lead(), sub, "ACCEPTED", 200);
		assertThat(strings(getOk(w.a(), history), "$.items[?(@.kind=='POINTS_AWARDED')].summary")).hasSize(1);

		UUID settlement = uuid(done, "$.award.settlementId");
		postIdem(w.lead(), "/api/v1/point-settlements/" + settlement + "/reverse", "{\"reason\":\"Ghi nhầm, cần hiệu chỉnh lại\"}", 200);
		assertThat(strings(getOk(w.a(), history), "$.items[?(@.kind=='POINTS_REVERSED')].summary")).hasSize(1);
		assertThat(body(getOk(w.a(), history))).doesNotContain("Ghi nhầm, cần hiệu chỉnh lại");
	}

	// ------------------------------------------------------------------------------------------------ AU-11 hết hợp lệ

	@Test
	void au11_aRequestWhoseTaskWasSubmittedOrWhosePeriodClosedTakesNoNewOffers() throws Exception {
		World w = world();
		activate(w);
		MvcResult pub = publish(w, "a1", w.a());
		UUID req = uuid(pub, "$.id");
		submitOwn(w, w.a(), "a1");

		assertThat(errorCode(offer(w.b(), req, version(pub), 409))).isEqualTo("TASK_AWAITING_REVIEW");
		MvcResult view = detail(w.b(), req);
		assertThat(strings(view, "$.allowedActions")).doesNotContain("OFFER_HELP");
		assertThat((String) at(view, "$.offerBlockedReason.code")).isEqualTo("TASK_AWAITING_REVIEW");
		assertThat((String) at(view, "$.statusLabel")).startsWith("Tạm ngưng nhận đề nghị");
		// thẻ trên dashboard S03 dùng cùng nhãn, không còn "đang tìm người"
		assertThat(strings(getOk(w.b(), groupPath(w, "/dashboard")), "$.openHelp[?(@.id=='" + req + "')].statusLabel"))
				.allMatch(l -> l.startsWith("Tạm ngưng nhận đề nghị")).hasSize(1);

		MvcResult pub2 = publish(w, "a2", w.a());
		UUID offerId = uuid(offer(w.c(), uuid(pub2, "$.id"), version(pub2), 201), "$.id");
		clock.set(w.cycle().closesAt().plusSeconds(60));
		assertThat(errorCode(offer(w.d(), uuid(pub2, "$.id"), version(pub2), 409))).isEqualTo("CARRYOVER_REQUIRED");
		assertThat(errorCode(postJson(w.c(), "/api/v1/support-offers/" + offerId + "/reconfirm",
				"{\"helpRequestVersion\":" + version(pub2) + "}", 409))).isEqualTo("CARRYOVER_REQUIRED");
		// rút đề nghị thì luôn được
		postJson(w.c(), "/api/v1/support-offers/" + offerId + "/withdraw", "", 200);
	}

	// ------------------------------------------------------------------------------------------------ AU-12 / AU-13 / BE-01 / BE-02

	@Test
	void au12_afterAReturnPastTheCutoffTheTaskShowsTheRealCurrentExecutor() throws Exception {
		World w = world();
		MvcResult acc = publishAndAccept(w, "a2", w.a(), w.b());
		UUID workId = uuid(acc, "$.work.id");
		unable(w.b(), workId, "Không còn thời gian để làm");
		clock.set(w.cycle().closesAt().plusSeconds(60));
		job.runOnce(clock.instant());
		resolve(w, workId, "CANCEL_REQUEST", "Trả lại người gốc", 200);

		UUID taskId = w.t("a2").taskId();
		assertThat((String) at(getOk(w.a(), "/api/v1/tasks/" + taskId), "$.currentExecutor.userId")).isEqualTo(w.a().id().toString());
		assertThat((String) at(getOk(w.a(), "/api/v1/tasks/" + taskId + "?roundId=" + w.t("a2").roundId()), "$.currentExecutor.userId"))
				.isEqualTo(w.a().id().toString());
		// ảnh chụp của kỳ cũ vẫn ghi Helper
		assertThat(strings(getOk(w.a(), groupPath(w, "/tasks?cycleId=" + w.cycle().id() + "&size=100")),
				"$.items[?(@.id=='" + taskId + "')].currentExecutor.userId")).containsExactly(w.b().id().toString());
	}

	@Test
	void au13_afterCarryoverTheHandoffShowsTheCurrentDeadlineAndKeepsTheAgreedSnapshot() throws Exception {
		World w = world();
		MvcResult acc = publishAndAccept(w, "a2", w.a(), w.b());
		UUID workId = uuid(acc, "$.work.id");
		clock.set(w.cycle().closesAt().plusSeconds(60));
		carryover(w, w.t("a2").roundId(), "2026-11-26T10:00:00Z");
		MvcResult view = work(w.b(), workId);
		assertThat((String) at(view, "$.currentDeadline")).isEqualTo("2026-11-26T10:00:00Z");
		assertThat((String) at(view, "$.deadlineSnapshot")).isEqualTo(w.t("a2").deadline().toString());
		assertThat((String) at(detail(w.lead(), uuid(acc, "$.helpRequest.id")), "$.deadline")).isEqualTo("2026-11-26T10:00:00Z");
	}

	@Test
	void be01_returningATaskTheHelperAlreadyReportedGivesAClearAnswerAndWorksAfterTheCutoff() throws Exception {
		World w = world();
		activate(w);
		MvcResult acc = publishAndAccept(w, "a2", w.a(), w.b());
		UUID workId = uuid(acc, "$.work.id");
		submitReport(w, w.b());
		unable(w.b(), workId, "Không còn thời gian để làm");

		assertThat(errorCode(resolve(w, workId, "CANCEL_REQUEST", "Trả lại người gốc", 409))).isEqualTo("CHECKPOINT_ALREADY_REPORTED");
		assertThat(currentRecipient(w.t("a2").taskId())).isEqualTo(w.b().id());

		clock.set(w.cycle().closesAt().plusSeconds(60));
		resolve(w, workId, "CANCEL_REQUEST", "Trả lại người gốc", 200);
		assertThat(currentRecipient(w.t("a2").taskId())).isEqualTo(w.a().id());
		assertThat(count("SELECT COUNT(*) FROM checkpoint_task_snapshots WHERE round_id = :p1 AND frozen_at IS NOT NULL AND assignee_id = :p2",
				w.t("a2").roundId(), w.b().id())).isEqualTo(1);
		MvcResult carry = carryover(w, w.t("a2").roundId(), "2026-11-26T10:00:00Z");
		assertThat((String) at(carry, "$.task.currentExecutor.userId")).isEqualTo(w.a().id().toString());
		assertQuotaInvariant(w);
	}

	@Test
	void be02_returningATaskAfterTheCutoffFreezesTheOldPeriodFirstEvenWhenTheJobHasNotRun() throws Exception {
		World w = world();
		activate(w);
		MvcResult acc = publishAndAccept(w, "a2", w.a(), w.b());
		UUID workId = uuid(acc, "$.work.id");
		unable(w.b(), workId, "Không còn thời gian để làm");

		clock.set(w.cycle().closesAt().plusSeconds(60));
		resolve(w, workId, "CANCEL_REQUEST", "Trả lại người gốc", 200);
		job.runOnce(clock.instant());
		// tại giờ chốt người chịu trách nhiệm là Helper: quyết định sau đó không được viết lại kỳ cũ
		assertThat(count("SELECT COUNT(*) FROM checkpoint_task_snapshots WHERE round_id = :p1 AND frozen_at IS NOT NULL AND assignee_id = :p2",
				w.t("a2").roundId(), w.b().id())).isEqualTo(1);
		assertThat(currentRecipient(w.t("a2").taskId())).isEqualTo(w.a().id());
		assertQuotaInvariant(w);
	}

	// ------------------------------------------------------------------------------------------------ BE-03..BE-08

	@Test
	void be03_popupSubmissionAimedAtAnOldRoundOfAHandedOverTaskIsRefused() throws Exception {
		World w = world();
		activate(w);
		MvcResult acc = publishAndAccept(w, "a3", w.a(), w.b());
		UUID oldRound = w.t("a3").roundId();
		String oldPlan = planOf(w, w.b(), "a3");
		UUID sub = uuid(helperSubmit(w.b(), uuid(acc, "$.work.id"), 201), "$.submission.taskSubmissionId");
		clock.set(w.cycle().closesAt().plusSeconds(60));
		review(w.lead(), sub, "FIX_REQUIRED", 200);
		UUID newRound = uuid(carryover(w, oldRound, "2026-11-26T10:00:00Z"), "$.targetRound.id");

		assertThat(errorCode(postIdem(w.b(), "/api/v1/task-rounds/" + oldRound + "/submissions", popup(oldPlan), 409)))
				.isEqualTo("INVALID_STATE");
		assertThat(count("SELECT COUNT(*) FROM task_submissions WHERE round_id = :p1", newRound)).isZero();
	}

	@Test
	void be04_submittedTasksKeepTheirOwnLabelInTheOverdueAndNeedsHelpGroups() throws Exception {
		World w = world();
		postJson(w.a(), supportPath(w, "a3"), supportJson("Cần trao đổi thêm về cách làm"), 201);
		submitOwn(w, w.a(), "a3");
		clock.set(Instant.parse("2026-11-19T16:00:00Z"));
		submitOwn(w, w.a(), "a2"); // nộp trễ

		MvcResult board = getOk(w.lead(), groupPath(w, "/dashboard/members/" + w.a().id() + "/tasks"));
		for (String t : List.of("a3", "a2")) {
			List<Boolean> awaiting = JsonPath.read(body(board), "$.tasks[?(@.task.id=='" + w.t(t).taskId() + "')].awaitingReview");
			assertThat(awaiting).as(t).containsExactly(true);
		}
		assertThat(strings(board, "$.tasks[?(@.task.id=='" + w.t("a3").taskId() + "')].section")).containsExactly("NEEDS_HELP");
		assertThat(strings(board, "$.tasks[?(@.task.id=='" + w.t("a2").taskId() + "')].section")).containsExactly("OVERDUE");
	}

	@Test
	void fe4_originalMemberIsToldAboutHandoffAndReturnWithALinkToTheTaskWithOrWithoutPoints() throws Exception {
		for (boolean points : List.of(false, true)) {
			World w = world();
			if (points) {
				activate(w);
			}
			UUID taskId = w.t("a3").taskId();
			MvcResult pub = publish(w, "a3", w.a());
			UUID offerId = uuid(offer(w.b(), uuid(pub, "$.id"), version(pub), 201), "$.id");
			notes.clear();
			MvcResult acc = accept(w, uuid(pub, "$.id"), offerId, version(pub), 200);
			assertThat(taskNotices(w.a(), taskId)).as("bàn giao, có điểm = %s", points).hasSize(1);

			UUID workId = uuid(acc, "$.work.id");
			unable(w.b(), workId, "Không làm tiếp được");
			notes.clear();
			resolve(w, workId, "CANCEL_REQUEST", "Trả lại người gốc", 200);
			assertThat(taskNotices(w.a(), taskId)).as("hoàn trả, có điểm = %s", points).hasSize(1);
			assertThat(taskNotices(w.b(), taskId)).hasSize(1);
		}
	}

	@Test
	void be06_workspaceListsRequestsThatAlreadyHaveAHelperForEveryoneInTheGroup() throws Exception {
		World w = world();
		MvcResult acc = publishAndAccept(w, "a3", w.a(), w.b());
		UUID req = uuid(acc, "$.helpRequest.id");
		String list = groupPath(w, "/help-requests?tab=ASSIGNED");
		for (UserRef viewer : List.of(w.lead(), w.a(), w.c())) {
			MvcResult r = getOk(viewer, list);
			assertThat(strings(r, "$.items[*].id")).containsExactly(req.toString());
			assertThat((String) at(r, "$.items[0].statusLabel")).isEqualTo("Đang được thực hiện");
		}
		helperSubmit(w.b(), uuid(acc, "$.work.id"), 201);
		assertThat(strings(getOk(w.c(), list), "$.items[*].status")).containsExactly("SUBMITTED");
		assertThat((Integer) at(getOk(w.c(), groupPath(w, "/help-requests?tab=OPEN")), "$.totalItems")).isZero();
	}

	@Test
	void be07_originalMemberCanTellPendingTransfersFromRecordedOnes() throws Exception {
		World w = world();
		activate(w);
		MvcResult acc = publishAndAccept(w, "a3", w.a(), w.b());
		String mine = groupPath(w, "/points/me/tasks?status=TRANSFERRED_OUT");
		assertThat((Boolean) at(getOk(w.a(), mine), "$.items[0].recorded")).isFalse();
		UUID sub = uuid(helperSubmit(w.b(), uuid(acc, "$.work.id"), 201), "$.submission.taskSubmissionId");
		assertThat((Boolean) at(getOk(w.a(), mine), "$.items[0].recorded")).isFalse();
		clock.set(w.cycle().closesAt().plusSeconds(60));
		review(w.lead(), sub, "ACCEPTED", 200);
		assertThat((Boolean) at(getOk(w.a(), mine), "$.items[0].recorded")).isTrue();
		assertThat((Boolean) at(getOk(w.b(), groupPath(w, "/points/me/tasks?source=TAKEN_OVER")), "$.items[0].recorded")).isTrue();
	}

	@Test
	void be08_independentApproverCannotBeSwappedWhileARequestForThatTaskIsOpen() throws Exception {
		World w = world();
		MvcResult pub = publish(w, "l1", w.lead());
		var change = put("/api/v1/tasks/" + w.t("l1").taskId() + "/independent-reviewer").contentType(MediaType.APPLICATION_JSON)
				.content("{\"reviewerUserId\":\"" + w.b().id() + "\"}");
		assertThat(errorCode(call(w.lead(), change, 409))).isEqualTo("HELP_REQUEST_ALREADY_OPEN");
		assertThat((String) at(detail(w.lead(), uuid(pub, "$.id")), "$.resultApprover.userId")).isEqualTo(w.d().id().toString());
	}

	@Test
	void be09_returningATaskDropsTheHelpersUnfinishedPlanProposal() throws Exception {
		World w = world();
		MvcResult acc = publishAndAccept(w, "a3", w.a(), w.b());
		UUID workId = uuid(acc, "$.work.id");
		postJson(w.b(), "/api/v1/tasks/" + w.t("a3").taskId() + "/plan-revisions",
				"{\"changeReason\":\"Muốn đổi cách làm\",\"description\":\"Cách làm khác của Helper\"}", 201);
		unable(w.b(), workId, "Không làm tiếp được");
		resolve(w, workId, "CANCEL_REQUEST", "Trả lại người gốc", 200);
		submitOwn(w, w.a(), "a3");
	}

	// ------------------------------------------------------------------------------------------------ AU-14..AU-18

	@Test
	void au14_hugePageNumbersReturnAnEmptyPageInsteadOfFailing() throws Exception {
		World w = world();
		activate(w);
		String q = "page=30000000&size=100";
		for (String path : List.of(groupPath(w, "/tasks?" + q), groupPath(w, "/points/me/tasks?" + q),
				"/api/v1/tasks/" + w.t("a1").taskId() + "/history?" + q)) {
			assertThat((List<?>) at(getOk(w.a(), path), "$.items")).as(path).isEmpty();
		}
	}

	@Test
	void au15_invisibleCharactersAndDisguisedInternalHostsAreRejected() throws Exception {
		World w = world();
		String path = groupPath(w, "/help-requests");
		String task = w.t("a3").taskId().toString();
		String head = "{\"taskId\":\"" + task + "\",\"beneficiaryId\":\"" + w.a().id() + "\",\"privacyChecked\":true,";
		for (String bad : List.of(head + "\"title\":\"\\u00a0\\u00a0\\u00a0\\u00a0\",\"description\":\"Mô tả đầy đủ cho phần việc\"}",
				head + "\"title\":\"\\u200b\\u200b\\u200b\",\"description\":\"Mô tả đầy đủ cho phần việc\"}")) {
			assertThat(errorCode(postIdem(w.lead(), path, bad, 400))).isEqualTo("VALIDATION_FAILED");
		}
		String plan = planOf(w, w.a(), "a2");
		String submit = "/api/v1/task-rounds/" + w.t("a2").roundId() + "/submissions";
		for (String url : List.of("https://2130706433/x", "https://localhost./x", "https://[::ffff:127.0.0.1]/x",
				"https://[fd00::1]/x", "https://[fe80::1]/x", "https://127.1/x", "https://0.0.0.0/x")) {
			String json = "{\"planRevisionId\":\"" + plan + "\",\"evidence\":[{\"url\":\"" + url + "\"}]}";
			assertThat(errorCode(postIdem(w.a(), submit, json, 400))).as(url).isEqualTo("VALIDATION_FAILED");
		}
		postIdem(w.a(), submit, "{\"planRevisionId\":\"" + plan + "\",\"evidence\":[{\"url\":\"https://8.8.8.8/x\"},"
				+ "{\"url\":\"https://example.com./y\"}]}", 201);
	}

	@Test
	void au16_nulCharacterIsABadRequestNotAVersionConflict() throws Exception {
		World w = world();
		String body = publishJson(w, "a3", w.a(), null).replace("Hỗ trợ toàn bộ task a3", "abc\\u0000def");
		assertThat(errorCode(postIdem(w.lead(), groupPath(w, "/help-requests"), body, 400))).isEqualTo("VALIDATION_FAILED");
		assertThat(errorCode(postJson(w.a(), supportPath(w, "a2"), supportJson("abc\\u0000defghijk"), 400))).isEqualTo("VALIDATION_FAILED");
	}

	@Test
	void au17_latestHandoffWinsTimestampTiesAndAssignmentHistoryUsesTheApplicationClock() throws Exception {
		World w = world(); // đồng hồ đứng yên như demo: hai lần bàn giao cùng created_at
		activate(w);
		UUID taskId = w.t("a3").taskId();
		List<UUID> works = new ArrayList<>();
		for (UserRef helper : List.of(w.b(), w.c(), w.b(), w.d())) {
			UUID workId = uuid(publishAndAccept(w, "a3", w.a(), helper), "$.work.id");
			works.add(workId);
			assertThat((String) at(getOk(w.a(), "/api/v1/tasks/" + taskId), "$.lastSupportWorkId")).isEqualTo(workId.toString());
			if (works.size() < 4) {
				unable(helper, workId, "Không làm tiếp được");
				resolve(w, workId, "CANCEL_REQUEST", "Trả lại người gốc", 200);
				assertThat((String) at(getOk(w.a(), "/api/v1/tasks/" + taskId), "$.lastSupportWorkId")).isEqualTo(workId.toString());
			}
		}
		List<String> when = strings(getOk(w.a(), groupPath(w, "/points/me/ledger?group=ASSIGNMENT&size=50")),
				"$.items[?(@.kind=='ASSIGNMENT_OUT' || @.kind=='ASSIGNMENT_IN')].occurredAt");
		assertThat(when).isNotEmpty().allMatch(t -> Instant.parse(t).equals(clock.instant()), "theo Clock của ứng dụng");
	}

	@Test
	void au18_leadCanDeclineOnePendingOfferPolitelyAndTheRequestStaysOpen() throws Exception {
		World w = world();
		activate(w);
		MvcResult pub = publish(w, "a3", w.a());
		UUID req = uuid(pub, "$.id");
		UUID offerB = uuid(offer(w.b(), req, version(pub), 201), "$.id");
		UUID offerC = uuid(offer(w.c(), req, version(pub), 201), "$.id");
		assertThat(strings(detail(w.lead(), req), "$.allowedActions")).contains("ACCEPT_OFFER", "DECLINE_OFFER");
		String path = "/api/v1/support-offers/" + offerB + "/decline";
		assertThat(errorCode(postJson(w.b(), path, "", 403))).isEqualTo("LEAD_ONLY");
		assertThat(errorCode(postJson(fx.user("Ngoài"), path, "", 404))).isEqualTo("NOT_A_GROUP_MEMBER");
		notes.clear();

		MvcResult declined = postJson(w.lead(), path, "", 200);
		assertThat((String) at(declined, "$.status")).isEqualTo("NOT_SELECTED");
		assertThat((String) at(declined, "$.decidedBy.userId")).isEqualTo(w.lead().id().toString());
		postJson(w.lead(), path, "", 200); // lặp lại không phát thêm
		assertThat(notes.ofType("SUPPORT_NOT_SELECTED")).hasSize(1);
		assertThat(notes.ofType("SUPPORT_NOT_SELECTED").get(0).recipientIds()).containsExactly(w.b().id());
		assertThat(notes.ofType("SUPPORT_NOT_SELECTED").get(0).message()).doesNotContainIgnoringCase("từ chối");
		MvcResult after = detail(w.lead(), req);
		assertThat((String) at(after, "$.status")).isEqualTo("OPEN");
		assertThat(errorCode(accept(w, req, offerB, version(after), 409))).isEqualTo("OFFER_NOT_PENDING");
		accept(w, req, offerC, version(after), 200);
		assertThat(errorCode(postJson(w.lead(), "/api/v1/support-offers/" + offerC + "/decline", "", 409))).isEqualTo("OFFER_NOT_PENDING");
		assertThat((Integer) at(getOk(w.b(), groupPath(w, "/points/me/ledger")), "$.totalItems")).isZero();
		assertQuotaInvariant(w);
	}

	// ------------------------------------------------------------------------------------------------ đã đúng: khóa chống đua

	@Test
	void concurrentAcceptanceOfTwoOffersHandsTheTaskToExactlyOneHelper() throws Exception {
		World w = world();
		activate(w);
		MvcResult pub = publish(w, "a3", w.a());
		UUID req = uuid(pub, "$.id");
		UUID offerB = uuid(offer(w.b(), req, version(pub), 201), "$.id");
		UUID offerC = uuid(offer(w.c(), req, version(pub), 201), "$.id");
		var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
		var go = new java.util.concurrent.CountDownLatch(1);
		try {
			List<java.util.concurrent.Future<Integer>> results = new ArrayList<>();
			for (UUID offerId : List.of(offerB, offerC)) {
				results.add(pool.submit(() -> {
					go.await();
					return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
							.post("/api/v1/help-requests/" + req + "/accept-offer").contentType(MediaType.APPLICATION_JSON)
							.header("Authorization", auth.bearer(w.lead())).header("Idempotency-Key", key())
							.content("{\"offerId\":\"" + offerId + "\",\"version\":" + version(pub) + "}")).andReturn().getResponse()
							.getStatus();
				}));
			}
			go.countDown();
			List<Integer> statuses = new ArrayList<>();
			for (var f : results) {
				statuses.add(f.get(20, java.util.concurrent.TimeUnit.SECONDS));
			}
			assertThat(statuses).containsExactlyInAnyOrder(200, 409);
		}
		finally {
			pool.shutdownNow();
		}
		assertThat(count("SELECT COUNT(*) FROM support_works WHERE help_request_id = :p1", req)).isEqualTo(1);
		assertThat(count("SELECT COUNT(*) FROM task_point_assignments a JOIN task_point_budgets b ON b.id = a.budget_id "
				+ "WHERE b.task_id = :p1 AND a.status = 'CURRENT'", w.t("a3").taskId())).isEqualTo(1);
		assertQuotaInvariant(w);
	}
}
