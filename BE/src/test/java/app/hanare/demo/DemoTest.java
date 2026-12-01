package app.hanare.demo;

import static org.assertj.core.api.Assertions.assertThat;

import app.hanare.testsupport.HanareTestInitializer;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.HttpClientErrorException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Profile demo thật (cổng ngẫu nhiên + PG nhúng): dữ liệu mẫu nạp qua API, mọi tài khoản đăng nhập được, idempotent. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("demo")
@ContextConfiguration(initializers = HanareTestInitializer.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DemoTest {

	@Autowired
	Environment env;
	@Autowired
	JdbcClient jdbc;
	@Autowired
	DemoDataLoader loader;
	@Autowired
	DemoClock clock;
	JsonMapper mapper = JsonMapper.builder().build();

	RestClient http() {
		return RestClient.create("http://localhost:" + env.getProperty("local.server.port") + "/api/v1");
	}

	JsonNode get(String path, String token) {
		RestClient.RequestHeadersSpec<?> spec = http().get().uri(path);
		if (token != null) {
			spec = spec.header("Authorization", "Bearer " + token);
		}
		return mapper.readTree(spec.retrieve().body(String.class));
	}

	String login(String email) {
		return mapper.readTree(http().post().uri("/auth/login").contentType(org.springframework.http.MediaType.APPLICATION_JSON)
				.body("{\"email\":\"" + email + "\",\"password\":\"Demo@1234\"}").retrieve().body(String.class)).path("accessToken")
				.asString();
	}

	int count(String sql) {
		return jdbc.sql(sql).query(Integer.class).single();
	}

	@Test
	void seededGroupCoversEveryScreenAndLoaderIsIdempotent() {
		assertThat(loader.isReady()).isTrue();
		JsonNode accounts = get("/demo/accounts", null);
		String g = accounts.path("groupId").asString();
		assertThat(accounts.path("items")).hasSize(5);
		assertThat(accounts.at("/items/0/role").asString()).isEqualTo("LEAD");
		assertThat(get("/auth/config", null).path("demoMode").asBoolean()).isTrue();
		assertThat(clock.instant()).isEqualTo(DemoDataLoader.DEMO_NOW);

		String tl = null;
		String an = null;
		String cuc = null;
		for (JsonNode a : accounts.path("items")) {
			String token = login(a.path("email").asString());
			assertThat(a.path("password").asString()).isEqualTo("Demo@1234");
			for (String p : List.of("/groups", "/groups/" + g + "/dashboard", "/groups/" + g + "/tasks?size=50", "/notifications",
					"/groups/" + g + "/points/me", "/groups/" + g + "/help-requests", "/groups/" + g + "/point-policy",
					"/groups/" + g + "/checkpoint-cycles/current", "/groups/" + g + "/risk-reports", "/demo/clock")) {
				get(p, token);
			}
			assertThat(get("/notifications", token).path("items").size()).as("thông báo của %s", a.path("name").asString()).isPositive();
			if (a.path("email").asString().startsWith("tl@")) {
				tl = token;
			}
			else if (a.path("email").asString().startsWith("an@")) {
				an = token;
			}
			else if (a.path("email").asString().startsWith("cuc@")) {
				cuc = token;
			}
		}
		// điểm: A 3,3333 / 6,6667 / 10,0000 (đã ghi 3,3333 + 6,6667), C 5 task Khó mỗi task 4,0000
		assertThat(get("/groups/" + g + "/points/me", an).at("/confirmedPoints/percentLabel").asString()).isEqualTo("10,0000");
		assertThat(get("/groups/" + g + "/points/me", an).at("/potentialPoints/percentLabel").asString()).isEqualTo("20,0000");
		JsonNode allocation = get("/groups/" + g + "/point-policy", tl).at("/allocation/members");
		for (JsonNode m : allocation) {
			String name = m.at("/user/name").asString();
			if (name.equals("Nguyễn Văn An")) {
				assertThat(m.path("tasks").findValuesAsString("percentLabel")).containsExactlyInAnyOrder("3,3333", "6,6667", "10,0000");
			}
			if (name.equals("Trần Thị Cúc")) {
				assertThat(m.path("tasks")).hasSize(5);
				assertThat(m.path("tasks").findValuesAsString("percentLabel")).containsOnly("4,0000");
				assertThat(m.path("tasks").findValuesAsString("difficulty")).containsOnly("HARD");
			}
		}
		assertThat(get("/groups/" + g + "/help-requests?tab=OPEN", cuc).path("items")).hasSize(1);
		assertThat(get("/groups/" + g + "/support-requests?status=OPEN", tl).path("items")).hasSize(1);
		assertThat(count("SELECT count(*) FROM task_result_reviews WHERE decision = 'FIX_REQUIRED'")).isEqualTo(2);
		assertThat(count("SELECT count(*) FROM point_ledger_entries WHERE entry_type = 'AWARD'")).isEqualTo(4);

		// tua đồng hồ tới giờ nhắc 15:00 thứ Sáu → mọi người nhận đúng một nhắc nhở
		JsonNode set = mapper.readTree(http().post().uri("/demo/clock").header("Authorization", "Bearer " + tl)
				.contentType(org.springframework.http.MediaType.APPLICATION_JSON).body("{\"now\":\"2026-11-20T08:00:00Z\"}")
				.retrieve().body(String.class));
		assertThat(Instant.parse(set.path("now").asString())).isEqualTo(Instant.parse("2026-11-20T08:00:00Z"));
		assertThat(count("SELECT count(*) FROM notifications n JOIN notification_events e ON e.id = n.event_id "
				+ "WHERE e.project_id = '" + g + "' AND e.event_type = 'CHECKPOINT_REMINDER'")).isEqualTo(5);
		clock.set(DemoDataLoader.DEMO_NOW);

		// idempotent: nạp lại không nhân đôi dữ liệu
		int users = count("SELECT count(*) FROM users");
		int tasks = count("SELECT count(*) FROM tasks");
		loader.onReady();
		assertThat(count("SELECT count(*) FROM users")).isEqualTo(users);
		assertThat(count("SELECT count(*) FROM tasks")).isEqualTo(tasks).isEqualTo(19);
		assertThat(count("SELECT count(*) FROM projects")).isEqualTo(2);
	}

	@Test
	void taskTwoSeedCoversWorkspaceSeparationPlanningAndHelperAwards() {
		assertThat(loader.isReady()).isTrue();
		String lead = login(DemoAccounts.TL.email());
		String bao = login(DemoAccounts.BAO.email());
		String duc = login(DemoAccounts.DUC.email());
		var groups = get("/groups", lead).path("items");
		assertThat(groups).hasSize(2);
		String primary = get("/demo/accounts", null).path("groupId").asString();
		String support = groups.get(0).path("id").asString();
		if (support.equals(primary)) {
			support = groups.get(1).path("id").asString();
		}
		String supportPath = "/groups/" + support;
		assertThat(get("/groups", duc).path("items")).hasSize(1);
		org.assertj.core.api.Assertions.assertThatThrownBy(() -> get(supportPath + "/tasks", duc))
				.isInstanceOf(HttpClientErrorException.NotFound.class);

		assertThat(get(supportPath + "/invitations", lead).findValuesAsString("status"))
				.contains("PENDING", "ACCEPTED", "DECLINED", "EXPIRED");
		assertThat(jdbc.sql("SELECT DISTINCT status FROM task_plan_revisions").query(String.class).list())
				.containsExactlyInAnyOrder("DRAFT", "PENDING_APPROVAL", "APPROVED", "CHANGES_REQUESTED");
		assertThat(jdbc.sql("SELECT DISTINCT difficulty FROM task_plan_revisions").query(String.class).list())
				.containsExactlyInAnyOrder("EASY", "MEDIUM", "HARD");
		assertThat(count("""
				SELECT count(*) FROM task_plan_revisions proposed
				JOIN task_plan_revisions original ON original.id=proposed.base_revision_id
				WHERE proposed.status='PENDING_APPROVAL' AND proposed.deadline<>original.deadline
				""")).isPositive();
		assertThat(jdbc.sql("SELECT DISTINCT status FROM checkpoint_cycles").query(String.class).list())
				.contains("OPEN", "CLOSED");
		assertThat(count("SELECT count(*) FROM checkpoint_reports WHERE status='SUBMITTED'")).isPositive();
		assertThat(count("SELECT count(*) FROM task_carryovers")).isPositive();

		assertThat(jdbc.sql("""
				SELECT w.status FROM support_works w JOIN help_requests h ON h.id=w.help_request_id
				WHERE h.project_id=CAST(:project AS uuid)
				""").param("project", support).query(String.class).list())
				.containsExactlyInAnyOrder("IN_PROGRESS", "SUBMITTED", "REVISION_REQUESTED", "APPROVED");
		String activeTask = jdbc.sql("""
				SELECT h.task_id::text FROM help_requests h JOIN support_works w ON w.help_request_id=h.id
				WHERE h.project_id=CAST(:project AS uuid) AND w.status='IN_PROGRESS'
				""").param("project", support).query(String.class).single();
		assertThat(get(supportPath + "/tasks?tab=MINE&size=50", bao).path("items").findValuesAsString("id"))
				.contains(activeTask);
		assertThat(count("""
				SELECT count(*) FROM support_works w JOIN help_requests h ON h.id=w.help_request_id
				JOIN task_point_budgets b ON b.task_id=h.task_id
				JOIN point_ledger_entries l ON l.budget_id=b.id AND l.entry_type='AWARD'
				WHERE w.status='APPROVED' AND l.recipient_id=w.helper_id AND l.delta_units=w.point_units_snapshot
				""")).isOne();
		assertThat(count("""
				SELECT count(*) FROM support_works w JOIN help_requests h ON h.id=w.help_request_id
				JOIN task_point_budgets b ON b.task_id=h.task_id
				JOIN point_ledger_entries l ON l.budget_id=b.id AND l.entry_type='AWARD'
				WHERE w.status<>'APPROVED'
				""")).isZero();
		assertThat(count("""
				SELECT count(*) FROM (
				    SELECT p.project_id FROM point_policies p JOIN point_ledger_entries l ON l.project_id=p.project_id
				    WHERE p.status='ACTIVE' GROUP BY p.project_id,p.total_units HAVING sum(l.delta_units)>p.total_units
				) overspent
				""")).isZero();
	}
}
