package com.example.demos.stage04.split;

/**
 * 切块实验的请求体。
 *
 * @param file      夹具文件名，必须位于 {@code demos/04-rag/data} 下，如 {@code travel-expense.md}
 * @param chunkSize 每块的最大字符数。太小会把一句规则劈成两半，太大则一块混着多个主题
 * @param overlap   相邻块的重叠字符数。防止答案正好落在切点上被切没
 * @param strategy  {@code recursive}（默认）或 {@code paragraph}
 */
public record SplitRequest(String file, Integer chunkSize, Integer overlap, String strategy) {}
