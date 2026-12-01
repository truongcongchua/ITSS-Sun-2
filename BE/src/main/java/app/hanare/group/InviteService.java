package app.hanare.group;

import app.hanare.common.ApiException;
import app.hanare.common.DbTime;
import app.hanare.group.GroupDtos.*;
import app.hanare.security.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class InviteService {
    private final JdbcClient jdbc;
    private final GroupAccess access;
    private final GroupReader groups;
    private final Clock clock;
    private final MailSender mail;
    private final String origin;
    private final String sender;
    private final boolean mailConfigured;

    InviteService(JdbcClient jdbc, GroupAccess access, GroupReader groups, Clock clock, MailSender mail,
            @Value("${hanare.web-origin}") String origin,
            @Value("${hanare.mail-from}") String sender,
            @Value("${hanare.mail-simulation:false}") boolean simulateMail,
            @Value("${spring.mail.host}") String smtpHost,
            @Value("${spring.mail.username}") String smtpUser,
            @Value("${spring.mail.password}") String smtpPassword,
            @Value("${HANARE_SMTP_AUTH:false}") boolean smtpAuth,
            @Value("${HANARE_SMTP_TLS:false}") boolean smtpTls) {
        this.jdbc = jdbc;
        this.access = access;
        this.groups = groups;
        this.clock = clock;
        this.mail = mail;
        this.origin = origin;
        this.sender = sender;
        boolean loopback = Set.of("localhost", "127.0.0.1", "::1", "[::1]").contains(smtpHost.toLowerCase(Locale.ROOT));
        this.mailConfigured = loopback
                ? simulateMail
                : !smtpHost.isBlank() && smtpAuth && smtpTls && !smtpUser.isBlank() && !smtpPassword.isBlank()
                    && !sender.isBlank() && !sender.endsWith(".test");
    }

    record Entry(UUID id, String email, String status) {}
    List<Entry> list(UUID project, CurrentUser user) {
        access.requireLeader(project, user);
        return jdbc.sql("""
                SELECT id,email,coalesce(decision, CASE WHEN revoked_at IS NOT NULL THEN 'REVOKED'
                WHEN expires_at <= :now THEN 'EXPIRED' ELSE 'PENDING' END) AS status
                FROM project_invitations WHERE project_id=:p AND email IS NOT NULL ORDER BY created_at DESC
                """).param("p", project).param("now", DbTime.toDb(clock.instant())).query(Entry.class).list();
    }

    @Transactional
    void create(UUID project, CurrentUser user, String address) {
        access.requireLeader(project,user);
        if (!mailConfigured) {
            throw ApiException.of(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_NOT_CONFIGURED",
                    "HANARE chưa có địa chỉ gửi thư chung. Quản trị viên cần cấu hình SMTP.");
        }
        String email = address.strip().toLowerCase(Locale.ROOT);
        String name = jdbc.sql("SELECT name FROM projects WHERE id=:p FOR UPDATE").param("p",project).query(String.class).single();
        if (jdbc.sql("""
                SELECT EXISTS(SELECT 1 FROM project_members m JOIN users u ON u.id=m.user_id
                WHERE project_id=:p AND u.email=:email AND left_at IS NULL)
                """).param("p",project).param("email",email).query(Boolean.class).single())
            throw ApiException.of(HttpStatus.CONFLICT,"ALREADY_MEMBER","Người này đã là thành viên.");
        Instant now = clock.instant();
        jdbc.sql("""
                UPDATE project_invitations SET revoked_at=:now WHERE project_id=:p AND email=:email
                AND expires_at<=:now AND decision IS NULL AND revoked_at IS NULL
                """).param("p",project).param("email",email).param("now",DbTime.toDb(now)).update();
        String code = UUID.randomUUID().toString().replace("-","").toUpperCase(Locale.ROOT);
        int added = jdbc.sql("""
                INSERT INTO project_invitations(project_id,email,code,created_by,created_at,expires_at)
                VALUES (:p,:email,:code,:u,:now,:exp) ON CONFLICT DO NOTHING
                """).param("p",project).param("email",email).param("code",code).param("u",user.id())
                .param("now",DbTime.toDb(now)).param("exp",DbTime.toDb(now.plus(Duration.ofDays(14)))).update();
        if (added == 0) throw ApiException.of(HttpStatus.CONFLICT,"INVITE_PENDING","Đã có lời mời đang chờ.");
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(email);
        message.setSubject("Lời mời tham gia HANARE");
        message.setText("Bạn được mời tham gia " + name + ". Mở liên kết để xem và trả lời: " + origin + "/join/" + code);
        try { mail.send(message); }
        catch (MailAuthenticationException ex) {
            throw ApiException.of(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_AUTH_FAILED",
                    "Dịch vụ SMTP từ chối xác thực địa chỉ gửi thư chung của HANARE.");
        }
        catch (MailException ex) {
            throw ApiException.of(HttpStatus.SERVICE_UNAVAILABLE,"EMAIL_UNAVAILABLE","Chưa gửi được email. Vui lòng thử lại.");
        }
    }

    void revoke(UUID project, UUID id, CurrentUser user) {
        access.requireLeader(project,user);
        if (jdbc.sql("UPDATE project_invitations SET revoked_at=:now WHERE project_id=:p AND id=:id AND revoked_at IS NULL AND decision IS NULL")
                .param("now",DbTime.toDb(clock.instant())).param("p",project).param("id",id).update()==0)
            throw unavailable();
    }

    private ApiException unavailable() {
        return ApiException.of(HttpStatus.GONE,"INVITE_EXPIRED","Lời mời không còn hiệu lực.");
    }
    private record Details(UUID id, UUID project, String name, String course, UUID inviter, String inviterName, Instant expires, int members) {}
    private Details lookup(String code, CurrentUser user, boolean lock) {
        return jdbc.sql("""
                SELECT i.id,p.id,p.name,p.course_name,u.id,u.name,i.expires_at,
                  (SELECT count(*) FROM project_members m WHERE m.project_id=p.id AND m.left_at IS NULL)
                FROM project_invitations i JOIN projects p ON p.id=i.project_id JOIN users u ON u.id=i.created_by
                WHERE i.code=:code AND i.email=:email AND i.revoked_at IS NULL AND i.decision IS NULL AND i.expires_at>:now
                """ + (lock ? " FOR UPDATE OF i" : "")).param("code",code.toUpperCase(Locale.ROOT)).param("email",user.email())
                .param("now",DbTime.toDb(clock.instant())).query((rs,n)->new Details(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),
                rs.getString(3),rs.getString(4),rs.getObject(5,UUID.class),rs.getString(6),rs.getTimestamp(7).toInstant(),rs.getInt(8)))
                .optional().orElseThrow(this::unavailable);
    }
    InvitePreviewDto preview(String code, CurrentUser user) {
        Details d=lookup(code,user,false);
        return new InvitePreviewDto(code,"PENDING",d.name(),d.course(),new UserRef(d.inviter(),d.inviterName()),d.members(),d.expires(),false,null);
    }
    @Transactional
    AcceptInviteResponse accept(String code, CurrentUser user) {
        Details d=lookup(code,user,true);
        int count=jdbc.sql("""
                INSERT INTO project_members(project_id,user_id,role,joined_at) VALUES (:p,:u,'MEMBER',:now)
                ON CONFLICT(project_id,user_id) DO UPDATE SET left_at=NULL,joined_at=excluded.joined_at,role='MEMBER'
                WHERE project_members.left_at IS NOT NULL
                """).param("p",d.project()).param("u",user.id()).param("now",DbTime.toDb(clock.instant())).update();
        if(count==0) throw ApiException.of(HttpStatus.CONFLICT,"ALREADY_MEMBER","Bạn đã là thành viên.");
        decide(d.id(),"ACCEPTED");
        return new AcceptInviteResponse(groups.load(d.project(),user.id()));
    }
    @Transactional
    void decline(String code, CurrentUser user) { decide(lookup(code,user,true).id(),"DECLINED"); }
    private void decide(UUID id,String decision) {
        jdbc.sql("UPDATE project_invitations SET decision=:d WHERE id=:id").param("d",decision).param("id",id).update();
    }
}
