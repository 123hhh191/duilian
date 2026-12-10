package com.coupletstudio.review;

import com.coupletstudio.persistence.mapper.BannedWordMapper;
import com.coupletstudio.web.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class BannedWordsTest {
    @Test
    void rulesCanBeFilteredPatchedAndDeletedWithoutLosingTheMatchedRule() throws Exception {
        assumeTrue(org.springframework.util.ClassUtils.isPresent("org.h2.Driver", getClass().getClassLoader()),
                "使用 local-db profile 验证实际 SQL");
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID()
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure().dataSource(source).locations("classpath:db/migration/common","classpath:db/migration/h2")
                .load().migrate();
        var config = new Configuration(new Environment("test", new SpringManagedTransactionFactory(), source));
        config.setMapUnderscoreToCamelCase(true);
        config.setArgNameBasedConstructorAutoMapping(true);
        config.addMapper(BannedWordMapper.class);
        config.addMapper(TextReviewMapper.class);
        var session = new SqlSessionTemplate(new SqlSessionFactoryBuilder().build(config));
        var management = new BannedWords(session.getMapper(BannedWordMapper.class));
        var reviews = session.getMapper(TextReviewMapper.class);
        var json = new ObjectMapper();
        var first = management.create(json.createObjectNode().put("word", " Ｔｅｓｔ＿词 "));
        long id = Long.parseLong(first.id());
        assertTrue(first.enabled());
        assertEquals("BANNED_WORD_EXISTS", assertThrows(ApiException.class,
                () -> management.create(json.createObjectNode().put("word", "test_\u200b词"))).code());
        var second = management.create(json.createObjectNode().put("word", "Test_词2").put("enabled", false));
        var page = management.list("＿词", null, null, 1);
        assertEquals(second.id(), page.items().getFirst().id());
        assertEquals(first.id(), management.list("＿词", null, page.nextCursor(), 1).items().getFirst().id());
        assertThrows(ApiException.class, () -> management.list("其他", null, page.nextCursor(), 1));
        assertEquals(1, management.list("＿词", true, null, 10).items().size());

        var match = reviews.enabledKeywords().getFirst();
        reviews.auditKeyword(1L, null, "DRAFT", match.id(), match.normalizedWord());
        assertFalse(management.patch(id, json.createObjectNode().put("enabled", false)).enabled());
        assertTrue(reviews.enabledKeywords().isEmpty());
        management.patch(id, json.createObjectNode().put("word", "新词").put("enabled", true));
        assertEquals("新词", reviews.enabledKeywords().getFirst().normalizedWord());
        management.delete(id);
        assertTrue(reviews.enabledKeywords().isEmpty());
        try (var connection = source.getConnection(); var query = connection.prepareStatement(
                "SELECT rule_id, matched_normalized_word FROM text_review_audit"); var rows = query.executeQuery()) {
            assertTrue(rows.next());
            assertEquals(id, rows.getLong(1));
            assertEquals("test_词", rows.getString(2));
        }
    }
}
