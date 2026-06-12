package com.stockbbs.service;

import com.stockbbs.model.Post;
import com.stockbbs.model.Sentiment;

public interface SentimentService {
    Sentiment predict(Post post, String text);
    Sentiment.Label predict(String text);
}