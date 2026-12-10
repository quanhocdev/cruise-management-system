
package com.project.chat.client;

import com.project.chat.dto.response.ManagerInfoResponse;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

@Component
public class InternalUserClient {

        private final RestClient restClient;
        private final ServiceTokenClient serviceTokenClient;

        public InternalUserClient(
                        RestClient.Builder builder,
                        ServiceTokenClient serviceTokenClient,
                        @Value("${auth-service.url}") String authServiceUrl) {
                this.restClient = builder
                                .baseUrl(authServiceUrl)
                                .build();

                this.serviceTokenClient = serviceTokenClient;
        }

        @Retry(name = "authService")
        @CircuitBreaker(name = "authService")
        public List<ManagerInfoResponse> getManagersByRoleName(String roleName) {
                String accessToken = serviceTokenClient.getAccessToken();

                List<ManagerInfoResponse> response = restClient.get()
                                .uri("/api/internal/users/by-role-name/{roleName}", roleName)
                                .headers(headers -> headers.setBearerAuth(accessToken))
                                .retrieve()
                                .body(new org.springframework.core.ParameterizedTypeReference<>() {
                                });

                return response != null ? response : List.of();
        }
}
