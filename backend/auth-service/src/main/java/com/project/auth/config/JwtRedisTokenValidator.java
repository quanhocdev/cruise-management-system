
package com.project.auth.config;

import com.project.auth.service.redis.TokenRedisService;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class JwtRedisTokenValidator implements OAuth2TokenValidator<Jwt> {

    private final TokenRedisService tokenRedisService;

    public JwtRedisTokenValidator(TokenRedisService tokenRedisService) {
        this.tokenRedisService = tokenRedisService;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {

        // Chỉ chấp nhận Access Token
        String tokenType = jwt.getClaimAsString("tokenType");

        if (!"ACCESS".equals(tokenType)) {
            return invalidToken("Token không phải Access Token");
        }

        // Lấy JTI
        String jti = jwt.getId();

        if (jti == null || jti.isBlank()) {
            return invalidToken("Access Token không chứa JTI");
        }

        try {
            // Kiểm tra JTI trong Redis whitelist
            boolean exists = tokenRedisService.existsAccessToken(jti);

            if (!exists) {
                return invalidToken(
                        "Access Token đã bị thu hồi hoặc không tồn tại trong Redis");
            }

            return OAuth2TokenValidatorResult.success();

        } catch (Exception e) {
            return invalidToken(
                    "Không thể xác minh Access Token trong Redis");
        }
    }

    private OAuth2TokenValidatorResult invalidToken(String description) {
        OAuth2Error error = new OAuth2Error(
                "invalid_token",
                description,
                null);

        return OAuth2TokenValidatorResult.failure(error);
    }
}
