package com.codenotfound.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.servlet.client.RestTestClient;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ErrorResponseTests {

  @LocalServerPort
  private int port;

  private RestTestClient client;

  @BeforeEach
  void createClient() {
    client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
  }

  @Test
  void unauthorizedHasAJsonBody() {
    client.get().uri("/api/me")
        .exchange()
        .expectStatus().isUnauthorized()
        .expectBody()
        .jsonPath("$.error").isEqualTo("Unauthorized")
        .jsonPath("$.path").isEqualTo("/api/me");
  }

  @Test
  void forbiddenHasAJsonBody() {
    client.get().uri("/api/admin")
        .headers(headers -> headers.setBasicAuth("user", "p4ssw0rd"))
        .exchange()
        .expectStatus().isForbidden()
        .expectBody()
        .jsonPath("$.error").isEqualTo("Forbidden")
        .jsonPath("$.path").isEqualTo("/api/admin");
  }
}
