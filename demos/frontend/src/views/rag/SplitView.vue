<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import type { DemoEndpoint, DemoService } from '../../../demos.config'
import { ragApi, type SplitResponse } from '@/api/rag'
import { useRunner } from '@/composables/useRunner'
import PageIntro from '@/components/PageIntro.vue'
import JsonPanel from '@/components/JsonPanel.vue'

/** 三组预置参数，对应 docs/stage-4.md 第 3 天的三个实验 */
interface SplitPreset {
  id: string
  label: string
  chunkSize: number
  overlap: number
  strategy: 'recursive' | 'paragraph'
  hint: string
}

const PRESETS: SplitPreset[] = [
  {
    id: 'default',
    label: '默认 300/30 recursive',
    chunkSize: 300,
    overlap: 30,
    strategy: 'recursive',
    hint: '1200 字切 300 字，totalChunks 应在 5~9 之间。这个数字是「检索粒度」，第 13 天要拿来算提示词成本。',
  },
  {
    id: 'tiny',
    label: '切太碎 100/0',
    chunkSize: 100,
    overlap: 0,
    strategy: 'recursive',
    hint: '块数会涨到 15 以上，很多 tail 是半句话。答案落在切点上就丢了——看 tail 有没有「实报实」这种断句。',
  },
  {
    id: 'paragraph',
    label: '按段落 300/60',
    chunkSize: 300,
    overlap: 60,
    strategy: 'paragraph',
    hint: '块数变少，chars 差异变大（有的 80 字、有的 280 字）。尊重作者的小节划分，但长度不可控。',
  },
]

/** 可选夹具，与 demos/04-rag/data 下的文件对应 */
const FILES = [
  { label: '差旅报销制度', value: 'travel-expense.md' },
  { label: '请假制度', value: 'leave-policy.md' },
  { label: '运维手册', value: 'ops-runbook.md' },
  { label: '合同评审', value: 'contract-review.md' },
]

const route = useRoute()
const demo = computed(() => route.meta.demo as DemoService)
const endpoint = computed(() => route.meta.endpoint as DemoEndpoint)

const activeId = ref(PRESETS[0].id)
const file = ref(FILES[0].value)
const chunkSize = ref(PRESETS[0].chunkSize)
const overlap = ref(PRESETS[0].overlap)
const strategy = ref<'recursive' | 'paragraph'>(PRESETS[0].strategy)

const activeHint = computed(
  () => PRESETS.find((item) => item.id === activeId.value)?.hint ?? PRESETS[0].hint,
)

const { loading, error, data, elapsedMs, run } = useRunner(() =>
  ragApi.split({
    file: file.value,
    chunkSize: chunkSize.value,
    overlap: overlap.value,
    strategy: strategy.value,
  }),
)

/** 块长度分布：最短 / 最长 / 平均，用来看出切得均不均匀 */
const stats = computed(() => {
  const chunks = (data.value as SplitResponse | null)?.chunks
  if (!chunks || chunks.length === 0) {
    return null
  }
  const chars = chunks.map((c) => c.chars)
  const total = chars.reduce((sum, n) => sum + n, 0)
  return {
    min: Math.min(...chars),
    max: Math.max(...chars),
    avg: Math.round(total / chars.length),
  }
})

function applyPreset(preset: SplitPreset) {
  activeId.value = preset.id
  chunkSize.value = preset.chunkSize
  overlap.value = preset.overlap
  strategy.value = preset.strategy
  data.value = null
  error.value = ''
}

function submit() {
  void run()
}
</script>

<template>
  <PageIntro :demo="demo" :endpoint="endpoint" />
  <el-card shadow="never">
    <div class="scenarios">
      <span class="label">参数组</span>
      <el-button
        v-for="item in PRESETS"
        :key="item.id"
        size="small"
        :type="activeId === item.id ? 'primary' : 'default'"
        :disabled="loading"
        @click="applyPreset(item)"
      >
        {{ item.label }}
      </el-button>
    </div>
    <p class="hint">{{ activeHint }}</p>

    <div class="form">
      <div class="field">
        <span class="field-label">文档</span>
        <el-select v-model="file" :disabled="loading" style="width: 200px">
          <el-option v-for="item in FILES" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </div>
      <div class="field">
        <span class="field-label">chunkSize</span>
        <el-input-number v-model="chunkSize" :min="20" :max="2000" :step="10" :disabled="loading" />
      </div>
      <div class="field">
        <span class="field-label">overlap</span>
        <el-input-number v-model="overlap" :min="0" :max="1000" :step="10" :disabled="loading" />
      </div>
      <div class="field">
        <span class="field-label">strategy</span>
        <el-radio-group v-model="strategy" :disabled="loading">
          <el-radio-button value="recursive">recursive</el-radio-button>
          <el-radio-button value="paragraph">paragraph</el-radio-button>
        </el-radio-group>
      </div>
    </div>

    <div class="toolbar">
      <el-button type="primary" :loading="loading" @click="submit">POST /split</el-button>
      <span v-if="elapsedMs" class="elapsed">耗时 {{ elapsedMs }} ms</span>
    </div>

    <el-alert v-if="error" type="error" :title="error" show-icon :closable="false" />

    <template v-if="data">
      <div class="metrics">
        <div class="metric">
          <span class="metric-label">totalChunks</span>
          <span class="metric-value">{{ data.totalChunks }}</span>
        </div>
        <template v-if="stats">
          <div class="metric">
            <span class="metric-label">最短 chars</span>
            <span class="metric-value">{{ stats.min }}</span>
          </div>
          <div class="metric">
            <span class="metric-label">最长 chars</span>
            <span class="metric-value">{{ stats.max }}</span>
          </div>
          <div class="metric">
            <span class="metric-label">平均 chars</span>
            <span class="metric-value">{{ stats.avg }}</span>
          </div>
        </template>
      </div>

      <p class="field-label">块明细（head 前 40 字 / tail 后 20 字，看有没有断在半句话上）</p>
      <el-table :data="data.chunks" size="small" border max-height="460">
        <el-table-column prop="index" label="#" width="56" />
        <el-table-column prop="chars" label="chars" width="80" />
        <el-table-column prop="head" label="head" min-width="240" show-overflow-tooltip />
        <el-table-column prop="tail" label="tail" min-width="160" show-overflow-tooltip />
      </el-table>

      <p class="field-label">原始响应</p>
      <JsonPanel :value="data" />
    </template>
  </el-card>
</template>

<style scoped>
.scenarios {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}
.label,
.field-label {
  font-size: 13px;
  color: #475569;
}
.field-label {
  display: block;
  margin: 14px 0 8px;
  font-weight: 600;
}
.hint {
  margin: 0 0 12px;
  color: #64748b;
  font-size: 13px;
}
.form {
  display: flex;
  flex-wrap: wrap;
  gap: 16px 24px;
}
.field {
  display: flex;
  align-items: center;
  gap: 8px;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 16px 0;
}
.elapsed {
  font-size: 12px;
  color: #94a3b8;
}
.metrics {
  display: flex;
  gap: 32px;
  margin-bottom: 4px;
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
</style>
