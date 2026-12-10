package com.coupletstudio.report;

import com.coupletstudio.review.TextReview;
import com.coupletstudio.review.TextReviewMapper;
import com.coupletstudio.model.DeepSeekClient;
import com.coupletstudio.web.ApiException;
import com.coupletstudio.work.PublicationMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.apache.ibatis.session.Configuration;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;

class ReportFlowTest {
    static boolean h2Present() {
        return org.springframework.util.ClassUtils.isPresent("org.h2.Driver",ReportFlowTest.class.getClassLoader());
    }

    @Test
    void decisionRoutesKeepUncertainAndConfirmedRiskForAnAdministrator() {
        assertEquals("PENDING_MANUAL",ReportReviewWorker.route("ERROR").status());
        assertEquals("PENDING_MANUAL",ReportReviewWorker.route("REVIEW").status());
        assertEquals("PENDING_ACTION",ReportReviewWorker.route("BLOCK").status());
        assertEquals("NO_VIOLATION",ReportReviewWorker.route("ALLOW").resolution());
    }

    @Test
    @EnabledIf("h2Present")
    void reviewUsesReportedVersionAndOnlyClosesTheReport() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:report_flow;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;TIME ZONE=UTC","sa","");
        Flyway.configure().dataSource(source).locations("classpath:db/migration/common","classpath:db/migration/h2").load().migrate();
        var config = new Configuration();
        config.setMapUnderscoreToCamelCase(true);
        config.setArgNameBasedConstructorAutoMapping(true);
        config.addMapper(ReportQueries.class);
        config.addMapper(ReportReviewQueries.class);
        config.addMapper(PublicationMapper.class);
        config.addMapper(TextReviewMapper.class);
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setConfiguration(config);
        var session = new SqlSessionTemplate(factory.getObject());
        var queries = session.getMapper(ReportQueries.class);
        var json = new ObjectMapper();
        var reports = new Reports(queries,session.getMapper(PublicationMapper.class),json);
        var tx = new TransactionTemplate(new DataSourceTransactionManager(source));
        var db = new JdbcTemplate(source);
        db.update("INSERT INTO account(id,login_name,password_hash,role,status) VALUES (1,'reader','x','USER','ACTIVE'),(2,'manager','x','ADMIN','ACTIVE')");
        db.update("INSERT INTO work(id,author_id) VALUES (1,1)");
        db.update("""
                INSERT INTO work_revision(id,work_id,revision_no,upper_line,lower_line,rhyme_standard)
                VALUES (1,1,1,'old upper','lower','NEW'),(2,1,2,'new upper','lower','NEW')
                """);
        db.update("""
                INSERT INTO work_submission(id,work_id,revision_id,submission_no,publication_generation,submission_type,status)
                VALUES(1,1,1,1,0,'INITIAL','APPROVED'),(2,1,2,2,0,'EDIT','APPROVED')
                """);
        db.update("UPDATE work SET public_submission_id=1 WHERE id=1");
        var input = new Reports.Input(Reports.Type.WORK,1L,1L,null,Reports.Reason.OTHER);
        var result = tx.execute(ignored -> reports.create(1,input));
        assertTrue(result.created());
        assertFalse(tx.execute(ignored -> reports.create(1,input)).created());
        var id = Long.parseLong(result.receipt().reportId());
        var page = reports.list(Reports.Status.PENDING_REVIEW,Reports.Type.WORK,null,1);
        assertEquals(1,page.items().size());
        assertFalse(page.items().getFirst().targetSnapshot().toString().contains("upper"));
        db.update("UPDATE work SET public_submission_id=2 WHERE id=1");
        var stale = assertThrows(ApiException.class,() -> tx.execute(ignored -> reports.create(1,input)));
        assertEquals("PUBLIC_VERSION_CHANGED",stale.code());
        var review = new TextReview(null,null,json) {
            @Override public Verdict inspect(Scope scope, Map<String,String> fields) {
                assertEquals("old upper",fields.get("upperLine"));
                return new Verdict("BLOCK","KEYWORD",7L,"old");
            }
        };
        var worker = new ReportReviewWorker(session.getMapper(ReportReviewQueries.class),queries,review,tx,json);
        worker.runOne();
        var reviewed = reports.detail(id);
        assertEquals("PENDING_ACTION",reviewed.status());
        assertEquals("REJECTED",reviewed.reviewSummary().verdict());
        assertEquals("TARGET_UNAVAILABLE",tx.execute(ignored -> reports.close(2,id,
                new Reports.Close(Reports.Resolution.TARGET_UNAVAILABLE,"原公开版本已更新"))).resolution());
        assertEquals(2L,db.queryForObject("SELECT public_submission_id FROM work WHERE id=1",Long.class));
        assertEquals(1L,db.queryForObject("SELECT COUNT(*) FROM admin_action_log",Long.class));

        db.update("INSERT INTO comment(id,work_id,author_id,publication_generation,body,status) VALUES(1,1,1,0,'reader text','APPROVED')");
        var comment = new Reports.Input(Reports.Type.COMMENT,null,null,1L,Reports.Reason.SPAM);
        var commentReport = tx.execute(ignored -> reports.create(1,comment));
        var offline = new TextReview(session.getMapper(TextReviewMapper.class),new DeepSeekClient("",json) {
            @Override public com.fasterxml.jackson.databind.JsonNode complete(String instructions, String input, int maxTokens) {
                assertTrue(input.contains("reader text"));
                throw new ModelFailure(true,"test unavailable");
            }
        },json);
        new ReportReviewWorker(session.getMapper(ReportReviewQueries.class),queries,offline,tx,json).runOne();
        var failed = reports.detail(Long.parseLong(commentReport.receipt().reportId()));
        assertEquals("PENDING_MANUAL",failed.status());
        assertEquals("FAILED",failed.reviewSummary().status());
        assertEquals("ERROR",failed.reviewSummary().verdict());
        assertEquals("REPORT_TARGET_VISIBLE",assertThrows(ApiException.class,() -> tx.execute(ignored ->
                reports.close(2,Long.parseLong(failed.id()),new Reports.Close(Reports.Resolution.ACTION_TAKEN,"已核查")))).code());
    }
}
