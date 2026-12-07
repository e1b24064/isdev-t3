package oit.is.t3.isdev_t3;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import oit.is.t3.isdev_t3.mapper.TeamMapper;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;

@SpringBootTest
@AutoConfigureMockMvc
class RoomControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private TeamMapper teamMapper;

  private MockHttpSession adminSession;
  private MockHttpSession participantSession;

  @BeforeEach
  void setUp() throws Exception {
    adminSession = new MockHttpSession();
    participantSession = new MockHttpSession();

    mockMvc.perform(post("/login")
        .session(adminSession)
        .param("username", "admin")
        .param("password", "p@ss"));

    mockMvc.perform(post("/login")
        .session(participantSession)
        .param("username", "participant")
        .param("password", "p@ss"));
  }

  @Test
  void adminCanCreateRoomAndSeeAdminControls() throws Exception {
    MvcResult createResult = mockMvc.perform(post("/rooms/create")
        .session(adminSession)
        .param("mode", "INDIVIDUAL"))
        .andExpect(status().is3xxRedirection())
        .andReturn();
    String roomUrl = createResult.getResponse().getRedirectedUrl();

    mockMvc.perform(get("/title")
        .session(adminSession))
        .andExpect(status().isOk())
        .andExpect(view().name("title"))
        .andExpect(content().string(containsString("<summary>部屋を作成</summary>")))
        .andExpect(content().string(containsString("value=\"INDIVIDUAL\"")))
        .andExpect(content().string(containsString("value=\"TEAM\"")))
        .andExpect(content().string(not(containsString("現在の部屋"))));

    mockMvc.perform(get(roomUrl)
        .session(adminSession))
        .andExpect(status().isOk())
        .andExpect(view().name("room"))
        .andExpect(content().string(containsString("個人戦")))
        .andExpect(content().string(containsString("ゲーム開始")));
  }

  @Test
  void participantCanJoinRoomAndCannotSeeStartButton() throws Exception {
    String roomUrl = mockMvc.perform(post("/rooms/create")
        .session(adminSession)
        .param("mode", "TEAM"))
        .andExpect(status().is3xxRedirection())
        .andReturn()
        .getResponse()
        .getRedirectedUrl();

    mockMvc.perform(post(roomUrl + "/join")
        .session(participantSession))
        .andExpect(status().is3xxRedirection());

    mockMvc.perform(get(roomUrl)
        .session(participantSession))
        .andExpect(status().isOk())
        .andExpect(view().name("room"))
        .andExpect(content().string(containsString("チーム戦")))
        .andExpect(content().string(containsString("participant")))
        .andExpect(content().string(containsString("window.setInterval(checkQuizStarted, 3000)")))
        .andExpect(content().string(containsString("/quiz/team/${roomId}/status")))
        .andExpect(content().string(containsString("/quiz/team/${roomId}")))
        .andExpect(content().string(not(containsString("現在の部屋"))))
        .andExpect(content().string(not(containsString("ゲーム開始"))));
  }

  @Test
  void adminCanRefreshParticipantListAfterParticipantJoins() throws Exception {
    String roomUrl = mockMvc.perform(post("/rooms/create")
        .session(adminSession)
        .param("mode", "TEAM"))
        .andExpect(status().is3xxRedirection())
        .andReturn()
        .getResponse()
        .getRedirectedUrl();

    mockMvc.perform(post(roomUrl + "/join")
        .session(participantSession))
        .andExpect(status().is3xxRedirection());

    mockMvc.perform(get(roomUrl + "/participants")
        .session(adminSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].displayName").value("participant"))
        .andExpect(jsonPath("$[0].participantId").isNotEmpty());

    mockMvc.perform(get(roomUrl)
        .session(adminSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("setInterval(refreshParticipants, 3000)")))
        .andExpect(content().string(containsString("/participants`")));
  }

  @Test
  void duplicateNamesAreNumberedOnlyInRoomAndPreferencesUseParticipantIds() throws Exception {
    String roomUrl = createRoom("TEAM");
    String roomId = roomUrl.substring("/rooms/".length());
    MockHttpSession firstDuplicateSession = login("same-player");
    MockHttpSession secondDuplicateSession = login("same-player");
    MockHttpSession uniqueSession = login("unique-player");

    for (MockHttpSession session : new MockHttpSession[] {
        firstDuplicateSession, secondDuplicateSession, uniqueSession
    }) {
      mockMvc.perform(post(roomUrl + "/join").session(session))
          .andExpect(status().is3xxRedirection());
    }

    mockMvc.perform(get(roomUrl + "/participants").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].displayName").value("same-player (1)"))
        .andExpect(jsonPath("$[1].displayName").value("same-player (2)"))
        .andExpect(jsonPath("$[2].displayName").value("unique-player"));

    mockMvc.perform(get(roomUrl).session(firstDuplicateSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("same-player (1)")))
        .andExpect(content().string(containsString("same-player (2)")))
        .andExpect(content().string(containsString("unique-player")))
        .andExpect(content().string(not(containsString("unique-player (1)"))))
        .andExpect(content().string(containsString("value=\"" + secondDuplicateSession.getId() + "\"")))
        .andExpect(content().string(not(containsString("value=\"" + firstDuplicateSession.getId() + "\""))));

    mockMvc.perform(post(roomUrl + "/preference")
        .session(firstDuplicateSession)
        .param("preferredParticipantId", secondDuplicateSession.getId()))
        .andExpect(status().is3xxRedirection());

    TeamMapper.PreferenceRow preference = teamMapper.selectPreferencesByRoom(Long.parseLong(roomId)).get(0);
    org.junit.jupiter.api.Assertions.assertEquals(firstDuplicateSession.getId(), preference.participantId());
    org.junit.jupiter.api.Assertions.assertEquals(secondDuplicateSession.getId(), preference.preferredParticipantId());

    mockMvc.perform(post(roomUrl + "/assign-teams").session(adminSession))
        .andExpect(status().is3xxRedirection());

    var members = teamMapper.selectMembersByRoom(Long.parseLong(roomId));
    org.junit.jupiter.api.Assertions.assertEquals(3, members.size());
    org.junit.jupiter.api.Assertions.assertTrue(members.stream()
        .anyMatch(member -> member.participantId().equals(firstDuplicateSession.getId())));
    org.junit.jupiter.api.Assertions.assertTrue(members.stream()
        .anyMatch(member -> member.participantId().equals(secondDuplicateSession.getId())));

    mockMvc.perform(get(roomUrl + "/teams").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("same-player (1)")))
        .andExpect(content().string(containsString("same-player (2)")))
        .andExpect(content().string(containsString("unique-player")));
  }

  @Test
  void participantLeavingRemovesNameFromAdminParticipantList() throws Exception {
    String roomUrl = mockMvc.perform(post("/rooms/create")
        .session(adminSession)
        .param("mode", "TEAM"))
        .andExpect(status().is3xxRedirection())
        .andReturn()
        .getResponse()
        .getRedirectedUrl();

    mockMvc.perform(post(roomUrl + "/join")
        .session(participantSession))
        .andExpect(status().is3xxRedirection());

    mockMvc.perform(get(roomUrl)
        .session(participantSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("ルームから退出")));

    mockMvc.perform(post(roomUrl + "/leave")
        .session(participantSession))
        .andExpect(status().is3xxRedirection());

    mockMvc.perform(get(roomUrl + "/participants")
        .session(adminSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isEmpty());
  }

  @Test
  void onlyRoomCreatingAdminCanSeeStartButton() throws Exception {
    String roomUrl = mockMvc.perform(post("/rooms/create")
        .session(adminSession)
        .param("mode", "INDIVIDUAL"))
        .andExpect(status().is3xxRedirection())
        .andReturn()
        .getResponse()
        .getRedirectedUrl();

    MockHttpSession anotherAdminSession = new MockHttpSession();
    mockMvc.perform(post("/login")
        .session(anotherAdminSession)
        .param("username", "admin")
        .param("password", "p@ss"));

    mockMvc.perform(get(roomUrl)
        .session(anotherAdminSession))
        .andExpect(status().isOk())
        .andExpect(content().string(not(containsString("ゲーム開始"))));
  }

  @Test
  void fortyFirstParticipantIsRejectedWithOverCapacityMessage() throws Exception {
    String roomUrl = mockMvc.perform(post("/rooms/create")
        .session(adminSession)
        .param("mode", "TEAM"))
        .andExpect(status().is3xxRedirection())
        .andReturn()
        .getResponse()
        .getRedirectedUrl();

    // 定員ちょうどの40人を参加させる
    for (int i = 0; i < 40; i++) {
      MockHttpSession session = new MockHttpSession();
      mockMvc.perform(post("/login")
          .session(session)
          .param("username", "participant")
          .param("password", "p@ss"));

      mockMvc.perform(post(roomUrl + "/join")
          .session(session))
          .andExpect(status().is3xxRedirection());
    }

    mockMvc.perform(get(roomUrl + "/participants")
        .session(adminSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(40));

    // 41人目
    MockHttpSession overflowSession = new MockHttpSession();
    mockMvc.perform(post("/login")
        .session(overflowSession)
        .param("username", "participant")
        .param("password", "p@ss"));

    mockMvc.perform(post(roomUrl + "/join")
        .session(overflowSession))
        .andExpect(status().is3xxRedirection())
        .andExpect(flash().attribute("joinError", containsString("定員")));

    // 参加者数が40人のまま増えていないことを確認
    mockMvc.perform(get(roomUrl + "/participants")
        .session(adminSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(40));

    // リダイレクト後のルーム画面にエラーメッセージが表示されることを確認
    mockMvc.perform(get(roomUrl)
        .session(overflowSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("定員(40人)に達しているため参加できません。")));
  }

  private String createRoom(String mode) throws Exception {
    return mockMvc.perform(post("/rooms/create")
        .session(adminSession)
        .param("mode", mode))
        .andExpect(status().is3xxRedirection())
        .andReturn()
        .getResponse()
        .getRedirectedUrl();
  }

  private MockHttpSession login(String username) throws Exception {
    MockHttpSession session = new MockHttpSession();
    mockMvc.perform(post("/login")
        .session(session)
        .param("username", username))
        .andExpect(status().is3xxRedirection());
    return session;
  }
}
