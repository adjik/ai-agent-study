package com.example.demos.stage04.embedding;

/**
 * 余弦相似度接口的请求体。
 *
 * @param a 第一段文本
 * @param b 第二段文本
 */
public record SimilarityRequest(String a, String b) {}
