package com.example.demos.stage04.split;

/**
 * 切块实验的请求体。四个参数全可空，缺省值在 {@link SplitController} 里给。
 */
public record SplitRequest(
        /** 夹具文件名，必须位于 demos/04-rag/data 下，如 travel-expense.md。只接受纯文件名，不能带路径 */
        String file,

        /** 每块的最大字符数。太小会把一句规则劈成两半，太大则一块混着多个主题。默认 300 */
        Integer chunkSize,

        /** 相邻块的重叠字符数。防止答案正好落在切点上被切没。默认 30 */
        Integer overlap,

        /** recursive（默认，逐级退让）或 paragraph（只按段落切） */
        String strategy) {}
