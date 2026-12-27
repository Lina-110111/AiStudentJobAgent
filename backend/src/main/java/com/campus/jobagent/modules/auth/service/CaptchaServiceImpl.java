package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.redis.RedisCacheKeys;
import com.campus.jobagent.common.redis.RedisCacheService;
import com.campus.jobagent.common.redis.auth.CaptchaCredential;
import com.campus.jobagent.modules.auth.entity.AuthCaptchaChallenge;
import com.campus.jobagent.modules.auth.enums.CaptchaScene;
import com.campus.jobagent.modules.auth.enums.CaptchaType;
import com.campus.jobagent.modules.auth.mapper.AuthCaptchaChallengeMapper;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.vo.CaptchaChallengeView;
import com.campus.jobagent.modules.auth.vo.CaptchaSequenceOption;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 图形验证码服务：登录、注册等敏感操作前的人机校验。
 *
 * <p>安全设计：</p>
 * <ul>
 *   <li>答案只存 HMAC-SHA256 摘要，明文答案不出现在数据库和 Redis；</li>
 *   <li>3 分钟过期、最多 5 次尝试、验证成功后一次性消费，不能重放；</li>
 *   <li>Redis 负责快速校验，MySQL 的条件更新是消费状态的权威依据；</li>
 *   <li>缓存清理放在事务提交之后，避免回滚导致两侧状态不一致。</li>
 * </ul>
 */
@Service
public class CaptchaServiceImpl implements CaptchaService {

    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_ANSWER_LENGTH = 128;

    private final AuthCaptchaChallengeMapper challengeMapper;
    private final HmacSha256Service hmacSha256Service;
    private final RedisCacheService cacheService;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();
    private final List<SequenceShape> sequenceShapes = List.of(
            new SequenceShape("red-circle", "红圆", "#D64545", "circle"),
            new SequenceShape("blue-square", "蓝方", "#2F6FED", "square"),
            new SequenceShape("green-triangle", "绿三角", "#2E8B57", "triangle"),
            new SequenceShape("orange-diamond", "橙菱形", "#E18416", "diamond"),
            new SequenceShape("purple-star", "紫星", "#7A4BB3", "star"),
            new SequenceShape("teal-hexagon", "青六边", "#168A87", "hexagon")
    );

    public CaptchaServiceImpl(
            AuthCaptchaChallengeMapper challengeMapper,
            HmacSha256Service hmacSha256Service,
            RedisCacheService cacheService,
            @Qualifier("authClock") Clock clock) {
        this.challengeMapper = challengeMapper;
        this.hmacSha256Service = hmacSha256Service;
        this.cacheService = cacheService;
        this.clock = clock;
    }

    /**
     * 生成一次验证码挑战：算术题或按序点选图形。
     *
     * <p>数据库与 Redis 各写一份：Redis 用于快速校验，数据库用于持久化和权威消费。</p>
     *
     * @param scene       使用场景（登录、注册等），校验时会核对，防止跨场景复用
     * @param type        验证码类型：MATH 算术 / SEQUENCE 按序点选
     * @param requesterIp 请求方 IP，仅存摘要，用于安全审计
     * @return 挑战 ID、题目内容、过期时间；答案不返回给前端
     */
    @Override
    @Transactional
    public CaptchaChallengeView createChallenge(
            CaptchaScene scene,
            CaptchaType type,
            String requesterIp) {
        if (scene == null || type == null) {
            throw new IllegalArgumentException("验证码场景和类型不能为空");
        }

        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
        LocalDateTime expiresAt = now.plusMinutes(3);
        String challengeId = UUID.randomUUID().toString();

        GeneratedChallenge generated = switch (type) {
            case MATH -> generateMathChallenge();
            case SEQUENCE -> generateSequenceChallenge();
        };

        AuthCaptchaChallenge entity = new AuthCaptchaChallenge();
        entity.setChallengeId(challengeId);
        entity.setChallengeType(type.name());
        entity.setScene(scene.name());
        entity.setAnswerHash(hmacSha256Service.hash(generated.answer()));
        entity.setAttemptCount(0);
        entity.setMaxAttempts(MAX_ATTEMPTS);
        entity.setRequesterIpHash(hashNullable(requesterIp));
        entity.setExpiresAt(expiresAt);
        entity.setCreatedAt(now);
        challengeMapper.insert(entity);

        CaptchaCredential credential = new CaptchaCredential(
                challengeId, type.name(), scene.name(), entity.getAnswerHash(),
                0, MAX_ATTEMPTS,
                expiresAt.atZone(clock.getZone()).toInstant().toEpochMilli(), false);
        cacheService.put(RedisCacheKeys.captchaChallenge(challengeId), credential, Duration.ofMinutes(3));

        return new CaptchaChallengeView(
                challengeId,
                type,
                scene,
                expiresAt,
                generated.prompt(),
                generated.imageSvg(),
                generated.options());
    }

    /**
     * 校验答案：优先走 Redis，缓存未命中时回源数据库。
     *
     * <p>使用 REQUIRES_NEW 独立事务，并且对 BizException 不回滚：
     * 即使外层登录失败回滚，「错误次数 +1 / 已消费」这些记录也必须保留，
     * 否则攻击者可以利用事务回滚无限次尝试。</p>
     *
     * @param challengeId 挑战 ID
     * @param scene       当前场景，必须与创建时一致
     * @param answer      用户提交的答案
     * @throws BizException 验证码无效、过期、已使用、场景不匹配或答案错误时抛出
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = BizException.class)
    public void verify(String challengeId, CaptchaScene scene, String answer) {
        if (!StringUtils.hasText(challengeId)
                || challengeId.length() > 36
                || scene == null
                || !StringUtils.hasText(answer)
                || answer.length() > MAX_ANSWER_LENGTH) {
            throw invalidChallenge();
        }

        String redisKey = RedisCacheKeys.captchaChallenge(challengeId);
        CaptchaCredential credential =
                cacheService.get(redisKey, CaptchaCredential.class);
        if (credential != null) {
            verifyViaRedis(redisKey, credential, scene, answer);
            return;
        }

        // 缓存未命中：回源数据库，并做过期、已消费、尝试次数检查
        AuthCaptchaChallenge challenge =
                challengeMapper.findUsableByChallengeId(challengeId);
        LocalDateTime now = LocalDateTime.now(clock);
        if (challenge == null
                || challenge.getExpiresAt() == null
                || !challenge.getExpiresAt().isAfter(now)
                || challenge.getConsumedAt() != null
                || attemptCount(challenge) >= maxAttempts(challenge)) {
            throw invalidChallenge();
        }
        if (!scene.name().equals(challenge.getScene())) {
            throw new BizException(ResultCode.PARAM_INVALID, "验证码场景不匹配");
        }

        String normalizedAnswer = normalizeAnswer(answer);
        boolean correct = hmacSha256Service.matches(
                normalizedAnswer, challenge.getAnswerHash());
        // 条件更新同时记录尝试次数与消费状态，返回 0 说明已被并发请求消费
        int updated = challengeMapper.recordAttempt(challenge.getId(), correct);
        if (updated != 1) {
            throw invalidChallenge();
        }
        if (!correct) {
            throw new BizException(ResultCode.PARAM_INVALID, "验证码错误");
        }
    }

    /**
     * 走 Redis 的校验路径：先检查凭证状态，再通过数据库条件更新完成权威消费。
     *
     * @param redisKey   缓存键，校验结束后按事务结果清理
     * @param credential 缓存中的验证码凭证
     * @param scene      当前场景
     * @param answer     用户答案
     */
    private void verifyViaRedis(String redisKey, CaptchaCredential credential,
                                CaptchaScene scene, String answer) {
        long nowMillis = clock.millis();
        if (credential.isConsumed()
                || credential.getExpiresAtEpochMillis() <= nowMillis
                || credential.getAttemptCount() >= credential.getMaxAttempts()) {
            throw invalidChallenge();
        }
        if (!scene.name().equals(credential.getScene())) {
            throw new BizException(ResultCode.PARAM_INVALID, "验证码场景不匹配");
        }

        boolean correct = hmacSha256Service.matches(
                normalizeAnswer(answer), credential.getAnswerHash());
        int updated = challengeMapper.recordAttemptByChallengeId(
                credential.getChallengeId(), correct);
        if (updated != 1) {
            evictAfterCommit(redisKey);
            throw invalidChallenge();
        }

        // 数据库条件更新是验证码消费的权威状态；提交后再清理 Redis，避免事务回滚后状态分叉。
        evictAfterCommit(redisKey);
        if (!correct) {
            throw new BizException(ResultCode.PARAM_INVALID, "验证码错误");
        }
    }

    /**
     * 事务提交后再删除缓存。
     *
     * <p>如果提前删除而事务随后回滚，数据库中的「未消费」状态会与缓存不一致，
     * 可能导致已用过的验证码被再次使用。无事务时则立即删除。</p>
     *
     * @param redisKey 待清理的缓存键
     */
    private void evictAfterCommit(String redisKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            cacheService.evict(redisKey);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                cacheService.evict(redisKey);
            }
        });
    }

    /**
     * 生成算术验证码：20 以内的加减法，SVG 中带随机干扰线。
     *
     * @return 题目文本、正确答案和 SVG 图片
     */
    private GeneratedChallenge generateMathChallenge() {
        int left = secureRandom.nextInt(20) + 1;
        int right = secureRandom.nextInt(20) + 1;
        boolean addition = secureRandom.nextBoolean();
        int result;
        String expression;
        if (addition || left >= right) {
            result = addition ? left + right : left - right;
            expression = addition ? left + " + " + right : left + " - " + right;
        } else {
            result = right - left;
            expression = right + " - " + left;
        }

        StringBuilder svg = new StringBuilder();
        svg.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"240\" height=\"88\" ")
                .append("viewBox=\"0 0 240 88\" role=\"img\" aria-label=\"算术验证码\">")
                .append("<rect width=\"240\" height=\"88\" rx=\"8\" fill=\"#F3F7FB\"/>");
        for (int index = 0; index < 4; index++) {
            svg.append("<line x1=\"").append(secureRandom.nextInt(240))
                    .append("\" y1=\"").append(secureRandom.nextInt(88))
                    .append("\" x2=\"").append(secureRandom.nextInt(240))
                    .append("\" y2=\"").append(secureRandom.nextInt(88))
                    .append("\" stroke=\"#91A4B7\" stroke-width=\"1\" opacity=\"0.45\"/>");
        }
        svg.append("<text x=\"120\" y=\"57\" text-anchor=\"middle\" ")
                .append("font-family=\"Arial,sans-serif\" font-size=\"30\" font-weight=\"700\" ")
                .append("fill=\"#1D3557\">")
                .append(expression)
                .append(" = ?</text></svg>");
        return new GeneratedChallenge(
                expression + " = ?",
                String.valueOf(result),
                svg.toString(),
                List.of());
    }

    /**
     * 生成按序点选验证码：随机抽 3 个图形作为答案顺序，选项整体打乱。
     *
     * @return 提示文案、正确答案（选项 ID 序列）和全部选项
     */
    private GeneratedChallenge generateSequenceChallenge() {
        List<SequenceShape> answerShapes = new ArrayList<>(sequenceShapes);
        Collections.shuffle(answerShapes, secureRandom);
        answerShapes = new ArrayList<>(answerShapes.subList(0, 3));

        List<SequenceShape> optionShapes = new ArrayList<>(sequenceShapes);
        Collections.shuffle(optionShapes, secureRandom);

        List<CaptchaSequenceOption> options = optionShapes.stream()
                .map(shape -> new CaptchaSequenceOption(
                        UUID.randomUUID().toString(),
                        shape.accessibleName(),
                        renderShapeSvg(shape)))
                .toList();

        List<String> answerIds = new ArrayList<>();
        for (SequenceShape expected : answerShapes) {
            options.stream()
                    .filter(option -> option.accessibleName().equals(expected.accessibleName()))
                    .findFirst()
                    .map(CaptchaSequenceOption::id)
                    .ifPresent(answerIds::add);
        }

        String prompt = "请依次点击：" + answerShapes.stream()
                .map(SequenceShape::accessibleName)
                .collect(Collectors.joining("、"));
        return new GeneratedChallenge(
                prompt,
                String.join(",", answerIds),
                null,
                options);
    }

    /** 渲染单个图形选项的 SVG，不依赖外部图片资源 */
    private String renderShapeSvg(SequenceShape shape) {
        String figure = switch (shape.kind()) {
            case "circle" -> "<circle cx=\"36\" cy=\"36\" r=\"22\"/>";
            case "square" -> "<rect x=\"16\" y=\"16\" width=\"40\" height=\"40\" rx=\"5\"/>";
            case "triangle" -> "<polygon points=\"36,12 62,60 10,60\"/>";
            case "diamond" -> "<polygon points=\"36,10 62,36 36,62 10,36\"/>";
            case "star" -> "<polygon points=\"36,8 44,28 66,28 48,41 55,63 36,50 17,63 "
                    + "24,41 6,28 28,28\"/>";
            case "hexagon" -> "<polygon points=\"20,14 52,14 66,36 52,58 20,58 6,36\"/>";
            default -> throw new IllegalStateException("无法生成验证码图形");
        };
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"72\" height=\"72\" "
                + "viewBox=\"0 0 72 72\" role=\"img\" aria-label=\""
                + shape.accessibleName() + "\">"
                + "<rect width=\"72\" height=\"72\" rx=\"10\" fill=\"#F3F7FB\"/>"
                + "<g fill=\"" + shape.color() + "\">" + figure + "</g></svg>";
    }

    /** 对可能为空的值计算摘要，空值直接返回 null */
    private String hashNullable(String value) {
        return StringUtils.hasText(value) ? hmacSha256Service.hash(value.trim()) : null;
    }

    /** 读取已尝试次数，兼容历史数据中的 null */
    private int attemptCount(AuthCaptchaChallenge challenge) {
        return challenge.getAttemptCount() == null ? 0 : challenge.getAttemptCount();
    }

    /** 读取允许的最大尝试次数，缺省为 5 次 */
    private int maxAttempts(AuthCaptchaChallenge challenge) {
        return challenge.getMaxAttempts() == null ? MAX_ATTEMPTS : challenge.getMaxAttempts();
    }

    /** 答案归一化：去空白、转小写，避免大小写或空格差异造成误判 */
    private String normalizeAnswer(String answer) {
        return answer.trim().replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    /** 验证码不可用时的统一异常，不区分具体原因，减少被探测的信息 */
    private BizException invalidChallenge() {
        return new BizException(ResultCode.CONFLICT, "验证码无效、已过期或已使用");
    }

    /** 生成后的挑战内容：题目、答案（仅存摘要）、图片与选项 */
    private record GeneratedChallenge(
            String prompt,
            String answer,
            String imageSvg,
            List<CaptchaSequenceOption> options
    ) {
    }

    /** 点选验证码使用的图形定义 */
    private record SequenceShape(
            String id,
            String accessibleName,
            String color,
            String kind
    ) {
    }
}
