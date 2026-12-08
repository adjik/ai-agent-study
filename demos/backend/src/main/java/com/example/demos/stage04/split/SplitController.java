package com.example.demos.stage04.split;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.loader.FileSystemDocumentLoader;
import dev.langchain4j.data.document.splitter.DocumentByParagraphSplitter;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 阶段 4 第 3 天：把同一份文档切成不同粒度的块，观察切法对检索质量的影响。
 * <p>
 * <b>为什么必须切块</b>：整篇文档进向量库有两个硬伤——一是太长，一次 embed 会把细节
 * 「平均」掉（1200 字的文档只对应一个向量，住宿标准和交通标准混在一起，相似度被稀释）；
 * 二是检索命中后整篇塞进提示词会吃掉上下文预算。所以要切成块。
 * <p>
 * <b>切法为什么重要</b>：块是检索的最小单位，也是引用溯源的最小单位。切得太大，一块里
 * 混着多个主题；切得太小，一块里没有完整答案（问题「住宿一晚最多报多少」的答案在
 * 「不超过 600 元」这半句里，切在「600」前面，检索到的块就没有数字）。
 * <b>切坏了，后面调参也救不回来</b>——这是本阶段唯一一个「早做对省事、做错返工」的环节。
 * <p>
 * 用 Java 后端经验类比：切块 ≈ 分库分表时的<b>分片键设计</b>。分片粒度定错了，
 * 后面的查询优化、缓存、扩容全都得推倒重来。
 * <p>
 * 今天还不涉及向量和存储，只做「文档 → 块数组」。
 * <p>
 * S4-T2 · docs/stage-4.md 第 3 天 · notes/rag.md K6 K7
 */
@RestController
@RequestMapping(SplitController.STAGE_PATH)
public class SplitController {

    /** 阶段路径，与 common/web/StageIndexController 的阶段索引一致。 */
    public static final String STAGE_PATH = "/api/stage/04/split";

    /**
     * 夹具目录的候选位置，按顺序取第一个存在的。
     * <p>
     * 为什么不写死一个：启动方式不同，工作目录也不同。在 {@code demos/backend} 下跑
     * {@code mvn spring-boot:run} 时是 {@code ../04-rag/data}；在仓库根跑
     * {@code mvn -f demos/backend/pom.xml spring-boot:run} 时是 {@code demos/04-rag/data}。
     * 写死任一个，换种启动方式就抛 NoSuchFileException，排查起来很绕。
     */
    private static final List<Path> DATA_DIR_CANDIDATES = List.of(
            Path.of("..", "04-rag", "data"),
            Path.of("demos", "04-rag", "data"),
            Path.of("04-rag", "data"));

    /** 默认块大小（字符数），对应文档里 1200 字切 300 的实验。 */
    private static final int DEFAULT_CHUNK_SIZE = 300;

    /** 默认重叠字符数。约为块大小的 10%，够覆盖一个短句。 */
    private static final int DEFAULT_OVERLAP = 30;

    /** 默认策略：recursive，先按段落、再按句子、最后按字符逐级退让。 */
    private static final String DEFAULT_STRATEGY = "recursive";

    /** head 取前多少字，用来判断这一块在讲什么。 */
    private static final int HEAD_CHARS = 40;

    /** tail 取后多少字，用来判断是不是断在半句话上。 */
    private static final int TAIL_CHARS = 20;

    @PostMapping
    public SplitResponse split(@RequestBody SplitRequest body) {
        String file = body.file() == null || body.file().isBlank() ? "travel-expense.md" : body.file();
        if (file.contains("/") || file.contains("\\") || file.contains("..")) {
            throw new IllegalArgumentException("file 只能是 data 目录下的纯文件名，收到：" + file);
        }
        int chunkSize = body.chunkSize() == null ? DEFAULT_CHUNK_SIZE : body.chunkSize();
        int overlap = body.overlap() == null ? DEFAULT_OVERLAP : body.overlap();
        String strategy = body.strategy() == null ? DEFAULT_STRATEGY : body.strategy();

        Document document = FileSystemDocumentLoader.loadDocument(resolveDataDir().resolve(file));
        DocumentSplitter splitter = createSplitter(strategy, chunkSize, overlap);
        List<TextSegment> segments = splitter.split(document);

        List<SplitResponse.ChunkView> chunks = new ArrayList<>(segments.size());
        for (int i = 0; i < segments.size(); i++) {
            String text = segments.get(i).text();
            chunks.add(new SplitResponse.ChunkView(
                    i, text.length(), head(text), tail(text)));
        }
        return new SplitResponse(file, strategy, chunkSize, overlap, chunks.size(), chunks);
    }

    /**
     * 找到夹具目录。都找不到时给出明确错误，把尝试过的路径都列出来。
     * <p>
     * 只允许 {@code file} 是纯文件名，<b>不带路径分隔符</b>，避免 {@code file=../../etc/passwd}
     * 读到目录外的文件。
     */
    private static Path resolveDataDir() {
        for (Path candidate : DATA_DIR_CANDIDATES) {
            if (Files.isDirectory(candidate)) {
                return candidate.toAbsolutePath().normalize();
            }
        }
        throw new IllegalStateException(
                "找不到 RAG 夹具目录，已尝试：" + DATA_DIR_CANDIDATES
                        + "。请确认在仓库内启动后端。");
    }

    /**
     * 按策略造切块器。
     * <p>
     * 两种策略的差别（也是今天要观察的核心）：
     * <ul>
     *   <li>{@code recursive}：{@link DocumentSplitters#recursive} 先按 {@code \n\n} 切段落，
     *       段太长再按句子切，句子还长才按字符硬切。块长度接近上限、比较均匀，
     *       但可能把一个小节切在中间</li>
     *   <li>{@code paragraph}：{@link DocumentByParagraphSplitter} 只按段落切，
     *       <b>尊重文档作者的小节划分</b>——一个 {@code ##} 小节讲一件事。
     *       缺点是长度不可控，短的 80 字、长的 280 字</li>
     * </ul>
     * 第 4 天两种都要试，看哪种检索更准，<b>不要凭感觉选</b>。
     */
    private static DocumentSplitter createSplitter(String strategy, int chunkSize, int overlap) {
        if ("paragraph".equalsIgnoreCase(strategy)) {
            return new DocumentByParagraphSplitter(chunkSize, overlap);
        }
        return DocumentSplitters.recursive(chunkSize, overlap);
    }

    /**
     * 取前 {@value #HEAD_CHARS} 字。用 {@code Math.min} 兜住，短块不会越界。
     */
    private static String head(String text) {
        return text.length() <= HEAD_CHARS ? text : text.substring(0, HEAD_CHARS);
    }

    /**
     * 取后 {@value #TAIL_CHARS} 字。用 {@code Math.max} 兜住，短块直接返回全量。
     */
    private static String tail(String text) {
        return text.length() <= TAIL_CHARS ? text : text.substring(text.length() - TAIL_CHARS);
    }
}
