package com.example.demos.stage04.embedding;

/**
 * 余弦相似度接口的请求体。
 */
public record SimilarityRequest(
        /** 第一段文本。缺省按空串处理，空串也能 embed，实验时少传一个字段不会变成 400 */
        String a,

        /** 第二段文本。和 a 语义越近，返回的 cosine 越高 */
        String b) {}
