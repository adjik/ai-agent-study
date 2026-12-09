package com.example.demos.stage04.retrieve;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingStore;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 阶段 4 第 4 天：top-k 检索。把问题 embed 成向量，在库里找最接近的 k 块，<b>只返回块，不生成</b>。
 * <p>
 * <b>为什么先只做检索：</b>这一步是整个 RAG 里唯一决定「能不能答对」的地方。答案错了，
 * 九成是块没找对。把检索结果直接打出来，比先接上生成再猜「是检索的锅还是模型的锅」快得多。
 * <p>
 * <b>为什么用核心 API 而不是 {@code ContentRetriever}：</b>{@code ContentRetriever} 是第 6 天
 * 的封装，它会把分数、块列表都藏起来。今天要看见索引和分数，所以直接调
 * {@link EmbeddingStore#search}。
 * <p>
 * 用 Java 后端经验类比：这相当于<b>先写 SQL 看执行计划，再上 ORM</b>。
 * <p>
 * S4-T3 · docs/stage-4.md 第 4 天 · notes/rag.md K8 K9
 */
@RestController
@RequestMapping(RetrieveController.STAGE_PATH)
public class RetrieveController {

    /** 阶段路径，与 common/web/StageIndexController 的阶段索引一致。 */
    public static final String STAGE_PATH = "/api/stage/04/retrieve";

    /** 默认返回条数。3 条足够覆盖一个问题的答案，又不至于把提示词撑爆。 */
    private static final int DEFAULT_TOP_K = 3;

    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;

    public RetrieveController(EmbeddingModel embeddingModel, EmbeddingStore<TextSegment> embeddingStore) {
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
    }

    @PostMapping
    public RetrieveResponse retrieve(@RequestBody RetrieveRequest body) {
        String question = body.question() == null ? "" : body.question();
        int topK = body.topK() == null ? DEFAULT_TOP_K : body.topK();
        double minScore = body.minScore() == null ? 0.0 : body.minScore();

        Embedding queryEmbedding = InMemoryRagStore.embed(embeddingModel, question);
        EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
                .queryEmbedding(queryEmbedding)
                .maxResults(topK)
                .minScore(minScore)
                .build();

        List<EmbeddingMatch<TextSegment>> matches = embeddingStore.search(request).matches();

        List<RetrieveResponse.MatchView> views = new ArrayList<>(matches.size());
        for (int i = 0; i < matches.size(); i++) {
            EmbeddingMatch<TextSegment> match = matches.get(i);
            TextSegment segment = match.embedded();
            Metadata metadata = segment.metadata();
            views.add(new RetrieveResponse.MatchView(
                    i + 1,
                    match.score(),
                    metadata.getString("file"),
                    metadata.getString("dept"),
                    segment.text().length(),
                    segment.text()));
        }
        return new RetrieveResponse(question, topK, minScore, views.size(), views);
    }
}
