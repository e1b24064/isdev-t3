package oit.is.t3.isdev_t3.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuthController {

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
    session.setAttribute("username", username);
    session.setAttribute("role", "admin".equals(username) ? "ADMIN" : "PARTICIPANT");
    session.setAttribute("internalId", session.getId());
    session.setAttribute("displayName", username);
    return "redirect:/title";
  }

  @PostMapping("/logout")
  public String logout(HttpSession session) {
    // 認証情報だけでなく、この利用者のセッション全体を無効化する。
    session.invalidate();
    return "redirect:/login";
  }
}
