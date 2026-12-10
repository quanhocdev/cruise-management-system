package com.project.auth.service.redis;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.project.auth.exception.AppException;

@Service
public class LoginAttemptRedisService {

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> incrementWithTtlScript;
    private final DefaultRedisScript<Long> recordFailureScript;

    @Value("${security.login.account.max-failures:5}")
    private int maxFailures;

    @Value("${security.login.account.failure-window:2m}")
    private Duration failureWindow;

    @Value("${security.login.account.lock-duration:10m}")
    private Duration lockDuration;

    @Value("${security.login.ip.max-requests:30}")
    private int maxIpRequests;

    @Value("${security.login.ip.window:1m}")
    private Duration ipWindow;

    public LoginAttemptRedisService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;

        this.incrementWithTtlScript = new DefaultRedisScript<>();
        this.incrementWithTtlScript.setLocation(new ClassPathResource("redis/increment_with_ttl.lua"));
        this.incrementWithTtlScript.setResultType(Long.class);

        this.recordFailureScript = new DefaultRedisScript<>();
        this.recordFailureScript.setLocation(new ClassPathResource("redis/record_failure.lua"));
        this.recordFailureScript.setResultType(Long.class);
    }

    public void checkIpRateLimit(String clientIp) {
        String key = "auth:login:rate:ip:" + hash(normalizeIp(clientIp));

        Long count = redisTemplate.execute(
                incrementWithTtlScript,
                List.of(key),
                String.valueOf(ipWindow.toMillis()));

        if (count == null) {
            throw new AppException(
                    "Không thể kiểm tra giới hạn đăng nhập. Vui lòng thử lại.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }

        if (count > maxIpRequests) {
            throw new AppException(
                    "Bạn đã gửi quá nhiều yêu cầu đăng nhập. Vui lòng thử lại sau.",
                    HttpStatus.TOO_MANY_REQUESTS);
        }
    }

    public void checkAccountLock(String username) {
        String lockKey = lockKey(username);

        if (Boolean.TRUE.equals(redisTemplate.hasKey(lockKey))) {
            throw new AppException(
                    "Tài khoản tạm thời bị khóa do đăng nhập sai nhiều lần. Vui lòng thử lại sau 10 phút.",
                    HttpStatus.LOCKED);
        }
    }

    public void recordFailedLogin(String username) {
        String failKey = failureKey(username);
        String lockedKey = lockKey(username);

        Long count = redisTemplate.execute(
                recordFailureScript,
                List.of(failKey, lockedKey),
                String.valueOf(failureWindow.toMillis()),
                String.valueOf(maxFailures),
                String.valueOf(lockDuration.toMillis()));

        if (count == null) {
            throw new AppException(
                    "Không thể kiểm tra trạng thái đăng nhập. Vui lòng thử lại.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }

        if (count >= maxFailures) {
            throw new AppException(
                    "Bạn đã nhập sai mật khẩu 5 lần trong 2 phút. Tài khoản bị khóa đăng nhập trong 10 phút.",
                    HttpStatus.LOCKED);
        }
    }

    public void clearFailedLogins(String username) {
        redisTemplate.delete(failureKey(username));
    }

    private String failureKey(String username) {
        return "auth:login:fail:" + hash(normalizeUsername(username));
    }

    private String lockKey(String username) {
        return "auth:login:lock:" + hash(normalizeUsername(username));
    }

    private String normalizeUsername(String username) {
        return username == null ? "" : username.trim().toLowerCase();
    }

    private String normalizeIp(String ip) {
        return ip == null || ip.isBlank() ? "unknown" : ip.trim();
    }

    private String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Không hỗ trợ SHA-256", e);
        }
    }
}