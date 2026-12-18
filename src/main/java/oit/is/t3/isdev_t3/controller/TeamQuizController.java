package oit.is.t3.isdev_t3.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import oit.is.t3.isdev_t3.mapper.QuizQuestionMapper;
import oit.is.t3.isdev_t3.mapper.TeamMapper;
import oit.is.t3.isdev_t3.model.QuizQuestion;
import oit.is.t3.isdev_t3.service.TeamQuizService;

@Controller
public class TeamQuizController {

  private final TeamMapper teamMapper;
  private final QuizQuestionMapper quizQuestionMapper;
  private final TeamQuizService teamQuizService;

  public TeamQuizController(TeamMapper teamMapper, QuizQuestionMapper quizQuestionMapper,
      TeamQuizService teamQuizService) {
    this.teamMapper = teamMapper;
    this.quizQuestionMapper = quizQuestionMapper;
    this.teamQuizService = teamQuizService;
  }

  @PostMapping("/quiz/team/{roomId}/start")
  public String startTeamQuiz(@PathVariable long roomId, HttpSession session) {
    if (!"ADMIN".equals(session.getAttribute("role"))) {
      return "redirect:/login";
    }

    List<TeamMapper.TeamMemberRow> rows = teamMapper.selectMembersByRoom(roomId);
    Map<String, String> displayNames = buildDisplayNames(rows);

    Map<Integer, List<TeamQuizService.TeamMember>> teams = new TreeMap<>();
    for (TeamMapper.TeamMemberRow row : rows) {
      teams.computeIfAbsent(row.teamNumber(), key -> new ArrayList<>())
          .add(new TeamQuizService.TeamMember(row.participantId(),
              displayNames.getOrDefault(row.participantId(), row.username())));
    }
    List<QuizQuestion> questions = quizQuestionMapper.findAll();
    if (!teams.isEmpty() && !questions.isEmpty()) {
      teamQuizService.startRoom(roomId, teams, questions.get(0));
    }
    return "redirect:/quiz/team/" + roomId;
  }

  private static Map<String, String> buildDisplayNames(List<TeamMapper.TeamMemberRow> rows) {
    Map<String, Integer> usernameCounts = new HashMap<>();
    for (TeamMapper.TeamMemberRow row : rows) {
      usernameCounts.merge(row.username(), 1, Integer::sum);
    }

    Map<String, Integer> displayNumbers = new HashMap<>();
    Map<String, String> displayNames = new LinkedHashMap<>();
    for (TeamMapper.TeamMemberRow row : rows) {
      if (usernameCounts.get(row.username()) == 1) {
        displayNames.put(row.participantId(), row.username());
      } else {
        int number = displayNumbers.merge(row.username(), 1, Integer::sum);
        displayNames.put(row.participantId(), row.username() + " (" + number + ")");
      }
    }
    return displayNames;
  }

  @GetMapping("/quiz/team/{roomId}")
  public String teamQuizPage(@PathVariable long roomId, HttpSession session, Model model) {
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    if (role == null || username == null) {
      return "redirect:/login";
    }
    String participantId = session.getId();

    Integer teamNumber = teamQuizService.getTeamNumber(roomId, participantId);
    model.addAttribute("roomId", roomId);
    model.addAttribute("quizStarted", teamQuizService.isStarted(roomId));
    model.addAttribute("question", teamQuizService.getCurrentQuestion(roomId));
    model.addAttribute("isAdmin", "ADMIN".equals(role));
    model.addAttribute("username", username);
    model.addAttribute("teamQuiz", true);
    // 終了表示と次問ボタンの可否は、参加者・管理者で同じルーム状態を使う。
    model.addAttribute("isFinished", teamQuizService.isFinished(roomId));
    model.addAttribute("canNext", teamQuizService.canNextQuestion(roomId));

    if (teamNumber != null) {
      model.addAttribute("teamNumber", teamNumber);
      model.addAttribute("teamScore", teamQuizService.getTeamScore(roomId, teamNumber));
      model.addAttribute("chatMessages", teamQuizService.getChatMessages(roomId, teamNumber));
      model.addAttribute("canAnswer", teamQuizService.isAnswerer(roomId, teamNumber, participantId));
      model.addAttribute("canClaimAnswer",
          teamQuizService.canClaimAnswer(roomId, teamNumber, participantId));
      model.addAttribute("nextRespondent", teamQuizService.getNextRespondent(roomId, teamNumber));
    }
    model.addAttribute("teamStates", teamQuizService.getTeamStates(roomId));
    return "quiz";
  }

  @GetMapping("/quiz/team/{roomId}/status")
  @ResponseBody
  public ResponseEntity<Boolean> teamQuizStatus(@PathVariable long roomId, HttpSession session) {
    if (session.getAttribute("role") == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    return ResponseEntity.ok(teamQuizService.isStarted(roomId));
  }

  @PostMapping("/quiz/team/{roomId}/chat")
  public String sendChat(@PathVariable long roomId, @RequestParam String message,
      HttpSession session) {
    String role = (String) session.getAttribute("role");
    String participantId = session.getId();
    Integer teamNumber = teamQuizService.getTeamNumber(roomId, participantId);
    if (!"PARTICIPANT".equals(role) || teamNumber == null) {
      return "redirect:/login";
    }
    teamQuizService.addChatMessage(roomId, teamNumber, participantId, message);
    return "redirect:/quiz/team/" + roomId;
  }

  @GetMapping("/quiz/team/{roomId}/chat")
  @ResponseBody
  public ResponseEntity<List<TeamQuizService.ChatMessage>> getChatMessages(
      @PathVariable long roomId, HttpSession session) {
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String participantId = session.getId();
    Integer teamNumber = teamQuizService.getTeamNumber(roomId, participantId);
    if (role == null || username == null || teamNumber == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    return ResponseEntity.ok(teamQuizService.getChatMessages(roomId, teamNumber));
  }

  @PostMapping("/quiz/team/{roomId}/claim")
  public String claimAnswer(@PathVariable long roomId, HttpSession session) {
    String participantId = session.getId();
    Integer teamNumber = teamQuizService.getTeamNumber(roomId, participantId);
    if (teamNumber != null) {
      teamQuizService.claimAnswer(roomId, teamNumber, participantId);
    }
    return "redirect:/quiz/team/" + roomId;
  }

  @PostMapping("/quiz/team/{roomId}/answer")
  public String answer(@PathVariable long roomId, @RequestParam int option,
      HttpSession session) {
    String participantId = session.getId();
    Integer teamNumber = teamQuizService.getTeamNumber(roomId, participantId);
    if (teamNumber != null) {
      teamQuizService.answer(roomId, teamNumber, participantId, option);
    }
    return "redirect:/quiz/team/" + roomId;
  }

  @PostMapping("/quiz/team/{roomId}/next")
  public String nextQuestion(@PathVariable long roomId, HttpSession session) {
    if (!"ADMIN".equals(session.getAttribute("role"))) {
      return "redirect:/login";
    }
    // 画面側の非表示だけに頼らず、未回答・終了後の直接POSTも拒否する。
    if (!teamQuizService.canNextQuestion(roomId)) {
      return "redirect:/quiz/team/" + roomId;
    }
    List<QuizQuestion> questions = quizQuestionMapper.findAll();
    if (questions.isEmpty()) {
      return "redirect:/quiz/team/" + roomId;
    }
    QuizQuestion current = teamQuizService.getCurrentQuestion(roomId);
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
    teamQuizService.nextQuestion(roomId, questions.get(nextIndex));
    return "redirect:/quiz/team/" + roomId;
  }

  @GetMapping("/quiz/team/{roomId}/state")
  @ResponseBody
  public ResponseEntity<Map<String, Object>> teamQuizState(
      @PathVariable long roomId, HttpSession session) {
    String username = (String) session.getAttribute("username");
    String role = (String) session.getAttribute("role");
    String participantId = session.getId();
    Integer teamNumber = teamQuizService.getTeamNumber(roomId, participantId);
    if (role == null || username == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    QuizQuestion question = teamQuizService.getCurrentQuestion(roomId);
    Map<String, Object> state = new TreeMap<>();
    if ("ADMIN".equals(role)) {
      state.put("teamStates", teamQuizService.getTeamStates(roomId));
    } else if (teamNumber == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    } else {
      state.put("teamNumber", teamNumber);
      state.put("teamScore", teamQuizService.getTeamScore(roomId, teamNumber));
      state.put("nextRespondent", teamQuizService.getNextRespondent(roomId, teamNumber));
      state.put("canAnswer", teamQuizService.isAnswerer(roomId, teamNumber, participantId));
      state.put("canClaimAnswer", teamQuizService.canClaimAnswer(roomId, teamNumber, participantId));
    }
    state.put("answeringTeamNumber", teamQuizService.getAnsweringTeamNumber(roomId));
    // ポーリング中の画面にも終了状態を返し、回答・次問操作の表示を同期する。
    state.put("isFinished", teamQuizService.isFinished(roomId));
    state.put("canNext", teamQuizService.canNextQuestion(roomId));
    if (question != null) {
      state.put("questionText", question.getQuestionText());
      state.put("optionA", question.getOptionA());
      state.put("optionB", question.getOptionB());
      state.put("optionC", question.getOptionC());
      state.put("optionD", question.getOptionD());
    }
    return ResponseEntity.ok(state);
  }
}
