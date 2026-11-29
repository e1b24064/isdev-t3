package oit.is.t3.isdev_t3.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import oit.is.t3.isdev_t3.model.QuizQuestion;

@Service
public class TeamQuizService {

  private static final int TARGET_SCORE = 30;

  private final Map<Long, TeamRoomState> rooms = new ConcurrentHashMap<>();

  public synchronized void startRoom(long roomId, Map<Integer, List<String>> teams,
      QuizQuestion question) {
    Map<Integer, TeamState> states = new LinkedHashMap<>();
    for (Map.Entry<Integer, List<String>> entry : teams.entrySet()) {
      states.put(entry.getKey(), new TeamState(new ArrayList<>(entry.getValue())));
    }
    rooms.put(roomId, new TeamRoomState(question, states));
  }

  public synchronized boolean isStarted(long roomId) {
    TeamRoomState state = rooms.get(roomId);
    return state != null;
  }

  public synchronized QuizQuestion getCurrentQuestion(long roomId) {
    TeamRoomState state = rooms.get(roomId);
    return state == null ? null : state.question;
  }

  public synchronized Integer getTeamNumber(long roomId, String username) {
    TeamRoomState state = rooms.get(roomId);
    if (state == null) {
      return null;
    }
    for (Map.Entry<Integer, TeamState> entry : state.teams.entrySet()) {
      if (entry.getValue().members.contains(username)) {
        return entry.getKey();
      }
    }
    return null;
  }

  public synchronized boolean addChatMessage(long roomId, int teamNumber, String username,
      String message) {
    TeamRoomState state = rooms.get(roomId);
    if (state == null || message == null || message.isBlank()) {
      return false;
    }
    TeamState team = state.teams.get(teamNumber);
    if (team == null || !team.members.contains(username)) {
      return false;
    }
    team.chat.add(new ChatMessage(username, message.trim()));
    return true;
  }

  public synchronized List<ChatMessage> getChatMessages(long roomId, int teamNumber) {
    TeamRoomState state = rooms.get(roomId);
    if (state == null) {
      return Collections.emptyList();
    }
    TeamState team = state.teams.get(teamNumber);
    return team == null ? Collections.emptyList() : new ArrayList<>(team.chat);
  }

  public synchronized boolean claimAnswer(long roomId, int teamNumber, String username) {
    TeamRoomState state = rooms.get(roomId);
    if (state == null || state.answeringTeamNumber != null || state.finished) {
      return false;
    }
    TeamState team = state.teams.get(teamNumber);
    if (team == null || team.members.isEmpty() || team.answered
        || team.answerer != null) {
      return false;
    }
    String nextRespondent = team.members.get(team.currentMemberIndex);
    if (!nextRespondent.equals(username)) {
      return false;
    }
    state.answeringTeamNumber = teamNumber;
    team.answerer = username;
    return true;
  }

  public synchronized boolean isAnswerer(long roomId, int teamNumber, String username) {
    TeamRoomState state = rooms.get(roomId);
    if (state == null) {
      return false;
    }
    TeamState team = state.teams.get(teamNumber);
    return team != null && username.equals(team.answerer) && !team.answered;
  }

  public synchronized AnswerResult answer(long roomId, int teamNumber, String username,
      int selectedOption) {
    TeamRoomState state = rooms.get(roomId);
    if (state == null || state.finished) {
      return AnswerResult.notAllowed(getTeamScore(roomId, teamNumber));
    }
    TeamState team = state.teams.get(teamNumber);
    if (team == null || team.answered || !username.equals(team.answerer)) {
      return AnswerResult.notAllowed(getTeamScore(roomId, teamNumber));
    }

    boolean correct = state.question.getCorrectOption() == selectedOption;
    team.score += correct ? 10 : -10;
    team.answered = true;
    state.answeringTeamNumber = null;

    if (team.score >= TARGET_SCORE) {
      state.finished = true;
    }

    return new AnswerResult(true, correct, team.score);
  }

  public synchronized int getTeamScore(long roomId, int teamNumber) {
    TeamRoomState state = rooms.get(roomId);
    if (state == null) {
      return 0;
    }
    TeamState team = state.teams.get(teamNumber);
    return team == null ? 0 : team.score;
  }

  public synchronized void nextQuestion(long roomId, QuizQuestion question) {
    TeamRoomState state = rooms.get(roomId);
    if (state == null) {
      return;
    }
    state.question = question;
    state.answeringTeamNumber = null;
    for (TeamState team : state.teams.values()) {
      team.answered = false;
      team.answerer = null;
      if (!team.members.isEmpty()) {
        int currentIndex = team.currentMemberIndex;
        team.currentMemberIndex = (currentIndex + 1) % team.members.size();
      }
    }
  }

  public synchronized String getNextRespondent(long roomId, int teamNumber) {
    TeamRoomState state = rooms.get(roomId);
    if (state == null) {
      return null;
    }
    TeamState team = state.teams.get(teamNumber);
    if (team == null || team.members.isEmpty()) {
      return null;
    }
    return team.members.get(team.currentMemberIndex);
  }

  public synchronized Map<Integer, Map<String, Object>> getTeamStates(long roomId) {
    TeamRoomState state = rooms.get(roomId);
    if (state == null) {
      return Map.of();
    }

    Map<Integer, Map<String, Object>> result = new LinkedHashMap<>();
    for (Map.Entry<Integer, TeamState> entry : state.teams.entrySet()) {
      Map<String, Object> teamState = new LinkedHashMap<>();
      teamState.put("score", entry.getValue().score);
      teamState.put("nextRespondent", getNextRespondent(roomId, entry.getKey()));
      teamState.put("answered", entry.getValue().answered);
      result.put(entry.getKey(), teamState);
    }
    return result;
  }

  public synchronized boolean canClaimAnswer(long roomId, int teamNumber, String username) {
    TeamRoomState state = rooms.get(roomId);
    if (state == null || state.answeringTeamNumber != null || state.finished) {
      return false;
    }
    TeamState team = state.teams.get(teamNumber);
    return team != null && !team.answered && !team.members.isEmpty()
        && username.equals(team.members.get(team.currentMemberIndex));
  }

  public synchronized Integer getAnsweringTeamNumber(long roomId) {
    TeamRoomState state = rooms.get(roomId);
    return state == null ? null : state.answeringTeamNumber;
  }

  public synchronized boolean isFinished(long roomId) {
    TeamRoomState state = rooms.get(roomId);
    return state != null && state.finished;
  }

  public synchronized Map<Integer, Integer> getFinalTeamScores(long roomId) {
    TeamRoomState state = rooms.get(roomId);
    if (state == null) {
      return Map.of();
    }
    Map<Integer, Integer> scores = new LinkedHashMap<>();
    state.teams.forEach((num, team) -> scores.put(num, team.score));
    return scores;
  }

  public record ChatMessage(String username, String message) {
  }

  public record AnswerResult(boolean accepted, boolean correct, int score) {

    static AnswerResult notAllowed(int score) {
      return new AnswerResult(false, false, score);
    }
  }

  private static class TeamRoomState {
    private QuizQuestion question;
    private final Map<Integer, TeamState> teams;
    private Integer answeringTeamNumber;
    private boolean finished;

    TeamRoomState(QuizQuestion question, Map<Integer, TeamState> teams) {
      this.question = question;
      this.teams = teams;
    }
  }

  private static class TeamState {
    private final List<String> members;
    private final List<ChatMessage> chat = new ArrayList<>();
    private int currentMemberIndex;
    private String answerer;
    private boolean answered;
    private int score;

    TeamState(List<String> members) {
      this.members = members;
    }
  }
}
