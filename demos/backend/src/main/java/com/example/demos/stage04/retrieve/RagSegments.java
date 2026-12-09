package com.example.demos.stage04.retrieve;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;

/**
 * RAG 入库/检索共用的小工具：造带元数据的段、把文本算成向量。
 * <p>
 * 这里只放无状态的静态方法。{@code EmbeddingModel} 和 {@code EmbeddingStore} 这两个需要
 * 全局唯一的实例已移到 common/config 下由 Spring 装配；本类的方法要求调用方把那个
 * 单例模型当参数传进来，从而保证入库和查询用的是同一个实例。
 * <p>
 * S4-T3 · docs/stage-4.md 第 4 天 · notes/rag.md K8
 */
public final class RagSegments {

    private RagSegments() {}

    /**
     * 造一个带元数据的段。元数据在<b>入库时</b>就要带上，检索出来才有得用。
     * <p>
     * 三个字段各有用途：
     * <ul>
     *   <li>{@code file} — 引用溯源，回答里要能说出「出自哪个文件」</li>
     *   <li>{@code dept} — 第 7 天做元数据过滤（行级权限），{@code isIn("all", dept)}</li>
     *   <li>{@code chunk} — 块序号，调参时用来定位是哪一块</li>
     * </ul>
     *
     * @param text  块的原文
     * @param file  文件名
     * @param dept  部门
     * @param chunk 块序号
     */
    public static TextSegment segment(String text, String file, String dept, int chunk) {
        Metadata metadata = new Metadata()
                .put("file", file)
                .put("dept", dept)
                .put("chunk", chunk);
        return TextSegment.from(text, metadata);
    }

    /** 把一段文本算成向量。入库和查询必须走同一个 {@link EmbeddingModel} 实例。 */
    public static Embedding embed(EmbeddingModel model, String text) {
        return model.embed(text).content();
    }
}
