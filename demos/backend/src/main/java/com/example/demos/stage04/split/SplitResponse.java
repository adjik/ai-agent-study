package com.example.demos.stage04.split;

import java.util.List;

/**
 * 切块实验结果。
 * <p>
 * 块是 RAG 的<b>最小检索单位</b>，也是<b>引用溯源的最小单位</b>——用户看到的「出自 travel-expense.md
 * 第二节」指的就是某一块的原文。所以这个响应里除了块数，还要把每块的 head 和 tail 带出来：
 * 光看块数判断不出切得好不好，得看每块是不是断在半句话上。
 */
public record SplitResponse(
        /** 被切的夹具文件名 */
        String file,

        /** 实际使用的切块策略（recursive / paragraph） */
        String strategy,

        /** 请求的块大小上限（字符数） */
        int chunkSize,

        /** 请求的相邻块重叠字符数 */
        int overlap,

        /** 切出的块数。「检索粒度」——块多命中更精确但提示词更长，块少则相反 */
        int totalChunks,

        /** 每一块的明细 */
        List<ChunkView> chunks) {

    /**
     * 单块视图。
     */
    public record ChunkView(
            /** 块序号，从 0 开始，与入库时的顺序一致 */
            int index,

            /**
             * 这一块的字符数。和 chunkSize 对比能看出切块器的「退让」程度：
             * recursive 会尽量填满，paragraph 则可能远小于上限
             */
            int chars,

            /** 原文前 40 字，用来判断这一块在讲什么 */
            String head,

            /** 原文后 20 字，用来判断是不是断在半句话上 */
            String tail) {}
}
