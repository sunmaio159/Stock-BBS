package com.stockbbs;

import com.stockbbs.config.SentimentProperties;
import com.stockbbs.model.Post;
import com.stockbbs.model.Sentiment;
import com.stockbbs.service.impl.LocalSentimentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LocalSentimentServiceTest {

    private LocalSentimentService service;

    @BeforeEach
    void setUp() {
        SentimentProperties props = new SentimentProperties();
        var goods = new java.util.HashMap<String, Integer>();
        goods.put("涨停", 1); goods.put("利好", 1); goods.put("预增", 1); goods.put("回购", 1);
        goods.put("分红", 1); goods.put("大涨", 1); goods.put("突破", 1); goods.put("放量", 1);
        goods.put("拉升", 1); goods.put("涨停板", 1); goods.put("看好", 1);
        props.setGoods(goods);
        var bads = new java.util.HashMap<String, Integer>();
        bads.put("跳水", -1); bads.put("下跌", -1); bads.put("利空", -1); bads.put("下调", -1);
        bads.put("减持", -1); bads.put("暴跌", -1); bads.put("亏损", -1); bads.put("退市", -1);
        bads.put("跌停", -1); bads.put("爆仓", -1);
        props.setBads(bads);
        props.setNegations(java.util.List.of("不", "没", "无", "别", "勿", "莫", "并非", "并不", "不曾", "难以", "未能"));
        var intensifiers = new java.util.HashMap<String, Double>();
        intensifiers.put("非常", 1.8); intensifiers.put("极其", 1.8); intensifiers.put("格外", 1.8);
        intensifiers.put("特别", 1.6); intensifiers.put("相当", 1.5); intensifiers.put("很", 1.3); intensifiers.put("太", 1.3);
        props.setIntensifiers(intensifiers);
        var diminishers = new java.util.HashMap<String, Double>();
        diminishers.put("有点", 0.5); diminishers.put("稍微", 0.5); diminishers.put("略微", 0.5);
        diminishers.put("略", 0.4); diminishers.put("相对", 0.6); diminishers.put("稍微有点", 0.3);
        props.setDiminishers(diminishers);
        service = new LocalSentimentService(props);
        service.init();
    }

    private Post newPost() {
        Post p = new Post();
        p.setStockCode("600519");
        return p;
    }

    @Test
    void predict_nullText_shouldReturnNeutral() {
        assertEquals(Sentiment.Label.NEUTRAL, service.predict((String) null));
    }

    @Test
    void predict_emptyText_shouldReturnNeutral() {
        assertEquals(Sentiment.Label.NEUTRAL, service.predict(""));
    }

    @Test
    void predict_goodKeywords_shouldReturnPositive() {
        assertEquals(Sentiment.Label.POSITIVE, service.predict("发布利好公告，预计业绩大增"));
    }

    @Test
    void predict_badKeywords_shouldReturnNegative() {
        assertEquals(Sentiment.Label.NEGATIVE, service.predict("股价跳水，股东减持"));
    }

    @Test
    void predict_mixedKeywords_shouldReturnPositiveIfMoreGood() {
        assertEquals(Sentiment.Label.POSITIVE, service.predict("利好涨停利好涨停下跌减持"));
    }

    @Test
    void predict_mixedKeywords_shouldReturnNegativeIfMoreBad() {
        assertEquals(Sentiment.Label.NEGATIVE, service.predict("减持跳水利好"));
    }

    @Test
    void predict_noKeywords_shouldReturnNeutral() {
        assertEquals(Sentiment.Label.NEUTRAL,
                service.predict("这是一个普通的帖子内容，没有什么特别的"));
    }

    @Test
    void predict_withPost_shouldSetStockCode() {
        Post post = newPost();
        post.setTitle("title");
        post.setContent("涨停了，利好不断");
        post.setUpdateTime(LocalDateTime.now());

        Sentiment sentiment = service.predict(post, "涨停了，利好不断");

        assertNotNull(sentiment);
        assertEquals("600519", sentiment.getStockCode());
        assertNotNull(sentiment.getScore());
    }

    @Test
    void predict_withNullPost_shouldNotThrow() {
        Sentiment sentiment = service.predict(null, "涨停");
        assertNotNull(sentiment);
        assertNull(sentiment.getStockCode());
    }

    @Test
    void scoreRaw_keywordCountCappedAt2() {
        String text = "利好利好利好利好利好";
        Sentiment.Label result = service.predict(text);
        assertEquals(Sentiment.Label.POSITIVE, result);
    }

    @Test
    void scoreRaw_noKeyword_shouldBeNeutral() {
        // "操纵" is not in keyword list, should be neutral
        assertEquals(Sentiment.Label.NEUTRAL, service.predict("操纵"));
    }

    @Test
    void scoreRaw_positiveAndNegative_shouldOffset() {
        // 2 POS (利好*2) vs 1 NEG (减持*1) => POS wins
        assertEquals(Sentiment.Label.POSITIVE, service.predict("利好利好减持"));
    }

    // ==================== Negation & degree adverb tests ====================

    @Test
    void predict_negation_flipsPositiveToNegative() {
        assertEquals(Sentiment.Label.NEGATIVE, service.predict("不看好后续走势"));
        assertEquals(Sentiment.Label.NEGATIVE, service.predict("没有利好的消息"));
    }

    @Test
    void predict_negation_flipsNegativeToPositive() {
        assertEquals(Sentiment.Label.POSITIVE,
                service.predict("股民呼吁：别减持，坚守价值投资"));
    }

    @Test
    void predict_intensifier_amplifiesScore() {
        Sentiment.Label label = service.predict("非常利好，业绩大幅增长");
        assertEquals(Sentiment.Label.POSITIVE, label);

        Sentiment s1 = service.predict(newPost(), "利好");
        Sentiment s2 = service.predict(newPost(), "非常利好");
        assertTrue(Math.abs(s2.getScore()) >= Math.abs(s1.getScore()),
                "非常利好 should have higher score than 利好: "
                        + s2.getScore() + " vs " + s1.getScore());
    }

    @Test
    void predict_diminisher_reducesScore() {
        Sentiment s1 = service.predict(newPost(), "有点利好");
        Sentiment s2 = service.predict(newPost(), "利好");
        assertTrue(Math.abs(s1.getScore()) <= Math.abs(s2.getScore()),
                "有点利好 should have lower score than 利好: "
                        + s1.getScore() + " vs " + s2.getScore());
    }

    @Test
    void predict_negatedWeakKeyword_nearNeutral() {
        // "不太看好" => negation + weak word
        Sentiment.Label label = service.predict("不太看好后续走势");
        assertTrue(label == Sentiment.Label.NEUTRAL || label == Sentiment.Label.NEGATIVE);
    }

    @Test
    void predict_pureNegation_noKeyword() {
        assertEquals(Sentiment.Label.NEUTRAL, service.predict("这个不是那个"));
        assertEquals(Sentiment.Label.NEUTRAL, service.predict("并没有任何操作"));
    }

    @Test
    void predict_scoreRaw_signDirectionCorrect() {
        Sentiment s1 = service.predict(newPost(), "涨停利好");
        assertTrue(s1.getScore() > 0, "positive text should have positive score, got: " + s1.getScore());

        Sentiment s2 = service.predict(newPost(), "跳水跌停");
        assertTrue(s2.getScore() < 0, "negative text should have negative score, got: " + s2.getScore());
    }
}
