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
