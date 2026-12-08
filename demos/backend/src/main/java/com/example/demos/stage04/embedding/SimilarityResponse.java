package com.example.demos.stage04.embedding;

import java.util.List;

/**
 * 两句话的向量对比结果，专门为「肉眼验证」设计：光看一个分数看不出实现对不对，
 * 把前 8 维也带出来，才能确认向量不是全 0、也不是复制粘贴的同一份。
 *
 * @param dimension 向量维度，BGE-small-zh 固定 512。对不上说明模型换了或者 embed 用错了
 * @param cosine    余弦相似度，值域 −1~1，文本检索里实际总落在 0~1。
 *                  三个锚点：1.0 是同一句话；0.7~0.9 是语义相同、字面不同；0.3 以下基本无关。
 *                  <b>注意：这个分数不能跨模型比较</b>，换模型后同样的两句话分数会变，
 *                  阈值只能在当前模型 + 当前数据上量
 * @param aHead     第一段文本向量的前 8 维
 * @param bHead     第二段文本向量的前 8 维
 */
public record SimilarityResponse(
        int dimension,
        double cosine,
        List<Float> aHead,
        List<Float> bHead) {}
