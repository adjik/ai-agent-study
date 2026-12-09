<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import type { DemoEndpoint, DemoService } from '../../../demos.config'
import { ragApi } from '@/api/rag'
import { useRunner } from '@/composables/useRunner'
import PageIntro from '@/components/PageIntro.vue'
import JsonPanel from '@/components/JsonPanel.vue'

/**
 * 四组预置实验，对应 docs/stage-4.md 第 4 天的四个执行步骤。
 * topK 和 minScore 直接从预置里带出来，方便逐组对照。
 */
interface RetrievePreset {
  id: string
  label: string
  question: string
  topK: number
  minScore: number
  hint: string
}

const PRESETS: RetrievePreset[] = [
  {
    id: 'normal',
    label: '正常 topK=3',
    question: '去上海出差住宿一晚最多报多少',
    topK: 3,
    minScore: 0,
    hint: 'rank=1 的块里应有「不超过 600 元」，file 是 travel-expense.md，score 在 0.6 以上。这条通了，检索部分就成立。',
  },
  {
    id: 'topk1',
    label: 'topK=1',
    question: '去上海出差住宿一晚最多报多少',
    topK: 1,
    minScore: 0,
    hint: '只剩一条，通常还是那条对的。省 token，但没有容错——第一名错了，答案就必错。',
  },
  {
    id: 'minscore',
    label: 'minScore=0.8 门槛太高',
    question: '去上海出差住宿一晚最多报多少',
    topK: 3,
    minScore: 0.8,
    hint: '很可能一条都不返回（totalMatches=0）。minScore 是硬门槛，设太高会出现「明明库里有，却检索不到」。',
  },
  {
    id: 'missing',
    label: '库里没有的问题',
    question: '公司年会在哪办',
    topK: 3,
    minScore: 0,
    hint: '仍然返回 3 条，score 在 0.3~0.45，内容是差旅或请假制度。向量库永远返回「最像的」，不会返回「没有」。',
  },
]

const route = useRoute()
const demo = computed(() => route.meta.demo as DemoService)
const endpoint = computed(() => route.meta.endpoint as DemoEndpoint)

const activeId = ref(PRESETS[0].id)
const question = ref(PRESETS[0].question)
const topK = ref(PRESETS[0].topK)
const minScore = ref(PRESETS[0].minScore)

const activeHint = computed(
  () => PRESETS.find((item) => item.id === activeId.value)?.hint ?? PRESETS[0].hint,
)

const { loading, error, data, elapsedMs, run } = useRunner(() =>
  ragApi.retrieve({
    question: question.value.trim(),
    topK: topK.value,
    minScore: minScore.value,
  }),
)

/** 分数条宽度：按 0~1 映射成百分比 */
function scorePercent(score: number): number {
  return Math.round(Math.max(0, Math.min(1, score)) * 100)
}

function applyPreset(preset: RetrievePreset) {
  activeId.value = preset.id
  question.value = preset.question
  topK.value = preset.topK
  minScore.value = preset.minScore
  data.value = null
  error.value = ''
}

function submit() {
  if (!question.value.trim()) {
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

    <el-input
      v-model="question"
      type="textarea"
      :rows="2"
      maxlength="300"
      show-word-limit
      placeholder="去上海出差住宿一晚最多报多少"
    />

    <div class="form">
      <div class="field">
        <span class="field-label">topK</span>
        <el-input-number v-model="topK" :min="1" :max="20" :disabled="loading" />
      </div>
      <div class="field">
        <span class="field-label">minScore</span>
        <el-input-number
          v-model="minScore"
          :min="0"
          :max="1"
          :step="0.05"
          :precision="2"
          :disabled="loading"
        />
      </div>
    </div>

    <div class="toolbar">
      <el-button
        type="primary"
        :loading="loading"
        :disabled="!question.trim()"
        @click="submit"
      >
        POST /retrieve
      </el-button>
      <span v-if="elapsedMs" class="elapsed">耗时 {{ elapsedMs }} ms（本地 ONNX 推理）</span>
    </div>

    <el-alert v-if="error" type="error" :title="error" show-icon :closable="false" />

    <template v-if="data">
      <div class="metrics">
        <div class="metric">
          <span class="metric-label">totalMatches</span>
          <span class="metric-value">{{ data.totalMatches }}</span>
        </div>
        <div class="metric">
          <span class="metric-label">topK</span>
          <span class="metric-value">{{ data.topK }}</span>
        </div>
        <div class="metric">
          <span class="metric-label">minScore</span>
          <span class="metric-value">{{ data.minScore }}</span>
        </div>
      </div>

      <el-alert
        v-if="data.totalMatches === 0"
        type="warning"
        title="一条都没命中。minScore 设太高，或库里确实没有相关内容。"
        show-icon
        :closable="false"
      />

      <div v-for="item in data.matches" :key="item.rank" class="match">
        <div class="match-head">
          <el-tag :type="item.rank === 1 ? 'success' : 'info'" size="small">
            rank {{ item.rank }}
          </el-tag>
          <span class="match-file">{{ item.file }}</span>
          <el-tag size="small" effect="plain">{{ item.dept }}</el-tag>
          <span class="match-chars">{{ item.chars }} 字</span>
          <span class="match-score">score {{ item.score.toFixed(4) }}</span>
        </div>
        <el-progress
          :percentage="scorePercent(item.score)"
          :stroke-width="8"
          :show-text="false"
        />
        <p class="match-text">{{ item.text }}</p>
      </div>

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
  line-height: 1.6;
}
.form {
  display: flex;
  flex-wrap: wrap;
  gap: 16px 24px;
  margin-top: 12px;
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
  margin-bottom: 16px;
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
.match {
  margin-bottom: 16px;
  padding: 12px;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  background: #f8fafc;
}
.match-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}
.match-file {
  font-size: 13px;
  font-weight: 600;
  color: #0f172a;
}
.match-chars {
  font-size: 12px;
  color: #94a3b8;
}
.match-score {
  margin-left: auto;
  font-size: 12px;
  color: #475569;
  font-variant-numeric: tabular-nums;
}
.match-text {
  margin: 8px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: #334155;
  white-space: pre-wrap;
}
</style>
