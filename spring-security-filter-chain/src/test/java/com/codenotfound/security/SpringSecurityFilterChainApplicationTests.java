package com.codenotfound.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.Filter;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class SpringSecurityFilterChainApplicationTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private FilterChainProxy filterChainProxy;

  @Test
  void chainRunsOurFilterAfterAnonymousAuthenticationFilter() {
    List<String> filters = filterChainProxy.getFilterChains().get(0).getFilters().stream()
        .map(Filter::getClass)
        .map(Class::getSimpleName)
        .toList();

    assertThat(filters).containsExactly(
        "DisableEncodeUrlFilter",
        "WebAsyncManagerIntegrationFilter",
        "SecurityContextHolderFilter",
        "HeaderWriterFilter",
        "CsrfFilter",
        "LogoutFilter",
        "BasicAuthenticationFilter",
        "RequestCacheAwareFilter",
        "SecurityContextHolderAwareRequestFilter",
        "AnonymousAuthenticationFilter",
        "CurrentUserLoggingFilter",
        "ExceptionTranslationFilter",
        "AuthorizationFilter");
  }

  @Test
  void publicGreetsTheWorldWhenAnonymous(CapturedOutput output) throws Exception {
    mockMvc.perform(get("/api/public"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.message").value("Hello World!"));

    assertThat(output).contains("GET /api/public by anonymousUser [ROLE_ANONYMOUS]");
  }

  @Test
  void publicGreetsTheUserWhoSendsCredentials() throws Exception {
    mockMvc.perform(get("/api/public").with(httpBasic("user", "password")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.message").value("Hello user!"));
  }

  @Test
  void publicRejectsAWrongPassword(CapturedOutput output) throws Exception {
    mockMvc.perform(get("/api/public").with(httpBasic("user", "wrong")))
        .andExpect(status().isUnauthorized());

    assertThat(output).doesNotContain("GET /api/public by");
  }

  @Test
  void meReturnsTheCurrentUser(CapturedOutput output) throws Exception {
    mockMvc.perform(get("/api/me").with(httpBasic("user", "password")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("user"))
        .andExpect(jsonPath("$.authorities", contains("ROLE_USER", "FACTOR_PASSWORD")));

    assertThat(output).containsOnlyOnce("GET /api/me by user [ROLE_USER, FACTOR_PASSWORD]");
  }

  @Test
  void meWithoutCredentialsIsUnauthorized(CapturedOutput output) throws Exception {
    mockMvc.perform(get("/api/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string("WWW-Authenticate", "Basic realm=\"Realm\", charset=\"UTF-8\""));

    assertThat(output).contains("GET /api/me by anonymousUser [ROLE_ANONYMOUS]");
  }

  @Test
  void meWithAWrongPasswordIsUnauthorized(CapturedOutput output) throws Exception {
    mockMvc.perform(get("/api/me").with(httpBasic("user", "wrong")))
        .andExpect(status().isUnauthorized());

    assertThat(output).doesNotContain("GET /api/me by");
  }

  @Test
  void adminGreetsTheAdmin() throws Exception {
    mockMvc.perform(get("/api/admin").with(httpBasic("admin", "s3cr3t")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.message").value("Hello admin!"));
  }

  @Test
  void adminIsForbiddenForAUser(CapturedOutput output) throws Exception {
    mockMvc.perform(get("/api/admin").with(httpBasic("user", "password")))
        .andExpect(status().isForbidden());

    assertThat(output).contains("GET /api/admin by user [ROLE_USER, FACTOR_PASSWORD]");
  }

  @Test
  void postWithoutACsrfTokenIsForbidden(CapturedOutput output) throws Exception {
    mockMvc.perform(post("/api/me").with(httpBasic("user", "password")))
        .andExpect(status().isForbidden());

    assertThat(output).doesNotContain("POST /api/me by");
  }
}
