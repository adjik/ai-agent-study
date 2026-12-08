package com.example.demos.stage04.split;

import java.util.List;

/**
 * 切块实验结果。
 * <p>
 * 块是 RAG 的<b>最小检索单位</b>，也是<b>引用溯源的最小单位</b>——用户看到的「出自 travel-expense.md
 * 第二节」指的就是某一块的原文。所以这个响应里除了 {@code totalChunks}，还要把每块的
 * {@code head}（前 40 字）和 {@code tail}（后 20 字）带出来：光看块数判断不出切得好不好，
 * 得看每块是不是断在半句话上。
 *
 * @param file         被切的夹具文件名
 * @param strategy     实际使用的切块策略（recursive / paragraph）
 * @param chunkSize    请求的块大小上限（字符数）
 * @param overlap      请求的相邻块重叠字符数
 * @param totalChunks  切出的块数。「检索粒度」——块多命中更精确但提示词更长，块少则相反
 * @param chunks       每一块的明细
 */
public record SplitResponse(
        String file,
        String strategy,
        int chunkSize,
        int overlap,
        int totalChunks,
        List<ChunkView> chunks) {

    /**
     * 单块视图。
     *
     * @param index 块序号，从 0 开始，与入库时的顺序一致
     * @param chars 这一块的字符数。和 {@code chunkSize} 对比能看出切块器的「退让」程度：
     *              recursive 会尽量填满，paragraph 则可能远小于上限
     * @param head  原文前 40 字，用来判断这一块在讲什么
     * @param tail  原文后 20 字，用来判断是不是断在半句话上
     */
    public record ChunkView(int index, int chars, String head, String tail) {}
}
