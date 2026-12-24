package oit.is.t3.isdev_t3.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import oit.is.t3.isdev_t3.service.QuizAnswerService;

@Controller
public class IndividualQuizController {

  private final QuizAnswerService quizAnswerService;

  public IndividualQuizController(QuizAnswerService quizAnswerService) {
    this.quizAnswerService = quizAnswerService;
  }

  @PostMapping("/quiz/answer")
  public String answer(@RequestParam("option") int option, HttpSession session,
      RedirectAttributes redirectAttributes) {
    return answerInRoom(null, option, session, redirectAttributes);
  }

  @PostMapping("/quiz/individual/{roomId}/answer")
  public String answerForRoom(@PathVariable long roomId, @RequestParam("option") int option,
      HttpSession session, RedirectAttributes redirectAttributes) {
    return answerInRoom(roomId, option, session, redirectAttributes);
  }

  private String answerInRoom(Long roomId, int option, HttpSession session,
      RedirectAttributes redirectAttributes) {
    String username = participantUsername(session);
    if (username == null) {
      return "redirect:/login";
    }

    String internalId = (String) session.getAttribute("internalId");
    if (internalId == null) {
      return "redirect:/login";
    }

    QuizAnswerService.AnswerResult result;
    if (roomId == null) {
      result = quizAnswerService.answer(internalId, username, option);
    } else {
      result = quizAnswerService.answer(roomId, internalId, username, option);
    }
    if (!result.accepted()) {
      redirectAttributes.addFlashAttribute("answerMessage", "回答権がありません。");
    } else {
      redirectAttributes.addFlashAttribute("answerMessage",
          result.correct() ? "正解です。" : "不正解です。");
    }
    return roomId == null ? "redirect:/quiz" : "redirect:/quiz/individual/" + roomId;
  }

  private String participantUsername(HttpSession session) {
    if (!"PARTICIPANT".equals(session.getAttribute("role"))) {
      return null;
    }
    return (String) session.getAttribute("username");
  }
}
