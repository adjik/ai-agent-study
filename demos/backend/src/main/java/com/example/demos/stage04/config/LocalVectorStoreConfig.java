package com.example.demos.stage04.config;

import com.example.demos.stage04.RagFixtures;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 路线 B：Redis 模块不全（缺 RediSearch 或 RedisJSON）时的向量库。
 * <p>
 * 向量留在进程内，只把「跨重启不丢」这件事用 {@code serializeToFile} / {@code fromFile} 解决。
 * Redis 在本阶段仍可用，但只当第 12 天的会话记忆仓库。
 * <p>
 * <b>路线 B 丢的是两件事：</b>多进程共享、服务端索引。检索、切块、过滤、评估全部照旧——
 * 因为 {@link EmbeddingStore} 这个接口没变，第 6–14 天的代码一行都不用改。
 * <p>
 * <b>代价要记住：</b>换 embedding 模型后 {@code InMemoryEmbeddingStore} 不会报维度不匹配，
 * 它会静默返回一堆低分块（第 9 天专门复盘的坑）。所以第 9 天的 {@code rag:meta}
 * 一致性检查在路线 B 上必须做。
 * <p>
 * S4-T2 · docs/stage-4.md 第 5 天 · notes/rag.md K10 K11
 */
@Configuration
@ConditionalOnProperty(name = "stage04.redis.vector-mode", havingValue = "B", matchIfMissing = true)
public class LocalVectorStoreConfig {

    private static final Logger log = LoggerFactory.getLogger(LocalVectorStoreConfig.class);

    /** 落盘文件。放在夹具目录同级的 {@code vector-data/}，已被 .gitignore 排除。 */
    public static Path indexFile() {
        return RagFixtures.vectorDataDir().resolve("index.json");
    }

    /**
     * 启动时若已有落盘文件就加载，否则给空库。
     * <p>
     * 这样「重启后检索还在」不依赖 ingest 是否重跑，和路线 A 从 Redis 读的行为对齐。
     */
    @Bean
    EmbeddingStore<TextSegment> embeddingStore() {
        Path file = indexFile();
        if (Files.exists(file)) {
            log.info("route B: loading vector store from {}", file.toAbsolutePath());
            return InMemoryEmbeddingStore.fromFile(file);
        }
        log.info("route B: empty vector store, will persist to {}", file.toAbsolutePath());
        return new InMemoryEmbeddingStore<>();
    }
}
