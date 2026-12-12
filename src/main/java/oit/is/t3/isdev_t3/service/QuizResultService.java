package oit.is.t3.isdev_t3.service;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class QuizResultService {

  private final QuizAnswerService quizAnswerService;
  private final TeamQuizService teamQuizService;

  public QuizResultService(QuizAnswerService quizAnswerService, TeamQuizService teamQuizService) {
    this.quizAnswerService = quizAnswerService;
    this.teamQuizService = teamQuizService;
  }

  public boolean isIndividualFinished() {
    return quizAnswerService.isFinished();
  }

  public List<RankingEntry> individualRanking() {
    return quizAnswerService.getScores().entrySet().stream()
        .map(e -> new RankingEntry(
            quizAnswerService.getDisplayName(e.getKey()),
            e.getValue()))
        .sorted(Comparator.comparingInt(RankingEntry::score).reversed())
        .collect(Collectors.toList());
  }

  public boolean isTeamFinished(long roomId) {
    return teamQuizService.isFinished(roomId);
  }

  public List<RankingEntry> teamRanking(long roomId) {
    return teamQuizService.getFinalTeamScores(roomId).entrySet().stream()
        .map(e -> new RankingEntry("チーム" + e.getKey(), e.getValue()))
        .sorted(Comparator.comparingInt(RankingEntry::score).reversed())
        .collect(Collectors.toList());
  }

  public record RankingEntry(String name, int score) {
  }
}
