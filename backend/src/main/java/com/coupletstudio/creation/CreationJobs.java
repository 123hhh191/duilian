package com.coupletstudio.creation;

import com.coupletstudio.model.ModelSettings;
import com.coupletstudio.persistence.GeneratedId;
import com.coupletstudio.persistence.mapper.CreationTaskMapper;
import com.coupletstudio.web.ApiException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 校验创作输入并在入队时记录模型版本，按登录账号限制任务结果的读取范围。 */
@Service
public class CreationJobs {
    static final String PROMPT_VERSION = "keywords-deepseek-v2";
    private final CreationQueue queue;
    private final CreationTaskMapper tasks;
    private final ModelSettings models;
    private final ObjectMapper json;
    private final CoupletCheck check;

    public CreationJobs(CreationQueue queue, CreationTaskMapper tasks, ModelSettings models, ObjectMapper json, CoupletCheck check) {
        this.queue = queue;
        this.tasks = tasks;
        this.models = models;
        this.json = json;
        this.check = check;
    }

    @Transactional
    public Accepted submit(long owner, Input input) {
        validate(input);
        // 受理时固定模型配置及规则版本，后台切换配置后，已入队任务仍使用原版本。
        var model = models.requireActiveConfig();
        var id = new GeneratedId();
        boolean analysis = "ANALYZE".equals(input.mode());
        String promptVersion = switch (input.mode()) {
            case "CONTINUE" -> "continuation-deepseek-v3";
            case "EXPAND" -> "expansion-deepseek-v2";
            case "ANALYZE" -> "analysis-deepseek-v1";
            default -> PROMPT_VERSION;
        };
        queue.enqueue(owner, model.id(), input.mode(), json.valueToTree(input.normalized()).toString(), promptVersion,
                analysis ? null : RhymeLexicon.VERSION, analysis ? null : CoupletCheck.VERSION, id);
        return new Accepted(id.getId().toString(), "PENDING");
    }

    public Job get(long owner, long id) {
        var task = tasks.findById(id).filter(row -> row.accountId().equals(owner))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "创作任务不存在或不可访问。"));
        try {
            return new Job(task.id().toString(), task.mode(), task.status(), task.createdAt().toInstant(ZoneOffset.UTC),
                    task.finishedAt() == null ? null : task.finishedAt().toInstant(ZoneOffset.UTC),
                    task.resultJson() == null ? null : json.readTree(task.resultJson()),
                    "FAILED".equals(task.status()) ? new Failure(task.errorCode(), task.errorDetail()) : null);
        } catch (JsonProcessingException malformed) { throw new IllegalStateException("Invalid persisted job result", malformed); }
    }

    @Transactional
    public Optional<Claim> claim() {
        queue.failExpired();
        // 行锁只在领取事务中持有，模型请求在事务提交后由工作线程发出。
        return queue.lockNext().map(row -> {
            var uuid = UUID.randomUUID();
            byte[] token = ByteBuffer.allocate(16).putLong(uuid.getMostSignificantBits()).putLong(uuid.getLeastSignificantBits()).array();
            queue.claim(row.id(), token, utcNow().plusMinutes(4));
            return new Claim(row, token);
        });
    }

    static LocalDateTime utcNow() { return LocalDateTime.now(ZoneOffset.UTC); }

    private void validate(Input input) {
        if (input.mode() == null || !Set.of("KEYWORDS", "CONTINUE", "EXPAND", "ANALYZE").contains(input.mode())) {
            throw invalid("请选择关键词创作、续写、扩写或赏析。");
        }
        if (input.excludeLowerLines() != null && (!"CONTINUE".equals(input.mode())
                || input.excludeLowerLines().size() > 10 || input.excludeLowerLines().stream().anyMatch(line -> line == null || line.length() > 1024)))
            throw invalid("换组最多可排除上一组的十条下联。");
        // 赏析直接解读原联文，无需音韵参数，也不会进入生成候选的格律校验。
        if ("ANALYZE".equals(input.mode())) {
            if (missingLine(input.upperLine()) || missingLine(input.lowerLine())) throw invalid("赏析需要完整的上下联。");
            return;
        }
        if (input.rhymeStandard() == null
                || !Set.of("PINGSHUI", "ZHONGHUA_NEW").contains(input.rhymeStandard())
                || (input.coupletType() != null && !Set.of("NORMAL", "WUQING").contains(input.coupletType()))) {
            throw invalid("请选择音韵标准和对联类型。");
        }
        if (!"KEYWORDS".equals(input.mode())) {
            var upper = missingLine(input.upperLine()) ? null : check.shape(input.upperLine());
            if (upper == null) throw invalid("请输入中文上联。");
            if ("EXPAND".equals(input.mode()) && input.lowerLine() != null) {
                var lower = missingLine(input.lowerLine()) ? null : check.shape(input.lowerLine());
                if (lower == null) throw invalid("下联应为非空中文联文，也可以省略下联。");
            }
            return;
        }
        if (input.keywords() == null || input.keywords().isEmpty() || input.keywords().size() > 12
                || input.keywords().stream().anyMatch(word -> word == null || word.isBlank() || word.length() > 40)
                || (input.theme() != null && input.theme().length() > 255)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "请提供 1 至 12 个非空关键词，主题最多 255 个字。");
        }
    }

    private static boolean missingLine(String line) { return line == null || line.isBlank() || line.length() > 1000; }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message);
    }

    public record Input(String mode, List<String> keywords, String theme, String rhymeStandard, String coupletType,
                        String upperLine, String lowerLine, List<String> excludeLowerLines) {
        Input normalized() {
            return switch (mode) {
                case "ANALYZE" -> new Input(mode, null, null, null, null, upperLine, lowerLine, null);
                case "CONTINUE" -> new Input(mode, null, null, rhymeStandard,
                        coupletType == null ? "NORMAL" : coupletType, upperLine, null, excludeLowerLines);
                case "EXPAND" -> new Input(mode, null, null, rhymeStandard,
                        coupletType == null ? "NORMAL" : coupletType, upperLine, lowerLine, null);
                default -> new Input(mode, keywords.stream().map(String::strip).distinct().toList(), theme, rhymeStandard,
                        coupletType == null ? "NORMAL" : coupletType, null, null, null);
            };
        }
    }

    public record Accepted(String jobId, String status) {}
    public record Failure(String code, String detail) {}
    public record Job(String jobId, String mode, String status, Instant createdAt, Instant finishedAt, JsonNode result, Failure failure) {}
    public record Claim(CreationQueue.Pending row, byte[] token) {}
}
