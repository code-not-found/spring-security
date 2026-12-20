package com.codenotfound.security;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HelloController {

  @GetMapping({"/", "/welcome"})
  public String welcome(Model model) {
    model.addAttribute("title", "Spring Security Hello World");
    model.addAttribute("message", "This is the welcome page: anyone can read it.");
    return "hello";
  }

  @GetMapping("/admin")
  public String admin(Model model) {
    model.addAttribute("title", "Spring Security Hello World");
    model.addAttribute("message", "This is the admin page: only a user with the role USER can read it.");
    return "admin";
  }
}
