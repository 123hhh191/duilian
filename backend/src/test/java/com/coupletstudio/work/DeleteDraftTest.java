package com.coupletstudio.work;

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

class DeleteDraftTest {
    static boolean h2Present() {
        return org.springframework.util.ClassUtils.isPresent("org.h2.Driver",DeleteDraftTest.class.getClassLoader());
    }

    @Test
    @EnabledIf("h2Present")
    void onlyOwnerCanDiscardCurrentDraftAndPublicVersionSurvives() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:delete_draft;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;TIME ZONE=UTC","sa","");
        Flyway.configure().dataSource(source).locations("classpath:db/migration/common","classpath:db/migration/h2").load().migrate();
        var config = new Configuration();
        config.setMapUnderscoreToCamelCase(true);
        config.setArgNameBasedConstructorAutoMapping(true);
        config.addMapper(DraftMapper.class);
        config.addMapper(PublicationMapper.class);
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setConfiguration(config);
        var session = new SqlSessionTemplate(factory.getObject());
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
        db.update("UPDATE work SET draft_revision_id=2, public_submission_id=1 WHERE id=1");
        var drafts = session.getMapper(DraftMapper.class);
        var publications = new Publications(session.getMapper(PublicationMapper.class), drafts, null, null, tx);
        var works = new PersonalWorks(drafts, null, null, publications, tx);
        assertThrows(com.coupletstudio.web.ApiException.class, () -> works.deleteDraft(2, 1, "2"));
        assertThrows(com.coupletstudio.web.ApiException.class, () -> works.deleteDraft(1, 1, "1"));
        works.deleteDraft(1, 1, "2");
        assertEquals("1", works.get(1, 1).draftVersion());
        assertTrue(works.get(1, 1).publication().visible());
        assertTrue(works.list(1, null, 20, true).items().isEmpty());
        assertThrows(com.coupletstudio.web.ApiException.class, () -> works.deleteDraft(1, 1, "1"));
        db.update("UPDATE work SET public_submission_id=NULL, draft_revision_id=2 WHERE id=1");
        works.deleteDraft(1, 1, "2");
        works.deleteDraft(1, 1, "2");
        assertThrows(com.coupletstudio.web.ApiException.class, () -> works.get(1, 1));
        assertTrue(works.list(1, null, 20, false).items().isEmpty());
    }
}
