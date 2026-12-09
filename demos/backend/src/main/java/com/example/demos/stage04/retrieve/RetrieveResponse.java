package com.example.demos.stage04.retrieve;

import java.util.List;

/**
 * 检索结果。今天只要检索，不要生成——先确认「找到的块对不对」，再谈「答案对不对」。
 * <p>
 * 响应里带 {@code totalMatches} 是为了让「minScore 设太高」这种情况立刻可见：
 * 库里有块、但一条都没过门槛时，它是 0 而不是报错。
 */
public record RetrieveResponse(
        /** 回显的问题，方便对照实验记录 */
        String question,

        /** 实际生效的参数，回显出来避免以为改了没生效 */
        int topK,

        /** 实际生效的相似度门槛 */
        double minScore,

        /** 过了门槛的块数。为 0 说明门槛太高或库里真没有 */
        int totalMatches,

        /** 按分数从高到低排好的块 */
        List<MatchView> matches) {

    /**
     * 单条命中。
     */
    public record MatchView(
            /** 排名，从 1 开始。第 1 名错了，答案基本就错了 */
            int rank,

            /** 余弦相似度。参考锚点：0.7~0.9 同义、0.3 以下基本无关 */
            double score,

            /** 块来自哪个文件，第 1 天那个问题的期望值是 travel-expense.md */
            String file,

            /** 部门，第 7 天用它做检索前过滤 */
            String dept,

            /** 块的字符数 */
            int chars,

            /** 块的完整原文，检索调参时直接看这段判断切得好不好 */
            String text) {}
}
