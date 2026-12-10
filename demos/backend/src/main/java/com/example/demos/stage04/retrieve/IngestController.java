package com.example.demos.stage04.retrieve;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 阶段 4 第 5 天：手动重建向量库。
 * <p>
 * <b>为什么需要一个「重建」接口而不是只靠启动入库：</b>改 embedding 模型、改切块参数、
 * 改元数据字段之后，都必须整库重算。重启后端也能达到同样效果，但重启会中断正在跑的
 * 其它实验；一个显式接口把「重建」变成一次可重复、可观察的操作。
 * <p>
 * 接口是幂等的：连续调两次，第二次结果和第一次一样（先清场再入库）。
 * <p>
 * S4-T2 · docs/stage-4.md 第 5 天 · notes/rag.md K10 K11
 */
@RestController
@RequestMapping(IngestController.STAGE_PATH)
public class IngestController {

    /** 阶段路径。第 9 天的一致性检查报错里会提示访问它。 */
    public static final String STAGE_PATH = "/api/stage/04/ingest";

    @Autowired
    private IngestService ingestService;

    @PostMapping
    public IngestService.IngestResult reindex() {
        return ingestService.reindex();
    }
}
