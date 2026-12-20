package oit.is.t3.isdev_t3;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import oit.is.t3.isdev_t3.mapper.QuizQuestionMapper;
import oit.is.t3.isdev_t3.model.QuizQuestion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class TeamQuizControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private QuizQuestionMapper quizQuestionMapper;

  private MockHttpSession adminSession;
  private MockHttpSession participantSession;

  @BeforeEach
  void setUp() throws Exception {
    adminSession = new MockHttpSession();
    participantSession = new MockHttpSession();
    mockMvc.perform(post("/login").session(adminSession)
        .param("username", "admin").param("password", "p@ss"));
    mockMvc.perform(post("/login").session(participantSession)
        .param("username", "participant").param("password", "p@ss"));
  }

  @Test
  void teamQuizShowsAllOptionsAndChatRefresh() throws Exception {
    MvcResult createResult = mockMvc.perform(post("/rooms/create")
        .session(adminSession).param("mode", "TEAM"))
        .andExpect(status().is3xxRedirection()).andReturn();
    String roomUrl = createResult.getResponse().getRedirectedUrl();

    mockMvc.perform(post(roomUrl + "/join").session(participantSession))
        .andExpect(status().is3xxRedirection());
    mockMvc.perform(post(roomUrl + "/assign-teams").session(adminSession))
        .andExpect(status().is3xxRedirection());
    mockMvc.perform(post(roomUrl.replace("/rooms/", "/quiz/team/") + "/start")
        .session(adminSession)).andExpect(status().is3xxRedirection());

    mockMvc.perform(get(roomUrl.replace("/rooms/", "/quiz/team/")).session(participantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("チーム内チャット")))
        .andExpect(content().string(containsString("setInterval(refreshTeamChat, 3000)")))
        .andExpect(content().string(containsString("name=\"option\"")))
        .andExpect(content().string(containsString("大阪")))
        .andExpect(content().string(containsString("id=\"claim-answer-area\"")))
        .andExpect(content().string(containsString("button.disabled = !state.canAnswer")));
  }

  @Test
  void teamChatEndpointRejectsParticipantOutsideStartedTeam() throws Exception {
    mockMvc.perform(get("/quiz/team/999/chat").session(participantSession))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void teamQuizDistinguishesDuplicateUsernamesByParticipantId() throws Exception {
    MockHttpSession firstDuplicateSession = new MockHttpSession();
    MockHttpSession secondDuplicateSession = new MockHttpSession();
    mockMvc.perform(post("/login").session(firstDuplicateSession)
        .param("username", "same-player").param("password", "p@ss"));
    mockMvc.perform(post("/login").session(secondDuplicateSession)
        .param("username", "same-player").param("password", "p@ss"));

    MvcResult createResult = mockMvc.perform(post("/rooms/create")
        .session(adminSession).param("mode", "TEAM"))
        .andExpect(status().is3xxRedirection()).andReturn();
    String roomUrl = createResult.getResponse().getRedirectedUrl();

    mockMvc.perform(post(roomUrl + "/join").session(firstDuplicateSession))
        .andExpect(status().is3xxRedirection());
    mockMvc.perform(post(roomUrl + "/join").session(secondDuplicateSession))
        .andExpect(status().is3xxRedirection());
    mockMvc.perform(post(roomUrl + "/assign-teams").session(adminSession))
        .andExpect(status().is3xxRedirection());

    String teamQuizUrl = roomUrl.replace("/rooms/", "/quiz/team/");
    mockMvc.perform(post(teamQuizUrl + "/start").session(adminSession))
        .andExpect(status().is3xxRedirection());

    // 同じ表示名の2人のうち、回答担当順にいる方だけがcanClaimAnswer=trueになるはず
    MvcResult firstState = mockMvc.perform(get(teamQuizUrl + "/state").session(firstDuplicateSession))
        .andExpect(status().isOk()).andReturn();
    MvcResult secondState = mockMvc.perform(get(teamQuizUrl + "/state").session(secondDuplicateSession))
        .andExpect(status().isOk()).andReturn();
    boolean firstCanClaim = firstState.getResponse().getContentAsString()
        .contains("\"canClaimAnswer\":true");
    boolean secondCanClaim = secondState.getResponse().getContentAsString()
        .contains("\"canClaimAnswer\":true");
    assertTrue(firstCanClaim ^ secondCanClaim,
        "同じ表示名の2人のうち、現在の回答担当者だけが解答権を取得できるはず");

    MockHttpSession respondentSession = firstCanClaim ? firstDuplicateSession : secondDuplicateSession;
    MockHttpSession otherSession = firstCanClaim ? secondDuplicateSession : firstDuplicateSession;

    // 回答担当者ではない方(同名の別内部ID)は解答権を取得できない
    mockMvc.perform(post(teamQuizUrl + "/claim").session(otherSession))
        .andExpect(status().is3xxRedirection());
    mockMvc.perform(get(teamQuizUrl + "/state").session(otherSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("\"canAnswer\":false")));

    // 回答担当者本人は解答権を取得できる
    mockMvc.perform(post(teamQuizUrl + "/claim").session(respondentSession))
        .andExpect(status().is3xxRedirection());
    mockMvc.perform(get(teamQuizUrl + "/state").session(respondentSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("\"canAnswer\":true")));

    mockMvc.perform(post(teamQuizUrl + "/chat").session(respondentSession)
        .param("message", "こっちが回答担当です"))
        .andExpect(status().is3xxRedirection());

    MvcResult chatResult = mockMvc.perform(get(teamQuizUrl + "/chat").session(otherSession))
        .andExpect(status().isOk()).andReturn();
    String chatJson = chatResult.getResponse().getContentAsString();
    assertTrue(chatJson.contains("same-player (1)") || chatJson.contains("same-player (2)"),
        "チャットの送信者は番号付き表示名で区別されるはず");
    assertFalse(chatJson.contains("\"displayName\":\"same-player\","),
        "チャットの送信者表示名が番号なしの生ユーザー名のままになっていないか");
  }

  @Test
  void teamQuizNextButtonRequiresAtLeastOneAnswerAndMovesToNextQuestion() throws Exception {
    MvcResult createResult = mockMvc.perform(post("/rooms/create")
        .session(adminSession).param("mode", "TEAM"))
        .andExpect(status().is3xxRedirection()).andReturn();
    String roomUrl = createResult.getResponse().getRedirectedUrl();
    mockMvc.perform(post(roomUrl + "/join").session(participantSession))
        .andExpect(status().is3xxRedirection());
    mockMvc.perform(post(roomUrl + "/assign-teams").session(adminSession))
        .andExpect(status().is3xxRedirection());

    String teamQuizUrl = roomUrl.replace("/rooms/", "/quiz/team/");
    mockMvc.perform(post(teamQuizUrl + "/start").session(adminSession))
        .andExpect(status().is3xxRedirection());

    MvcResult beforeAnswer = mockMvc.perform(get(teamQuizUrl).session(adminSession))
        .andExpect(status().isOk()).andReturn();
    String adminHtmlBeforeAnswer = beforeAnswer.getResponse().getContentAsString();
    assertFalse(adminHtmlBeforeAnswer.contains("次の問題へ"));
    // チーム管理者はteamNumberがnullでも、個人戦用の得点表示へ入らない。
    assertFalse(adminHtmlBeforeAnswer.contains("<p>得点: <span"));

    mockMvc.perform(post(teamQuizUrl + "/claim").session(participantSession))
        .andExpect(status().is3xxRedirection());
    QuizQuestion question = quizQuestionMapper.findAll().get(0);
    mockMvc.perform(post(teamQuizUrl + "/answer").session(participantSession)
        .param("option", String.valueOf(question.getCorrectOption())))
        .andExpect(status().is3xxRedirection());

    MvcResult afterAnswer = mockMvc.perform(get(teamQuizUrl).session(adminSession))
        .andExpect(status().isOk()).andReturn();
    assertTrue(afterAnswer.getResponse().getContentAsString().contains("次の問題へ"));

    mockMvc.perform(post(teamQuizUrl + "/next").session(adminSession))
        .andExpect(status().is3xxRedirection());
  }

  @Test
  void teamQuizFinishesAtThirtyAndStopsAnswerAndNextOperations() throws Exception {
    MvcResult createResult = mockMvc.perform(post("/rooms/create")
        .session(adminSession).param("mode", "TEAM"))
        .andExpect(status().is3xxRedirection()).andReturn();
    String roomUrl = createResult.getResponse().getRedirectedUrl();
    mockMvc.perform(post(roomUrl + "/join").session(participantSession))
        .andExpect(status().is3xxRedirection());
    mockMvc.perform(post(roomUrl + "/assign-teams").session(adminSession))
        .andExpect(status().is3xxRedirection());

    String teamQuizUrl = roomUrl.replace("/rooms/", "/quiz/team/");
    mockMvc.perform(post(teamQuizUrl + "/start").session(adminSession))
        .andExpect(status().is3xxRedirection());

    QuizQuestion question = quizQuestionMapper.findAll().get(0);
    java.util.List<QuizQuestion> questions = quizQuestionMapper.findAll();
    for (int i = 0; i < 3; i++) {
      mockMvc.perform(post(teamQuizUrl + "/claim").session(participantSession))
          .andExpect(status().is3xxRedirection());
      mockMvc.perform(post(teamQuizUrl + "/answer").session(participantSession)
          .param("option", String.valueOf(questions.get(i).getCorrectOption())))
          .andExpect(status().is3xxRedirection());
      if (i < 2) {
        mockMvc.perform(post(teamQuizUrl + "/next").session(adminSession))
            .andExpect(status().is3xxRedirection());
      }
    }

    MvcResult finishedState = mockMvc.perform(get(teamQuizUrl + "/state").session(participantSession))
        .andExpect(status().isOk()).andReturn();
    assertTrue(finishedState.getResponse().getContentAsString().contains("\"isFinished\":true"));
    assertTrue(finishedState.getResponse().getContentAsString().contains("\"canAnswer\":false"));

    MvcResult participantPage = mockMvc.perform(get(teamQuizUrl).session(participantSession))
        .andExpect(status().isOk()).andReturn();
    String participantHtml = participantPage.getResponse().getContentAsString();
    assertTrue(participantHtml.contains("ゲーム終了"));

    MvcResult adminPage = mockMvc.perform(get(teamQuizUrl).session(adminSession))
        .andExpect(status().isOk()).andReturn();
    assertTrue(adminPage.getResponse().getContentAsString().contains("ゲーム終了"));
    assertFalse(adminPage.getResponse().getContentAsString().contains("次の問題へ"));

    mockMvc.perform(post(teamQuizUrl + "/answer").session(participantSession)
        .param("option", "1")).andExpect(status().is3xxRedirection());
    mockMvc.perform(post(teamQuizUrl + "/next").session(adminSession))
        .andExpect(status().is3xxRedirection());
  }

  @Test
  void チーム戦の参加者には文字送りがあり管理者は即時表示になる() throws Exception {
    MvcResult createResult = mockMvc.perform(post("/rooms/create")
        .session(adminSession).param("mode", "TEAM"))
        .andExpect(status().is3xxRedirection()).andReturn();
    String roomUrl = createResult.getResponse().getRedirectedUrl();

    mockMvc.perform(post(roomUrl + "/join").session(participantSession))
        .andExpect(status().is3xxRedirection());
    mockMvc.perform(post(roomUrl + "/assign-teams").session(adminSession))
        .andExpect(status().is3xxRedirection());

    String teamQuizUrl = roomUrl.replace("/rooms/", "/quiz/team/");
    mockMvc.perform(post(teamQuizUrl + "/start").session(adminSession))
        .andExpect(status().is3xxRedirection());

    MvcResult participantPage = mockMvc.perform(get(teamQuizUrl).session(participantSession))
        .andExpect(status().isOk()).andReturn();
    String participantHtml = participantPage.getResponse().getContentAsString();
    assertTrue(participantHtml.contains("id=\"team-question-text\""),
        "チーム参加者の問題文には文字送り用の識別子が必要");
    assertTrue(participantHtml.contains("animateQuestionText("),
        "チーム参加者には問題文の文字送りスクリプトが必要");

    MvcResult adminPage = mockMvc.perform(get(teamQuizUrl).session(adminSession))
        .andExpect(status().isOk()).andReturn();
    String adminHtml = adminPage.getResponse().getContentAsString();
    assertFalse(adminHtml.contains("id=\"team-question-text\""),
        "チーム管理者の問題文に参加者向け文字送り識別子を付けない");
    assertFalse(adminHtml.contains("animateQuestionText("),
        "チーム管理者には問題文の文字送りスクリプトを付けない");
  }
}
