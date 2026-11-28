package oit.is.t3.isdev_t3;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
}
