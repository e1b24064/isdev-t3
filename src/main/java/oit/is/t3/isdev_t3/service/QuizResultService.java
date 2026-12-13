package oit.is.t3.isdev_t3.service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
    Map<String, Integer> displayNameCounts = new HashMap<>();
    Map<String, Integer> displayNameNumbers = new HashMap<>();

    List<Map.Entry<String, Integer>> entries = quizAnswerService.getScores().entrySet().stream()
        .sorted(Comparator
            .comparingInt((Map.Entry<String, Integer> e) -> e.getValue()).reversed()
            .thenComparing(Map.Entry::getKey))
        .collect(Collectors.toList());

    for (Map.Entry<String, Integer> entry : entries) {
      String displayName = quizAnswerService.getDisplayName(entry.getKey());
      displayNameCounts.merge(displayName, 1, Integer::sum);
    }

    return entries.stream()
        .map(entry -> {
          String displayName = quizAnswerService.getDisplayName(entry.getKey());
          if (displayNameCounts.get(displayName) > 1) {
            int number = displayNameNumbers.merge(displayName, 1, Integer::sum);
            displayName = displayName + " (" + number + ")";
          }
          return new RankingEntry(displayName, entry.getValue());
        })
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
