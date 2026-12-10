package com.coupletstudio.model;

import com.coupletstudio.web.ApiException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.junit.jupiter.api.Assertions.*;

class DeepSeekCredentialTest {
    @Test
    void loadsMigratesRotatesAndClears(@TempDir Path directory) throws Exception {
        var db = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:file:" + directory.resolve("db")));
        db.execute("CREATE TABLE deepseek_credential(id INT PRIMARY KEY, ciphertext VARBINARY(1100))");
        db.update("INSERT INTO deepseek_credential VALUES(1,NULL)");
        Path file = directory.resolve("legacy");
        var credential = new DeepSeekCredential(db, file.toString());
        credential.initialize();
        assertEquals("NONE", credential.source());
        Files.writeString(file, "legacy-test");
        credential.initialize();
        assertFalse(Files.exists(file));
        assertEquals("legacy-test", credential.resolve());
        credential.save("replacement-test-value");
        assertThrows(ApiException.class, () -> credential.save("bad\nvalue"));
        byte[] stored = db.queryForObject("SELECT ciphertext FROM deepseek_credential", byte[].class);
        assertNotNull(stored);
        assertFalse(new String(stored, StandardCharsets.ISO_8859_1).contains("replacement-test-value"));
        var reopened = new DeepSeekCredential(db, file.toString());
        reopened.initialize();
        assertEquals("replacement-test-value", reopened.resolve());
        db.update("UPDATE deepseek_credential SET ciphertext=?", new byte[35]);
        assertEquals("replacement-test-value", reopened.resolve());
        reopened.initialize();
        assertEquals("ERROR", reopened.source());
        assertEquals("", reopened.resolve());
        reopened.save("restored-test-value");
        db.execute("DROP TABLE deepseek_credential");
        assertThrows(org.springframework.dao.DataAccessException.class, reopened::clear);
        assertEquals("restored-test-value", reopened.resolve());
        db.execute("CREATE TABLE deepseek_credential(id INT PRIMARY KEY, ciphertext VARBINARY(1100))");
        db.update("INSERT INTO deepseek_credential VALUES(1,NULL)");
        reopened.clear();
        reopened.initialize();
        assertEquals("NONE", reopened.source());
        assertEquals("", reopened.resolve());
    }
}
