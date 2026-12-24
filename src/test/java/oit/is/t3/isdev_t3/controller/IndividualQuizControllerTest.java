package oit.is.t3.isdev_t3.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import oit.is.t3.isdev_t3.model.QuizQuestion;
import oit.is.t3.isdev_t3.service.QuizAnswerService;

@SpringBootTest
@AutoConfigureMockMvc
class IndividualQuizControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private QuizAnswerService quizAnswerService;

  private MockHttpSession adminSession;
  private MockHttpSession firstParticipantSession;
  private MockHttpSession secondParticipantSession;
  private QuizQuestion question;

  @BeforeEach
  void setUp() throws Exception {
    adminSession = login("admin");
    firstParticipantSession = login("participant");
    secondParticipantSession = login("participant");
    mockMvc.perform(post("/quiz/start").session(adminSession))
        .andExpect(status().is3xxRedirection());
    question = quizAnswerService.getCurrentQuestion();
  }

  @Test
  void 最初に解答ボタンを押した参加者だけが回答でき正解で10点増える() throws Exception {
    mockMvc.perform(post("/quiz/answer").session(firstParticipantSession)
        .param("option", String.valueOf(question.getCorrectOption())))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/quiz"));

    mockMvc.perform(get("/quiz").session(firstParticipantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("得点: <span>10</span>")))
        .andExpect(content().string(containsString("正解です。")));

    mockMvc.perform(post("/quiz/answer").session(secondParticipantSession)
        .param("option", String.valueOf(question.getCorrectOption())))
        .andExpect(status().is3xxRedirection());

    mockMvc.perform(get("/quiz").session(secondParticipantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("回答権がありません。")));
  }

  @Test
  void 回答権を得た参加者が不正解なら10点減る() throws Exception {
    int incorrectOption = question.getCorrectOption() == 1 ? 2 : 1;

    mockMvc.perform(post("/quiz/answer").session(firstParticipantSession)
        .param("option", String.valueOf(incorrectOption)))
        .andExpect(status().is3xxRedirection());

    mockMvc.perform(get("/quiz").session(firstParticipantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("得点: <span>-10</span>")))
        .andExpect(content().string(containsString("不正解です。")));
  }

  @Test
  void 管理者は回答できない() throws Exception {
    mockMvc.perform(post("/quiz/answer").session(adminSession).param("option", "1"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }

  @Test
  void 同じ表示名の別セッションは次の問題でも得点が分離される() throws Exception {
    mockMvc.perform(post("/quiz/answer").session(firstParticipantSession)
        .param("option", String.valueOf(question.getCorrectOption())))
        .andExpect(status().is3xxRedirection());

    mockMvc.perform(post("/quiz/next").session(adminSession))
        .andExpect(status().is3xxRedirection());

    QuizQuestion nextQuestion = quizAnswerService.getCurrentQuestion();
    int incorrectOption = nextQuestion.getCorrectOption() == 1 ? 2 : 1;
    mockMvc.perform(post("/quiz/answer").session(secondParticipantSession)
        .param("option", String.valueOf(incorrectOption)))
        .andExpect(status().is3xxRedirection());

    mockMvc.perform(get("/quiz").session(firstParticipantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("得点: <span>10</span>")));

    mockMvc.perform(get("/quiz").session(secondParticipantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("得点: <span>-10</span>")));
  }

  @Test
  void ルーム別回答URLでは同じ参加者が各ルームで独立して回答できる() throws Exception {
    long firstRoomId = createIndividualRoom();
    long secondRoomId = createIndividualRoom();
    startIndividualRoom(firstRoomId);
    startIndividualRoom(secondRoomId);
    QuizQuestion firstQuestion = quizAnswerService.getCurrentQuestionForRoom(firstRoomId);
    QuizQuestion secondQuestion = quizAnswerService.getCurrentQuestionForRoom(secondRoomId);

    mockMvc.perform(post("/quiz/individual/" + firstRoomId + "/answer").session(firstParticipantSession)
        .param("option", String.valueOf(firstQuestion.getCorrectOption())))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/quiz/individual/" + firstRoomId));
    mockMvc.perform(post("/quiz/individual/" + secondRoomId + "/answer").session(firstParticipantSession)
        .param("option", String.valueOf(secondQuestion.getCorrectOption())))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/quiz/individual/" + secondRoomId));

    String participantId = (String) firstParticipantSession.getAttribute("internalId");
    org.assertj.core.api.Assertions.assertThat(quizAnswerService.getScore(firstRoomId, participantId)).isEqualTo(10);
    org.assertj.core.api.Assertions.assertThat(quizAnswerService.getScore(secondRoomId, participantId)).isEqualTo(10);
  }

  @Test
  void 個人戦の参加者には文字送りがあり管理者は即時表示になる() throws Exception {
    MvcResult participantPage = mockMvc.perform(get("/quiz").session(firstParticipantSession))
        .andExpect(status().isOk()).andReturn();
    String participantHtml = participantPage.getResponse().getContentAsString();
    assertTrue(participantHtml.contains("<h2>") || participantHtml.contains("<h2 "),
        "参加者には問題文の見出しが必要");
    assertTrue(participantHtml.contains("animateQuestionText("),
        "参加者には問題文の文字送りスクリプトが必要");

    MvcResult adminPage = mockMvc.perform(get("/quiz").session(adminSession))
        .andExpect(status().isOk()).andReturn();
    String adminHtml = adminPage.getResponse().getContentAsString();
    assertFalse(adminHtml.contains("id=\"individual-question-text\""),
        "管理者の問題文に参加者向け文字送り識別子を付けない");
    assertFalse(adminHtml.contains("animateQuestionText("),
        "管理者には問題文の文字送りスクリプトを付けない");
  }

  private MockHttpSession login(String username) throws Exception {
    MockHttpSession session = new MockHttpSession();
    mockMvc.perform(post("/login").session(session)
        .param("username", username).param("password", "p@ss"))
        .andExpect(status().is3xxRedirection());
    return session;
  }

  private long createIndividualRoom() throws Exception {
    String roomUrl = mockMvc.perform(post("/rooms/create").session(adminSession).param("mode", "INDIVIDUAL"))
        .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
    return Long.parseLong(roomUrl.substring(roomUrl.lastIndexOf('/') + 1));
  }

  private void startIndividualRoom(long roomId) throws Exception {
    mockMvc.perform(post("/quiz/individual/" + roomId + "/start").session(adminSession))
        .andExpect(status().is3xxRedirection());
  }
}
