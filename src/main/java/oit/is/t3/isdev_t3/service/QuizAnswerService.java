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

  // Issue #46: 個人戦ルームごとの開始状態・表示中の問題だけを分けて管理する。
  // 回答権・得点・終了状態は#47で分離するまで、既存の上記フィールド(グローバル)を使い続ける。
  private final Map<Long, QuizQuestion> currentQuestionByRoom = new HashMap<>();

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
    start(question);
    currentQuestionByRoom.put(roomId, question);
  }

  public synchronized void nextQuestionForRoom(long roomId, QuizQuestion question) {
    nextQuestion(question);
    currentQuestionByRoom.put(roomId, question);
  }

  public synchronized boolean isStartedForRoom(long roomId) {
    return currentQuestionByRoom.get(roomId) != null;
  }

  public synchronized QuizQuestion getCurrentQuestionForRoom(long roomId) {
    return currentQuestionByRoom.get(roomId);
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
}
