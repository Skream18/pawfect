package hk.pawfect.review.persistence;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import java.sql.*;
import java.nio.file.*;
import static org.assertj.core.api.Assertions.*;
class MigrationTest {
    @org.junit.jupiter.api.io.TempDir Path temporaryDirectory;
    @Test void additiveMigrationPreservesExistingRowsAndEnforcesConstraints() throws Exception {
        try(var c=DriverManager.getConnection("jdbc:h2:mem:migration;MODE=PostgreSQL;DB_CLOSE_DELAY=-1","sa","")) {
            c.createStatement().execute("create table bookings(id varchar(255) primary key)");
            c.createStatement().execute("insert into bookings values('legacy')");
            ScriptUtils.executeSqlScript(c,new ClassPathResource("db/manual/001_review_reporting.sql"));
            ScriptUtils.executeSqlScript(c,new ClassPathResource("db/manual/001_review_reporting.sql"));
            try(var result=c.createStatement().executeQuery("select count(*) from bookings")) {result.next();assertThat(result.getInt(1)).isEqualTo(1);}
            String insert="insert into pf_reviews(id,booking_id,owner_id,sitter_id,rating,created_at) values('r','legacy','mei','wing',5,current_timestamp)";
            c.createStatement().execute(insert);
            assertThatThrownBy(() -> c.createStatement().execute("insert into pf_reviews(id,booking_id,owner_id,sitter_id,rating,created_at) values('r2','legacy','mei','wing',5,current_timestamp)")).isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> c.createStatement().execute("update pf_reviews set rating=6")).isInstanceOf(SQLException.class);
        }
    }
    @Test void reviewNoticeMigrationPreservesReportNoticesAndRejectsInvalidReferences() throws Exception {
        try(var c=DriverManager.getConnection("jdbc:h2:mem:review-notice-migration;MODE=PostgreSQL;DB_CLOSE_DELAY=-1","sa","")) {
            c.createStatement().execute("create table bookings(id varchar(255) primary key)");
            ScriptUtils.executeSqlScript(c,new ClassPathResource("db/manual/001_review_reporting.sql"));
            c.createStatement().execute("insert into bookings values('b')");
            c.createStatement().execute("insert into pf_reviews(id,booking_id,owner_id,sitter_id,rating,created_at) values('review','b','mei','wing',5,current_timestamp)");
            c.createStatement().execute("insert into pf_reports(id,reporter_id,reported_user_id,reason,details,status,review_removed,created_at) values('report','mei','wing','CONTENT_VIOLATION','Details','PENDING',false,current_timestamp)");
            c.createStatement().execute("insert into pf_notices(id,user_id,report_id,text,created_at,email_status,attempts) values('old','mei','report','Original',current_timestamp,'PENDING',0)");
            ScriptUtils.executeSqlScript(c,new ClassPathResource("db/manual/003_review_notifications.sql"));
            try(var r=c.createStatement().executeQuery("select text from pf_notices where id='old'")) {assertThat(r.next()).isTrue();assertThat(r.getString(1)).isEqualTo("Original");}
            c.createStatement().execute("insert into pf_notices(id,user_id,review_id,text,created_at,email_status,attempts) values('new','wing','review','Review update',current_timestamp,'PENDING',0)");
            assertThatThrownBy(() -> c.createStatement().execute("insert into pf_notices(id,user_id,review_id,text,created_at,email_status,attempts) values('duplicate','wing','review','Test',current_timestamp,'PENDING',0)")).isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> c.createStatement().execute("update pf_notices set report_id='report' where id='new'")).isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> c.createStatement().execute("update pf_notices set review_id=null where id='new'")).isInstanceOf(SQLException.class);
        }
    }
    @Test void committedRowsSurviveAFileDatabaseRestart() throws Exception {
        Path parent=temporaryDirectory;
        String url="jdbc:h2:file:"+parent.toAbsolutePath().resolve("db-"+java.util.UUID.randomUUID()).toString().replace('\\','/')+";MODE=PostgreSQL";
        try(var c=DriverManager.getConnection(url,"sa","")) {
            c.createStatement().execute("create table bookings(id varchar(255) primary key)");
            ScriptUtils.executeSqlScript(c,new ClassPathResource("db/manual/001_review_reporting.sql"));
            c.createStatement().execute("insert into pf_reports(id,reporter_id,reported_user_id,reason,details,status,review_removed,created_at) values('r','mei','wing','SAFETY_VIOLATION','Details','PENDING',false,current_timestamp)");
            c.createStatement().execute("insert into pf_evidence(id,report_id,name,type,size,content) values('e','r','p.pdf','application/pdf',5,X'255044462D')");
        }
        try(var c=DriverManager.getConnection(url,"sa", "");var result=c.createStatement().executeQuery("select content from pf_evidence where id='e'")) {assertThat(result.next()).isTrue();assertThat(result.getBytes(1)).containsExactly((byte)37,(byte)80,(byte)68,(byte)70,(byte)45);}
    }
}
