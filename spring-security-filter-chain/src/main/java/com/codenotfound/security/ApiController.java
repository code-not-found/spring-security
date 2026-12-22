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
