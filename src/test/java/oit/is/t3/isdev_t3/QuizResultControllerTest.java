package oit.is.t3.isdev_t3;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import oit.is.t3.isdev_t3.service.TeamQuizService;

@SpringBootTest
@AutoConfigureMockMvc
class QuizResultControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private QuizAnswerService quizAnswerService;

  @Autowired
  private TeamQuizService teamQuizService;

  private MockHttpSession adminSession;
  private MockHttpSession participantSession;

  @BeforeEach
  void setUp() throws Exception {
    adminSession = login("admin");
    participantSession = login("participant");
  }

  @Test
  void individualResultIsHiddenUntilTargetScoreIsReached() throws Exception {
    mockMvc.perform(post("/quiz/start").session(adminSession))
        .andExpect(status().is3xxRedirection());

    answerCorrectly(participantSession);

    mockMvc.perform(get("/quiz/result").session(participantSession))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/quiz"));
  }

  @Test
  void individualResultShowsRankingAfterThreeCorrectAnswersReachThirtyPoints() throws Exception {
    mockMvc.perform(post("/quiz/start").session(adminSession))
        .andExpect(status().is3xxRedirection());

    for (int i = 0; i < 3; i++) {
      answerCorrectly(participantSession);
      if (i < 2) {
        mockMvc.perform(post("/quiz/next").session(adminSession))
            .andExpect(status().is3xxRedirection());
      }
    }

    mockMvc.perform(get("/quiz/result").session(participantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("個人戦の結果")))
        .andExpect(content().string(containsString("participant")))
        .andExpect(content().string(containsString("30")));
  }

  @Test
  void teamResultShowsRankingAfterTeamReachesThirtyPoints() throws Exception {
    MvcResult createResult = mockMvc.perform(post("/rooms/create")
        .session(adminSession).param("mode", "TEAM"))
        .andExpect(status().is3xxRedirection()).andReturn();
    String roomUrl = createResult.getResponse().getRedirectedUrl();
    long roomId = Long.parseLong(roomUrl.substring(roomUrl.lastIndexOf('/') + 1));
    String quizTeamUrl = "/quiz/team/" + roomId;

    mockMvc.perform(post(roomUrl + "/join").session(participantSession))
        .andExpect(status().is3xxRedirection());
    mockMvc.perform(post(roomUrl + "/assign-teams").session(adminSession))
        .andExpect(status().is3xxRedirection());
    mockMvc.perform(post(quizTeamUrl + "/start").session(adminSession))
        .andExpect(status().is3xxRedirection());

    for (int i = 0; i < 3; i++) {
      mockMvc.perform(post(quizTeamUrl + "/claim").session(participantSession))
          .andExpect(status().is3xxRedirection());
      QuizQuestion question = teamQuizService.getCurrentQuestion(roomId);
      mockMvc.perform(post(quizTeamUrl + "/answer").session(participantSession)
          .param("option", String.valueOf(question.getCorrectOption())))
          .andExpect(status().is3xxRedirection());
      if (i < 2) {
        mockMvc.perform(post(quizTeamUrl + "/next").session(adminSession))
            .andExpect(status().is3xxRedirection());
      }
    }

    mockMvc.perform(get(quizTeamUrl + "/result").session(participantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("チーム戦の結果")))
        .andExpect(content().string(containsString("チーム1")))
        .andExpect(content().string(containsString("30")));
  }

  @Test
  void individualResultDistinguishesDuplicateNamesWithNumberedEntries() throws Exception {
    MockHttpSession firstDuplicateSession = login("same-player");
    MockHttpSession secondDuplicateSession = login("same-player");

    mockMvc.perform(post("/quiz/start").session(adminSession))
        .andExpect(status().is3xxRedirection());

    answerCorrectly(firstDuplicateSession);
    mockMvc.perform(post("/quiz/next").session(adminSession))
        .andExpect(status().is3xxRedirection());
    answerCorrectly(firstDuplicateSession);
    mockMvc.perform(post("/quiz/next").session(adminSession))
        .andExpect(status().is3xxRedirection());

    answerCorrectly(secondDuplicateSession);
    mockMvc.perform(post("/quiz/next").session(adminSession))
        .andExpect(status().is3xxRedirection());
    answerCorrectly(secondDuplicateSession);
    mockMvc.perform(post("/quiz/next").session(adminSession))
        .andExpect(status().is3xxRedirection());

    answerCorrectly(firstDuplicateSession);

    mockMvc.perform(get("/quiz/result").session(firstDuplicateSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("same-player (1)")))
        .andExpect(content().string(containsString("same-player (2)")))
        .andExpect(content().string(containsString("30")))
        .andExpect(content().string(containsString("20")));
  }

  private void answerCorrectly(MockHttpSession session) throws Exception {
    QuizQuestion question = quizAnswerService.getCurrentQuestion();
    mockMvc.perform(post("/quiz/answer").session(session)
        .param("option", String.valueOf(question.getCorrectOption())))
        .andExpect(status().is3xxRedirection());
  }

  private MockHttpSession login(String username) throws Exception {
    MockHttpSession session = new MockHttpSession();
    mockMvc.perform(post("/login").session(session)
        .param("username", username).param("password", "p@ss"))
        .andExpect(status().is3xxRedirection());
    return session;
  }
}
