package oit.is.t3.isdev_t3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class IsdevT3ApplicationTests {
  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private Environment environment;

  @Test
  void contextLoads() {
  }

  @Test
  void serverUsesPort80() {
    assertEquals("80", environment.getProperty("server.port"));
  }

  @Test
  void initializationRemovesPasswordUsersAndLoadsAllQuizQuestions() {
    Integer usersTableCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES "
            + "WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_NAME = 'USERS'",
        Integer.class);
    Integer quizQuestionCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM quiz_questions",
        Integer.class);

    assertEquals(0, usersTableCount);
    assertEquals(103, quizQuestionCount);
  }

  @Test
  void rootDisplaysTopPageWithLoginLink() throws Exception {
    mockMvc.perform(get("/"))
        .andExpect(status().isOk())
        .andExpect(forwardedUrl("index.html"));

    var result = mockMvc.perform(get("/index.html"))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith("text/html"))
        .andReturn();
    String page = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    assertTrue(page.contains("<h1>isdev-t3</h1>"));
    assertTrue(page.contains("href=\"/login\">ログイン</a>"));
  }

}
