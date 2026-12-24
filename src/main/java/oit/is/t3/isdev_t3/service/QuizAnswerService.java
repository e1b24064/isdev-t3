package oit.is.t3.isdev_t3.service;

import java.util.HashMap;
import java.util.Map;
import oit.is.t3.isdev_t3.model.QuizQuestion;
import org.springframework.stereotype.Service;

@Service
public class QuizAnswerService {

  private static final int TARGET_SCORE = 30;

  private QuizQuestion currentQuestion;
  private String answerer;
  private boolean answered;
  private boolean finished;
  private final Map<String, Integer> scores = new HashMap<>();
  private final Map<String, String> displayNames = new HashMap<>();

  // 旧 /quiz の状態は維持しつつ、ルーム戦は状態一式を別々に保持する。
  private final Map<Long, IndividualRoomState> individualRooms = new HashMap<>();

  public synchronized void registerParticipant(String internalId, String displayName) {
    if (internalId != null) {
      scores.putIfAbsent(internalId, 0);
      if (displayName != null) {
        displayNames.put(internalId, displayName);
      }
    }
  }

  public synchronized void start(QuizQuestion question) {
    currentQuestion = question;
    answerer = null;
    answered = false;
    finished = false;
    scores.clear();
    displayNames.clear();
  }

  public synchronized void nextQuestion(QuizQuestion question) {
    if (finished) {
      return;
    }
    currentQuestion = question;
    answerer = null;
    answered = false;
  }

  public synchronized boolean isStarted() {
    return currentQuestion != null;
  }

  public synchronized QuizQuestion getCurrentQuestion() {
    return currentQuestion;
  }

  public synchronized void startForRoom(long roomId, QuizQuestion question) {
    IndividualRoomState state = new IndividualRoomState();
    state.currentQuestion = question;
    individualRooms.put(roomId, state);
  }

  public synchronized void nextQuestionForRoom(long roomId, QuizQuestion question) {
    IndividualRoomState state = individualRooms.get(roomId);
    if (state == null || state.finished) {
      return;
    }
    state.currentQuestion = question;
    state.answerer = null;
    state.answered = false;
  }

  public synchronized boolean isStartedForRoom(long roomId) {
    IndividualRoomState state = individualRooms.get(roomId);
    return state != null && state.currentQuestion != null;
  }

  public synchronized QuizQuestion getCurrentQuestionForRoom(long roomId) {
    IndividualRoomState state = individualRooms.get(roomId);
    return state == null ? null : state.currentQuestion;
  }

  public synchronized boolean canAttempt(long roomId, String internalId, String displayName) {
    IndividualRoomState state = individualRooms.get(roomId);
    if (state == null) {
      return false;
    }
    registerParticipant(state, internalId, displayName);
    return state.currentQuestion != null && !state.answered && !state.finished
        && (state.answerer == null || internalId.equals(state.answerer));
  }

  public synchronized boolean hasAnswerer(long roomId) {
    IndividualRoomState state = individualRooms.get(roomId);
    return state != null && state.answerer != null;
  }

  public synchronized boolean isAnswered(long roomId) {
    IndividualRoomState state = individualRooms.get(roomId);
    return state != null && state.answered;
  }

  public synchronized boolean isFinished(long roomId) {
    IndividualRoomState state = individualRooms.get(roomId);
    return state != null && state.finished;
  }

  public synchronized int getScore(long roomId, String internalId) {
    IndividualRoomState state = individualRooms.get(roomId);
    return state == null || internalId == null ? 0 : state.scores.getOrDefault(internalId, 0);
  }

  public synchronized AnswerResult answer(long roomId, String internalId, String displayName,
      int selectedOption) {
    IndividualRoomState state = individualRooms.get(roomId);
    if (state == null) {
      return AnswerResult.notAllowed(0);
    }
    registerParticipant(state, internalId, displayName);
    if (state.currentQuestion == null || state.finished || state.answered
        || (state.answerer != null && !internalId.equals(state.answerer))) {
      return AnswerResult.notAllowed(getScore(roomId, internalId));
    }

    state.answerer = internalId;
    boolean correct = state.currentQuestion.getCorrectOption() == selectedOption;
    int score = getScore(roomId, internalId) + (correct ? 10 : -10);
    state.scores.put(internalId, score);
    state.answered = true;
    if (score >= TARGET_SCORE) {
      state.finished = true;
    }
    return new AnswerResult(true, correct, score);
  }

  private void registerParticipant(IndividualRoomState state, String internalId, String displayName) {
    if (internalId != null) {
      state.scores.putIfAbsent(internalId, 0);
      if (displayName != null) {
        state.displayNames.put(internalId, displayName);
      }
    }
  }

  public synchronized boolean claim(String internalId, String displayName) {
    registerParticipant(internalId, displayName);
    if (!isStarted() || finished || answerer != null || answered) {
      return false;
    }
    answerer = internalId;
    return true;
  }

  public synchronized boolean isAnswerer(String internalId) {
    return internalId != null && internalId.equals(answerer) && !answered;
  }

  public synchronized boolean canAttempt(String internalId, String displayName) {
    registerParticipant(internalId, displayName);
    return isStarted() && !answered && !finished && (answerer == null || isAnswerer(internalId));
  }

  public synchronized boolean hasAnswerer() {
    return answerer != null;
  }

  public synchronized int getScore(String internalId) {
    return internalId == null ? 0 : scores.getOrDefault(internalId, 0);
  }

  public synchronized String getDisplayName(String internalId) {
    return internalId == null ? null : displayNames.get(internalId);
  }

  public synchronized boolean isFinished() {
    return finished;
  }

  public synchronized Map<String, Integer> getScores() {
    return Map.copyOf(scores);
  }

  public synchronized boolean isAnswered() {
    return answered;
  }

  public synchronized AnswerResult answer(String internalId, String displayName, int selectedOption) {
    registerParticipant(internalId, displayName);
    if (!isStarted() || finished || answered || (answerer != null && !internalId.equals(answerer))) {
      return AnswerResult.notAllowed(getScore(internalId));
    }

    answerer = internalId;

    boolean correct = currentQuestion.getCorrectOption() == selectedOption;
    int score = getScore(internalId) + (correct ? 10 : -10);
    scores.put(internalId, score);
    answered = true;

    if (score >= TARGET_SCORE) {
      finished = true;
    }

    return new AnswerResult(true, correct, score);
  }

  public record AnswerResult(boolean accepted, boolean correct, int score) {

    static AnswerResult notAllowed(int score) {
      return new AnswerResult(false, false, score);
    }
  }

  private static class IndividualRoomState {

    private QuizQuestion currentQuestion;
    private String answerer;
    private boolean answered;
    private boolean finished;
    private final Map<String, Integer> scores = new HashMap<>();
    private final Map<String, String> displayNames = new HashMap<>();
  }
}
