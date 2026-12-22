package oit.is.t3.isdev_t3.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;
import oit.is.t3.isdev_t3.mapper.QuizQuestionMapper;
import oit.is.t3.isdev_t3.model.QuizQuestion;
import oit.is.t3.isdev_t3.service.QuizAnswerService;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class QuizQuestionControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private QuizQuestionMapper quizQuestionMapper;

  @Autowired
  private QuizAnswerService quizAnswerService;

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
  void 管理者が開始すると問題文と4つの選択肢を表示する() throws Exception {
    mockMvc.perform(post("/quiz/start").session(adminSession))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/quiz"));

    MvcResult result = mockMvc.perform(get("/quiz").session(participantSession))
        .andExpect(status().isOk())
        .andExpect(view().name("quiz"))
        .andExpect(content().string(not(containsString("correctOption"))))
        .andReturn();

    String response = result.getResponse().getContentAsString();
    List<QuizQuestion> questions = quizQuestionMapper.findAll();
    List<QuizQuestion> displayedQuestions = questions.stream()
        .filter(question -> response.contains(question.getQuestionText()))
        .toList();
    org.assertj.core.api.Assertions.assertThat(displayedQuestions).hasSize(1);
    QuizQuestion displayedQuestion = displayedQuestions.get(0);
    org.assertj.core.api.Assertions.assertThat(response).contains(displayedQuestion.getOptionA(),
        displayedQuestion.getOptionB(), displayedQuestion.getOptionC(), displayedQuestion.getOptionD());
  }

  @Test
  void 管理者が開始するまで参加者には問題を表示しない() throws Exception {
    MvcResult result = mockMvc.perform(get("/quiz").session(participantSession))
        .andExpect(status().isOk())
        .andExpect(view().name("quiz"))
        .andReturn();

    String response = result.getResponse().getContentAsString();
    quizQuestionMapper.findAll().forEach(
        question -> org.assertj.core.api.Assertions.assertThat(response).doesNotContain(question.getQuestionText()));
  }

  @Test
  void 管理者が開始すると参加者にも開始状態を通知する() throws Exception {
    mockMvc.perform(get("/quiz/status").session(participantSession))
        .andExpect(status().isOk())
        .andExpect(content().string("false"));

    mockMvc.perform(post("/quiz/start").session(adminSession))
        .andExpect(status().is3xxRedirection());

    mockMvc.perform(get("/quiz/status").session(participantSession))
        .andExpect(status().isOk())
        .andExpect(content().string("true"));
  }

  @Test
  void 管理者と参加者には同じ問題を表示する() throws Exception {
    mockMvc.perform(post("/quiz/start").session(adminSession))
        .andExpect(status().is3xxRedirection());

    MvcResult adminResult = mockMvc.perform(get("/quiz").session(adminSession))
        .andExpect(status().isOk())
        .andReturn();
    MvcResult participantResult = mockMvc.perform(get("/quiz").session(participantSession))
        .andExpect(status().isOk())
        .andReturn();

    String adminResponse = adminResult.getResponse().getContentAsString();
    String participantResponse = participantResult.getResponse().getContentAsString();
    org.assertj.core.api.Assertions.assertThat(participantResponse)
        .contains(adminResponse.substring(adminResponse.indexOf("<h2>"),
            adminResponse.indexOf("</h2>") + "</h2>".length()));
  }

  @Test
  void 回答前は管理者に次の問題へボタンを表示しない() throws Exception {
    mockMvc.perform(post("/quiz/start").session(adminSession))
        .andExpect(status().is3xxRedirection());

    mockMvc.perform(get("/quiz").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(content().string(not(containsString("次の問題へ"))));
  }

  @Test
  void 回答後は管理者に次の問題へボタンを表示する() throws Exception {
    mockMvc.perform(post("/quiz/start").session(adminSession))
        .andExpect(status().is3xxRedirection());
    QuizQuestion question = quizAnswerService.getCurrentQuestion();

    mockMvc.perform(post("/quiz/answer").session(participantSession)
        .param("option", String.valueOf(question.getCorrectOption())))
        .andExpect(status().is3xxRedirection());

    mockMvc.perform(get("/quiz").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("次の問題へ")));
  }

  @Test
  void 管理者が次の問題へを押すと問題文が変わる() throws Exception {
    mockMvc.perform(post("/quiz/start").session(adminSession))
        .andExpect(status().is3xxRedirection());
    QuizQuestion before = quizAnswerService.getCurrentQuestion();
    mockMvc.perform(post("/quiz/answer").session(participantSession)
        .param("option", String.valueOf(before.getCorrectOption())))
        .andExpect(status().is3xxRedirection());

    mockMvc.perform(post("/quiz/next").session(adminSession))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/quiz"));

    QuizQuestion after = quizAnswerService.getCurrentQuestion();
    org.assertj.core.api.Assertions.assertThat(after.getId()).isNotEqualTo(before.getId());
  }

  @Test
  void 三十点到達後は終了表示を出して回答と次問を拒否する() throws Exception {
    mockMvc.perform(post("/quiz/start").session(adminSession))
        .andExpect(status().is3xxRedirection());

    for (int i = 0; i < 3; i++) {
      QuizQuestion question = quizAnswerService.getCurrentQuestion();
      mockMvc.perform(post("/quiz/answer").session(participantSession)
          .param("option", String.valueOf(question.getCorrectOption())))
          .andExpect(status().is3xxRedirection());
      if (i < 2) {
        mockMvc.perform(post("/quiz/next").session(adminSession))
            .andExpect(status().is3xxRedirection());
      }
    }

    mockMvc.perform(get("/quiz").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("ゲーム終了")))
        .andExpect(content().string(not(containsString("次の問題へ"))));
    mockMvc.perform(get("/quiz").session(participantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("ゲーム終了")))
        .andExpect(content().string(not(containsString("name=\"option\""))));

    QuizQuestion finishedQuestion = quizAnswerService.getCurrentQuestion();
    mockMvc.perform(post("/quiz/answer").session(participantSession)
        .param("option", "1"))
        .andExpect(status().is3xxRedirection());
    mockMvc.perform(post("/quiz/next").session(adminSession))
        .andExpect(status().is3xxRedirection());

    org.assertj.core.api.Assertions.assertThat(quizAnswerService.isFinished()).isTrue();
    org.assertj.core.api.Assertions.assertThat(quizAnswerService.getCurrentQuestion().getId())
        .isEqualTo(finishedQuestion.getId());
  }

  @Test
  void 個人戦画面は回答状態を反映するため定期更新する() throws Exception {
    mockMvc.perform(post("/quiz/start").session(adminSession))
        .andExpect(status().is3xxRedirection());

    mockMvc.perform(get("/quiz").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("window.location.reload()")))
        .andExpect(content().string(containsString("window.setInterval")));
  }

  @Test
  void 一方の個人戦ルームを開始してももう一方のルームには問題を表示しない() throws Exception {
    // ロールは"admin"というユーザー名のときだけADMINになる仕様のため、
    // 同じadminSessionで2部屋作成する(両方の所有者になる)。
    String roomAUrl = mockMvc.perform(post("/rooms/create").session(adminSession).param("mode", "INDIVIDUAL"))
        .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
    String roomBUrl = mockMvc.perform(post("/rooms/create").session(adminSession).param("mode", "INDIVIDUAL"))
        .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
    long roomAId = Long.parseLong(roomAUrl.substring(roomAUrl.lastIndexOf('/') + 1));
    long roomBId = Long.parseLong(roomBUrl.substring(roomBUrl.lastIndexOf('/') + 1));

    mockMvc.perform(post("/quiz/individual/" + roomAId + "/start").session(adminSession))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/quiz/individual/" + roomAId));

    mockMvc.perform(get("/quiz/individual/" + roomAId + "/status").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(content().string("true"));
    mockMvc.perform(get("/quiz/individual/" + roomBId + "/status").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(content().string("false"));

    MvcResult roomAResult = mockMvc.perform(get("/quiz/individual/" + roomAId).session(adminSession))
        .andExpect(status().isOk())
        .andReturn();
    String roomAResponse = roomAResult.getResponse().getContentAsString();
    List<QuizQuestion> questions = quizQuestionMapper.findAll();
    List<QuizQuestion> displayedInA = questions.stream()
        .filter(question -> roomAResponse.contains(question.getQuestionText())).toList();
    org.assertj.core.api.Assertions.assertThat(displayedInA).hasSize(1);

    String roomBResponse = mockMvc.perform(get("/quiz/individual/" + roomBId).session(adminSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("管理者が問題を開始するまでお待ちください。")))
        .andReturn().getResponse().getContentAsString();
    questions.forEach(question -> org.assertj.core.api.Assertions.assertThat(roomBResponse)
        .doesNotContain(question.getQuestionText()));
  }

  @Test
  void 回答と得点は個人戦ルームごとに独立する() throws Exception {
    long roomAId = createIndividualRoom();
    long roomBId = createIndividualRoom();
    startIndividualRoom(roomAId);
    startIndividualRoom(roomBId);

    QuizQuestion questionA = quizAnswerService.getCurrentQuestionForRoom(roomAId);
    QuizQuestion questionB = quizAnswerService.getCurrentQuestionForRoom(roomBId);
    mockMvc.perform(post("/quiz/individual/" + roomAId + "/answer").session(participantSession)
        .param("option", String.valueOf(questionA.getCorrectOption())))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/quiz/individual/" + roomAId));

    mockMvc.perform(get("/quiz/individual/" + roomAId).session(participantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("得点: <span>10</span>")))
        .andExpect(content().string(not(containsString("name=\"option\""))));
    mockMvc.perform(get("/quiz/individual/" + roomBId).session(participantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("得点: <span>0</span>")))
        .andExpect(content().string(containsString("name=\"option\"")));

    mockMvc.perform(post("/quiz/individual/" + roomBId + "/answer").session(participantSession)
        .param("option", String.valueOf(questionB.getCorrectOption())))
        .andExpect(status().is3xxRedirection());
    org.assertj.core.api.Assertions.assertThat(quizAnswerService.getScore(roomAId,
        (String) participantSession.getAttribute("internalId"))).isEqualTo(10);
    org.assertj.core.api.Assertions.assertThat(quizAnswerService.getScore(roomBId,
        (String) participantSession.getAttribute("internalId"))).isEqualTo(10);
  }

  @Test
  void 次問と三十点到達後の終了状態は個人戦ルームごとに独立する() throws Exception {
    long roomAId = createIndividualRoom();
    long roomBId = createIndividualRoom();
    startIndividualRoom(roomAId);
    startIndividualRoom(roomBId);
    QuizQuestion roomBQuestion = quizAnswerService.getCurrentQuestionForRoom(roomBId);

    // Aだけ進め、Bの表示中の問題と進行状態が保たれることを確認する。
    QuizQuestion firstAQuestion = quizAnswerService.getCurrentQuestionForRoom(roomAId);
    mockMvc.perform(post("/quiz/individual/" + roomAId + "/answer").session(participantSession)
        .param("option", String.valueOf(firstAQuestion.getCorrectOption())))
        .andExpect(status().is3xxRedirection());
    mockMvc.perform(post("/quiz/individual/" + roomAId + "/next").session(adminSession))
        .andExpect(status().is3xxRedirection());
    org.assertj.core.api.Assertions.assertThat(quizAnswerService.getCurrentQuestionForRoom(roomAId).getId())
        .isNotEqualTo(firstAQuestion.getId());
    org.assertj.core.api.Assertions.assertThat(quizAnswerService.getCurrentQuestionForRoom(roomBId).getId())
        .isEqualTo(roomBQuestion.getId());

    // Aでは正解を重ねて30点にし、未回答のBには終了状態を波及させない。
    for (int i = 0; i < 2; i++) {
      QuizQuestion currentAQuestion = quizAnswerService.getCurrentQuestionForRoom(roomAId);
      mockMvc.perform(post("/quiz/individual/" + roomAId + "/answer").session(participantSession)
          .param("option", String.valueOf(currentAQuestion.getCorrectOption())))
          .andExpect(status().is3xxRedirection());
      if (i == 0) {
        mockMvc.perform(post("/quiz/individual/" + roomAId + "/next").session(adminSession))
            .andExpect(status().is3xxRedirection());
      }
    }

    mockMvc.perform(get("/quiz/individual/" + roomAId).session(participantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("ゲーム終了")))
        .andExpect(content().string(not(containsString("name=\"option\""))));
    mockMvc.perform(get("/quiz/individual/" + roomBId).session(participantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(not(containsString("ゲーム終了"))))
        .andExpect(content().string(containsString("name=\"option\"")));
    org.assertj.core.api.Assertions.assertThat(quizAnswerService.isFinished(roomBId)).isFalse();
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
