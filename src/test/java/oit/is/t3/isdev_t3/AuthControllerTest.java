package oit.is.t3.isdev_t3;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Test
  void adminCanLoginAndSeeRoomCreationControls() throws Exception {
    MvcResult loginResult = mockMvc.perform(post("/login")
        .param("username", "admin"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/title"))
        .andReturn();

    MockHttpSession adminSession = (MockHttpSession) loginResult.getRequest().getSession(false);
    assertEquals("ADMIN", adminSession.getAttribute("role"));

    mockMvc.perform(get("/title").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(view().name("title"))
        .andExpect(content().string(containsString("部屋を作成")))
        .andExpect(content().string(containsString("個人戦")))
        .andExpect(content().string(containsString("チーム戦")))
        .andExpect(content().string(containsString("action=\"/logout\" method=\"post\"")))
        .andExpect(content().string(containsString("onsubmit=\"return confirm('ログアウトしてもよろしいですか？')\"")))
        .andExpect(content().string(containsString("ログアウト")));
  }

  @Test
  void participantCanLoginAndSeeRoomJoinControlsWithoutAdminControls() throws Exception {
    MvcResult loginResult = mockMvc.perform(post("/login")
        .param("username", "participant"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/title"))
        .andReturn();

    MockHttpSession participantSession = (MockHttpSession) loginResult.getRequest().getSession(false);
    assertEquals("PARTICIPANT", participantSession.getAttribute("role"));

    mockMvc.perform(get("/title").session(participantSession))
        .andExpect(status().isOk())
        .andExpect(view().name("title"))
        .andExpect(content().string(containsString("部屋に参加")))
        .andExpect(content().string(containsString("部屋ID")))
        .andExpect(content().string(not(containsString("部屋を作成"))))
        .andExpect(content().string(containsString("action=\"/logout\" method=\"post\"")))
        .andExpect(content().string(containsString("onsubmit=\"return confirm('ログアウトしてもよろしいですか？')\"")))
        .andExpect(content().string(containsString("ログアウト")));
  }

  @Test
  void adminAndParticipantCanLogoutAndCannotReturnToTitle() throws Exception {
    for (String username : List.of("admin", "participant")) {
      MockHttpSession session = login(username);

      mockMvc.perform(post("/logout").session(session))
          .andExpect(status().is3xxRedirection())
          .andExpect(redirectedUrl("/login"));

      assertTrue(session.isInvalid());
      // 破棄済みセッションを再利用せず、新しい未ログイン要求として保護画面を確認する。
      mockMvc.perform(get("/title"))
          .andExpect(status().is3xxRedirection())
          .andExpect(redirectedUrl("/login"));
    }
  }

  @Test
  void loginPageDoesNotAskForPassword() throws Exception {
    mockMvc.perform(get("/login"))
        .andExpect(status().isOk())
        .andExpect(view().name("login"))
        .andExpect(content().string(not(containsString("id=\"password\""))));
  }

  @Test
  void adminUsernameIsMatchedCaseSensitively() throws Exception {
    MockHttpSession session = login("Admin");
    assertEquals("PARTICIPANT", session.getAttribute("role"));
  }

  @Test
  void titlePageDisplaysUsernameWithoutNumberForDuplicateLogins() throws Exception {
    MockHttpSession firstSession = login("duplicate");
    MockHttpSession secondSession = login("duplicate");

    assertNotNull(firstSession.getAttribute("internalId"));
    assertNotNull(secondSession.getAttribute("internalId"));
    assertNotEquals(firstSession.getAttribute("internalId"), secondSession.getAttribute("internalId"));
    assertEquals("duplicate", firstSession.getAttribute("displayName"));
    assertEquals("duplicate", secondSession.getAttribute("displayName"));

    mockMvc.perform(get("/title").session(firstSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("ログイン中: <span>duplicate</span>")));
    mockMvc.perform(get("/title").session(secondSession))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("ログイン中: <span>duplicate</span>")));
  }

  @Test
  void titlePageDisplaysUniqueUsernameWithoutNumber() throws Exception {
    MockHttpSession session = login("single-player");

    mockMvc.perform(get("/title").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("ログイン中: <span>single-player</span>")))
        .andExpect(content().string(not(containsString("single-player ("))));
  }

  @Test
  void additionalParticipantsCanLoginWithoutPasswords() throws Exception {
    for (String username : List.of("participant3", "participant4")) {
      mockMvc.perform(post("/login").param("username", username))
          .andExpect(status().is3xxRedirection())
          .andExpect(redirectedUrl("/title"));
    }
  }

  private MockHttpSession login(String username) throws Exception {
    MvcResult loginResult = mockMvc.perform(post("/login").param("username", username))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/title"))
        .andReturn();
    return (MockHttpSession) loginResult.getRequest().getSession(false);
  }
}
