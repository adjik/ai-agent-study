package com.example.demos.stage04;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * 阶段 4 的文档夹具约定，集中放「路径怎么找」和「文件对应哪个部门」。
 * <p>
 * 第 3 天（切块）和第 4 天（入库检索）都要读同一批文档，这里收口一次，
 * 免得两处各写一份路径探测逻辑、改的时候漏掉一处。
 */
public final class RagFixtures {

    private RagFixtures() {}

    /**
     * 夹具目录的候选位置，按顺序取第一个存在的。
     * <p>
     * 为什么不写死一个：启动方式不同，工作目录也不同。在 {@code demos/backend} 下跑
     * {@code mvn spring-boot:run} 时是 {@code ../04-rag/data}；在仓库根跑
     * {@code mvn -f demos/backend/pom.xml spring-boot:run} 时是 {@code demos/04-rag/data}。
     */
    private static final List<Path> DATA_DIR_CANDIDATES = List.of(
            Path.of("..", "04-rag", "data"),
            Path.of("demos", "04-rag", "data"),
            Path.of("04-rag", "data"));

    /**
     * 四份文档的部门归属，第 7 天用 {@code dept} 做检索前过滤。
     * <p>
     * 过滤写法是 {@code isIn("all", dept)}——公共 + 本部门，不是 {@code isEqualTo(dept)}。
     */
    public static final Map<String, String> DEPT_BY_FILE = Map.of(
            "travel-expense.md", "all",
            "leave-policy.md", "all",
            "ops-runbook.md", "tech",
            "contract-review.md", "legal");

    /** 参与入库的全部夹具文件名，顺序固定，保证每次重建索引结果一致。 */
    public static final List<String> FILES = List.of(
            "travel-expense.md",
            "leave-policy.md",
            "ops-runbook.md",
            "contract-review.md");

    /**
     * 找到夹具目录并返回绝对路径。
     *
     * @throws IllegalStateException 都找不到时，把尝试过的路径列进异常信息
     */
    public static Path dataDir() {
        for (Path candidate : DATA_DIR_CANDIDATES) {
            if (Files.isDirectory(candidate)) {
                return candidate.toAbsolutePath().normalize();
            }
        }
        throw new IllegalStateException(
                "找不到 RAG 夹具目录，已尝试：" + DATA_DIR_CANDIDATES + "。请确认在仓库内启动后端。");
    }

    /**
     * 路线 B 的向量落盘目录：和 {@code data/} 平级，已由 {@code .gitignore} 的
     * {@code vector-data/} 排除，不会入库。
     * <p>
     * 不写死相对路径的原因和 {@link #dataDir()} 一样：启动目录不同，相对路径就不同。
     */
    public static Path vectorDataDir() {
        Path dir = dataDir().getParent().resolve("vector-data");
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建向量落盘目录：" + dir, e);
        }
        return dir;
    }

    /**
     * 解析单个夹具文件，并挡掉路径穿越。
     * <p>
     * 只允许纯文件名（不能带 {@code /}、{@code \}、{@code ..}），否则
     * {@code file=../../etc/passwd} 能读到目录外的文件。
     */
    public static Path resolveFile(String file) {
        if (file == null || file.isBlank()) {
            throw new IllegalArgumentException("file 不能为空");
        }
        if (file.contains("/") || file.contains("\\") || file.contains("..")) {
            throw new IllegalArgumentException("file 只能是 data 目录下的纯文件名，收到：" + file);
        }
        return dataDir().resolve(file);
    }

    /** 取文件的部门，未知文件当公共处理。 */
    public static String deptOf(String file) {
        return DEPT_BY_FILE.getOrDefault(file, "all");
    }
}
