package oit.is.t3.isdev_t3.controller;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import oit.is.t3.isdev_t3.mapper.QuizQuestionMapper;
import oit.is.t3.isdev_t3.model.QuizQuestion;
import oit.is.t3.isdev_t3.service.QuizAnswerService;

@Controller
public class QuizQuestionController {

  private final QuizQuestionMapper quizQuestionMapper;
  private final QuizAnswerService quizAnswerService;

  public QuizQuestionController(QuizQuestionMapper quizQuestionMapper,
      QuizAnswerService quizAnswerService) {
    this.quizQuestionMapper = quizQuestionMapper;
    this.quizAnswerService = quizAnswerService;
  }

  @GetMapping("/quiz")
  public String quizPage(HttpSession session, Model model) {
    String role = (String) session.getAttribute("role");
    if (role == null) {
      return "redirect:/login";
    }

    model.addAttribute("quizStarted", quizAnswerService.isStarted());
    if (quizAnswerService.isStarted()) {
      model.addAttribute("question", quizAnswerService.getCurrentQuestion());
    }
    model.addAttribute("isAdmin", "ADMIN".equals(role));
    String username = (String) session.getAttribute("username");
    String internalId = (String) session.getAttribute("internalId");
    model.addAttribute("canAnswer", quizAnswerService.canAttempt(internalId, username));
    model.addAttribute("answerClaimed", quizAnswerService.hasAnswerer());
    model.addAttribute("isAnswered", quizAnswerService.isAnswered());
    model.addAttribute("isFinished", quizAnswerService.isFinished());
    model.addAttribute("canNext", quizAnswerService.isAnswered() && !quizAnswerService.isFinished());
    model.addAttribute("score", quizAnswerService.getScore(internalId));
    return "quiz";
  }

  @PostMapping("/quiz/start")
  public String startQuiz(HttpSession session) {
    if (!"ADMIN".equals(session.getAttribute("role"))) {
      return "redirect:/login";
    }
    List<QuizQuestion> questions = quizQuestionMapper.findAll();
    if (!questions.isEmpty()) {
      int questionIndex = ThreadLocalRandom.current().nextInt(questions.size());
      quizAnswerService.start(questions.get(questionIndex));
    }
    return "redirect:/quiz";
  }

  @PostMapping("/quiz/next")
  public String nextQuestion(HttpSession session) {
    if (!"ADMIN".equals(session.getAttribute("role"))) {
      return "redirect:/login";
    }
    List<QuizQuestion> questions = quizQuestionMapper.findAll();
    if (questions.isEmpty()) {
      return "redirect:/quiz";
    }
    QuizQuestion current = quizAnswerService.getCurrentQuestion();
    int currentIndex = 0;
    if (current != null) {
      for (int i = 0; i < questions.size(); i++) {
        if (questions.get(i).getId() == current.getId()) {
          currentIndex = i;
          break;
        }
      }
    }
    int nextIndex = (currentIndex + 1) % questions.size();
    quizAnswerService.nextQuestion(questions.get(nextIndex));
    return "redirect:/quiz";
  }

  @GetMapping("/quiz/status")
  public ResponseEntity<Boolean> quizStatus(HttpSession session) {
    if (session.getAttribute("role") == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    return ResponseEntity.ok(quizAnswerService.isStarted());
  }

  // Issue #46: 個人戦をルームごとに分けた画面。既存の/quiz系(上記)は
  // /quiz/answerの遷移先として残すため変更しない。

  @GetMapping("/quiz/individual/{roomId}")
  public String individualQuizPage(@PathVariable long roomId, HttpSession session, Model model) {
    String role = (String) session.getAttribute("role");
    if (role == null) {
      return "redirect:/login";
    }

    model.addAttribute("roomId", roomId);
    boolean started = quizAnswerService.isStartedForRoom(roomId);
    model.addAttribute("quizStarted", started);
    if (started) {
      model.addAttribute("question", quizAnswerService.getCurrentQuestionForRoom(roomId));
    }
    model.addAttribute("isAdmin", "ADMIN".equals(role));
    String username = (String) session.getAttribute("username");
    String internalId = (String) session.getAttribute("internalId");
    // ルームの表示可否・得点は、そのルームの進行状態だけから作る。
    model.addAttribute("canAnswer", quizAnswerService.canAttempt(roomId, internalId, username));
    model.addAttribute("answerClaimed", quizAnswerService.hasAnswerer(roomId));
    model.addAttribute("isAnswered", quizAnswerService.isAnswered(roomId));
    model.addAttribute("isFinished", quizAnswerService.isFinished(roomId));
    model.addAttribute("canNext", quizAnswerService.isAnswered(roomId)
        && !quizAnswerService.isFinished(roomId));
    model.addAttribute("score", quizAnswerService.getScore(roomId, internalId));
    return "quiz";
  }

  @PostMapping("/quiz/individual/{roomId}/start")
  public String startIndividualQuiz(@PathVariable long roomId, HttpSession session) {
    if (!"ADMIN".equals(session.getAttribute("role"))) {
      return "redirect:/login";
    }
    List<QuizQuestion> questions = quizQuestionMapper.findAll();
    if (!questions.isEmpty()) {
      int questionIndex = ThreadLocalRandom.current().nextInt(questions.size());
      quizAnswerService.startForRoom(roomId, questions.get(questionIndex));
    }
    return "redirect:/quiz/individual/" + roomId;
  }

  @PostMapping("/quiz/individual/{roomId}/next")
  public String nextIndividualQuestion(@PathVariable long roomId, HttpSession session) {
    if (!"ADMIN".equals(session.getAttribute("role"))) {
      return "redirect:/login";
    }
    List<QuizQuestion> questions = quizQuestionMapper.findAll();
    if (questions.isEmpty()) {
      return "redirect:/quiz/individual/" + roomId;
    }
    QuizQuestion current = quizAnswerService.getCurrentQuestionForRoom(roomId);
    int currentIndex = 0;
    if (current != null) {
      for (int i = 0; i < questions.size(); i++) {
        if (questions.get(i).getId() == current.getId()) {
          currentIndex = i;
          break;
        }
      }
    }
    int nextIndex = (currentIndex + 1) % questions.size();
    quizAnswerService.nextQuestionForRoom(roomId, questions.get(nextIndex));
    return "redirect:/quiz/individual/" + roomId;
  }

  @GetMapping("/quiz/individual/{roomId}/status")
  public ResponseEntity<Boolean> individualQuizStatus(@PathVariable long roomId, HttpSession session) {
    if (session.getAttribute("role") == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    return ResponseEntity.ok(quizAnswerService.isStartedForRoom(roomId));
  }
}
