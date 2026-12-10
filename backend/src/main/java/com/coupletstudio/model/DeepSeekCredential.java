package com.coupletstudio.model;

import com.coupletstudio.web.ApiException;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.EnumSet;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 单实例后端共享此缓存。管理操作串行执行，数据库写入成功后才替换当前值。 */
@Component
@DependsOnDatabaseInitialization
public class DeepSeekCredential {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JdbcTemplate db;
    private final Path legacyFile;
    private final Path masterFile;
    private volatile String cached = "";
    private volatile boolean unreadable;

    public DeepSeekCredential(JdbcTemplate db,
            @Value("${couplet.deepseek.credential-file:${user.home}/.couplet-studio/deepseek.key}") String file) {
        this.db = db;
        legacyFile = Path.of(file).toAbsolutePath();
        masterFile = legacyFile.resolveSibling(legacyFile.getFileName() + ".master");
    }

    /** 启动时从数据库恢复凭据缓存；持久部署升级时，验证新密文能还原旧值后移除旧凭据文件。 */
    @PostConstruct
    public synchronized void initialize() throws IOException {
        byte[] stored = db.queryForObject("SELECT ciphertext FROM deepseek_credential WHERE id=1", byte[].class);
        if (stored != null) {
            try {
                cached = decrypt(stored);
                unreadable = false;
            } catch (IOException | GeneralSecurityException | IllegalArgumentException error) {
                cached = "";
                unreadable = true;
            }
        } else {
            cached = "";
            unreadable = false;
        }
        // 临时 H2 数据库关闭后数据会消失，不能消费持久部署留下的旧文件。
        if (Files.isRegularFile(legacyFile) && !ephemeralDatabase()) {
            String legacy = Files.readString(legacyFile, StandardCharsets.US_ASCII);
            if (stored == null) {
                save(legacy);
                byte[] migrated = db.queryForObject("SELECT ciphertext FROM deepseek_credential WHERE id=1", byte[].class);
                try {
                    if (!legacy.equals(decrypt(migrated))) throw new IOException("Credential migration verification failed");
                } catch (GeneralSecurityException error) {
                    throw new IOException("Credential migration verification failed", error);
                }
            }
            if (legacy.equals(cached)) Files.delete(legacyFile);
            else throw new IOException("Legacy and database credentials differ; preserve legacy file for recovery");
        }
    }

    private boolean ephemeralDatabase() {
        return Boolean.TRUE.equals(db.execute((org.springframework.jdbc.core.ConnectionCallback<Boolean>)
                connection -> connection.getMetaData().getURL().startsWith("jdbc:h2:mem:")));
    }

    public String source() { return unreadable ? "ERROR" : cached.isEmpty() ? "NONE" : "ADMIN"; }
    String resolve() { return cached; }

    /** 使用新的随机数加密每次提交的密钥，持久化成功后再替换模型请求使用的缓存。 */
    public synchronized void save(String value) {
        if (value == null || !value.matches("[!-~]{1,1024}"))
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "请输入有效的 API Key，不能包含空格或换行。");
        try {
            byte[] nonce = new byte[12];
            RANDOM.nextBytes(nonce);
            var cipher = cipher(Cipher.ENCRYPT_MODE, masterKey(true), nonce);
            byte[] ciphertext = cipher.doFinal(value.getBytes(StandardCharsets.US_ASCII));
            persist(ByteBuffer.allocate(nonce.length + ciphertext.length).put(nonce).put(ciphertext).array());
        } catch (IOException | GeneralSecurityException error) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "CREDENTIAL_STORAGE_UNAVAILABLE", "密钥加密失败，请检查服务账号的主密钥文件及权限。");
        }
        cached = value;
        unreadable = false;
    }

    public synchronized void clear() {
        persist(null);
        cached = "";
        unreadable = false;
    }

    private void persist(byte[] ciphertext) {
        if (db.update("UPDATE deepseek_credential SET ciphertext=? WHERE id=1", ciphertext) != 1)
            throw new IllegalStateException("Missing credential row");
    }

    private String decrypt(byte[] payload) throws IOException, GeneralSecurityException {
        if (payload == null || payload.length < 29) throw new GeneralSecurityException("Invalid ciphertext");
        byte[] nonce = java.util.Arrays.copyOf(payload, 12);
        var cipher = cipher(Cipher.DECRYPT_MODE, masterKey(false), nonce);
        return new String(cipher.doFinal(payload, 12, payload.length - 12), StandardCharsets.US_ASCII);
    }

    private static Cipher cipher(int mode, byte[] key, byte[] nonce) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        return cipher;
    }

    private byte[] masterKey(boolean create) throws IOException {
        try {
            byte[] key = Files.readAllBytes(masterFile);
            if (key.length != 32) throw new IOException("Invalid master key length");
            return key;
        } catch (NoSuchFileException missing) {
            if (!create) throw missing;
        }
        Path directory = Files.createDirectories(masterFile.getParent());
        Path temp = Files.createTempFile(directory, ".master-", ".tmp", privatePermissions(directory));
        try {
            byte[] key = new byte[32];
            RANDOM.nextBytes(key);
            Files.write(temp, key);
            // 原子发布已写完整的主密钥；并发创建时沿用先创建的那一份。
            try { Files.createLink(masterFile, temp); }
            catch (FileAlreadyExistsException exists) { return masterKey(false); }
            return key;
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static FileAttribute<?> privatePermissions(Path directory) throws IOException {
        if (Files.getFileStore(directory).supportsFileAttributeView("posix"))
            return PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"));
        var owner = directory.getFileSystem().getUserPrincipalLookupService()
                .lookupPrincipalByName(System.getProperty("user.name"));
        var acl = AclEntry.newBuilder().setType(AclEntryType.ALLOW).setPrincipal(owner)
                .setPermissions(EnumSet.allOf(AclEntryPermission.class)).build();
        return new FileAttribute<List<AclEntry>>() {
            public String name() { return "acl:acl"; }
            public List<AclEntry> value() { return List.of(acl); }
        };
    }

}
