
package com.project.chat.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.github.benmanes.caffeine.cache.Cache;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ServiceTokenClient {

    private static final String CACHE_KEY_PREFIX = "chat-service-token:";

    private final AuthTokenRequester authTokenRequester;
    private final Cache<String, String> serviceTokenCache;

    private final String defaultScope;

    public ServiceTokenClient(
            AuthTokenRequester authTokenRequester,
            Cache<String, String> serviceTokenCache,
            @Value("${service.oauth2.scope}") String defaultScope) {
        this.authTokenRequester = authTokenRequester;
        this.serviceTokenCache = serviceTokenCache;
        this.defaultScope = defaultScope;
    }

    /**
     * Giữ tương thích với code cũ.
     * Mặc định sử dụng scope manager.read.
     */
    public String getAccessToken() {
        return getAccessToken(defaultScope);
    }

    /**
     * Lấy access token theo scope yêu cầu.
     * Mỗi scope có cache key riêng.
     */
    public String getAccessToken(String scope) {

        if (scope == null || scope.isBlank()) {
            throw new IllegalArgumentException(
                    "OAuth2 scope must not be blank");
        }

        String normalizedScope = scope.trim();
        String cacheKey = CACHE_KEY_PREFIX + normalizedScope;

        String cachedToken = serviceTokenCache.getIfPresent(cacheKey);

        if (cachedToken != null) {
            return cachedToken;
        }

        return requestNewAccessToken(normalizedScope, cacheKey);
    }

    /**
     * Chỉ một thread thực hiện request lấy token
     * khi cache chưa có token.
     */
    private synchronized String requestNewAccessToken(
            String scope,
            String cacheKey) {

        // Double-check cache để tránh nhiều thread
        // cùng request token khi cache vừa được cập nhật.
        String cachedToken = serviceTokenCache.getIfPresent(cacheKey);

        if (cachedToken != null) {
            return cachedToken;
        }

        try {
            ServiceTokenResponse response = authTokenRequester.requestToken(scope);

            if (response == null
                    || response.getAccessToken() == null
                    || response.getAccessToken().isBlank()) {

                throw new IllegalStateException(
                        "Cannot obtain access token from Auth Service for scope: "
                                + scope);
            }

            String accessToken = response.getAccessToken();

            serviceTokenCache.put(cacheKey, accessToken);

            return accessToken;

        } catch (Exception exception) {

            throw new ServiceTokenException(
                    "Failed to obtain access token from Auth Service for scope: "
                            + scope,
                    exception);
        }
    }

    public static class ServiceTokenResponse {

        @JsonProperty("access_token")
        private String accessToken;

        @JsonProperty("token_type")
        private String tokenType;

        @JsonProperty("scope")
        private String scope;

        @JsonProperty("expires_in")
        private Long expiresIn;

        public String getAccessToken() {
            return accessToken;
        }

        public void setAccessToken(String accessToken) {
            this.accessToken = accessToken;
        }

        public String getTokenType() {
            return tokenType;
        }

        public void setTokenType(String tokenType) {
            this.tokenType = tokenType;
        }

        public String getScope() {
            return scope;
        }

        public void setScope(String scope) {
            this.scope = scope;
        }

        public Long getExpiresIn() {
            return expiresIn;
        }

        public void setExpiresIn(Long expiresIn) {
            this.expiresIn = expiresIn;
        }
    }
}
