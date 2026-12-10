package com.example.demos.stage04.retrieve;

import com.example.demos.stage04.RagFixtures;
import com.example.demos.stage04.config.VectorStoreSupport;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.loader.FileSystemDocumentLoader;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;

/**
 * 把四份文档切块、算向量、入库，启动时跑一次；也可由 {@code POST /api/stage/04/ingest} 手动重建。
 * <p>
 * <b>入库做的事和「缓存预热」是同一个模式</b>：启动时把所有块算好放进向量库，
 * 查询时就不用再算文档。区别在于缓存预热失败可以回源，向量库没入库就一条都查不到。
 * <p>
 * <b>第 5 天改了什么：</b>不再 {@code new InMemoryEmbeddingStore}，改成注入
 * {@link EmbeddingStore}——路线 A 拿到的是 Redis 实现，路线 B 拿到的是进程内实现。
 * 所以「换仓库」这件事在本类里<b>只体现为多了一个注入</b>，入库逻辑一行没变。
 * <p>
 * <b>为什么要判空再入库：</b>路线 A 的数据在 Redis 里、路线 B 的数据从 {@code index.json}
 * 读回来，重启时库通常已经不是空的。无条件重建会让每次重启都白算一遍向量
 * （四份文档 + 本地 ONNX 推理，秒级，但完全是浪费）。
 * <p>
 * 切块参数固定 {@code recursive(300, 30)}——第 3 天实验得出的默认值。
 * <p>
 * S4-T2 · docs/stage-4.md 第 5 天 · notes/rag.md K10 K11
 */
@Service
public class IngestService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(IngestService.class);

    /** 切块参数：第 3 天的默认值。块大小 300 字、重叠 30 字。 */
    private static final int CHUNK_SIZE = 300;
    private static final int OVERLAP = 30;

    @Autowired
    private EmbeddingModel embeddingModel;

    @Autowired
    private EmbeddingStore<TextSegment> embeddingStore;

    @Autowired
    private VectorStoreSupport vectorStoreSupport;

    /** 入库结果，启动时只写日志，手动重建时整体回给前端。 */
    public record IngestResult(
            /** 本次写入的块数 */
            int indexed,
            /** A / B，以及数据落在哪 */
            String mode,
            String location,
            /** 入库后库里一共多少条 */
            long total) {}

    /**
     * 启动时入库。库非空就跳过，避免每次重启重算向量。
     * <p>
     * 任何一份文档读不到都直接抛，让应用起不来——起来但库是空的，比起不来更难排查。
     */
    @Override
    public void run(ApplicationArguments args) {
        if (!vectorStoreSupport.isEmpty()) {
            log.info("vector store already has {} segments (mode={}), skip startup ingest",
                    vectorStoreSupport.count(), vectorStoreSupport.modeLabel());
            return;
        }
        log.info("vector store is empty, start ingest (mode={})", vectorStoreSupport.modeLabel());
        reindex();
    }

    /**
     * 全量重建：清场 → 四份文档重新切块入库 → 路线 B 落盘。
     * <p>
     * <b>换 embedding 模型或改切块参数后必须走这条路。</b>索引里存的是旧模型算的旧向量，
     * 混着新的会算出一堆无意义的分数。
     */
    public IngestResult reindex() {
        vectorStoreSupport.prepareForRebuild();

        DocumentSplitter splitter = DocumentSplitters.recursive(CHUNK_SIZE, OVERLAP);
        int total = 0;

        for (String file : RagFixtures.FILES) {
            Document document = FileSystemDocumentLoader.loadDocument(RagFixtures.resolveFile(file));
            List<TextSegment> segments = splitter.split(document);
            String dept = RagFixtures.deptOf(file);

            for (int i = 0; i < segments.size(); i++) {
                // 必须重新造段带元数据：splitter 产出的段没有 file / dept
                TextSegment segment = RagSegments.segment(segments.get(i).text(), file, dept, i);
                embeddingStore.add(RagSegments.embed(embeddingModel, segment.text()), segment);
                total++;
            }
            log.info("ingested {} segments from {} (dept={})", segments.size(), file, dept);
        }

        vectorStoreSupport.afterIngest();
        long stored = vectorStoreSupport.count();
        log.info("reindex done: indexed={}, stored={}, mode={}", total, stored,
                vectorStoreSupport.modeLabel());

        return new IngestResult(total, vectorStoreSupport.modeLabel(),
                vectorStoreSupport.location(), stored);
    }
}
