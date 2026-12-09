package com.example.demos.stage04.retrieve;

/**
 * 检索实验的请求体。三个参数全可空，缺省值在 {@link RetrieveController} 里给。
 */
public record RetrieveRequest(
        /** 用户问题。会被 embed 成向量，在库里找最接近的块 */
        String question,

        /** 返回前 k 条。默认 3；k 越小越省 token，但第一名错了就没容错 */
        Integer topK,

        /**
         * 相似度硬门槛，低于它的块直接丢掉。默认 0。
         * <b>设太高会出现「明明库里有，却检索不到」</b>——它是用来挡完全无关的块，
         * 不是用来做精确筛选的
         */
        Double minScore) {}
