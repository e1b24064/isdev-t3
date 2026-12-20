package oit.is.t3.isdev_t3;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class VisualStyleTest {

  @Autowired
  private MockMvc mockMvc;

  @Test
  void commonStylesheetIsServedWithResponsiveAndAccessibleRules() throws Exception {
    // ブラウザーへCSSが配信され、狭い画面とキーボード操作向けの規則が含まれることを確認する。
    mockMvc.perform(get("/css/app.css"))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith("text/css"))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("@media (max-width: 40rem)")))
        .andExpect(content().string(org.hamcrest.Matchers.containsString(":focus-visible")));
  }

  @Test
  void everyPrimaryPageReferencesTheCommonStylesheet() throws IOException {
    // Thymeleafのロール別表示に依存せず、主要画面とトップページに共通CSSが残ることを確認する。
    for (String page : List.of("templates/login.html", "templates/title.html", "templates/room.html",
        "templates/quiz.html", "templates/result.html", "static/index.html")) {
      ClassPathResource resource = new ClassPathResource(page);
      String html;
      try (var input = resource.getInputStream()) {
        html = new String(input.readAllBytes(), StandardCharsets.UTF_8);
      }
      assertTrue(html.contains("href=\"/css/app.css\""),
          () -> page + " must reference /css/app.css");
      assertTrue(html.contains("name=\"viewport\""),
          () -> page + " must declare a responsive viewport");
    }
  }
}
