package com.stockbbs.service.impl;

import com.stockbbs.config.SentimentProperties;
import com.stockbbs.model.Post;
import com.stockbbs.model.Sentiment;
import com.stockbbs.service.SentimentService;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class LocalSentimentService implements SentimentService {

  private static final int BASE_SCORE = 2;
  private static final int MAX_PER_KEYWORD = 2;
  private static final int NEGATION_WINDOW = 6;

  // 运行时词库 (从配置属性加载)
  private final SentimentProperties props;
  private Pattern goodPattern;
  private Pattern badPattern;
  private Pattern negationPattern;
  private Pattern intensifierPattern;
  private Pattern diminisherPattern;
  private List<Map.Entry<String, Double>> intensifiersSorted;
  private List<Map.Entry<String, Double>> diminishersSorted;

  public LocalSentimentService(SentimentProperties props) {
    this.props = props;
  }

  @PostConstruct
  public void init() {
    // 兜底默认值 (YAML 加载失败时使用)
    List<String> goodsList = props.getGoods().isEmpty()
        ? List.of("涨停", "利好", "预增", "回购", "分红", "大涨", "突破", "放量", "拉升", "涨停板", "看好")
        : new ArrayList<>(props.getGoods().keySet());
    List<String> badsList = props.getBads().isEmpty()
        ? List.of("跳水", "下跌", "利空", "下调", "减持", "暴跌", "亏损", "退市", "跌停", "爆仓")
        : new ArrayList<>(props.getBads().keySet());
    List<String> negations = props.getNegations().isEmpty()
        ? List.of("不", "没", "无", "别", "勿", "莫", "并非", "并不", "不曾", "难以", "未能")
        : props.getNegations();
    Map<String, Double> intensifiers = props.getIntensifiers().isEmpty()
        ? Map.of("非常", 1.8, "极其", 1.8, "格外", 1.8, "特别", 1.6, "相当", 1.5, "很", 1.3, "太", 1.3)
        : props.getIntensifiers();
    Map<String, Double> diminishers = props.getDiminishers().isEmpty()
        ? Map.of("有点", 0.5, "稍微", 0.5, "略微", 0.5, "略", 0.4, "相对", 0.6, "稍微有点", 0.3)
        : props.getDiminishers();

    this.goodPattern = Pattern.compile(
        String.join("|", goodsList.stream().map(Pattern::quote).toArray(String[]::new)));
    this.badPattern = Pattern.compile(
        String.join("|", badsList.stream().map(Pattern::quote).toArray(String[]::new)));
    this.negationPattern = Pattern.compile(
        String.join("|", negations.stream().map(Pattern::quote).toArray(String[]::new)));
    this.intensifierPattern = Pattern.compile(
        String.join("|", intensifiers.keySet().stream().map(Pattern::quote).toArray(String[]::new)));
    this.diminisherPattern = Pattern.compile(
        String.join("|", diminishers.keySet().stream().map(Pattern::quote).toArray(String[]::new)));
    this.intensifiersSorted = intensifiers.entrySet().stream()
        .sorted((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length())).toList();
    this.diminishersSorted = diminishers.entrySet().stream()
        .sorted((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length())).toList();
  }

  @Override
  public Sentiment predict(Post post, String text) {
    Sentiment sentiment = new Sentiment();
    sentiment.setPostId(post != null ? post.getId() : null);
    if (post != null) {
      sentiment.setStockCode(post.getStockCode());
    }
    sentiment.setLabel(predict(text));
    sentiment.setScore(scoreRaw(text));
    sentiment.setUpdateTime(LocalDateTime.now());
    return sentiment;
  }

  @Override
  public Sentiment.Label predict(String text) {
    if (text == null || text.isEmpty()) {
      return Sentiment.Label.NEUTRAL;
    }
    double score = scoreRaw(text);
    if (score > 0) return Sentiment.Label.POSITIVE;
    if (score < 0) return Sentiment.Label.NEGATIVE;
    return Sentiment.Label.NEUTRAL;
  }

  double scoreRaw(String text) {
    if (text == null || text.isEmpty()) return 0;

    double score = 0;
    List<KeywordHit> goodHits = findKeywords(text, goodPattern, +1);
    List<KeywordHit> badHits = findKeywords(text, badPattern, -1);

    List<KeywordHit> allHits = new ArrayList<>();
    allHits.addAll(goodHits);
    allHits.addAll(badHits);
    allHits.sort(Comparator.comparingInt(h -> h.position));

    List<Integer> negPositions = findPatternPositions(text, negationPattern);
    List<Integer> intPositions = findPatternPositions(text, intensifierPattern);
    List<Integer> dimPositions = findPatternPositions(text, diminisherPattern);

    Map<String, Integer> keywordCount = new HashMap<>();

    for (KeywordHit hit : allHits) {
      String key = hit.word;
      int count = keywordCount.getOrDefault(key, 0);
      if (count >= MAX_PER_KEYWORD) continue;
      keywordCount.put(key, count + 1);

      double bestIntensity = findBestDegree(hit.position, intPositions, dimPositions, text);
      boolean negated = isNegated(hit.position, negPositions, text);

      double multiplier = negated ? -bestIntensity : bestIntensity;
      score += BASE_SCORE * multiplier * hit.polarity;
    }

    return Math.round(score * 100.0) / 100.0;
  }

  private List<KeywordHit> findKeywords(String text, Pattern pattern, int polarity) {
    List<KeywordHit> hits = new ArrayList<>();
    Matcher m = pattern.matcher(text);
    while (m.find()) {
      hits.add(new KeywordHit(m.group(), m.start(), polarity));
    }
    return hits;
  }

  private List<Integer> findPatternPositions(String text, Pattern pattern) {
    List<Integer> positions = new ArrayList<>();
    Matcher m = pattern.matcher(text);
    while (m.find()) {
      positions.add(m.start());
    }
    return positions;
  }

  private boolean isNegated(int keywordPos, List<Integer> negPositions, String text) {
    for (int negPos : negPositions) {
      int dist = keywordPos - negPos;
      if (dist > 0 && dist <= NEGATION_WINDOW) {
        String between = text.substring(negPos, keywordPos);
        if (!between.matches(".*[。！？；：\\n].*")) {
          return true;
        }
      }
    }
    return false;
  }

  private double findBestDegree(int keywordPos, List<Integer> intPositions,
      List<Integer> dimPositions, String text) {
    double bestMult = 1.0;
    int bestDist = Integer.MAX_VALUE;

    List<Integer> allPositions = new ArrayList<>();
    allPositions.addAll(intPositions);
    allPositions.addAll(dimPositions);
    allPositions.sort(Integer::compareTo);

    for (int pos : allPositions) {
      int dist = keywordPos - pos;
      if (dist > 0 && dist <= 8) {
        String between = text.substring(pos, keywordPos);
        if (!between.matches(".*[。！？；：\\n].*") && dist < bestDist) {
          String candidate = text.substring(pos, keywordPos);
          Double mult = matchLongestDegree(candidate);
          if (mult != null) {
            bestMult = mult;
            bestDist = dist;
          }
        }
      }
    }
    return bestMult;
  }

  private Double matchLongestDegree(String candidate) {
    String trimmed = candidate.trim();
    for (Map.Entry<String, Double> entry : intensifiersSorted) {
      if (trimmed.endsWith(entry.getKey())) return entry.getValue();
    }
    for (Map.Entry<String, Double> entry : diminishersSorted) {
      if (trimmed.endsWith(entry.getKey())) return entry.getValue();
    }
    return null;
  }

  private static class KeywordHit {
    final String word;
    final int position;
    final int polarity;

    KeywordHit(String word, int position, int polarity) {
      this.word = word;
      this.position = position;
      this.polarity = polarity;
    }
  }
}
