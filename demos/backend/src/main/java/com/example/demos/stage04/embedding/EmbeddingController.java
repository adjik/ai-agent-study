package com.example.demos.stage04.embedding;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.model.embedding.EmbeddingModel;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 阶段 4 第 2 天的对照实验：把两句话变成两个向量，看余弦相似度能不能把「语义近」和「语义远」分开。
 * <p>
 * 今天没有任何存储和检索，只做「文本 → 向量 → 一个数」。第 4 天的 top-k 检索本质上就是对
 * 这个数排序，所以先把分数打印出来、量出锚点，后面设 {@code minScore} 才有依据。
 * <p>
 * 用 Java 后端经验类比：embedding 相当于把一段文本映射成一行「特征列」，
 * 余弦相似度就是两行特征向量的相关度；它替代的是 {@code LIKE '%关键词%'}，
 * 区别在于它匹配的是语义而不是字面——用户不会用文档里的原词提问。
 * <p>
 * S4-T1 · docs/stage-4.md 第 2 天 · notes/rag.md K3 K4
 */
@RestController
@RequestMapping(EmbeddingController.STAGE_PATH)
public class EmbeddingController {

    /** 阶段路径，和 common/web/StageIndexController 里的阶段索引保持一致。 */
    public static final String STAGE_PATH = "/api/stage/04/embedding";

    /** 返回多少维做「抽样展示」。8 维足够看出不是全 0，又不会把响应撑得读不下去。 */
    private static final int HEAD_SIZE = 8;

    /**
     * 注入的是 stage04/config/EmbeddingConfig 里那一个实例。
     * 后面第 4 天入库、第 6 天检索都用同一个 Bean，保证查询和入库在同一个语义空间里。
     */
    private final EmbeddingModel embeddingModel;

    public EmbeddingController(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    /**
     * 对两段文本求余弦相似度。
     * <p>
     * 入参缺省时按空串处理，空串也能 embed（模型会给一个固定向量），
     * 这样实验时少传一个字段不会变成 400，方便逐组对照。
     */
    @PostMapping("/similarity")
    public SimilarityResponse similarity(@RequestBody SimilarityRequest body) {
        String a = body.a() == null ? "" : body.a();
        String b = body.b() == null ? "" : body.b();

        // 两次独立的 embed 调用：模型是无状态的，同一段文本每次结果完全一致
        float[] ea = embed(a);
        float[] eb = embed(b);

        // 维度取第一个向量的长度，理论上两个必须相等，不相等说明实现有问题
        return new SimilarityResponse(ea.length, cosine(ea, eb), head(ea), head(eb));
    }

    /**
     * 调模型把文本变成向量。
     * <p>
     * LangChain4j 的 {@code embed()} 返回 {@code Response<Embedding>}，
     * 外面包一层是为了带 token 用量之类的元信息；{@code content()} 取出真正的 {@code Embedding}，
     * {@code vector()} 再取出 {@code float[]}。这三层包装容易记混，写一次就清楚了。
     */
    private float[] embed(String text) {
        Embedding embedding = embeddingModel.embed(text).content();
        return embedding.vector();
    }

    /**
     * 手写余弦相似度，只用 {@link Math}，不引第三方数学库。
     * <p>
     * 公式：cos(a, b) = (a · b) / (|a| × |b|)。
     * 一次循环同时累加点积和两个模长平方，O(n) 且只遍历一遍数组。
     */
    private static double cosine(float[] a, float[] b) {
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        // 模长为 0 时（理论上只有空向量才会出现）这里会得到 NaN，实验接口不做额外兜底
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    /**
     * 取向量前 {@value #HEAD_SIZE} 维，用于响应里肉眼校验。
     * 用 {@code Math.min} 兜住，将来换更小的模型也不会数组越界。
     */
    private static List<Float> head(float[] v) {
        List<Float> out = new ArrayList<>(HEAD_SIZE);
        for (int i = 0; i < Math.min(HEAD_SIZE, v.length); i++) {
            out.add(v[i]);
        }
        return out;
    }
}
