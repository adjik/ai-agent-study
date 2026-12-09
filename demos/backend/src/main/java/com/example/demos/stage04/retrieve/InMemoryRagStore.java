package com.example.demos.stage04.retrieve;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 向量库装配。今天用进程内的 {@link InMemoryEmbeddingStore}，第 5 天换成 Redis。
 * <p>
 * <b>为什么把类型写成 {@code EmbeddingStore<TextSegment>} 而不是 {@code InMemoryEmbeddingStore}：</b>
 * 第 5 天换仓库时，只要改这一个 {@code @Bean} 的实现，{@code IngestService} 和
 * {@code RetrieveController} 一行都不用动。这就是接口的价值——和阶段 3 的
 * {@code ChatMemory} / {@code ChatMemoryRepository} 是同一组概念。
 * <p>
 * S4-T3 · docs/stage-4.md 第 4 天 · notes/rag.md K8
 */
@Configuration
public class InMemoryRagStore {

    /**
     * 进程内向量库，重启即清空。
     * <p>
     * 今天先用内存是刻意的：它没有网络、没有索引、没有序列化，出问题时只剩「切块」和
     * 「embedding」两个变量。等检索链路通了，第 5 天再引入 Redis 这个外部依赖。
     */
    @Bean
    EmbeddingStore<TextSegment> embeddingStore() {
        return new InMemoryEmbeddingStore<>();
    }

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
