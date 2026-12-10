package com.coupletstudio.work;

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

class ProfileStatsTest {
    @Test
    void countsFollowDirectionsAndLikesOnVisibleWorks() {
        assumeTrue(ClassUtils.isPresent("org.h2.Driver", getClass().getClassLoader()));
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID()
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure().dataSource(source).locations("classpath:db/migration/common", "classpath:db/migration/h2")
                .load().migrate();
        var config = new Configuration(new Environment("test", new SpringManagedTransactionFactory(), source));
        config.setMapUnderscoreToCamelCase(true);
        config.setArgNameBasedConstructorAutoMapping(true);
        config.addMapper(SquareMapper.class);
        var square = new SqlSessionTemplate(new SqlSessionFactoryBuilder().build(config)).getMapper(SquareMapper.class);
        var db = new JdbcTemplate(source);
        db.update("INSERT INTO account(id,login_name,password_hash,role,status) VALUES (1,'author','x','USER','ACTIVE'),(2,'reader','x','USER','ACTIVE')");
        db.update("INSERT INTO work(id,author_id) VALUES (1,1)");
        db.update("INSERT INTO work_revision(id,work_id,revision_no,upper_line,lower_line,rhyme_standard) VALUES (1,1,1,'upper','lower','NEW')");
        db.update("INSERT INTO work_submission(id,work_id,revision_id,submission_no,publication_generation,submission_type,status) VALUES (1,1,1,1,0,'INITIAL','APPROVED')");
        db.update("UPDATE work SET public_submission_id=1 WHERE id=1");
        square.follow(2, 1);
        square.like(1, 2);
        assertEquals(new Square.ProfileStats(0, 1, 1), square.profileStats(1));
        assertEquals(new Square.ProfileStats(1, 0, 0), square.profileStats(2));
        db.update("UPDATE work SET public_submission_id=NULL WHERE id=1");
        square.unfollow(2, 1);
        assertEquals(new Square.ProfileStats(0, 0, 0), square.profileStats(1));
    }
}
