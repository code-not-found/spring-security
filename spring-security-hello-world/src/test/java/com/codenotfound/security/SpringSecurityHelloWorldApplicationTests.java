package com.codenotfound.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SpringSecurityHelloWorldApplicationTests {

  @Autowired
  private MockMvc mockMvc;

  @Test
  void welcomePageIsPublic() throws Exception {
    mockMvc.perform(get("/welcome"))
        .andExpect(status().isOk())
        .andExpect(view().name("hello"))
        .andExpect(content().string(containsString("<title>Welcome Page</title>")))
        .andExpect(content().string(containsString("Hello World!")));
  }

  @Test
  void rootShowsTheWelcomePage() throws Exception {
    mockMvc.perform(get("/"))
        .andExpect(status().isOk())
        .andExpect(view().name("hello"));
  }

  @Test
  void adminPageRedirectsAnonymousUserToTheLoginPage() throws Exception {
    mockMvc.perform(get("/admin"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }

  @Test
  void everythingBelowAdminIsProtectedToo() throws Exception {
    mockMvc.perform(get("/admin/users"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }

  @Test
  void everyOtherPageNeedsALogin() throws Exception {
    mockMvc.perform(get("/somewhere-else"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }

  @Test
  void loginPageIsGeneratedBySpringSecurity() throws Exception {
    mockMvc.perform(get("/login"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Please sign in")));
  }

  @Test
  void validLoginAuthenticatesTheUser() throws Exception {
    mockMvc.perform(formLogin().user("admin").password("s3cr3t"))
        .andExpect(authenticated().withUsername("admin").withRoles("ADMIN"))
        .andExpect(redirectedUrl("/"));
  }

  @Test
  void wrongPasswordIsRejected() throws Exception {
    mockMvc.perform(formLogin().user("admin").password("wrong"))
        .andExpect(unauthenticated())
        .andExpect(redirectedUrl("/login?error"));
  }

  @Test
  void unknownUserIsRejected() throws Exception {
    mockMvc.perform(formLogin().user("unknown").password("s3cr3t"))
        .andExpect(unauthenticated())
        .andExpect(redirectedUrl("/login?error"));
  }

  @Test
  void loginSendsTheUserBackToTheAdminPageThatWasRequested() throws Exception {
    MockHttpSession session = new MockHttpSession();
    mockMvc.perform(get("/admin").session(session))
        .andExpect(redirectedUrl("/login"));

    mockMvc.perform(post("/login").session(session).with(csrf())
        .param("username", "admin").param("password", "s3cr3t"))
        .andExpect(authenticated())
        .andExpect(redirectedUrl("http://localhost/admin?continue"));
  }

  @Test
  void adminPageGreetsTheLoggedInUser() throws Exception {
    mockMvc.perform(get("/admin").with(user("admin").roles("ADMIN")))
        .andExpect(status().isOk())
        .andExpect(view().name("admin"))
        .andExpect(content().string(containsString("Hello <span>admin</span>!")))
        .andExpect(content().string(containsString("action=\"/logout\"")))
        .andExpect(content().string(containsString("name=\"_csrf\"")));
  }

  @Test
  void adminPageIsForbiddenForAUserWithoutTheRoleAdmin() throws Exception {
    mockMvc.perform(get("/admin").with(user("user").roles("USER")))
        .andExpect(status().isForbidden());
  }

  @Test
  void logoutEndsTheSession() throws Exception {
    MockHttpSession session = new MockHttpSession();
    mockMvc.perform(post("/logout").session(session).with(user("admin").roles("ADMIN")).with(csrf()))
        .andExpect(unauthenticated())
        .andExpect(redirectedUrl("/login?logout"));

    assertThat(session.isInvalid()).isTrue();
  }

  @Test
  void logoutWithoutCsrfTokenIsForbidden() throws Exception {
    mockMvc.perform(post("/logout").with(user("admin").roles("ADMIN")))
        .andExpect(status().isForbidden());
  }
}
