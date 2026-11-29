package oit.is.t3.isdev_t3.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import oit.is.t3.isdev_t3.service.QuizResultService;

@Controller
public class QuizResultController {

  private final QuizResultService quizResultService;

  public QuizResultController(QuizResultService quizResultService) {
    this.quizResultService = quizResultService;
  }

  @GetMapping("/quiz/result")
  public String individualResult(HttpSession session, Model model) {
    if (session.getAttribute("role") == null) {
      return "redirect:/login";
    }
    if (!quizResultService.isIndividualFinished()) {
      return "redirect:/quiz";
    }
    model.addAttribute("mode", "INDIVIDUAL");
    model.addAttribute("ranking", quizResultService.individualRanking());
    return "result";
  }

  @GetMapping("/quiz/team/{roomId}/result")
  public String teamResult(@PathVariable long roomId, HttpSession session, Model model) {
    if (session.getAttribute("role") == null) {
      return "redirect:/login";
    }
    if (!quizResultService.isTeamFinished(roomId)) {
      return "redirect:/quiz/team/" + roomId;
    }
    model.addAttribute("mode", "TEAM");
    model.addAttribute("ranking", quizResultService.teamRanking(roomId));
    return "result";
  }
}
