<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import type { DemoEndpoint, DemoService } from '../../../demos.config'
import { ragApi } from '@/api/rag'
import { useRunner } from '@/composables/useRunner'
import PageIntro from '@/components/PageIntro.vue'
import JsonPanel from '@/components/JsonPanel.vue'

/**
 * 第 5 天的三个观察点，顺序固定：
 * 1. 重建一次，看 mode 是 A 还是 B、location 落在哪
 * 2. 再重建一次，看结果是否一致（幂等，先清场再入库）
 * 3. 重启后端后直接去「检索结果」页问同一句，看分数是否不变（仓库换了，效果不变）
 */
const CHECKS = [
  {
    id: 'once',
    label: '① 重建一次',
    hint: '记下 mode 和 indexed。路线 A 的 location 是 redis:rag-idx；路线 B 是本地 index.json 的绝对路径。',
  },
  {
    id: 'again',
    label: '② 再重建一次',
    hint: 'indexed 和 total 应与上一次相同。若 total 翻倍，说明清场没生效——旧向量还堆在库里。',
  },
  {
    id: 'restart',
    label: '③ 重启后端再检索',
    hint: '这一步不在本页做：去「检索结果」问「去上海出差住宿一晚最多报多少」，score 和 file 应与第 4 天一致。仓库变了，结果不变，才叫分层。',
  },
]

const route = useRoute()
const demo = computed(() => route.meta.demo as DemoService)
const endpoint = computed(() => route.meta.endpoint as DemoEndpoint)

const { loading, error, data, elapsedMs, run } = useRunner(() => ragApi.ingest())

/** 上一次的 total，用来判断「再重建一次」有没有清干净 */
const previousTotal = computed(() => (data.value ? data.value.total : 0))

async function submit() {
  await run()
}
</script>

<template>
  <PageIntro :demo="demo" :endpoint="endpoint" />
  <el-card shadow="never">
    <div class="checks">
      <el-tag v-for="item in CHECKS" :key="item.id" size="small" effect="plain">
        {{ item.label }}
      </el-tag>
    </div>
    <ul class="hint-list">
      <li v-for="item in CHECKS" :key="item.id">{{ item.hint }}</li>
    </ul>

    <div class="toolbar">
      <el-button type="primary" :loading="loading" @click="submit">
        POST /ingest
      </el-button>
      <span v-if="elapsedMs" class="elapsed">耗时 {{ elapsedMs }} ms（四份文档 + 本地 ONNX 推理）</span>
    </div>

    <el-alert v-if="error" type="error" :title="error" show-icon :closable="false" />

    <template v-if="data">
      <div class="metrics">
        <div class="metric">
          <span class="metric-label">mode</span>
          <span class="metric-value">{{ data.mode }}</span>
        </div>
        <div class="metric">
          <span class="metric-label">indexed</span>
          <span class="metric-value">{{ data.indexed }}</span>
        </div>
        <div class="metric">
          <span class="metric-label">total</span>
          <span class="metric-value">{{ data.total }}</span>
        </div>
      </div>

      <p class="location">
        <span class="metric-label">location</span>
        <code>{{ data.location }}</code>
      </p>

      <el-alert
        v-if="data.total !== data.indexed"
        type="warning"
        title="total 与 indexed 不一致：清场没有生效，旧向量还留在库里。检查重建前是否真的 drop 了索引 / 清空了 store。"
        show-icon
        :closable="false"
      />
      <el-alert
        v-else
        type="success"
        :title="`清场干净：库里正好 ${previousTotal} 条，全部来自本次重建。`"
        show-icon
        :closable="false"
      />

      <p class="field-label">原始响应</p>
      <JsonPanel :value="data" />
    </template>
  </el-card>
</template>

<style scoped>
.checks {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}
.hint-list {
  margin: 0 0 16px;
  padding-left: 20px;
  color: #64748b;
  font-size: 13px;
  line-height: 1.8;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}
.elapsed {
  font-size: 12px;
  color: #94a3b8;
}
.metrics {
  display: flex;
  gap: 32px;
  margin-bottom: 12px;
}
.metric {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.metric-label {
  font-size: 12px;
  color: #94a3b8;
}
.metric-value {
  font-size: 20px;
  font-weight: 600;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}
.location {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin: 0 0 16px;
}
.location code {
  font-size: 12px;
  color: #475569;
  word-break: break-all;
}
.field-label {
  margin: 18px 0 8px;
  font-size: 13px;
  font-weight: 600;
  color: #475569;
}
</style>
