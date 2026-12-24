package oit.is.t3.isdev_t3.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import oit.is.t3.isdev_t3.model.QuizQuestion;

@SpringBootTest
class QuizQuestionMapperTest {

  @Autowired
  private QuizQuestionMapper quizQuestionMapper;

  @Test
  void 登録済み問題を100件重複なく4ジャンルで取得できる() {
    List<QuizQuestion> questions = quizQuestionMapper.findAll();

    assertThat(questions).hasSize(100);
    assertThat(questions).extracting(QuizQuestion::getQuestionText).doesNotHaveDuplicates();
    assertThat(questions).allSatisfy(question -> {
      assertThat(question.getId()).isPositive();
      assertThat(question.getGenreId()).isBetween(1, 4);
      assertThat(question.getGenre()).isNotBlank();
      assertThat(question.getQuestionText()).isNotBlank();
      assertThat(question.getOptionA()).isNotBlank();
      assertThat(question.getOptionB()).isNotBlank();
      assertThat(question.getOptionC()).isNotBlank();
      assertThat(question.getOptionD()).isNotBlank();
      assertThat(question.getCorrectOption()).isBetween(1, 4);
    });
    assertThat(questions.stream().map(QuizQuestion::getGenre).distinct()).containsExactlyInAnyOrder(
        "地理", "モンスト", "HUNTER×HUNTER", "バスケ");
    assertThat(questions).filteredOn(question -> question.getGenreId() == 1).hasSize(25);
    assertThat(questions).filteredOn(question -> question.getGenreId() == 2).hasSize(25);
    assertThat(questions).filteredOn(question -> question.getGenreId() == 3).hasSize(25);
    assertThat(questions).filteredOn(question -> question.getGenreId() == 4).hasSize(25);
  }

  @Test
  void ジャンル別検索とジャンル一覧を取得できる() {
    assertThat(quizQuestionMapper.findByGenre("地理")).hasSize(25);
    assertThat(quizQuestionMapper.findByGenreId(2)).hasSize(25);
    assertThat(quizQuestionMapper.findGenres()).containsExactlyInAnyOrder(
        "地理", "モンスト", "HUNTER×HUNTER", "バスケ");
  }
}
