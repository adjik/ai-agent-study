package com.example.demos.stage04.config;

import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.bgesmallzhv15q.BgeSmallZhV15QuantizedEmbeddingModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 阶段 4 的向量化模型装配。放在 stage04/config 下，本阶段内所有入库、查询、相似度实验共用这一个实例。
 * <p>
 * 为什么用本地 ONNX 模型而不是调 API：DeepSeek 只提供 chat 接口，{@code POST /embeddings}
 * 实测返回 404，所以向量化只能本地跑。BGE-small-zh-v1.5 的量化版模型文件（约 24MB）
 * 已经打进 jar，首次调用不需要联网下载，也不产生 API 费用。
 * <p>
 * 为什么用 {@code @Bean} 而不是每次 new：全阶段入库和查询必须共用同一个模型实例。
 * 两个不同的 embedding 模型产出的向量维度可能不同、语义空间也不同，混用会得到
 * 一堆「看起来有分数、实际毫无意义」的结果（第 9 天 K16 专门讲这个坑）。
 * <p>
 * S4-T1 · docs/stage-4.md 第 2 天 · notes/rag.md K3 / K5
 */
@Configuration
public class EmbeddingConfig {

    /**
     * 中文小模型，输出 512 维。
     * <p>
     * 选它而不是英文模型的原因：本阶段语料是中文制度文档，中文检索效果明显更好；
     * 512 维比 1024 维省一半存储和内存，学习阶段够用。
     * 代价是检索质量弱于云端大模型，但本阶段练的是链路和评估方法，与模型质量无关。
     */
    @Bean
    EmbeddingModel embeddingModel() {
        return new BgeSmallZhV15QuantizedEmbeddingModel();
    }
}
