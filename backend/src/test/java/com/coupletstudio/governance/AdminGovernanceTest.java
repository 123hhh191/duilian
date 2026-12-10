package com.coupletstudio.governance;

import com.coupletstudio.web.ApiException;
import com.coupletstudio.review.AcceptedReviews;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

class AdminGovernanceTest {
    private static JdbcClient db;
    private static AdminGovernance admin;
    private static AdminReviews reviews;
    private static TransactionTemplate tx;
    private static org.apache.ibatis.session.SqlSessionFactory sessions;

    @BeforeAll
    static void setup() {
        org.junit.jupiter.api.Assumptions.assumeTrue(org.springframework.util.ClassUtils.isPresent(
                "org.h2.Driver",AdminGovernanceTest.class.getClassLoader()), "Requires the local-db profile");
        var source = new DriverManagerDataSource("jdbc:h2:mem:governance_"+UUID.randomUUID()
                +";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","sa","");
        Flyway.configure().dataSource(source).locations("classpath:db/migration/common","classpath:db/migration/h2")
                .load().migrate();
        db = JdbcClient.create(source);
        tx = new TransactionTemplate(new DataSourceTransactionManager(source));
        var config = new org.apache.ibatis.session.Configuration(new org.apache.ibatis.mapping.Environment("test",
                new org.mybatis.spring.transaction.SpringManagedTransactionFactory(),source));
        config.addMapper(AcceptedReviews.class);
        sessions = new org.apache.ibatis.session.SqlSessionFactoryBuilder().build(config);
        admin = new AdminGovernance(db);
        reviews = new AdminReviews(db);
        db.sql("INSERT INTO account(id,login_name,password_hash,role,status) VALUES(1,'admin','x','ADMIN','ACTIVE'),(2,'person','x','USER','ACTIVE')").update();
        db.sql("INSERT INTO work(id,author_id) VALUES(3,2)").update();
        db.sql("INSERT INTO work_revision(id,work_id,revision_no,upper_line,lower_line,rhyme_standard,text_checked_at) VALUES(4,3,1,'春','福','PINGSHUI',CURRENT_TIMESTAMP)").update();
        db.sql("INSERT INTO work_submission(id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES(5,3,4,1,0,'INITIAL','APPROVED')").update();
        db.sql("UPDATE work SET draft_revision_id=4,public_submission_id=5,latest_submission_id=5,publish_requested=TRUE WHERE id=3").update();
        db.sql("INSERT INTO comment(id,author_id,work_id,publication_generation,body,status) VALUES(6,2,3,0,'喜','APPROVED')").update();
    }

    @Test
    void accountBanDeletesSessionsAndCannotTargetAdministrator() {
        tx.executeWithoutResult(s -> {
            db.sql("INSERT INTO SPRING_SESSION VALUES('aa','bb',0,0,1,1,'person')").update();
            assertEquals("BANNED",admin.accountStatus(1,2,true,"检查").status());
            admin.accountStatus(1,2,true,"重试");
            assertEquals(0,db.sql("SELECT COUNT(*) FROM SPRING_SESSION").query(Integer.class).single());
            assertEquals(1,db.sql("SELECT COUNT(*) FROM admin_action_log WHERE action_code='BAN_ACCOUNT'").query(Integer.class).single());
            assertEquals("ACTIVE",admin.accountStatus(1,2,false,"复核").status());
            assertThrows(ApiException.class,() -> admin.accountStatus(1,1,true,"保护"));
            assertEquals(1,admin.accounts("pers","ACTIVE",null,2).items().size());
            var page = admin.accounts(null,null,null,1);
            assertEquals(1,admin.accounts(null,null,page.nextCursor(),1).items().size());
            assertThrows(ApiException.class,() -> admin.accounts("changed",null,page.nextCursor(),1));
            s.setRollbackOnly();
        });
    }

    @Test
    void restoringPublicationEligibilityRequiresReviewAndKeepsContentHidden() {
        tx.executeWithoutResult(s -> {
            assertTrue(admin.work(3).publication().visible());
            assertFalse(admin.restrict(1,3,true,"检查").publication().visible());
            admin.restrict(1,3,true,"重试");
            assertEquals(1,db.sql("SELECT publication_generation FROM work WHERE id=3").query(Integer.class).single());
            assertEquals(1,admin.works(2L,false,true,null,10).items().size());
            var restored = admin.restrict(1,3,false,"通过").publication();
            assertFalse(restored.visible());
            assertFalse(restored.publishRequested());
            assertFalse(restored.publicationRestricted());
            assertTrue(db.sql("SELECT text_checked_at IS NULL FROM work_revision WHERE id=4").query(Boolean.class).single());
            admin.removeComment(1,6,"检查");
            admin.removeComment(1,6,"重试");
            assertEquals(1,admin.comments(3L,2L,"APPROVED",true,null,10).items().size());
            assertEquals(3,db.sql("SELECT COUNT(*) FROM admin_action_log").query(Integer.class).single());
            s.setRollbackOnly();
        });
    }

    @Test
    void reviewsIncludePrewriteAndPersistedSnapshotAttempts() {
        tx.executeWithoutResult(s -> {
            try (var session = sessions.openSession()) {
                var accepted = session.getMapper(AcceptedReviews.class);
                accepted.comment(6);
                accepted.submission(5);
            }
            db.sql("INSERT INTO text_review_audit(id,actor_id,scope,decision,category) VALUES(1,2,'DRAFT','REVIEW','OTHER')").update();
            var page = reviews.list(null,null,null,null,1);
            assertNotNull(page.nextCursor());
            var second = reviews.list(null,null,null,page.nextCursor(),1);
            assertNotEquals(page.items().getFirst().id(),second.items().getFirst().id());
            assertNotNull(second.nextCursor());
            var third = reviews.list(null,null,null,second.nextCursor(),1);
            assertNull(third.nextCursor());
            String commentReview = admin.comments(null,null,null,null,null,10).items().getFirst().reviewSummary().reviewId();
            assertEquals("PREWRITE_DECISION",reviews.detail(commentReview).attempts().getFirst().serviceVersion());
            var published = reviews.list("INITIAL","SUCCEEDED",5L,null,10).items().getFirst();
            assertEquals("REUSED_PREWRITE",reviews.detail(published.id()).attempts().getFirst().serviceVersion());
            assertEquals("INCONCLUSIVE",reviews.detail("audit-1").review().verdict());
            assertEquals(1,reviews.list("COMMENT","SUCCEEDED",6L,null,10).items().size());
            assertEquals(published.id(),admin.work(3).reviewSummary().reviewId());
            s.setRollbackOnly();
        });
    }
}
