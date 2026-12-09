package com.example.demos.stage04.config;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 阶段 4 的向量库装配。今天用进程内的 {@link InMemoryEmbeddingStore}，第 5 天换成 Redis。
 * <p>
 * <b>为什么把类型写成 {@code EmbeddingStore<TextSegment>} 而不是 {@code InMemoryEmbeddingStore}：</b>
 * 第 5 天换仓库时，只要改这一个 {@code @Bean} 的实现，入库和检索的代码一行都不用动。
 * 这就是接口的价值——和阶段 3 的 {@code ChatMemory} / {@code ChatMemoryRepository} 是同一组概念。
 * <p>
 * <b>为什么放在 stage04/config：</b>写入（IngestService）和读取（RetrieveController）
 * 必须落在同一个库实例上，所以它不属于 embedding 或 retrieve 任何一方，
 * 而是本阶段跨子包共用的基础设施。
 * <p>
 * S4-T3 · docs/stage-4.md 第 4 天 · notes/rag.md K8
 */
@Configuration
public class EmbeddingStoreConfig {

    /**
     * 进程内向量库，重启即清空。
     * <p>
     * 阶段 4 先用内存是刻意的：它没有网络、没有索引、没有序列化，出问题时只剩「切块」和
     * 「embedding」两个变量。等检索链路通了，第 5 天再引入 Redis 这个外部依赖。
     */
    @Bean
    EmbeddingStore<TextSegment> embeddingStore() {
        return new InMemoryEmbeddingStore<>();
    }
}
