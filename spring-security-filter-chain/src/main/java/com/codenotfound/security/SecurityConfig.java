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
