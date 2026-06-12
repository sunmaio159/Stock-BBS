package com.stockbbs.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@ConfigurationProperties(prefix = "sentiment")
public class SentimentProperties {

  private Map<String, Integer> goods = Map.of();
  private Map<String, Integer> bads = Map.of();
  private List<String> negations = List.of();
  private Map<String, Double> intensifiers = Map.of();
  private Map<String, Double> diminishers = Map.of();

  public Map<String, Integer> getGoods() { return goods; }
  public void setGoods(Map<String, Integer> goods) { this.goods = goods; }

  public Map<String, Integer> getBads() { return bads; }
  public void setBads(Map<String, Integer> bads) { this.bads = bads; }

  public List<String> getNegations() { return negations; }
  public void setNegations(List<String> negations) { this.negations = negations; }

  public Map<String, Double> getIntensifiers() { return intensifiers; }
  public void setIntensifiers(Map<String, Double> intensifiers) { this.intensifiers = intensifiers; }

  public Map<String, Double> getDiminishers() { return diminishers; }
  public void setDiminishers(Map<String, Double> diminishers) { this.diminishers = diminishers; }
}
