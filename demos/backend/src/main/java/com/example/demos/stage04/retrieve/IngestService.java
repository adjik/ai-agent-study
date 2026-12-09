package com.example.demos.stage04.retrieve;

import com.example.demos.stage04.RagFixtures;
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
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;

/**
 * 把四份文档切块、算向量、入库，启动时跑一次。
 * <p>
 * <b>入库做的事和「缓存预热」是同一个模式</b>：启动时把所有块算好放进向量库，
 * 查询时就不用再算文档。区别在于缓存预热失败可以回源，向量库没入库就一条都查不到。
 * <p>
 * 切块参数固定 {@code recursive(300, 30)}——第 3 天实验得出的默认值。第 4 天
 * 要观察的是「检索准不准」，不是「切块参数怎么调」，所以这里不暴露参数。
 * <p>
 * S4-T3 · docs/stage-4.md 第 4 天 · notes/rag.md K8
 */
@Service
public class IngestService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(IngestService.class);

    /** 切块参数：第 3 天的默认值。块大小 300 字、重叠 30 字。 */
    private static final int CHUNK_SIZE = 300;
    private static final int OVERLAP = 30;

    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;

    public IngestService(EmbeddingModel embeddingModel, EmbeddingStore<TextSegment> embeddingStore) {
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
    }

    /**
     * 启动时入库。任何一份文档读不到都直接抛，让应用起不来——
     * 起来但库是空的，比起不来更难排查。
     */
    @Override
    public void run(ApplicationArguments args) {
        DocumentSplitter splitter = DocumentSplitters.recursive(CHUNK_SIZE, OVERLAP);
        int total = 0;

        for (String file : RagFixtures.FILES) {
            Document document = FileSystemDocumentLoader.loadDocument(RagFixtures.resolveFile(file));
            List<TextSegment> segments = splitter.split(document);
            String dept = RagFixtures.deptOf(file);

            for (int i = 0; i < segments.size(); i++) {
                // 必须重新造段带元数据：splitter 产出的段没有 file / dept
                TextSegment segment = InMemoryRagStore.segment(segments.get(i).text(), file, dept, i);
                embeddingStore.add(InMemoryRagStore.embed(embeddingModel, segment.text()), segment);
                total++;
            }
            log.info("ingested {} segments from {} (dept={})", segments.size(), file, dept);
        }
        log.info("ingested {} segments in total", total);
    }
}
