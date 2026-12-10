package com.example.demos.stage04.config;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import jakarta.annotation.PostConstruct;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 把「两条路由谁来做、怎么做」集中在这一处：是否已有数据、重建前清场、入库后落盘。
 * <p>
 * <b>为什么需要它：</b>{@code EmbeddingStore} 接口只保证「add / search」，没有「清空」「落盘」
 * 「还剩多少条」。这些是仓库特有的动作，散落在 {@code IngestService} 里就会变成
 * 一堆 {@code if (路线A) ... else ...}。收口到这里之后，入库和检索的代码对两条路完全一致。
 * <p>
 * <b>为什么用 {@code @Value} 判模式而不是判断 Bean 类型：</b>模式是配置决定的，
 * 判断配置比 {@code instanceof} 更直接，也不会因为两个 Bean 同时存在而误判。
 * <p>
 * S4-T2 · docs/stage-4.md 第 5 天 · notes/rag.md K10 K11
 */
@Component
public class VectorStoreSupport {

    private static final Logger log = LoggerFactory.getLogger(VectorStoreSupport.class);

    @Autowired
    private EmbeddingStore<TextSegment> embeddingStore;

    /** 只在路线 A 存在，路线 B 时容器里没有这个 Bean。 */
    @Autowired(required = false)
    private RedisStoreConfig redisStoreConfig;

    @Value("${stage04.redis.vector-mode:B}")
    private String mode;

    /**
     * 模式拼错时给一条能看懂的报错。
     * <p>
     * 两个 {@code @Configuration} 都是按配置值精确匹配的：写成 {@code a} 或 {@code AB}
     * 会导致两个都不生效，Spring 只会说「找不到 EmbeddingStore Bean」，和「模式写错」
     * 差着好几层排查。这里提前把它翻译成人话。
     */
    @PostConstruct
    void validateMode() {
        if (!"A".equalsIgnoreCase(mode) && !"B".equalsIgnoreCase(mode)) {
            throw new IllegalStateException(
                    "stage04.redis.vector-mode 只能是 A 或 B，当前是：" + mode);
        }
    }

    /** 路线 A = Redis 服务端索引；路线 B = 进程内 + 本地文件。 */
    public boolean isRedisBacked() {
        return "A".equalsIgnoreCase(mode);
    }

    /** 给响应和日志用的模式标识。 */
    public String modeLabel() {
        return isRedisBacked() ? "A(redis)" : "B(local-file)";
    }

    /** 向量条数。路线 A 问索引，路线 B 问进程内的 store。 */
    public long count() {
        if (!isRedisBacked()) {
            return embeddingStore instanceof InMemoryEmbeddingStore<TextSegment> local ? local.size() : 0;
        }
        try {
            Map<String, Object> info = redisStoreConfig.indexInfo();
            Object numDocs = info.get("num_docs");
            return numDocs instanceof Number number ? number.longValue() : 0;
        } catch (Exception e) {
            log.warn("read index info failed, treat as empty: {}", e.getMessage());
            return 0;
        }
    }

    public boolean isEmpty() {
        return count() == 0;
    }

    /** 重建前清场：路线 A 连索引一起删，路线 B 只清内存数据。 */
    public void prepareForRebuild() {
        if (isRedisBacked()) {
            redisStoreConfig.resetIndex();
        } else {
            embeddingStore.removeAll();
        }
    }

    /** 入库后收尾：只有路线 B 需要落盘，路线 A 数据已经在 Redis 里。 */
    public void afterIngest() {
        if (!isRedisBacked() && embeddingStore instanceof InMemoryEmbeddingStore<TextSegment> local) {
            local.serializeToFile(LocalVectorStoreConfig.indexFile());
            log.info("vector store persisted to {}", LocalVectorStoreConfig.indexFile().toAbsolutePath());
        }
    }

    /** 路线 B 落盘文件的路径描述，路线 A 返回索引名，用于响应回显。 */
    public String location() {
        return isRedisBacked()
                ? "redis:" + RedisStoreConfig.INDEX_NAME
                : LocalVectorStoreConfig.indexFile().toAbsolutePath().toString();
    }
}
