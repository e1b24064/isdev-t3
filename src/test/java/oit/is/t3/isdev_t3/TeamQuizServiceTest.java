package oit.is.t3.isdev_t3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import oit.is.t3.isdev_t3.model.QuizQuestion;
import oit.is.t3.isdev_t3.service.TeamQuizService;
import oit.is.t3.isdev_t3.service.TeamQuizService.TeamMember;

class TeamQuizServiceTest {

  @Test
  void teamChatIsVisibleOnlyToSameTeam() {
    TeamQuizService service = new TeamQuizService();
    service.startRoom(1L, Map.of(
        1, List.of(new TeamMember("a", "a"), new TeamMember("b", "b")),
        2, List.of(new TeamMember("c", "c"))), question(2));

    assertTrue(service.addChatMessage(1L, 1, "a", "東京が正解"));

    assertEquals(1, service.getChatMessages(1L, 1).size());
    assertTrue(service.getChatMessages(1L, 2).isEmpty());
  }

  @Test
  void onlyCurrentRespondentCanAnswerAndCorrectTeamScoreIncreases() {
    TeamQuizService service = new TeamQuizService();
    service.startRoom(1L, Map.of(1, List.of(new TeamMember("a", "a"), new TeamMember("b", "b"))),
        question(2));

    assertEquals("a", service.getNextRespondent(1L, 1));
    assertFalse(service.claimAnswer(1L, 1, "b"));
    assertTrue(service.claimAnswer(1L, 1, "a"));

    TeamQuizService.AnswerResult result = service.answer(1L, 1, "a", 2);

    assertTrue(result.accepted());
    assertTrue(result.correct());
    assertEquals(10, service.getTeamScore(1L, 1));
  }

  @Test
  void incorrectAnswerDecreasesTeamScore() {
    TeamQuizService service = new TeamQuizService();
    service.startRoom(1L, Map.of(1, List.of(new TeamMember("a", "a"))), question(2));
    service.claimAnswer(1L, 1, "a");

    TeamQuizService.AnswerResult result = service.answer(1L, 1, "a", 1);

    assertTrue(result.accepted());
    assertFalse(result.correct());
    assertEquals(-10, service.getTeamScore(1L, 1));
  }

  @Test
  void nextQuestionRotatesCurrentRespondent() {
    TeamQuizService service = new TeamQuizService();
    service.startRoom(1L, Map.of(1, List.of(new TeamMember("a", "a"), new TeamMember("b", "b"))),
        question(2));

    assertTrue(service.claimAnswer(1L, 1, "a"));
    service.answer(1L, 1, "a", 2);
    service.nextQuestion(1L, question(4));

    assertEquals("b", service.getNextRespondent(1L, 1));
  }

  @Test
  void onlyOneTeamCanClaimAnswerAndNextTeamCanClaimAfterAnswer() {
    TeamQuizService service = new TeamQuizService();
    service.startRoom(1L, Map.of(
        1, List.of(new TeamMember("a", "a"), new TeamMember("b", "b")),
        2, List.of(new TeamMember("c", "c"), new TeamMember("d", "d"))), question(2));

    assertTrue(service.claimAnswer(1L, 1, "a"));
    assertFalse(service.claimAnswer(1L, 2, "c"));

    service.answer(1L, 1, "a", 2);

    assertTrue(service.claimAnswer(1L, 2, "c"));
  }

  @Test
  void nextQuestionUpdatesQuestionAndRotatesEachTeamRespondent() {
    TeamQuizService service = new TeamQuizService();
    service.startRoom(1L, Map.of(
        1, List.of(new TeamMember("a", "a"), new TeamMember("b", "b")),
        2, List.of(new TeamMember("c", "c"), new TeamMember("d", "d"))), question(2));

    assertTrue(service.claimAnswer(1L, 1, "a"));
    service.answer(1L, 1, "a", 2);
    service.nextQuestion(1L, question(4));

    assertEquals(4, service.getCurrentQuestion(1L).getCorrectOption());
    assertEquals("b", service.getNextRespondent(1L, 1));
    assertEquals("d", service.getNextRespondent(1L, 2));
  }

  @Test
  void nextRespondentCanClaimAnswerAgainAfterNextQuestion() {
    TeamQuizService service = new TeamQuizService();
    service.startRoom(1L, Map.of(1, List.of(new TeamMember("a", "a"), new TeamMember("b", "b"))),
        question(2));

    assertTrue(service.canClaimAnswer(1L, 1, "a"));
    assertTrue(service.claimAnswer(1L, 1, "a"));
    assertFalse(service.canClaimAnswer(1L, 1, "b"));

    service.answer(1L, 1, "a", 2);
    service.nextQuestion(1L, question(4));

    assertTrue(service.canClaimAnswer(1L, 1, "b"));
  }

  @Test
  void duplicateDisplayNamesAreDistinguishedByParticipantId() {
    TeamQuizService service = new TeamQuizService();
    service.startRoom(1L, Map.of(1, List.of(
        new TeamMember("session-1", "same-player (1)"),
        new TeamMember("session-2", "same-player (2)"))), question(2));

    assertEquals("same-player (1)", service.getNextRespondent(1L, 1));
    assertFalse(service.claimAnswer(1L, 1, "session-2"));
    assertTrue(service.claimAnswer(1L, 1, "session-1"));

    assertTrue(service.addChatMessage(1L, 1, "session-1", "こんにちは"));
    assertEquals("same-player (1)", service.getChatMessages(1L, 1).get(0).displayName());

    service.answer(1L, 1, "session-1", 2);
    service.nextQuestion(1L, question(4));

    assertEquals("same-player (2)", service.getNextRespondent(1L, 1));
    assertFalse(service.claimAnswer(1L, 1, "session-1"));
    assertTrue(service.claimAnswer(1L, 1, "session-2"));

    assertTrue(service.addChatMessage(1L, 1, "session-2", "次は任せて"));
    assertEquals("same-player (2)", service.getChatMessages(1L, 1).get(1).displayName());
  }

  @Test
  void teamQuizFinishesAtTargetScoreAndRejectsAnswerAndNextQuestion() {
    TeamQuizService service = new TeamQuizService();
    service.startRoom(1L, Map.of(1, List.of(new TeamMember("a", "a"))), question(2));

    for (int i = 0; i < 3; i++) {
      assertTrue(service.claimAnswer(1L, 1, "a"));
      assertTrue(service.answer(1L, 1, "a", 2).accepted());
      if (i < 2) {
        service.nextQuestion(1L, question(2));
      }
    }

    assertTrue(service.isFinished(1L));
    assertFalse(service.canNextQuestion(1L));
    QuizQuestion finishedQuestion = service.getCurrentQuestion(1L);

    assertFalse(service.claimAnswer(1L, 1, "a"));
    assertFalse(service.answer(1L, 1, "a", 2).accepted());
    service.nextQuestion(1L, question(4));

    assertEquals(finishedQuestion, service.getCurrentQuestion(1L));
  }

  private QuizQuestion question(int correctOption) {
    QuizQuestion question = new QuizQuestion();
    question.setQuestionText("テスト問題");
    question.setOptionA("A");
    question.setOptionB("B");
    question.setOptionC("C");
    question.setOptionD("D");
    question.setCorrectOption(correctOption);
    return question;
  }
}
