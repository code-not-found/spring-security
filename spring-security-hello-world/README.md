# Spring Security Hello World Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-security-hello-world/)._

This example builds a small [Spring Boot](https://spring.io/projects/spring-boot) web application with two pages, and secures it with [Spring Security](https://spring.io/projects/spring-security). The welcome page we create says "Hello World!" to everyone. Our admin page sits behind a login form, and says hello to the logged-in user by name. We define a single user in the configuration file, who can log in.

## What You Will Build

A small Spring MVC application with a public `/welcome` page that says "Hello World!", and an `/admin` page that says "Hello admin!" to a logged-in user with the role `ADMIN`, and to no one else. A Spring Boot test logs in, logs out and gets turned away, to prove it works.

## What You Need

* About 14 minutes to read
* A favourite text editor or IDE
* A JDK 25, or a JDK 17 or later if you change the `java.version` property in the `pom.xml`
* Nothing else: the Maven wrapper downloads Maven, and the test runs without starting a server

> [!TIP]
> Looking for more Spring Security tutorials? See the [overview](../README.md).

## What is Spring Security?

[Spring Security](https://docs.spring.io/spring-security/reference/index.html) is the standard way to secure a Spring application. It works out who the caller is (authentication) and what the caller may do (authorization). In a web application it does this with **a chain of servlet filters in front of your code**: every request passes through the chain before it reaches a controller.

```mermaid
flowchart TB
    Browser(["browser"]) -- "every request" --> Who
    subgraph Security["Spring Security filter chain, in front of your code"]
        direction TB
        Who{"Who are you?<br/>authentication"} -- "a user, or anonymous" --> May{"May you do this?<br/>authorization"}
    end
    May -- "yes" --> Controller["Controller<br/>returns the page"]
    May -- "no, not logged in" --> Login["Login form"]
    May -- "no, logged in" --> E403["403 Forbidden"]
```

You don't write those filters. You describe the rules, for example "the welcome page is open to everyone, `/admin` needs the role `ADMIN`, every other URL needs a login, and visitors who are not logged in get a login form", and Spring Security builds the chain. Spring Boot adds the plumbing: it registers the chain with the servlet container and creates a user from a few properties.

To show how this works, we build an application with a welcome page that everybody can open and an admin page that only a logged-in user with the role `ADMIN` can open.

## General Project Overview

Tools used:

* Spring Boot 4.2
* Spring Security 7.2 (managed by Spring Boot)
* Thymeleaf 3.1 (managed by Spring Boot)
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

We build the following project:

```text
spring-security-hello-world
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound/security
    │   │   ├── HelloController.java
    │   │   ├── SecurityConfig.java
    │   │   └── SpringSecurityHelloWorldApplication.java
    │   └── resources
    │       ├── application.yml
    │       └── templates
    │           ├── admin.html
    │           └── hello.html
    └── test/java/com/codenotfound/security
        └── SpringSecurityHelloWorldApplicationTests.java
```

## Maven Setup

We build the project with [Maven](https://maven.apache.org/). Maven reads the `pom.xml` and downloads every dependency it lists, such as Spring Boot and Spring Security, together with the libraries those depend on.

The project contains the Maven wrapper, so there is nothing to install: `./mvnw` (`mvnw` on Windows) downloads Maven 3.10 on first use. Maven uses the Java installation in `JAVA_HOME` or on the `PATH`. That must be a JDK: a JRE can run Maven, but it has no compiler to build the project.

> [!NOTE]
> Spring Boot 4 runs on Java 17 and higher. To build with an older JDK, change the `java.version` property in the `pom.xml`.

The quickest way to create the project is this [pre-filled Spring Initializr link](https://start.spring.io/#!type=maven-project&language=java&platformVersion=4.2.1&packaging=jar&jvmVersion=25&groupId=com.codenotfound&artifactId=spring-security-hello-world&name=spring-security-hello-world&description=Spring%20Security%20Hello%20World%20Example&packageName=com.codenotfound.security&dependencies=web,thymeleaf,security). It generates the `pom.xml` below, with two changes: we removed the empty `<url/>`, `<licenses>`, `<developers>` and `<scm>` elements, and we excluded Mockito from the three test starters:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>
  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.1</version>
    <relativePath/> <!-- lookup parent from repository -->
  </parent>
  <groupId>com.codenotfound</groupId>
  <artifactId>spring-security-hello-world</artifactId>
  <version>0.0.1-SNAPSHOT</version>
  <name>spring-security-hello-world</name>
  <description>Spring Security Hello World Example</description>
  <properties>
    <java.version>25</java.version>
  </properties>
  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-thymeleaf</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-webmvc</artifactId>
    </dependency>
    <dependency>
      <groupId>org.thymeleaf.extras</groupId>
      <artifactId>thymeleaf-extras-springsecurity6</artifactId>
    </dependency>

    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-security-test</artifactId>
      <scope>test</scope>
      <exclusions>
        <exclusion>
          <groupId>org.mockito</groupId>
          <artifactId>*</artifactId>
        </exclusion>
      </exclusions>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-thymeleaf-test</artifactId>
      <scope>test</scope>
      <exclusions>
        <exclusion>
          <groupId>org.mockito</groupId>
          <artifactId>*</artifactId>
        </exclusion>
      </exclusions>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-webmvc-test</artifactId>
      <scope>test</scope>
      <exclusions>
        <exclusion>
          <groupId>org.mockito</groupId>
          <artifactId>*</artifactId>
        </exclusion>
      </exclusions>
    </dependency>
  </dependencies>

  <build>
    <plugins>
      <plugin>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-maven-plugin</artifactId>
      </plugin>
    </plugins>
  </build>

</project>
```

What each part does:

* `spring-boot-starter-parent` manages the versions of Spring Security, Thymeleaf and the test libraries, so none of them has a version of its own.
* `spring-boot-starter-security` brings Spring Security and its Spring Boot auto-configuration.
* `spring-boot-starter-webmvc` brings Spring MVC and the embedded Tomcat.
* `spring-boot-starter-thymeleaf` renders our two pages. `thymeleaf-extras-springsecurity6` lets a page ask Spring Security who is logged in. Despite the `6` in its name, it is the integration for Spring Security 7 too.
* The three `*-test` starters bring JUnit, AssertJ, MockMvc and the Spring Security test support. Each of them also brings Mockito, which our tests don't use. Mockito attaches an agent to the running test JVM, and the JDK warns about that, so we exclude it from all three (`*` excludes every `org.mockito` artifact). If you later need Mockito, for example for `@MockitoBean`, remove the exclusions.

## Spring Boot Setup

A Spring Boot application starts from a class annotated with [`@SpringBootApplication`](https://docs.spring.io/spring-boot/api/java/org/springframework/boot/autoconfigure/SpringBootApplication.html):

```java
package com.codenotfound.security;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SpringSecurityHelloWorldApplication {

  public static void main(String[] args) {
    SpringApplication.run(SpringSecurityHelloWorldApplication.class, args);
  }
}
```

The starters in our `pom.xml` put Spring Security, Spring MVC and Thymeleaf on the classpath. Spring Boot sees them there and configures each one for us:

| Bean created by Spring Boot | Used by | Configured by |
| --- | --- | --- |
| `springSecurityFilterChain`, the [`FilterChainProxy`](https://docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-filterchainproxy) that holds all [`SecurityFilterChain`](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/web/SecurityFilterChain.html) beans (`@EnableWebSecurity`, from `ServletWebSecurityAutoConfiguration`) | The servlet container, through a [`DelegatingFilterProxy`](https://docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-delegatingfilterproxy) that `SecurityFilterAutoConfiguration` registers for every request | The `SecurityFilterChain` bean in `SecurityConfig` |
| An [`InMemoryUserDetailsManager`](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/provisioning/InMemoryUserDetailsManager.html) with one user (`UserDetailsServiceAutoConfiguration`) | The login form, to look up the user and check the password | `spring.security.user.*` in `application.yml` |
| A `ThymeleafViewResolver` and a `SpringSecurityDialect` (`ThymeleafAutoConfiguration`) | `HelloController`, which returns the view names `hello` and `admin`, and `admin.html`, which uses `sec:authentication` | The defaults: templates in `classpath:/templates/` with the suffix `.html` |

The only configuration we write is `application.yml`:

```yaml
spring:
  security:
    user:
      name: admin
      password: s3cr3t
      roles: ADMIN

logging:
  level:
    root: WARN
    com.codenotfound: INFO
    org.springframework.boot.tomcat.TomcatWebServer: INFO
```

* `spring.security.user.name`, `password` and `roles` end up in the `InMemoryUserDetailsManager`: one user called `admin`, with the authority `ROLE_ADMIN`. If you leave the password out, Spring Boot generates a random one and logs it at startup.
* `logging.level.*` keeps the console quiet: warnings for everything, info for our own package and for `TomcatWebServer`, which logs the port it listens on.

> [!WARNING]
> Spring Boot stores this password as plain text (it prefixes it with `{noop}`), and it sits in a file in your repository. That is fine for a tutorial and for a local demo. In a real application the users come from a database or an identity provider, with hashed passwords, and secrets stay out of the repository.

## Create the Pages

We start with the pages, because they are what we protect. The controller maps the two URLs to two views and gives each a title and a message:

```java
package com.codenotfound.security;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HelloController {

  @GetMapping({"/", "/welcome"})
  public String welcome(Model model) {
    model.addAttribute("title", "Welcome Page");
    model.addAttribute("message", "Hello World! Anyone can read this page.");
    return "hello";
  }

  @GetMapping("/admin")
  public String admin(Model model) {
    model.addAttribute("title", "Admin Page");
    model.addAttribute("message", "Only a user with the role ADMIN can read this page.");
    return "admin";
  }
}
```

Each method returns a view name, not the page itself: Thymeleaf renders `templates/hello.html` or `templates/admin.html` and fills in the `title` and `message` from the `Model`.

Nothing in the controller knows about security. That is the point: the rules live in one place, outside the code they protect.

The welcome page only shows the two values and links to the admin page:

```html
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head>
  <meta charset="UTF-8">
  <title th:text="${title}">Title</title>
</head>
<body>
  <h1 th:text="${title}">Title</h1>
  <h2 th:text="${message}">Message</h2>
  <p><a th:href="@{/admin}">Go to the admin page</a></p>
</body>
</html>
```

The admin page also says hello to the logged-in user by name and offers a logout button:

```html
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org" xmlns:sec="http://www.thymeleaf.org/extras/spring-security">
<head>
  <meta charset="UTF-8">
  <title th:text="${title}">Title</title>
</head>
<body>
  <h1 th:text="${title}">Title</h1>
  <h2 th:text="${message}">Message</h2>
  <p>Hello <span sec:authentication="name">user</span>!</p>
  <form th:action="@{/logout}" method="post">
    <button type="submit">Log out</button>
  </form>
</body>
</html>
```

Two things to notice:

* `sec:authentication="name"` prints the name of the logged-in user, so the welcome page's "Hello World!" becomes "Hello admin!" here. It comes from the Thymeleaf [Spring Security integration](https://www.thymeleaf.org/doc/articles/springsecurity.html).
* Logout is a **form with `method="post"`**, not a link. Spring Security's [CSRF protection](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html) requires a token on every request that changes something (POST, PUT, PATCH, DELETE). Another site can make your browser send such a request with your session cookie, but it can't read the token from our pages, so a forged request is turned away. Thymeleaf adds the token to a form that uses `th:action`: the page we get from the running application contains `<input type="hidden" name="_csrf" ...>`.

## Secure the Pages

Now the rules. In Spring Security 7 we declare a [`SecurityFilterChain`](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/web/SecurityFilterChain.html) bean, with the lambda style of [`HttpSecurity`](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/config/annotation/web/builders/HttpSecurity.html):

```java
package com.codenotfound.security;

import static org.springframework.security.config.Customizer.withDefaults;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) {
    http.authorizeHttpRequests(requests -> requests
        .requestMatchers("/", "/welcome", "/error").permitAll()
        .requestMatchers("/admin/**").hasRole("ADMIN")
        .anyRequest().authenticated())
        .formLogin(withDefaults())
        .logout(withDefaults());
    return http.build();
  }
}
```

* [`authorizeHttpRequests`](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html) lists the rules, and the first one that matches wins.
* `permitAll()` opens `/` and `/welcome` to everyone. It also opens `/error`, where Spring Boot renders its error page. Without that, a visitor who is not logged in and runs into an error, such as the 403 for a missing CSRF token, would be sent to the login form instead of seeing the error.
* `/admin/**` matches the admin page and everything below it, and `hasRole("ADMIN")` checks for the authority `ROLE_ADMIN`, which is what `roles: ADMIN` in `application.yml` gave our user.
* `anyRequest().authenticated()` requires a login for every other URL. A page you add later is protected until you open it on purpose.
* `formLogin(withDefaults())` turns on [form login](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/form.html) with the login page that Spring Security generates at `/login`. We don't write a login page, and it needs no rule: Spring Security answers `/login` before it checks the rules.
* `logout(withDefaults())` adds [logout](https://docs.spring.io/spring-security/reference/servlet/authentication/logout.html): a `POST` to `/logout` ends the session and redirects to `/login?logout`.

Defining our own `SecurityFilterChain` makes Spring Boot back off from its default chain, which requires a login for every URL (with a form or HTTP basic).

## How it works

What happens when an anonymous visitor asks for the admin page, and then logs in:

```mermaid
sequenceDiagram
    actor Browser
    participant Chain as Security filter chain
    participant Users as InMemoryUserDetailsManager
    participant Controller as HelloController

    Browser->>Chain: GET /admin
    Chain-->>Browser: 302 to /login (the request is saved in the session)
    Browser->>Chain: GET /login
    Chain-->>Browser: 200 generated login form with CSRF token
    Browser->>Chain: POST /login (username, password, CSRF token)
    Chain->>Users: load user "admin", check the password
    Users-->>Chain: user with ROLE_ADMIN
    Chain-->>Browser: 302 to the saved request /admin?continue
    Browser->>Chain: GET /admin
    Chain->>Controller: ROLE_ADMIN is allowed
    Controller-->>Browser: 200 admin page
```

The `?continue` on the redirect marks the request as a replay of the one that was saved before the login. Spring Security's [`RequestCache`](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/web/savedrequest/RequestCache.html) uses it to find the saved request again.

## Testing the Security

The test starts the whole application, with MockMvc in front of it instead of a real server. Every request still goes through the real security filter chain, so the test shows what a browser would get, without a port to choose.

```java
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
```

The test names say what each test proves. A few things to notice:

* `formLogin()` posts the username, password and CSRF token the way the generated login form does. `authenticated()` and `unauthenticated()` check whether the login worked.
* `user(...)` runs a request as a user who is already logged in, so the tests of the admin page and the logout don't need to log in first. The user with the role `USER` is the one who gets a 403 on `/admin`.
* `csrf()` adds a valid CSRF token. Without it, a `POST` to `/logout` gets the 403 that a forged request would get. The test of the admin page checks that the logout form contains the `_csrf` field, so the logout button in the browser works.
* `everyOtherPageNeedsALogin` asks for a URL that has no page at all. It still gets the login form, because the last rule covers every URL.
* The test for the saved request uses one `MockHttpSession` for both requests, the way a browser keeps its session cookie. After the login it ends on `/admin?continue`. The logout test also keeps its session, and checks afterwards that the logout invalidated it.

Run the tests with:

```shell
./mvnw test
```

On Windows, use `mvnw test`. The test output ends like this:

```text
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running com.codenotfound.security.SpringSecurityHelloWorldApplicationTests
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.547 s -- in com.codenotfound.security.SpringSecurityHelloWorldApplicationTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

## Run it

Start the application (on Windows, use `mvnw` instead of `./mvnw`):

```shell
./mvnw spring-boot:run
```

Maven compiles the code and starts the application on an embedded Tomcat on port 8080:

```text
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v4.2.1)

2026-12-20T23:04:02.149+01:00  INFO 972 --- [           main] .c.s.SpringSecurityHelloWorldApplication : Starting SpringSecurityHelloWorldApplication using Java 25.0.5.1 with PID 972 (C:\repos\spring-security\spring-security-hello-world\target\classes started by CodeNotFound in C:\repos\spring-security\spring-security-hello-world)
2026-12-20T23:04:02.158+01:00  INFO 972 --- [           main] .c.s.SpringSecurityHelloWorldApplication : No active profile set, falling back to 1 default profile: "default"
2026-12-20T23:04:03.977+01:00  INFO 972 --- [           main] o.s.boot.tomcat.TomcatWebServer          : Tomcat initialized with port 8080 (http)
2026-12-20T23:04:05.113+01:00  INFO 972 --- [           main] o.s.boot.tomcat.TomcatWebServer          : Tomcat started on port 8080 (http) with context path '/'
2026-12-20T23:04:05.122+01:00  INFO 972 --- [           main] .c.s.SpringSecurityHelloWorldApplication : Started SpringSecurityHelloWorldApplication in 3.883 seconds (process running for 4.872)
```

Open a web browser and go to [http://localhost:8080/welcome](http://localhost:8080/welcome). Anyone can read the welcome page and its "Hello World!":

![The welcome page](images/welcome-page.png)

Click **Go to the admin page**. We are not logged in, so Spring Security sends us to `/login`, the login form it generates:

![The login form that Spring Security generates](images/login-page.png)

Log in with the username `admin` and a wrong password. Spring Security sends us back to the form, at `/login?error`:

![The login form after a wrong password](images/login-error.png)

Now log in with `admin` and `s3cr3t`. Spring Security remembered that we asked for the admin page, and sends us there, at `/admin?continue`. The page says hello to the logged-in user, "Hello admin!":

![The admin page after the login](images/admin-page.png)

Click **Log out**. The logout form posts to `/logout` with its CSRF token, Spring Security ends the session and shows the login form again, at `/login?logout`:

![The login form after the logout](images/logged-out.png)

The tests cover what is hard to show in a browser: a user without the role `ADMIN`, who gets a 403 on the admin page, and a logout without a CSRF token.

Stop the application with `Ctrl+C`.

In this tutorial you learned how to secure a Spring Boot web application with Spring Security: a `SecurityFilterChain` bean whose rules open the welcome page, restrict the admin page to the role `ADMIN` and require a login for everything else, form login and logout, a user defined in `application.yml`, and a test that checks the public page, the login, the role and the logout.

Next, follow one request through the filters Spring Security builds from these rules, in the [Spring Security Filter Chain Example](../spring-security-filter-chain/README.md).

If you have a question or something is unclear, [open an issue or start a discussion](https://github.com/code-not-found/spring-security/issues).
