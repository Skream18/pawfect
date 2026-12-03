package hk.pawfect.account;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.DatabaseMetaData;
import java.util.List;

/**
 * Removes a person from everywhere: their login, profile, verification files, calendar, bookings and payments,
 * chat, reviews, reports and notices, and any report or review that mentions them. Afterwards the id is kept
 * as a suspended account, so nobody can sign back in or be recreated under it.
 */
@Service
public class AccountDeletion {

    private static final String BOOKINGS = "(select id from bookings where owner_id = :id or sitter_id = :id)";
    private static final String REVIEWS = "(select id from pf_reviews where owner_id = :id or sitter_id = :id"
            + " or booking_id in " + BOOKINGS + ")";
    private static final String REPORTS = "(select id from pf_reports where reporter_id = :id or reported_user_id = :id"
            + " or review_id in " + REVIEWS + ")";
    private static final String MESSAGES = "(select id from pf_messages where user_id = :id or sender_user_id = :id"
            + " or report_id in " + REPORTS + " or review_id in " + REVIEWS + ")";
    private static final String CHAT = "(select id from chat_messages where booking_id in " + BOOKINGS
            + " or from_user_id = :id or receiver_id = :id)";
    private static final String APPLICATIONS = "(select id from verification_applications where sitter_id = :id)";

    private final NamedParameterJdbcTemplate jdbc;

    public AccountDeletion(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public int delete(String id) {
        var p = new MapSqlParameterSource("id", id);
        int removed = 0;
        removed += run("delete from pf_evidence where report_id in " + REPORTS, p);
        removed += run("delete from pf_report_followups where report_id in " + REPORTS, p);
        removed += run("delete from pf_email_jobs where user_id = :id or message_id in " + MESSAGES, p);
        removed += run("delete from pf_message_reads where user_id = :id or message_id in " + MESSAGES, p);
        removed += run("delete from pf_messages where id in " + MESSAGES, p);
        removed += run("delete from pf_reports where id in " + REPORTS, p);
        removed += run("delete from pf_reviews where id in " + REVIEWS, p);
        removed += run("delete from notifications where recipient_id = :id or message_id in " + CHAT, p);
        removed += run("delete from media_attachments where uploaded_by = :id or message_id in " + CHAT, p);
        removed += run("delete from chat_messages where id in " + CHAT, p);
        removed += run("delete from conversations where owner_id = :id or sitter_id = :id or booking_id in " + BOOKINGS, p);
        removed += run("delete from booking_transactions where booking_id in " + BOOKINGS, p);
        removed += run("delete from bookings where owner_id = :id or sitter_id = :id", p);
        removed += run("delete from sitter_unavailable_dates where sitter_id = :id", p);
        removed += run("delete from sitter_profile_pet_types where sitter_id = :id", p);
        removed += run("delete from sitter_profile_skills where sitter_id = :id", p);
        removed += run("delete from sitter_profiles where sitter_id = :id", p);
        removed += run("delete from verification_documents where application_id in " + APPLICATIONS, p);
        removed += run("delete from verification_background_checks where application_id in " + APPLICATIONS, p);
        removed += run("delete from verification_applications where sitter_id = :id", p);
        removed += run("delete from auth_otp_challenges where email in "
                + "(select email from auth_user_accounts where id = :id union select email from accounts where id = :id)", p);
        removed += run("delete from auth_user_accounts where id = :id", p);
        removed += run("delete from accounts where id = :id", p);
        if (tableExists("pf_account_directory")) removed += run("delete from pf_account_directory where id = :id", p);
        // Keep the id blocked: any later request under it is refused as suspended.
        if (jdbc.update("update pf_account_status set suspended = true where id = :id", p) == 0) {
            jdbc.update("insert into pf_account_status (id, suspended) values (:id, true)", p);
        }
        return removed;
    }

    private int run(String sql, MapSqlParameterSource p) {
        return jdbc.update(sql, p);
    }

    private boolean tableExists(String name) {
        return Boolean.TRUE.equals(jdbc.getJdbcTemplate().execute((java.sql.Connection c) -> {
            DatabaseMetaData meta = c.getMetaData();
            for (String candidate : List.of(name, name.toUpperCase())) {
                try (var rs = meta.getTables(null, null, candidate, new String[] {"TABLE"})) {
                    if (rs.next()) return true;
                }
            }
            return false;
        }));
    }
}
