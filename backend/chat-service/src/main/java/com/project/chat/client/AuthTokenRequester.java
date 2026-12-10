
package com.project.chat.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@Component
public class AuthTokenRequester {

    private final RestClient restClient;
    private final String clientId;
    private final String clientSecret;

    public AuthTokenRequester(
            RestClient.Builder builder,
            @Value("${auth-service.url}") String authServiceUrl,
            @Value("${service.oauth2.client-id}") String clientId,
            @Value("${service.oauth2.client-secret}") String clientSecret) {
        this.restClient = builder
                .baseUrl(authServiceUrl)
                .build();

        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    @Retry(name = "authTokenService")
    @CircuitBreaker(name = "authTokenService")
    public ServiceTokenClient.ServiceTokenResponse requestToken(String scope) {

        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("grant_type", "client_credentials");
        formData.add("scope", scope);

        return restClient.post()
                .uri("/oauth2/token")
                .headers(headers -> headers.setBasicAuth(clientId, clientSecret))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(formData)
                .retrieve()
                .body(ServiceTokenClient.ServiceTokenResponse.class);
    }
}
