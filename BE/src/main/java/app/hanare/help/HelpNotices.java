package app.hanare.help;

import app.hanare.notification.NotificationEvent;
import app.hanare.notification.NotificationService;
import app.hanare.points.PointMath;
import app.hanare.security.GroupAccess;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Thông báo dùng chung của gói help (không chứa nội dung riêng tư). */
@Component
public class HelpNotices {

	private final NotificationService notifications;
	private final GroupAccess access;
	private final JdbcClient jdbc;

	public HelpNotices(NotificationService notifications, GroupAccess access, JdbcClient jdbc) {
		this.notifications = notifications;
		this.access = access;
		this.jdbc = jdbc;
	}

	/** HELP_PUBLISHED tới mọi thành viên trừ người đăng: `Task T · Khó · +10,0000 điểm % khi TL duyệt`. */
	public void helpPublished(UUID projectId, UUID helpRequestId, String taskTitle, String difficulty, Long units,
			UUID poster) {
		List<UUID> recipients = access.activeMemberIds(projectId).stream().filter(u -> !u.equals(poster)).toList();
		String message = taskTitle + " · " + PointMath.difficultyLabel(difficulty)
				+ (units == null ? "" : " · +" + PointMath.label(units) + " điểm % khi TL duyệt");
		notifications.publish(new NotificationEvent(projectId, "HELP_PUBLISHED", "HELP_REQUEST", helpRequestId, null,
				"help:" + helpRequestId + ":published", recipients, "Có phần việc cần hỗ trợ", message,
				Map.of("helpRequestId", helpRequestId.toString())));
	}

	/**
	 * L2-1: điều Helper đã đồng ý vừa đổi → mọi đề nghị đang chờ phải xác nhận lại và người đề nghị được báo (dẫn về yêu cầu).
	 */
	public void requireReconfirmation(UUID helpRequestId) {
		List<UUID> helpers = jdbc.sql("""
				UPDATE support_offers SET needs_reconfirmation = true WHERE help_request_id = :h AND status = 'PENDING'
				RETURNING helper_id
				""").param("h", helpRequestId).query(UUID.class).list();
		if (helpers.isEmpty()) {
			return;
		}
		jdbc.sql("SELECT project_id, title, version FROM help_requests WHERE id = :h").param("h", helpRequestId).query((rs, i) -> {
			notifications.publish(new NotificationEvent(rs.getObject("project_id", UUID.class), "HELP_PUBLISHED", "HELP_REQUEST",
					helpRequestId, null, "help:" + helpRequestId + ":reconfirm:" + rs.getLong("version"), helpers,
					"Yêu cầu hỗ trợ đã thay đổi",
					"Yêu cầu \"" + rs.getString("title") + "\" vừa được cập nhật. Hãy xem lại và xác nhận lại đề nghị của bạn.",
					Map.of("helpRequestId", helpRequestId.toString())));
			return 0;
		}).list();
	}

	/**
	 * L2-4 / §7: báo thay đổi người thực hiện, dẫn về CHÍNH task (dù nhóm có phương án điểm hay chưa). Dùng loại
	 * {@code RISK_RELEVANT} (đích task, "Xem task") để không thêm loại thông báo mới vào hợp đồng.
	 */
	public void taskChanged(UUID projectId, UUID taskId, String dedupKey, List<UUID> recipients, String title, String message) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("taskId", taskId.toString());
		notifications.publish(new NotificationEvent(projectId, "RISK_RELEVANT", "TASK", taskId, null, dedupKey, recipients, title,
				message, payload));
	}
}
