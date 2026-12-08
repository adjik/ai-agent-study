<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import type { DemoEndpoint, DemoService } from '../../../demos.config'
import { ragApi } from '@/api/rag'
import { useRunner } from '@/composables/useRunner'
import PageIntro from '@/components/PageIntro.vue'
import JsonPanel from '@/components/JsonPanel.vue'

/** 三组预置对照，对应 docs/stage-4.md 第 2 天的三个实验 */
interface PairPreset {
  id: string
  label: string
  a: string
  b: string
  hint: string
}

const PRESETS: PairPreset[] = [
  {
    id: 'synonym',
    label: '同义句',
    a: '去上海出差住酒店能报多少钱',
    b: '一线城市住宿费报销上限是多少',
    hint: '两句话没有一个共同的词，cosine 应在 0.7~0.9。这正是 embedding 比 LIKE 强的地方。',
  },
  {
    id: 'unrelated',
    label: '无关句',
    a: '去上海出差住酒店能报多少钱',
    b: '数据库主从延迟告警怎么处理',
    hint: '主题完全不同，cosine 应掉到 0.2~0.4。这是第 4 天 top-k 排序的依据。',
  },
  {
    id: 'same',
    label: '同一句',
    a: '去上海出差住酒店能报多少钱',
    b: '去上海出差住酒店能报多少钱',
    hint: '自相似上界，cosine 必须等于 1.0。用来确认实现没写错。',
  },
]

const route = useRoute()
const demo = computed(() => route.meta.demo as DemoService)
const endpoint = computed(() => route.meta.endpoint as DemoEndpoint)

const textA = ref(PRESETS[0].a)
const textB = ref(PRESETS[0].b)
const activeId = ref(PRESETS[0].id)
const activeHint = computed(
  () => PRESETS.find((item) => item.id === activeId.value)?.hint ?? PRESETS[0].hint,
)

const { loading, error, data, elapsedMs, run } = useRunner(() =>
  ragApi.similarity({ a: textA.value.trim(), b: textB.value.trim() }),
)

/** 把 0~1 的分数映射成进度条百分比，保留两位小数展示 */
const cosinePercent = computed(() => Math.round((data.value?.cosine ?? 0) * 100))
const cosineText = computed(() => (data.value?.cosine ?? 0).toFixed(4))
const dimension = computed(() => data.value?.dimension ?? 0)

function applyPreset(preset: PairPreset) {
  activeId.value = preset.id
  textA.value = preset.a
  textB.value = preset.b
  data.value = null
  error.value = ''
}

function submit() {
  if (!textA.value.trim() || !textB.value.trim()) {
    return
  }
  void run()
}
</script>

<template>
  <PageIntro :demo="demo" :endpoint="endpoint" />
  <el-card shadow="never">
    <div class="scenarios">
      <span class="label">对照组</span>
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

    <div class="pair">
      <label class="field-label">句子 A</label>
      <el-input v-model="textA" type="textarea" :rows="2" maxlength="300" show-word-limit />
      <label class="field-label">句子 B</label>
      <el-input v-model="textB" type="textarea" :rows="2" maxlength="300" show-word-limit />
    </div>

    <div class="toolbar">
      <el-button
        type="primary"
        :loading="loading"
        :disabled="!textA.trim() || !textB.trim()"
        @click="submit"
      >
        POST /embedding/similarity
      </el-button>
      <span v-if="elapsedMs" class="elapsed">耗时 {{ elapsedMs }} ms（本地 ONNX 推理）</span>
    </div>

    <el-alert v-if="error" type="error" :title="error" show-icon :closable="false" />

    <template v-if="data">
      <div class="metrics">
        <div class="metric">
          <span class="metric-label">dimension</span>
          <span class="metric-value">{{ dimension }}</span>
        </div>
        <div class="metric">
          <span class="metric-label">cosine</span>
          <span class="metric-value">{{ cosineText }}</span>
        </div>
      </div>
      <el-progress
        :percentage="cosinePercent"
        :stroke-width="14"
        :format="() => cosineText"
      />
      <p class="anchor">
        锚点：1.0 同一句 · 0.7~0.9 同义 · 0.2~0.4 无关。
        <strong>分数不能跨模型比较</strong>，换模型后要重新量。
      </p>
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
  margin: 8px 0 6px;
  font-weight: 600;
}
.pair {
  margin-bottom: 4px;
}
.hint {
  margin: 0 0 12px;
  color: #64748b;
  font-size: 13px;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 14px 0;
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
.anchor {
  margin: 10px 0 14px;
  font-size: 12px;
  color: #64748b;
  line-height: 1.6;
}
</style>
