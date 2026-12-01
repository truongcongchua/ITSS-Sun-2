package app.hanare.task;

import app.hanare.common.ApiException;
import app.hanare.task.TaskReader.Ctx;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Shared state rules for API guards and allowedActions. */
public final class TaskWritePolicy {
	private TaskWritePolicy() { }

	public static boolean reported(JdbcClient jdbc, UUID roundId) {
		return jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM checkpoint_report_items i JOIN checkpoint_reports r ON r.id = i.report_id
				 WHERE i.round_id = :r AND r.status = 'SUBMITTED')
				""").param("r", roundId).query(Boolean.class).single();
	}

	public static boolean canExecute(Scope s, Ctx c, boolean reported) {
		return c.committed() && "ACTIVE".equals(c.round().state()) && c.sub() == null
				&& !reported && !s.cycle(c.round().cycleId()).isClosed(s.now());
	}

	/**
	 * Solution 2 §4: "Cần giúp đỡ" (gửi riêng TL, không đổi task/hạn/điểm) dùng được cho MỌI task đã duyệt mình còn phụ
	 * trách — kể cả đã gửi báo cáo checkpoint, đã qua giờ chốt chờ chuyển kỳ hay đang chờ sửa. Chỉ trừ task đã DONE, đang
	 * có bản nộp chờ TL duyệt, hoặc vòng cũ đã chuyển kỳ.
	 */
	public static boolean canAskForHelp(Ctx c) {
		return c.committed() && !"ACCEPTED".equals(c.round().state()) && !"CARRIED_OVER".equals(c.round().state())
				&& !(c.sub() != null && c.rev() == null);
	}

	public static void requireExecution(JdbcClient jdbc, Scope s, Ctx c) {
		if (!canExecute(s, c, reported(jdbc, c.round().id()))) {
			throw ApiException.invalidState("Vòng đã nộp kết quả, đã báo cáo hoặc đã khóa. Hãy cập nhật báo cáo nếu kỳ còn mở.");
		}
	}

	public static void requirePlanEdit(JdbcClient jdbc, Scope s, Ctx c) {
		if (s.cycle(c.round().cycleId()).isClosed(s.now()) || (c.committed()
				&& !canExecute(s, c, reported(jdbc, c.round().id())))) {
			throw ApiException.invalidState("Kế hoạch của vòng đã bị khóa.");
		}
	}
}
