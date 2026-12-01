package oit.is.t3.isdev_t3.controller;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuthController {

  private final ConcurrentHashMap<String, AtomicInteger> displayNumberByUsername = new ConcurrentHashMap<>();

  @GetMapping("/login")
  public String loginPage(HttpSession session, Model model) {
    String role = (String) session.getAttribute("role");
    if (role != null) {
      model.addAttribute("title", role.equals("ADMIN") ? "管理者タイトル画面" : "参加者タイトル画面");
    }
    return "login";
  }

  @PostMapping("/login")
  public String login(@RequestParam String username, HttpSession session) {
    int displayNumber = displayNumberByUsername
        .computeIfAbsent(username, key -> new AtomicInteger())
        .incrementAndGet();

    session.setAttribute("username", username);
    session.setAttribute("role", "admin".equals(username) ? "ADMIN" : "PARTICIPANT");
    session.setAttribute("internalId", session.getId());
    session.setAttribute("displayName", username + " (" + displayNumber + ")");
    return "redirect:/title";
  }
}
