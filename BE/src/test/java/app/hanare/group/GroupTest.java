package app.hanare.group;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.hanare.testsupport.DbFixtures;
import app.hanare.testsupport.DbFixtures.UserRef;
import app.hanare.testsupport.FixedClock;
import app.hanare.testsupport.HanareTest;
import app.hanare.testsupport.TestAuth;
import app.hanare.testsupport.TestSupportConfig;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;

/** Mục B: tạo nhóm, danh sách, chi tiết/sửa, thành viên, mã mời, tham gia. Giờ test: thứ Hai 16/11/2026 10:00 giờ VN. */
@HanareTest
class GroupTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	DbFixtures fx;
	@Autowired
	TestAuth auth;
	@Autowired
	FixedClock clock;
	@Autowired
	JdbcClient jdbc;

	@BeforeEach
	void resetClock() {
		fx.resetData();
		clock.set(Instant.parse(TestSupportConfig.DEFAULT_NOW));
	}

	private JsonNode create(UserRef lead, String name) throws Exception {
		return ApiHelper.createGroup(mvc, auth, lead, name, 5, "22:00");
	}

	private UUID groupId(JsonNode created) {
		return ApiHelper.id(created, "/group/id");
	}

	// ------------------------------------------------------------------ tạo nhóm
	@Test
	void createGroupReturnsContractShapeAndSeedsScheduleCyclesAndInvite() throws Exception {
		UserRef minh = fx.user("Minh");
		JsonNode res = ApiHelper.JSON.readTree(mvc.perform(post("/api/v1/groups")
				.header("Authorization", auth.bearer(minh)).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"  Bài tập lớn CSDL ","courseName":"Cơ sở dữ liệu","deadline":"2026-12-20",
						 "schedule":{"weekday":5,"cutoffTime":"22:00","timezone":"Asia/Ho_Chi_Minh"},"scheduleAgreed":true}
						"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.group.name").value("Bài tập lớn CSDL"))
				.andExpect(jsonPath("$.group.courseName").value("Cơ sở dữ liệu"))
				.andExpect(jsonPath("$.group.startDate").value("2026-11-16"))
				.andExpect(jsonPath("$.group.deadline").value("2026-12-20"))
				.andExpect(jsonPath("$.group.timezone").value("Asia/Ho_Chi_Minh"))
				.andExpect(jsonPath("$.group.memberCount").value(1))
				.andExpect(jsonPath("$.group.leader.userId").value(minh.id().toString()))
				.andExpect(jsonPath("$.group.leader.name").value("Minh"))
				.andExpect(jsonPath("$.group.leader.email").doesNotExist())
				.andExpect(jsonPath("$.group.myRole").value("LEAD"))
				.andExpect(jsonPath("$.group.createdAt").value("2026-11-16T03:00:00Z"))
				.andExpect(jsonPath("$.group.version").value(0))
				.andExpect(jsonPath("$.schedule.versionNo").value(1))
				.andExpect(jsonPath("$.schedule.weekday").value(5))
				.andExpect(jsonPath("$.schedule.cutoffTime").value("22:00"))
				.andExpect(jsonPath("$.schedule.reminderBeforeMinutes").value(420))
				.andExpect(jsonPath("$.schedule.reportingWindowMinutes").value((Object) null))
				.andExpect(jsonPath("$.schedule.effectiveFrom").value("2026-11-15T17:00:00Z"))
				.andExpect(jsonPath("$.schedule.agreedAt").value("2026-11-16T03:00:00Z"))
				.andExpect(jsonPath("$.schedule.recordedBy.userId").value(minh.id().toString()))
				.andExpect(jsonPath("$.schedule.isCurrent").value(true))
				.andExpect(jsonPath("$.schedule.summaryLabel").value("Chốt thứ Sáu 22:00 → nhắc thứ Sáu 15:00"))
				.andExpect(jsonPath("$.currentCycle.sequenceNo").value(1))
				.andExpect(jsonPath("$.currentCycle.periodStartAt").value("2026-11-15T17:00:00Z"))
				.andExpect(jsonPath("$.currentCycle.opensAt").value("2026-11-15T17:00:00Z"))
				.andExpect(jsonPath("$.currentCycle.reminderAt").value("2026-11-20T08:00:00Z"))
				.andExpect(jsonPath("$.currentCycle.closesAt").value("2026-11-20T15:00:00Z"))
				.andExpect(jsonPath("$.currentCycle.status").value("OPEN"))
				.andExpect(jsonPath("$.currentCycle.phase").value("TENTATIVE"))
				.andExpect(jsonPath("$.currentCycle.phaseLabel").value("Tạm tính"))
				.andExpect(jsonPath("$.currentCycle.finalizedAt").value((Object) null))
				.andExpect(jsonPath("$.currentCycle.isCurrent").value(true))
				.andExpect(jsonPath("$.currentCycle.reportWindowOpen").value(true))
				.andExpect(jsonPath("$.currentCycle.label").value("Kỳ 1 · 16/11 00:00 → 20/11 22:00"))
				.andReturn().getResponse().getContentAsString());

		UUID gid = groupId(res);
		// 5 kỳ liền nhau: kỳ hiện tại + 4 kỳ tương lai, mỗi kỳ 7 ngày
		assertThat(jdbc.sql("SELECT count(*) FROM checkpoint_cycles WHERE project_id = :p").param("p", gid)
				.query(Integer.class).single()).isEqualTo(5);
		assertThat(jdbc.sql("SELECT status FROM checkpoint_cycles WHERE project_id = :p ORDER BY sequence_no")
				.param("p", gid).query(String.class).list())
				.containsExactly("OPEN", "SCHEDULED", "SCHEDULED", "SCHEDULED", "SCHEDULED");
		// deadline nhóm hết hiệu lực 23:59:59.999 ngày 20/12 giờ VN
		assertThat(jdbc.sql("SELECT to_char(deadline AT TIME ZONE 'UTC', 'YYYY-MM-DD\"T\"HH24:MI:SS.MS') FROM projects WHERE id = :p")
				.param("p", gid).query(String.class).single()).isEqualTo("2026-12-20T16:59:59.999");
		assertThat(jdbc.sql("SELECT role FROM project_members WHERE project_id = :p AND user_id = :u")
				.param("p", gid).param("u", minh.id()).query(String.class).single()).isEqualTo("LEAD");
	}

	@Test
	void createGroupValidatesInputAndBusinessRules() throws Exception {
		UserRef minh = fx.user("Minh");
		String bearer = auth.bearer(minh);
		// tên quá ngắn + thiếu xác nhận lịch -> 400
		mvc.perform(post("/api/v1/groups").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"ab","deadline":"2026-12-20",
						 "schedule":{"weekday":5,"cutoffTime":"22:00","timezone":"Asia/Ho_Chi_Minh"},"scheduleAgreed":false}
						"""))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.fieldErrors[?(@.field=='name')]").exists());
		mvc.perform(post("/api/v1/groups").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
				.content(ApiHelper.groupBody("Nhóm hợp lệ", "2026-12-20", 5, "22:00", "Asia/Ho_Chi_Minh")
						.replace("\"scheduleAgreed\":true", "\"scheduleAgreed\":false")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[?(@.field=='scheduleAgreed')]").exists());
		// thiếu deadline -> 400
		mvc.perform(post("/api/v1/groups").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"Nhóm hợp lệ","schedule":{"weekday":5,"cutoffTime":"22:00","timezone":"Asia/Ho_Chi_Minh"},"scheduleAgreed":true}
						"""))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[?(@.field=='deadline')]").exists());
		// startDate trước hôm nay -> 400
		mvc.perform(post("/api/v1/groups").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"Nhóm hợp lệ","startDate":"2026-11-15","deadline":"2026-12-20",
						 "schedule":{"weekday":5,"cutoffTime":"22:00","timezone":"Asia/Ho_Chi_Minh"},"scheduleAgreed":true}
						"""))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[?(@.field=='startDate')]").exists());
		// deadline trước startDate -> 422 GROUP_DEADLINE_INVALID
		mvc.perform(post("/api/v1/groups").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"Nhóm hợp lệ","startDate":"2026-11-20","deadline":"2026-11-19",
						 "schedule":{"weekday":5,"cutoffTime":"22:00","timezone":"Asia/Ho_Chi_Minh"},"scheduleAgreed":true}
						"""))
				.andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("GROUP_DEADLINE_INVALID"));
		// lịch sai -> 422 SCHEDULE_INVALID (weekday, giờ, múi giờ, khung mở)
		mvc.perform(post("/api/v1/groups").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"Nhóm hợp lệ","deadline":"2026-12-20",
						 "schedule":{"weekday":8,"cutoffTime":"25:61","timezone":"Mars/Olympus","reportingWindowMinutes":10},
						 "scheduleAgreed":true}
						"""))
				.andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("SCHEDULE_INVALID"))
				.andExpect(jsonPath("$.fieldErrors.length()").value(4))
				.andExpect(jsonPath("$.fieldErrors[?(@.field=='schedule.weekday')]").exists())
				.andExpect(jsonPath("$.fieldErrors[?(@.field=='schedule.cutoffTime')]").exists())
				.andExpect(jsonPath("$.fieldErrors[?(@.field=='schedule.timezone')]").exists())
				.andExpect(jsonPath("$.fieldErrors[?(@.field=='schedule.reportingWindowMinutes')]").exists());
		assertThat(jdbc.sql("SELECT count(*) FROM projects").query(Integer.class).single()).isZero();
		mvc.perform(post("/api/v1/groups").contentType(MediaType.APPLICATION_JSON)
				.content(ApiHelper.groupBody("Nhóm hợp lệ", "2026-12-20", 5, "22:00", "Asia/Ho_Chi_Minh")))
				.andExpect(status().isUnauthorized());
	}

	// ------------------------------------------------------------------ danh sách nhóm của tôi
	@Test
	void listsMyGroupsNewestActivityFirstWithAttentionLabels() throws Exception {
		UserRef minh = fx.user("Minh");
		UserRef an = fx.user("An");
		JsonNode first = create(minh, "Nhóm cũ");
		clock.advance(Duration.ofMinutes(5));
		JsonNode second = create(minh, "Nhóm mới");
		clock.advance(Duration.ofMinutes(1));
		// An vào nhóm cũ qua mã mời
		mvc.perform(post("/api/v1/invites/" + invite(first,minh,an) + "/accept")
				.header("Authorization", auth.bearer(an))).andExpect(status().isOk());

		mvc.perform(get("/api/v1/groups").header("Authorization", auth.bearer(minh))).andExpect(status().isOk())
				.andExpect(jsonPath("$.items.length()").value(2))
				.andExpect(jsonPath("$.items[0].id").value(groupId(first).toString())) // An vừa vào nhóm cũ = hoạt động mới nhất
				.andExpect(jsonPath("$.items[0].name").value("Nhóm cũ"))
				.andExpect(jsonPath("$.items[0].memberCount").value(2))
				.andExpect(jsonPath("$.items[0].deadline").value("2026-12-20"))
				.andExpect(jsonPath("$.items[0].myRole").value("LEAD"))
				.andExpect(jsonPath("$.items[0].attention.count").value(0))
				.andExpect(jsonPath("$.items[0].attention.label").value("Không có việc cần chú ý"))
				.andExpect(jsonPath("$.items[0].unreadNotifications").value(0))
				.andExpect(jsonPath("$.items[1].id").value(groupId(second).toString()));

		mvc.perform(get("/api/v1/groups").header("Authorization", auth.bearer(an))).andExpect(status().isOk())
				.andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.items[0].myRole").value("MEMBER"));
		mvc.perform(get("/api/v1/groups").header("Authorization", auth.bearer(fx.user("Cô đơn"))))
				.andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0));
	}

	@Test
	void groupCardAsksForCheckpointAfterReminderUntilReportSubmitted() throws Exception {
		UserRef minh = fx.user("Minh");
		create(minh, "Nhóm checkpoint");
		clock.set(Instant.parse("2026-11-20T08:30:00Z")); // sau nhắc 15:00 VN, trước chốt 22:00 VN
		mvc.perform(get("/api/v1/groups").header("Authorization", auth.bearer(minh))).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[0].attention.count").value(1))
				.andExpect(jsonPath("$.items[0].attention.label").value("1 checkpoint cần phản hồi"));
		clock.set(Instant.parse("2026-11-20T16:00:00Z")); // sau chốt: không còn "cần phản hồi"
		mvc.perform(get("/api/v1/groups").header("Authorization", auth.bearer(minh)))
				.andExpect(jsonPath("$.items[0].attention.label").value("Không có việc cần chú ý"));
	}

	// ------------------------------------------------------------------ chi tiết / sửa / thành viên
	@Test
	void groupDetailVisibleToMembersOnly() throws Exception {
		UserRef minh = fx.user("Minh");
		UUID gid = groupId(create(minh, "Nhóm riêng"));
		mvc.perform(get("/api/v1/groups/" + gid).header("Authorization", auth.bearer(minh))).andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(gid.toString())).andExpect(jsonPath("$.myRole").value("LEAD"));
		mvc.perform(get("/api/v1/groups/" + gid).header("Authorization", auth.bearer(fx.user("Người ngoài"))))
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_A_GROUP_MEMBER"));
		mvc.perform(get("/api/v1/groups/" + UUID.randomUUID()).header("Authorization", auth.bearer(minh)))
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_A_GROUP_MEMBER"));
		mvc.perform(get("/api/v1/groups/" + gid)).andExpect(status().isUnauthorized());
	}

	@Test
	void leaderEditsGroupWithOptimisticVersion() throws Exception {
		UserRef minh = fx.user("Minh");
		UserRef an = fx.user("An");
		JsonNode created = create(minh, "Nhóm sửa");
		UUID gid = groupId(created);
		mvc.perform(post("/api/v1/invites/" + invite(created,minh,an) + "/accept")
				.header("Authorization", auth.bearer(an))).andExpect(status().isOk());

		mvc.perform(patch("/api/v1/groups/" + gid).header("Authorization", auth.bearer(minh))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Tên mới\",\"courseName\":\"Môn mới\",\"deadline\":\"2026-12-31\",\"version\":0}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Tên mới"))
				.andExpect(jsonPath("$.courseName").value("Môn mới")).andExpect(jsonPath("$.deadline").value("2026-12-31"))
				.andExpect(jsonPath("$.version").value(1));
		// không gửi courseName = giữ nguyên; courseName null = xóa
		mvc.perform(patch("/api/v1/groups/" + gid).header("Authorization", auth.bearer(minh))
				.contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Tên khác\",\"version\":1}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.courseName").value("Môn mới"))
				.andExpect(jsonPath("$.version").value(2));
		mvc.perform(patch("/api/v1/groups/" + gid).header("Authorization", auth.bearer(minh))
				.contentType(MediaType.APPLICATION_JSON).content("{\"courseName\":null,\"version\":2}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.courseName").value((Object) null))
				.andExpect(jsonPath("$.name").value("Tên khác"));
		// version cũ -> 409
		mvc.perform(patch("/api/v1/groups/" + gid).header("Authorization", auth.bearer(minh))
				.contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Lại sửa\",\"version\":0}"))
				.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
		// thành viên thường -> 403; deadline trước ngày bắt đầu -> 422; thiếu version/tên sai -> 400
		mvc.perform(patch("/api/v1/groups/" + gid).header("Authorization", auth.bearer(an))
				.contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Tôi sửa\",\"version\":3}"))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("LEAD_ONLY"));
		mvc.perform(patch("/api/v1/groups/" + gid).header("Authorization", auth.bearer(minh))
				.contentType(MediaType.APPLICATION_JSON).content("{\"deadline\":\"2026-11-15\",\"version\":3}"))
				.andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("GROUP_DEADLINE_INVALID"));
		mvc.perform(patch("/api/v1/groups/" + gid).header("Authorization", auth.bearer(minh))
				.contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"x\"}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.length()").value(2));
		mvc.perform(patch("/api/v1/groups/" + gid).header("Authorization", auth.bearer(fx.user("Người ngoài")))
				.contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Xâm nhập\",\"version\":3}"))
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_A_GROUP_MEMBER"));
	}

	@Test
	void membersListsLeaderFirstThenByJoinTimeWithoutEmails() throws Exception {
		UserRef minh = fx.user("Minh");
		UserRef an = fx.user("An");
		UserRef binh = fx.user("Bình");
		JsonNode created = create(minh, "Nhóm đông");
		String code = invite(created,minh,binh);
		mvc.perform(post("/api/v1/invites/" + code + "/accept").header("Authorization", auth.bearer(binh)))
				.andExpect(status().isOk());
		clock.advance(Duration.ofMinutes(1));
		mvc.perform(post("/api/v1/invites/" + invite(created,minh,an) + "/accept").header("Authorization", auth.bearer(an)))
				.andExpect(status().isOk());

		String body = mvc.perform(get("/api/v1/groups/" + groupId(created) + "/members")
				.header("Authorization", auth.bearer(an))).andExpect(status().isOk())
				.andExpect(jsonPath("$.items.length()").value(3))
				.andExpect(jsonPath("$.items[0].userId").value(minh.id().toString()))
				.andExpect(jsonPath("$.items[0].role").value("LEAD"))
				.andExpect(jsonPath("$.items[1].userId").value(binh.id().toString()))
				.andExpect(jsonPath("$.items[1].role").value("MEMBER"))
				.andExpect(jsonPath("$.items[2].userId").value(an.id().toString()))
				.andReturn().getResponse().getContentAsString();
		assertThat(body).doesNotContain("email").doesNotContain("@");
		mvc.perform(get("/api/v1/groups/" + groupId(created) + "/members")
				.header("Authorization", auth.bearer(fx.user("Người ngoài")))).andExpect(status().isNotFound());
	}

	@org.springframework.test.context.bean.override.mockito.MockitoBean
    org.springframework.mail.MailSender sender;

    private String invite(JsonNode group, UserRef lead, UserRef recipient) throws Exception {
        return invite(group, lead, recipient.email());
    }

    private String invite(JsonNode group, UserRef lead, String email) throws Exception {
        mvc.perform(post("/api/v1/groups/"+groupId(group)+"/invitations").header("Authorization",auth.bearer(lead))
                .contentType(MediaType.APPLICATION_JSON).content(ApiHelper.JSON.writeValueAsString(java.util.Map.of("email",email))))
                .andExpect(status().isCreated());
        return jdbc.sql("SELECT code FROM project_invitations WHERE project_id=:p AND email=:e AND revoked_at IS NULL AND decision IS NULL")
                .param("p",groupId(group)).param("e",email).query(String.class).single();
    }

    @Test
    void recipientCanRegisterAfterBeingInvitedAndAcceptTheOriginalLink() throws Exception {
        UserRef lead = fx.user("Trưởng nhóm");
        JsonNode group = create(lead, "Nhóm đăng ký");
        String email = "new-member@example.test";
        String path = "/api/v1/invites/" + invite(group, lead, email);
        mvc.perform(get(path)).andExpect(status().isUnauthorized());

        String body = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Thành viên mới","email":"new-member@example.test","password":"LocalTestPassword"}
                        """)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String token = "Bearer " + ApiHelper.JSON.readTree(body).path("accessToken").asString();
        mvc.perform(get(path).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(post(path + "/accept").header("Authorization", token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.group.myRole").value("MEMBER"));
    }

    @Test
    void onlyIntendedRecipientCanRespondOnce() throws Exception {
        UserRef lead=fx.user("Lead"), recipient=fx.user("Recipient"), other=fx.user("Other");
        JsonNode group=create(lead,"Nhóm email");
        String path="/api/v1/invites/"+invite(group,lead,recipient);
        var sent=org.mockito.ArgumentCaptor.forClass(org.springframework.mail.SimpleMailMessage.class);
        org.mockito.Mockito.verify(sender).send(sent.capture());
        assertThat(sent.getValue().getFrom()).isEqualTo("hanare@example.test");
        assertThat(sent.getValue().getTo()).containsExactly(recipient.email());
        assertThat(sent.getValue().getText()).contains("/join/"+path.substring(path.lastIndexOf('/')+1));
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(post(path+"/accept").header("Authorization",auth.bearer(other))).andExpect(status().isGone());
        mvc.perform(get(path).header("Authorization",auth.bearer(recipient))).andExpect(jsonPath("$.groupName").value("Nhóm email"));
        mvc.perform(post(path+"/decline").header("Authorization",auth.bearer(recipient))).andExpect(status().isNoContent());
        mvc.perform(post(path+"/accept").header("Authorization",auth.bearer(recipient))).andExpect(status().isGone());
        String active="/api/v1/invites/"+invite(group,lead,recipient);
        mvc.perform(post(active+"/accept").header("Authorization",auth.bearer(recipient))).andExpect(status().isOk());
        mvc.perform(post(active+"/accept").header("Authorization",auth.bearer(recipient))).andExpect(status().isGone());
        mvc.perform(post("/api/v1/groups/"+groupId(group)+"/invitations").header("Authorization",auth.bearer(recipient))
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"other@example.test\"}")).andExpect(status().isForbidden());
    }

    @Test
    void expiredRevokedAndDuplicateInvitations() throws Exception {
        UserRef lead=fx.user("TL"), recipient=fx.user("Member");
        JsonNode group=create(lead,"Nhóm thử");
        String base="/api/v1/groups/"+groupId(group)+"/invitations";
        String code=invite(group,lead,recipient);
        mvc.perform(post(base).header("Authorization",auth.bearer(lead)).contentType(MediaType.APPLICATION_JSON)
                .content(ApiHelper.JSON.writeValueAsString(java.util.Map.of("email",recipient.email())))).andExpect(status().isConflict());
        String id=jdbc.sql("SELECT id FROM project_invitations WHERE code=:c").param("c",code).query(UUID.class).single().toString();
        mvc.perform(delete(base+"/"+id).header("Authorization",auth.bearer(lead))).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/invites/"+code+"/accept").header("Authorization",auth.bearer(recipient))).andExpect(status().isGone());
        code=invite(group,lead,recipient);
        clock.advance(Duration.ofDays(15));
        mvc.perform(post("/api/v1/invites/"+code+"/accept").header("Authorization",auth.bearer(recipient))).andExpect(status().isGone());
    }

    @Test
    void concurrentAcceptanceAddsOneMember() throws Exception {
        UserRef lead=fx.user("TL"), recipient=fx.user("Recipient");
        JsonNode group=create(lead,"Hai yêu cầu");
        String path="/api/v1/invites/"+invite(group,lead,recipient)+"/accept";
        var start=new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.Callable<Integer> request=()->{
            start.await();
            return mvc.perform(post(path).header("Authorization",auth.bearer(recipient))).andReturn().getResponse().getStatus();
        };
        try(var workers=java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var a=workers.submit(request);
            var b=workers.submit(request);
            start.countDown();
            assertThat(java.util.List.of(a.get(),b.get())).containsExactlyInAnyOrder(200,410);
        }
        assertThat(jdbc.sql("SELECT count(*) FROM project_members WHERE project_id=:p AND user_id=:u")
                .param("p",groupId(group)).param("u",recipient.id()).query(Integer.class).single()).isOne();
    }

    @Test
    void mailFailureLeavesAddressAvailableForRetry() throws Exception {
        UserRef lead=fx.user("TL"), recipient=fx.user("Recipient");
        JsonNode group=create(lead,"Gửi lại email");
        org.mockito.Mockito.doThrow(new org.springframework.mail.MailSendException("SMTP unavailable")).doNothing()
                .when(sender).send(org.mockito.ArgumentMatchers.any(org.springframework.mail.SimpleMailMessage.class));
        mvc.perform(post("/api/v1/groups/"+groupId(group)+"/invitations").header("Authorization",auth.bearer(lead))
                .contentType(MediaType.APPLICATION_JSON).content(ApiHelper.JSON.writeValueAsString(java.util.Map.of("email",recipient.email()))))
                .andExpect(status().isServiceUnavailable());
        invite(group,lead,recipient);
    }

    @Test
    void emailDeliveredOverSmtpContainsTheWorkingRecipientLink() throws Exception {
        UserRef lead=fx.user("TL"), recipient=fx.user("Recipient");
        JsonNode group=create(lead,"Nhóm SMTP");
        try (var server=new java.net.ServerSocket(0,1,java.net.InetAddress.getByName("127.0.0.1"));
                var worker=java.util.concurrent.Executors.newSingleThreadExecutor()) {
            server.setSoTimeout(5000);
            var delivered=worker.submit(()->{
                try (var socket=server.accept()) {
                    socket.setSoTimeout(5000);
                    var input=socket.getInputStream();
                    var output=socket.getOutputStream();
                    var reader=new java.io.BufferedReader(new java.io.InputStreamReader(input,java.nio.charset.StandardCharsets.US_ASCII));
                    var writer=new java.io.PrintWriter(output,true,java.nio.charset.StandardCharsets.US_ASCII);
                    writer.println("220 localhost SMTP");
                    StringBuilder message=new StringBuilder();
                    String line;
                    while ((line=reader.readLine())!=null) {
                        if (line.equals("QUIT")) { writer.println("221 closing"); break; }
                        if (line.equals("DATA")) {
                            writer.println("354 end with dot");
                            while ((line=reader.readLine())!=null && !line.equals(".")) message.append(line).append("\r\n");
                        }
                        writer.println("250 OK");
                    }
                    return message.toString();
                }
            });
            var smtp=new org.springframework.mail.javamail.JavaMailSenderImpl();
            smtp.setHost("127.0.0.1");
            smtp.setPort(server.getLocalPort());
            org.mockito.Mockito.doAnswer(call->{
                smtp.send((org.springframework.mail.SimpleMailMessage)call.getArgument(0));
                return null;
            }).when(sender).send(org.mockito.ArgumentMatchers.any(org.springframework.mail.SimpleMailMessage.class));
            String code=invite(group,lead,recipient);
            var mime=new jakarta.mail.internet.MimeMessage(jakarta.mail.Session.getInstance(new java.util.Properties()),
                    new java.io.ByteArrayInputStream(delivered.get().getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
            assertThat(mime.getAllRecipients()[0].toString()).isEqualTo(recipient.email());
            assertThat(mime.getContent().toString()).contains("/join/"+code);
            mvc.perform(post("/api/v1/invites/"+code+"/accept").header("Authorization",auth.bearer(recipient)))
                    .andExpect(status().isOk());
        }
    }
}
