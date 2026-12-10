package com.coupletstudio.analytics;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.util.ClassUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class AnalyticsMapperTest {
    @Test
    void retriesKeepTheOriginalEventAndBannedUsersRemainInRegistrationTotals() {
        assumeTrue(ClassUtils.isPresent("org.h2.Driver", getClass().getClassLoader()));
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID()
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure().dataSource(source).locations("classpath:db/migration/common", "classpath:db/migration/h2")
                .load().migrate();
        var config = new Configuration(new Environment("test", new SpringManagedTransactionFactory(), source));
        config.setMapUnderscoreToCamelCase(true);
        config.setArgNameBasedConstructorAutoMapping(true);
        config.addMapper(AnalyticsMapper.class);
        var analytics = new SqlSessionTemplate(new SqlSessionFactoryBuilder().build(config)).getMapper(AnalyticsMapper.class);
        var db = new JdbcTemplate(source);
        db.update("INSERT INTO account(login_name,password_hash,role,status) VALUES('reader','x','USER','BANNED'),('admin','x','ADMIN','ACTIVE')");
        byte[] event = new byte[16];
        analytics.record(event, "LOGIN", null);
        analytics.record(event, "PROFILE", 1L);
        assertEquals(new AnalyticsMapper.Stats(1, 0, 1, 0), analytics.stats());
        assertEquals("LOGIN", db.queryForObject("SELECT page_key FROM page_view_event", String.class));
        assertNull(db.queryForObject("SELECT account_id FROM page_view_event", Long.class));
        assertEquals(1, analytics.daily(LocalDate.now(ZoneOffset.UTC).minusDays(1)).getFirst().visits());
    }
}
