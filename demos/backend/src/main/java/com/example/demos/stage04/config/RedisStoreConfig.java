package com.example.demos.stage04.config;

import dev.langchain4j.community.store.embedding.redis.RedisEmbeddingStore;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingStore;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import redis.clients.jedis.UnifiedJedis;
import redis.clients.jedis.search.schemafields.NumericField;
import redis.clients.jedis.search.schemafields.SchemaField;
import redis.clients.jedis.search.schemafields.TagField;

/**
 * 路线 A：向量真正落在 Redis 服务端。
 * <p>
 * 前提是 Redis 同时带 <b>RediSearch</b> 和 <b>RedisJSON</b>——{@code RedisEmbeddingStore}
 * 入库用 {@code JSON.SET}、建索引用 {@code FT.CREATE ... ON JSON}、查询用 {@code FT.SEARCH}，
 * 缺一个就只能走路线 B（见 {@link LocalVectorStoreConfig}）。
 * <p>
 * <b>索引不是自动的。</b>Redis 的向量检索必须先建索引，声明「哪个字段是向量、几维、
 * 什么算法、哪些字段可过滤」。{@code RedisEmbeddingStore} 构造时若发现索引不存在会自动
 * {@code FT.CREATE}，所以这里的重点是<b>把 schema 参数配对</b>。
 * <p>
 * <b>元数据字段必须提前声明。</b>{@code metadataConfig} 里没有的 key，第 7 天没法拿来过滤，
 * 后加要重建索引。这里按字段用途选类型：
 * <ul>
 *   <li>{@code file} / {@code dept} — 枚举值，用 {@link TagField}，等值和集合过滤又准又快</li>
 *   <li>{@code chunk} — 块序号，用 {@link NumericField}，将来能按范围过滤</li>
 * </ul>
 * <p>
 * S4-T2 · docs/stage-4.md 第 5 天 · notes/rag.md K10 K11
 */
@Configuration
@ConditionalOnProperty(name = "stage04.redis.vector-mode", havingValue = "A")
public class RedisStoreConfig {

    private static final Logger log = LoggerFactory.getLogger(RedisStoreConfig.class);

    /** 索引名。{@code FT.INFO} / {@code FT.DROPINDEX} 都用它。 */
    public static final String INDEX_NAME = "rag-idx";

    /** key 前缀，和探测用的 {@code stage04:probe:} 分开，避免误删。必须以冒号结尾。 */
    public static final String KEY_PREFIX = "rag:";

    @Autowired
    private UnifiedJedis unifiedJedis;

    /** 维度从配置读，默认 512（BGE-small-zh-v1.5 的输出维度）。 */
    @Value("${stage04.embedding.dimension:512}")
    private int dimension;

    /** 业务代码只认这个类型，路线 A / B 换的只是它的实现。 */
    @Bean
    EmbeddingStore<TextSegment> embeddingStore() {
        return newStore();
    }

    /**
     * 每次调用都新建一个实例：{@code RedisEmbeddingStore} 构造时发现索引不存在会自动
     * {@code FT.CREATE}，所以「重建索引」只需丢掉旧索引再走一次构造。
     */
    private RedisEmbeddingStore newStore() {
        log.info("route A: Redis vector store, index={}, prefix={}, dim={}",
                INDEX_NAME, KEY_PREFIX, dimension);
        try {
            return RedisEmbeddingStore.builder()
                    .unifiedJedis(unifiedJedis)
                    .indexName(INDEX_NAME)
                    .prefix(KEY_PREFIX)
                    .dimension(dimension)
                    .metadataConfig(metadataConfig())
                    .build();
        } catch (RuntimeException e) {
            // 构造时会 FT._LIST 探测索引，缺 RediSearch 模块就报 unknown command。
            // 原始堆栈埋在十几层 Spring 里看不出根因，这里翻译成一句能照做的提示。
            if (e.getMessage() != null && e.getMessage().contains("unknown command")) {
                throw new IllegalStateException(
                        """
                                当前 Redis 缺少 RediSearch / RedisJSON 模块（%s）。
                                路线 A 需要 FT.CREATE + JSON.SET；这个实例不支持，请改用路线 B：
                                  STAGE04_VECTOR_MODE=B
                                向量会落到本地文件，Redis 仍可用于第 12 天的会话记忆。
                                """
                                .formatted(e.getMessage()),
                        e);
            }
            throw e;
        }
    }

    private static Map<String, SchemaField> metadataConfig() {
        return Map.of(
                "file", TagField.of("$.file").as("file"),
                "dept", TagField.of("$.dept").as("dept"),
                "chunk", NumericField.of("$.chunk").as("chunk"));
    }

    /**
     * 清掉旧索引和 {@code rag:*} 数据，并按当前维度重建索引。
     * <p>
     * <b>为什么必须 drop 而不是只清 key：</b>索引里存着旧的 {@code DIM}。只删数据不删索引，
     * 换模型后 add 进去的新向量和索引声明的维度对不上，检索直接报维度不匹配。
     * 第一次跑时索引不存在，{@code unknown index name} 属正常。
     */
    public void resetIndex() {
        try {
            unifiedJedis.ftDropIndexDD(INDEX_NAME);
            log.info("dropped index {} (with documents)", INDEX_NAME);
        } catch (Exception e) {
            log.info("drop index {} skipped: {}", INDEX_NAME, e.getMessage());
        }
        // 索引已删；store 只持有 client + schema，重新 new 一次即触发 FT.CREATE
        newStore();
    }

    /** 供第 9 天一致性检查用：读服务端索引的实况。 */
    public Map<String, Object> indexInfo() {
        return unifiedJedis.ftInfo(INDEX_NAME);
    }
}
