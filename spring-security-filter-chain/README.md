# Spring Security Filter Chain Example

This example builds a [Spring Boot](https://spring.io/projects/spring-boot) REST API and follows one request through the API's servlet filters to the controller. [Spring Security](https://spring.io/projects/spring-security) hooks its own security filter chain into those filters. The example prints the security filters that our application runs, shows which filter turns a request away with a 401 or a 403, and adds a filter of our own that logs who is calling.

## What You Will Build

A REST API with three endpoints: `/api/public` for everyone, `/api/me` that returns the logged-in user, and `/api/admin` for the role `ADMIN`. Two users, `user` and `admin`, log in with [HTTP Basic authentication](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/basic.html). Two Spring Boot test classes check the filters of the chain in their order, the requests that pass, and the ones that get a 401 or a 403, with their JSON body.

## What You Need

* About 15 minutes
* A favourite text editor or IDE
* A JDK 25, or a JDK 17 or later if you change the `java.version` property in the `pom.xml`
* Nothing else: the Maven wrapper downloads Maven, and the tests start the server they need. To try the API by hand you use `curl`, which comes with Windows 10 and later, macOS and most Linux distributions.

> [!TIP]
> Looking for more Spring Security tutorials? See the [overview](../README.md).

## What is the Security Filter Chain?

Every request to a Spring web application passes through a chain of servlet filters before it reaches a controller. Spring Security adds **one filter to that chain, which runs a chain of its own**: the servlet container calls a [`DelegatingFilterProxy`](https://docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-delegatingfilterproxy), which hands the request to a Spring bean, the [`FilterChainProxy`](https://docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-filterchainproxy).

The proxy is there because the servlet container manages its filters itself and doesn't know the Spring application context: the proxy is a plain servlet filter that the container can call, and it finds the bean in that context. The `FilterChainProxy` picks the first [`SecurityFilterChain`](https://docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-securityfilterchain) that matches the request, and runs its filters one after the other.

The core idea: those security filters ask every request two questions before any controller code runs.

```mermaid
flowchart TB
    Request(["request"]) --> Who
    subgraph Security["Spring Security, in front of the application"]
        direction TB
        Who{"Who are you?<br/>authentication"} -- "a user, or anonymous" --> May{"May you do this?<br/>authorization"}
    end
    Who -- "wrong password" --> E401["401 Unauthorized"]
    May -- "no, not logged in" --> E401
    May -- "yes" --> Controller["Controller<br/>knows the current user"]
    May -- "no, logged in" --> E403["403 Forbidden"]
```

Each filter does one job. One reads the username and password from the request, one puts an anonymous user in place when nobody logged in, one checks the rules, and one turns a "no" into a 401 or a 403. The order matters: a filter can only use what the filters before it did.

The filters that authenticate a user put the result in the [`SecurityContextHolder`](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html#servlet-authentication-securitycontextholder), which keeps it for the thread that handles the request. That is where everything after them finds **the current user**: the other filters, our own filter and the controller.

Put together, with four of the filters that our API will run:

```mermaid
flowchart TB
    Request(["HTTP request"]) --> Servlet
    subgraph Servlet["Servlet filter chain"]
        direction TB
        Other["other servlet filters"] --> Proxy["DelegatingFilterProxy"]
    end
    Proxy -- "hands the request to a Spring bean" --> FCP["FilterChainProxy"]
    FCP -- "picks the first chain that matches" --> SFC
    subgraph SFC["SecurityFilterChain"]
        direction TB
        Basic["BasicAuthenticationFilter<br/>reads the username and password"]
        Anon["AnonymousAuthenticationFilter<br/>anonymousUser when nobody logged in"]
        ETF["ExceptionTranslationFilter<br/>turns a no into a 401 or a 403"]
        Authz["AuthorizationFilter<br/>checks the rules"]
        Basic --> Anon --> ETF --> Authz
    end
    Authz -- "the rest of the servlet chain" --> Controller["Controller"]
    Basic -. "stores the user" .-> Holder[("SecurityContextHolder")]
    Anon -. "stores anonymousUser" .-> Holder
    Holder -. "the current user" .-> Authz
    Holder -. "the current user" .-> Controller
```

In the rest of this tutorial, we build an API with three endpoints, print its chain, and follow a request through it.

## General Project Overview

Tools used:

* Spring Boot 4.2
* Spring Security 7.2 (managed by Spring Boot)
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

We build the following project:

```text
spring-security-filter-chain
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound/security
    │   │   ├── ApiController.java
    │   │   ├── CurrentUserLoggingFilter.java
    │   │   ├── SecurityConfig.java
    │   │   └── SpringSecurityFilterChainApplication.java
    │   └── resources
    │       └── application.yml
    └── test/java/com/codenotfound/security
        ├── ErrorResponseTests.java
        └── SpringSecurityFilterChainApplicationTests.java
```

## Maven Setup

We build the project with [Maven](https://maven.apache.org/). Maven reads the `pom.xml` and downloads every dependency it lists, such as Spring Boot and Spring Security, together with the libraries those depend on.

The project contains the Maven wrapper, so there is nothing to install: `./mvnw` (`mvnw` on Windows) downloads Maven 3.10 on first use. Maven uses the Java installation in `JAVA_HOME` or on the `PATH`. That must be a JDK: a JRE can run Maven, but it has no compiler to build the project.

> [!NOTE]
> Spring Boot 4 runs on Java 17 and higher. To build with an older JDK, change the `java.version` property in the `pom.xml`.

The quickest way to create the project is this [pre-filled Spring Initializr link](https://start.spring.io/#!type=maven-project&language=java&platformVersion=4.2.1&packaging=jar&jvmVersion=25&groupId=com.codenotfound&artifactId=spring-security-filter-chain&name=spring-security-filter-chain&description=Spring%20Security%20Filter%20Chain%20Example&packageName=com.codenotfound.security&dependencies=web,security). It generates the `pom.xml` below, with two changes: we removed the empty `<url/>`, `<licenses>`, `<developers>` and `<scm>` elements, and we excluded Mockito from the two test starters:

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
  <artifactId>spring-security-filter-chain</artifactId>
  <version>0.0.1-SNAPSHOT</version>
  <name>spring-security-filter-chain</name>
  <description>Spring Security Filter Chain Example</description>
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
      <artifactId>spring-boot-starter-webmvc</artifactId>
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

* `spring-boot-starter-security` brings Spring Security 7.2 and Spring Boot's auto-configuration for it.
* `spring-boot-starter-webmvc` brings Spring MVC, an embedded Tomcat, and `spring-boot-starter-jackson`, which turns the records our controller returns into JSON.
* `spring-boot-starter-security-test` brings Spring Security's test support, such as `httpBasic()`, which adds an `Authorization` header to a test request.
* `spring-boot-starter-webmvc-test` brings `MockMvc`, and through `spring-boot-starter-test` JUnit, AssertJ, Hamcrest and JsonPath.
* No test uses Mockito, so we exclude it from both test starters. Mockito would otherwise attach an agent to the test JVM, and the JDK warns about that.

## Spring Boot Setup

A Spring Boot application starts from a class annotated with [`@SpringBootApplication`](https://docs.spring.io/spring-boot/api/java/org/springframework/boot/autoconfigure/SpringBootApplication.html):

```java
package com.codenotfound.security;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SpringSecurityFilterChainApplication {

  public static void main(String[] args) {
    SpringApplication.run(SpringSecurityFilterChainApplication.class, args);
  }
}
```

The starters in our `pom.xml` put Spring Security, Spring MVC and Jackson on the classpath. Spring Boot sees them there and configures each one for us:

| Bean created by Spring Boot | Used by | Configured by |
| --- | --- | --- |
| `springSecurityFilterChain`, the [`FilterChainProxy`](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/web/FilterChainProxy.html) that holds all [`SecurityFilterChain`](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/web/SecurityFilterChain.html) beans (`ServletWebSecurityAutoConfiguration`) | The servlet container, through a `DelegatingFilterProxy` that `SecurityFilterAutoConfiguration` registers for every request | The `SecurityFilterChain` bean in `SecurityConfig` |
| A `BasicErrorController` at `/error` (`ErrorMvcAutoConfiguration`) | The servlet container: after a 401 or a 403 it forwards the request to `/error`, which writes the JSON error body | The defaults |
| A JSON mapper (`JacksonAutoConfiguration`) | Spring MVC, to write the records `ApiController` returns | The defaults |

In the [hello world example](../spring-security-hello-world/README.md#spring-boot-setup), Spring Boot created the user from the `spring.security.user.*` properties. This time it doesn't create one: the `SecurityConfig` class we write in the next section defines an `InMemoryUserDetailsManager` bean that takes its place, so there is no generated password in the log.

The only configuration we write is `application.yml`:

```yaml
logging:
  level:
    root: WARN
    com.codenotfound: INFO
    org.springframework.boot.tomcat.TomcatWebServer: INFO
    org.springframework.security.web.DefaultSecurityFilterChain: DEBUG
```

* `logging.level.*` keeps the console quiet: warnings for everything, info for our own package, which includes the log line of our filter, and for `TomcatWebServer`, which logs the port it listens on.
* `org.springframework.security.web.DefaultSecurityFilterChain: DEBUG` [prints the filters](https://docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-print-filters) of every chain at startup. That line is the answer to "which filters does my application run?", and we read it in [Run it](#run-it).

## Secure the API

`SecurityConfig` describes the chain we want: the rules, how a caller logs in, where our own filter goes, and the users:

```java
package com.codenotfound.security;

import static org.springframework.security.config.Customizer.withDefaults;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

@Configuration
public class SecurityConfig {

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) {
    http.authorizeHttpRequests(requests -> requests
        .requestMatchers("/api/public", "/error").permitAll()
        .requestMatchers("/api/admin").hasRole("ADMIN")
        .anyRequest().authenticated())
        .httpBasic(withDefaults())
        .addFilterAfter(new CurrentUserLoggingFilter(), AnonymousAuthenticationFilter.class);
    return http.build();
  }

  @Bean
  InMemoryUserDetailsManager userDetailsManager() {
    return new InMemoryUserDetailsManager(
        User.withUsername("user").password("{noop}p4ssw0rd").roles("USER").build(),
        User.withUsername("admin").password("{noop}s3cr3t").roles("ADMIN").build());
  }
}
```

Spring Boot picks this chain up without any extra wiring. `@SpringBootApplication` scans its own package, so it finds `SecurityConfig` and registers both beans. Spring Security puts every `SecurityFilterChain` bean into the `FilterChainProxy`. And Spring Boot's own default chain, which asks for a login on every URL, is only created when there is no `SecurityFilterChain` bean: ours [takes its place](https://docs.spring.io/spring-boot/reference/web/spring-security.html#web.security.spring-mvc).

Every call on `HttpSecurity` adds or configures filters:

* `authorizeHttpRequests(...)` adds the [`AuthorizationFilter`](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/web/access/intercept/AuthorizationFilter.html), the last filter of the chain. It checks the rules in order: `/api/public` and `/error` are open, `/api/admin` needs the role `ADMIN`, and every other URL needs a logged-in user. `/error` is where Spring Boot writes the JSON body of an error response. This is not a redirect: Tomcat forwards the request there inside the server, and the caller gets one response, with the 401 or the 403. `/error` must be open for callers who aren't logged in: the chain runs again for the forward, and without the rule it would say no a second time, which leaves the 401 without its JSON body. A 403 doesn't need the rule: that caller is still logged in during the forward.
* `httpBasic(...)` adds the [`BasicAuthenticationFilter`](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/web/authentication/www/BasicAuthenticationFilter.html), which reads the username and password from the `Authorization` header of every request. When nobody is logged in and a rule says no, it answers with a 401 and a `WWW-Authenticate: Basic` header. `withDefaults()` keeps the default settings; to change one, such as the realm name, pass a lambda instead: `httpBasic(basic -> basic.realmName("My API"))`.
* `addFilterAfter(...)` puts our `CurrentUserLoggingFilter` right after the [`AnonymousAuthenticationFilter`](https://docs.spring.io/spring-security/reference/servlet/authentication/anonymous.html#anonymous-overview). [`addFilterBefore` and `addFilterAt`](https://docs.spring.io/spring-security/reference/servlet/architecture.html#adding-custom-filter) place a filter the same way.
* The other filters, such as the [`CsrfFilter`](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/web/csrf/CsrfFilter.html), the `LogoutFilter` and the `ExceptionTranslationFilter`, are already there when we get `HttpSecurity`: the bean that Spring Security injects into `securityFilterChain(...)` has already called `csrf()`, `logout()`, `exceptionHandling()` and a few more, in [`HttpSecurityConfiguration`](https://github.com/spring-projects/spring-security/blob/7.2.1/config/src/main/java/org/springframework/security/config/annotation/web/configuration/HttpSecurityConfiguration.java#L114-L144). The reference docs only hint at this, in [Hello Web Security Java Configuration](https://docs.spring.io/spring-security/reference/servlet/configuration/java.html#jc-hello-wsca), so we check it ourselves: the chain we print in [Run it](#run-it) shows them all.

The [`InMemoryUserDetailsManager`](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/provisioning/InMemoryUserDetailsManager.html) holds two users: `user` with the role `USER`, and `admin` with the role `ADMIN`. The `BasicAuthenticationFilter` looks them up to check the password.

> [!WARNING]
> `{noop}` means the passwords are stored as plain text, and they sit in the code. That is fine for a tutorial and for a local demo. In a real application the users come from a database or an identity provider, with hashed passwords. HTTP Basic sends the password with every request, so outside your own machine it needs HTTPS.

## Add a Filter of Our Own

To show how a custom filter fits into the chain, we add `CurrentUserLoggingFilter`. It logs every request that reaches it, with the user and the authorities:

```java
package com.codenotfound.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class CurrentUserLoggingFilter extends OncePerRequestFilter {

  private static final Logger LOGGER = LoggerFactory.getLogger(CurrentUserLoggingFilter.class);

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
      FilterChain filterChain) throws ServletException, IOException {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    List<String> authorities = authentication.getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .toList();
    LOGGER.info("{} {} by {} {}", request.getMethod(), request.getRequestURI(),
        authentication.getName(), authorities);
    filterChain.doFilter(request, response);
  }
}
```

What to notice:

* It extends [`OncePerRequestFilter`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/filter/OncePerRequestFilter.html), which runs it once per request. When the servlet container forwards a 401 or a 403 to `/error` and the chain runs again, our filter doesn't run a second time.
* It reads the user from the `SecurityContextHolder`. That works anywhere on the thread that handles the request, after the filter that logged the user in: in a filter, a service or a controller.
* It runs after the `AnonymousAuthenticationFilter`, so `getAuthentication()` is never `null`: a caller who didn't log in is `anonymousUser`, with the authority `ROLE_ANONYMOUS`. A filter in front of the chain, or before `BasicAuthenticationFilter`, would not see the user at all.
* `filterChain.doFilter(...)` passes the request on to the next filter. A filter that leaves it out ends the request there.
* It is **not a Spring bean**: `SecurityConfig` creates it with `new`. Spring Boot registers every `Filter` bean with the servlet container as well, after the security chain. A plain `Filter` would then run twice for one request: once in the security chain, and once after it. `OncePerRequestFilter` skips that second run, but with `new` there is none to skip. When the filter must be a bean, the reference docs show the way out: [a disabled `FilterRegistrationBean`](https://docs.spring.io/spring-security/reference/servlet/architecture.html#_declaring_your_filter_as_a_bean).

## Get the Current User

`ApiController` gets the current user in the two ways Spring MVC offers, next to the `SecurityContextHolder` in our filter:

```java
package com.codenotfound.security;

import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ApiController {

  @GetMapping("/public")
  public Greeting publicGreeting(@AuthenticationPrincipal UserDetails user) {
    String name = user == null ? "World" : user.getUsername();
    return new Greeting("Hello " + name + "!");
  }

  @GetMapping("/me")
  public CurrentUser me(Authentication authentication) {
    List<String> authorities = authentication.getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .toList();
    return new CurrentUser(authentication.getName(), authorities);
  }

  @GetMapping("/admin")
  public Greeting adminGreeting(@AuthenticationPrincipal UserDetails admin) {
    return new Greeting("Hello " + admin.getUsername() + "!");
  }

  public record Greeting(String message) {
  }

  public record CurrentUser(String name, List<String> authorities) {
  }
}
```

* **An `Authentication` parameter**, in `me(...)`, gets the whole [`Authentication`](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/core/Authentication.html): the name, the authorities and the principal. Spring MVC takes it from the `SecurityContextHolder`.
* **[`@AuthenticationPrincipal`](https://docs.spring.io/spring-security/reference/servlet/integrations/mvc.html#mvc-authentication-principal)** gets only the principal, `Authentication.getPrincipal()`, as the type of the parameter. For our users that is a `UserDetails`. For an anonymous caller the principal is the `String` `anonymousUser`, which is no `UserDetails`, so the parameter is `null`. That is why `publicGreeting(...)` checks for `null`, and why `adminGreeting(...)` doesn't need to: the rules let only `admin` through.
* `/api/me` returns the authorities as they are. Besides `ROLE_USER` there is `FACTOR_PASSWORD`: since Spring Security 7.0, a login with a password adds a [`FactorGrantedAuthority`](https://docs.spring.io/spring-security/reference/servlet/authentication/mfa.html#_factorgrantedauthority) that says how the user logged in. It is the base of multi-factor authentication, and it doesn't change what `hasRole("ADMIN")` checks.

## How it works

What happens when `curl` asks for `/api/me` or `/api/admin`, with the right password, a wrong one, or none at all:

```mermaid
%%{init: {"sequence": {"width": 110, "actorMargin": 15}}}%%
sequenceDiagram
    actor Client as curl
    participant Chain as FilterChain<br/>Proxy
    participant Basic as Basic<br/>Authentication<br/>Filter
    participant Anon as Anonymous<br/>Authentication<br/>Filter
    participant Ours as CurrentUser<br/>Logging<br/>Filter
    participant ETF as Exception<br/>Translation<br/>Filter
    participant Authz as Authorization<br/>Filter
    participant Api as Api<br/>Controller

    Client->>Chain: GET /api/me<br/>or /api/admin,<br/>through the<br/>DelegatingFilterProxy
    Chain->>Basic: filters 1 to 6,<br/>then filter 7
    break wrong password
        Basic-->>Client: 401, no other filter runs
    end
    alt right password
        Basic->>Basic: store user,<br/>ROLE_USER and<br/>FACTOR_PASSWORD<br/>in the Security<br/>ContextHolder
    else no Authorization header
        Basic->>Basic: nothing to do
    end
    Basic->>Anon: filters 8 and 9,<br/>then filter 10
    Anon->>Anon: nobody logged in?<br/>Then anonymousUser<br/>with ROLE_ANONYMOUS
    Anon->>Ours: filter 11
    Ours->>Ours: read the<br/>Security<br/>ContextHolder,<br/>log the user
    Ours->>ETF: filter 12
    ETF->>Authz: filter 13,<br/>in a try block
    alt anonymousUser
        Authz-->>ETF: Authorization<br/>Denied<br/>Exception
        ETF-->>Client: 401 from the BasicAuthenticationEntryPoint
    else user, but on /api/admin
        Authz-->>ETF: Authorization<br/>Denied<br/>Exception
        ETF-->>Client: 403 from the AccessDeniedHandlerImpl
    else the rule is met
        Authz->>Api: me(...) or<br/>adminGreeting(...)
        Api-->>Client: 200 with the JSON
    end
```

Two filters can say no to a `GET` request, and they say it differently:

* **A wrong password** stops the request at the `BasicAuthenticationFilter`, with a 401. The rules don't matter, not even for `/api/public`, and our filter never logs the request.
* **The rules** say no in the `AuthorizationFilter`, which throws an `AuthorizationDeniedException`. The [`ExceptionTranslationFilter`](https://docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-exceptiontranslationfilter) right before it catches the exception and decides: a caller who isn't logged in gets a 401, a logged-in caller gets a 403.

> [!NOTE]
> Our API only has `GET` endpoints. A `POST`, `PUT` or `DELETE` would get a 403 from a third filter, the `CsrfFilter`, even with the right password: it wants a CSRF token, and our API doesn't hand one out. If only programs such as `curl` call your API, and no browser, you can switch the protection off with `.csrf(csrf -> csrf.disable())`. If a browser calls it too, keep it on: see [Cross Site Request Forgery](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html).

## Testing the Security

`SpringSecurityFilterChainApplicationTests` starts the whole application, with MockMvc in front of it instead of a real server. Every request still goes through the real security filter chain, and `httpBasic(...)` sends a real `Authorization` header, so the `BasicAuthenticationFilter` checks the password just as it does for `curl`. The [`OutputCaptureExtension`](https://docs.spring.io/spring-boot/api/java/org/springframework/boot/test/system/OutputCaptureExtension.html) captures the log, so a test can check what our filter logged, or that it logged nothing.

```java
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
    mockMvc.perform(get("/api/public").with(httpBasic("user", "p4ssw0rd")))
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
    mockMvc.perform(get("/api/me").with(httpBasic("user", "p4ssw0rd")))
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
    mockMvc.perform(get("/api/admin").with(httpBasic("user", "p4ssw0rd")))
        .andExpect(status().isForbidden());

    assertThat(output).contains("GET /api/admin by user [ROLE_USER, FACTOR_PASSWORD]");
  }

  @Test
  void postWithoutACsrfTokenIsForbidden(CapturedOutput output) throws Exception {
    mockMvc.perform(post("/api/me").with(httpBasic("user", "p4ssw0rd")))
        .andExpect(status().isForbidden());

    assertThat(output).doesNotContain("POST /api/me by");
  }
}
```

The tests prove each step of the diagram:

* `chainRunsOurFilterAfterAnonymousAuthenticationFilter` reads the filters from the `FilterChainProxy` bean, and checks all 13 in their order, with ours in the 11th place. If a Spring Security upgrade changes the chain, this test tells you.
* `publicGreetsTheWorldWhenAnonymous` and `publicGreetsTheUserWhoSendsCredentials` check that `@AuthenticationPrincipal` gives `null` for an anonymous caller, and the user when there is one.
* `publicRejectsAWrongPassword` and `meWithAWrongPasswordIsUnauthorized` check the 401 of the `BasicAuthenticationFilter`, and that the request never reached our filter.
* `meReturnsTheCurrentUser` checks the user and both authorities, and that our filter logged the request exactly once.
* `meWithoutCredentialsIsUnauthorized` checks the 401 with its `WWW-Authenticate` header, after our filter saw `anonymousUser`.
* `adminGreetsTheAdmin` and `adminIsForbiddenForAUser` check the role rule: a 200 for `admin`, a 403 for `user`.
* `postWithoutACsrfTokenIsForbidden` checks that a `POST` gets a 403 even with the right password, and that it never reached our filter: the `CsrfFilter` stopped it first.

MockMvc doesn't forward to `/error`, so the 401 and the 403 have no body in these tests. `ErrorResponseTests` checks the body: it starts the application on a real Tomcat, on a free port, and calls it with a [`RestTestClient`](https://docs.spring.io/spring-framework/reference/testing/resttestclient.html):

```java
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
```

`unauthorizedHasAJsonBody` fails when you take `/error` out of the rules in `SecurityConfig`. `forbiddenHasAJsonBody` checks the body of the 403.

Run the tests:

```shell
./mvnw test
```

On Windows, use `mvnw test`. The output ends like this, with the 10 tests of the second class and the total of 12:

```text
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.672 s -- in com.codenotfound.security.SpringSecurityFilterChainApplicationTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0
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

Maven compiles the code and starts the application on an embedded Tomcat on port 8080. The `DEBUG` line lists the filters of our chain, in the order they run, with `CurrentUserLoggingFilter` after `AnonymousAuthenticationFilter`:

```text
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v4.2.1)

2026-12-22T10:13:22.776+01:00  INFO 14456 --- [           main] c.s.SpringSecurityFilterChainApplication : Starting SpringSecurityFilterChainApplication using Java 25.0.5.1 with PID 14456 (C:\repos\spring-security\spring-security-filter-chain\target\classes started by CodeNotFound in C:\repos\spring-security\spring-security-filter-chain)
2026-12-22T10:13:22.781+01:00  INFO 14456 --- [           main] c.s.SpringSecurityFilterChainApplication : No active profile set, falling back to 1 default profile: "default"
2026-12-22T10:13:23.899+01:00  INFO 14456 --- [           main] o.s.boot.tomcat.TomcatWebServer          : Tomcat initialized with port 8080 (http)
2026-12-22T10:13:24.307+01:00 DEBUG 14456 --- [           main] o.s.s.web.DefaultSecurityFilterChain     : Will secure any request with filters: DisableEncodeUrlFilter, WebAsyncManagerIntegrationFilter, SecurityContextHolderFilter, HeaderWriterFilter, CsrfFilter, LogoutFilter, BasicAuthenticationFilter, RequestCacheAwareFilter, SecurityContextHolderAwareRequestFilter, AnonymousAuthenticationFilter, CurrentUserLoggingFilter, ExceptionTranslationFilter, AuthorizationFilter
2026-12-22T10:13:24.615+01:00  INFO 14456 --- [           main] o.s.boot.tomcat.TomcatWebServer          : Tomcat started on port 8080 (http) with context path '/'
2026-12-22T10:13:24.620+01:00  INFO 14456 --- [           main] c.s.SpringSecurityFilterChainApplication : Started SpringSecurityFilterChainApplication in 2.407 seconds (process running for 2.852)
```

Open a second terminal. In Windows PowerShell, type `curl.exe` instead of `curl`: there `curl` is a different command.

The public endpoint greets everyone, and the user when they log in:

```shell
curl http://localhost:8080/api/public
curl -u user:p4ssw0rd http://localhost:8080/api/public
```

```text
{"message":"Hello World!"}
{"message":"Hello user!"}
```

`/api/me` returns the logged-in user, and `/api/admin` greets the admin:

```shell
curl -u user:p4ssw0rd http://localhost:8080/api/me
curl -u admin:s3cr3t http://localhost:8080/api/admin
```

```text
{"name":"user","authorities":["ROLE_USER","FACTOR_PASSWORD"]}
{"message":"Hello admin!"}
```

Without a password, `/api/me` gets a 401. The `-i` option shows the response headers:

```shell
curl -i http://localhost:8080/api/me
```

```text
HTTP/1.1 401 
Set-Cookie: JSESSIONID=C2D48E9035865711257F8C6CC04B6E1D; Path=/; HttpOnly
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/json
Transfer-Encoding: chunked
Date: Tue, 22 Dec 2026 09:13:27 GMT

{"timestamp":"2026-12-22T09:13:27.104Z","status":401,"error":"Unauthorized","path":"/api/me"}
```

* `WWW-Authenticate: Basic` comes from the `BasicAuthenticationEntryPoint`: it tells the client to log in with HTTP Basic.
* The `JSESSIONID` cookie comes from the `ExceptionTranslationFilter`: before it sends the 401, it saves the request in a new session, so that a login form could send the user back to it, as `?continue` did in the hello world example. An API with HTTP Basic doesn't need that; a later tutorial on sessions turns it off.
* The `X-...` and `Cache-Control` headers come from the `HeaderWriterFilter`, on every response.
* The JSON body comes from the `BasicErrorController`, after the forward to `/error`.

`user` is logged in but has no role `ADMIN`, so `/api/admin` gets a 403:

```shell
curl -i -u user:p4ssw0rd http://localhost:8080/api/admin
```

```text
HTTP/1.1 403 
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/json
Transfer-Encoding: chunked
Date: Tue, 22 Dec 2026 09:13:27 GMT

{"timestamp":"2026-12-22T09:13:27.441Z","status":403,"error":"Forbidden","path":"/api/admin"}
```

A wrong password gets a 401, even on the public endpoint:

```shell
curl -i -u user:wrong http://localhost:8080/api/public
```

```text
HTTP/1.1 401 
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/json
Transfer-Encoding: chunked
Date: Tue, 22 Dec 2026 09:13:27 GMT

{"timestamp":"2026-12-22T09:13:27.623Z","status":401,"error":"Unauthorized","path":"/api/public"}
```

Back in the first terminal, our filter logged every request that reached it:

```text
2026-12-22T10:13:26.279+01:00  INFO 14456 --- [nio-8080-exec-1] c.c.security.CurrentUserLoggingFilter    : GET /api/public by anonymousUser [ROLE_ANONYMOUS]
2026-12-22T10:13:26.631+01:00  INFO 14456 --- [nio-8080-exec-2] c.c.security.CurrentUserLoggingFilter    : GET /api/public by user [ROLE_USER, FACTOR_PASSWORD]
2026-12-22T10:13:26.828+01:00  INFO 14456 --- [nio-8080-exec-4] c.c.security.CurrentUserLoggingFilter    : GET /api/me by user [ROLE_USER, FACTOR_PASSWORD]
2026-12-22T10:13:26.991+01:00  INFO 14456 --- [nio-8080-exec-6] c.c.security.CurrentUserLoggingFilter    : GET /api/admin by admin [ROLE_ADMIN, FACTOR_PASSWORD]
2026-12-22T10:13:27.072+01:00  INFO 14456 --- [nio-8080-exec-8] c.c.security.CurrentUserLoggingFilter    : GET /api/me by anonymousUser [ROLE_ANONYMOUS]
2026-12-22T10:13:27.438+01:00  INFO 14456 --- [nio-8080-exec-2] c.c.security.CurrentUserLoggingFilter    : GET /api/admin by user [ROLE_USER, FACTOR_PASSWORD]
```

Six of the seven requests are there, the 401 and the 403 included: they reached our filter before the `AuthorizationFilter` said no. The request with the wrong password is missing: the `BasicAuthenticationFilter` stopped it first.

### Follow one request in the log

Stop the application with `Ctrl+C`, and start it again with Spring Security's [logging](https://docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-logging) at `TRACE`. The quotes keep PowerShell from splitting the argument:

```shell
./mvnw spring-boot:run "-Dspring-boot.run.arguments=--logging.level.org.springframework.security=TRACE"
```

Then send one request without a password:

```shell
curl http://localhost:8080/api/me
```

The log now shows every filter the request passes, numbered. This is an excerpt: we left out the line that names the matching chain, the stack trace of the `AuthorizationDeniedException`, and the second run of the chain for the forward to `/error`:

```text
2026-12-22T10:13:48.585+01:00 DEBUG 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Securing GET /api/me
2026-12-22T10:13:48.585+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Invoking DisableEncodeUrlFilter (1/13)
2026-12-22T10:13:48.586+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Invoking WebAsyncManagerIntegrationFilter (2/13)
2026-12-22T10:13:48.588+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Invoking SecurityContextHolderFilter (3/13)
2026-12-22T10:13:48.590+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Invoking HeaderWriterFilter (4/13)
2026-12-22T10:13:48.591+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Invoking CsrfFilter (5/13)
2026-12-22T10:13:48.594+01:00 TRACE 17404 --- [nio-8080-exec-1] s.s.w.c.CsrfTokenRequestAttributeHandler : Wrote a CSRF token to the following request attributes: [_csrf, org.springframework.security.web.csrf.CsrfToken]
2026-12-22T10:13:48.594+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.csrf.CsrfFilter         : Did not protect against CSRF since request did not match IsNotHttpMethod [TRACE, HEAD, GET, OPTIONS]
2026-12-22T10:13:48.594+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Invoking LogoutFilter (6/13)
2026-12-22T10:13:48.594+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.s.w.a.logout.LogoutFilter            : Did not match request to PathPattern [POST /logout]
2026-12-22T10:13:48.594+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Invoking BasicAuthenticationFilter (7/13)
2026-12-22T10:13:48.595+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.s.w.a.www.BasicAuthenticationFilter  : Did not process authentication request since failed to find username and password in Basic Authorization header
2026-12-22T10:13:48.595+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Invoking RequestCacheAwareFilter (8/13)
2026-12-22T10:13:48.595+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.s.w.s.HttpSessionRequestCache        : matchingRequestParameterName is required for getMatchingRequest to lookup a value, but not provided
2026-12-22T10:13:48.595+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Invoking SecurityContextHolderAwareRequestFilter (9/13)
2026-12-22T10:13:48.596+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Invoking AnonymousAuthenticationFilter (10/13)
2026-12-22T10:13:48.596+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Invoking CurrentUserLoggingFilter (11/13)
2026-12-22T10:13:48.597+01:00 TRACE 17404 --- [nio-8080-exec-1] w.c.HttpSessionSecurityContextRepository : No HttpSession currently exists
2026-12-22T10:13:48.597+01:00 TRACE 17404 --- [nio-8080-exec-1] .s.s.w.c.SupplierDeferredSecurityContext : Created SecurityContextImpl [Null authentication]
2026-12-22T10:13:48.597+01:00 TRACE 17404 --- [nio-8080-exec-1] .s.s.w.c.SupplierDeferredSecurityContext : Created SecurityContextImpl [Null authentication]
2026-12-22T10:13:48.598+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.s.w.a.AnonymousAuthenticationFilter  : Set SecurityContextHolder to AnonymousAuthenticationToken [Principal=anonymousUser, Credentials=[PROTECTED], Authenticated=true, Details=WebAuthenticationDetails [RemoteIpAddress=0:0:0:0:0:0:0:1, SessionId=null], Granted Authorities=[ROLE_ANONYMOUS]]
2026-12-22T10:13:48.598+01:00  INFO 17404 --- [nio-8080-exec-1] c.c.security.CurrentUserLoggingFilter    : GET /api/me by anonymousUser [ROLE_ANONYMOUS]
2026-12-22T10:13:48.599+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Invoking ExceptionTranslationFilter (12/13)
2026-12-22T10:13:48.599+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.security.web.FilterChainProxy        : Invoking AuthorizationFilter (13/13)
2026-12-22T10:13:48.599+01:00 TRACE 17404 --- [nio-8080-exec-1] estMatcherDelegatingAuthorizationManager : Authorizing GET /api/me
2026-12-22T10:13:48.600+01:00 TRACE 17404 --- [nio-8080-exec-1] estMatcherDelegatingAuthorizationManager : Checking authorization on GET /api/me using org.springframework.security.authorization.AuthenticatedAuthorizationManager@450010aa
2026-12-22T10:13:48.600+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.s.w.a.ExceptionTranslationFilter     : Sending AnonymousAuthenticationToken [Principal=anonymousUser, Credentials=[PROTECTED], Authenticated=true, Details=WebAuthenticationDetails [RemoteIpAddress=0:0:0:0:0:0:0:1, SessionId=null], Granted Authorities=[ROLE_ANONYMOUS]] to authentication entry point since access is denied
org.springframework.security.authorization.AuthorizationDeniedException: Access Denied
2026-12-22T10:13:48.620+01:00 DEBUG 17404 --- [nio-8080-exec-1] o.s.s.w.s.HttpSessionRequestCache        : Saved request http://localhost:8080/api/me?continue to session
2026-12-22T10:13:48.620+01:00 DEBUG 17404 --- [nio-8080-exec-1] s.w.a.DelegatingAuthenticationEntryPoint : Trying to match using RequestHeaderRequestMatcher [expectedHeaderName=X-Requested-With, expectedHeaderValue=XMLHttpRequest]
2026-12-22T10:13:48.620+01:00 DEBUG 17404 --- [nio-8080-exec-1] s.w.a.DelegatingAuthenticationEntryPoint : No match found. Using default entry point org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint@b8eb56f
2026-12-22T10:13:48.620+01:00 TRACE 17404 --- [nio-8080-exec-1] o.s.s.w.header.writers.HstsHeaderWriter  : Not injecting HSTS header since it did not match request to [Is Secure]
```

Read it from the top, and you follow the diagram:

* `BasicAuthenticationFilter (7/13)` finds no `Authorization` header and lets the request pass.
* `AnonymousAuthenticationFilter (10/13)` logs its line only after `CurrentUserLoggingFilter (11/13)` starts: Spring Security creates the security context when something first reads it, and our filter is the first.
* `AuthorizationFilter (13/13)` checks the rule for `/api/me`, `authenticated()`, and says no.
* The `ExceptionTranslationFilter` sends the anonymous user to the entry point, after it saved the request in the session: that is the `JSESSIONID` cookie. The `BasicAuthenticationEntryPoint` answers with the 401.

When a request gets a 401 or a 403 you didn't expect, this log tells you which filter said no.

The tests check the same requests, and a `POST` without a CSRF token, which we didn't send here. They also check the exact place of our filter in the chain, so an upgrade that moves it fails the build. Stop the application with `Ctrl+C`.

In this tutorial you learned how a request travels through the Spring Security filter chain: how to print the chain your application runs and follow one request through it in the log, which filter sends a 401 and which a 403, how to add a filter of your own in the right place, and how to get the current user with an `Authentication` parameter, `@AuthenticationPrincipal` and the `SecurityContextHolder`, with a test for each of them.

If you have a question or something is unclear, [open an issue or start a discussion](https://github.com/code-not-found/spring-security/issues).
