<template>
  <div class="trace-panel">
    <div class="trace-toolbar">
      <span class="trace-label">选择用例</span>
      <el-select
        v-model="selectedCaseId"
        class="case-select"
        placeholder="选择 Case"
        filterable
      >
        <el-option
          v-for="opt in caseOptions"
          :key="opt.value"
          :label="opt.label"
          :value="opt.value"
        />
      </el-select>
    </div>

    <div v-if="!currentRow" class="trace-empty">
      <el-empty description="暂无评测结果" :image-size="64" />
    </div>

    <div v-else class="trace-grid">
      <aside class="trace-col trace-col--input glass-block">
        <h4 class="col-title">原始需求（输入）</h4>
        <pre class="input-block">{{ currentInput }}</pre>
      </aside>

      <section class="trace-col trace-col--timeline glass-block">
        <h4 class="col-title">思考轨迹 Thought → Action → Observation</h4>
        <div v-if="timelineSteps.length === 0" class="trace-placeholder">
          暂无结构化轨迹数据。评测端写入结果的 <code>traceJson</code> 后将在此以时间线展示。
        </div>
        <el-timeline v-else class="agent-timeline">
          <el-timeline-item
            v-for="(step, idx) in timelineSteps"
            :key="idx"
            :type="timelineType(step)"
            :hollow="step.type === 'observation'"
            placement="top"
          >
            <div class="step-card">
              <span class="step-kind">{{ stepLabel(step) }}</span>
              <p class="step-body">{{ step.content || '—' }}</p>
            </div>
          </el-timeline-item>
        </el-timeline>
      </section>

      <aside class="trace-col trace-col--metrics glass-block">
        <h4 class="col-title">Ragas 指标</h4>
        <div class="gauge-row">
          <div class="gauge-item">
            <span class="gauge-caption">Faithfulness</span>
            <el-progress
              type="dashboard"
              :percentage="toPercent(currentRow.faithfulness)"
              :width="120"
              :stroke-width="10"
              class="gauge gauge--faith"
            />
          </div>
          <div class="gauge-item">
            <span class="gauge-caption">Relevancy</span>
            <el-progress
              type="dashboard"
              :percentage="toPercent(currentRow.relevancy)"
              :width="120"
              :stroke-width="10"
              class="gauge gauge--rel"
            />
          </div>
        </div>
        <div class="bar-fallback">
          <span class="bar-mini-label">Faithfulness</span>
          <el-progress
            :percentage="toPercent(currentRow.faithfulness)"
            :stroke-width="14"
            :format="() => formatBar(currentRow.faithfulness)"
            class="bar-faith"
          />
          <span class="bar-mini-label">Relevancy</span>
          <el-progress
            :percentage="toPercent(currentRow.relevancy)"
            :stroke-width="14"
            :format="() => formatBar(currentRow.relevancy)"
            class="bar-rel"
          />
        </div>
        <h4 class="col-title sub">扣分 / 反馈说明</h4>
        <div class="feedback-box">
          {{ feedbackText }}
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue';

const props = defineProps({
  results: { type: Array, default: () => [] },
  caseInputById: { type: Object, default: () => ({}) }
});

const selectedCaseId = ref(null);

const normalizedRows = computed(() => {
  const list = Array.isArray(props.results) ? props.results : [];
  return list.map((row, idx) => {
    const caseId = row.caseId ?? row.case_id ?? idx;
    const faith = pickNum(row.ragasFaithfulness ?? row.ragas_faithfulness);
    const rel = pickNum(row.ragasRelevancy ?? row.ragas_relevancy);
    const inputQuery =
      row.inputQuery ??
      row.input_query ??
      props.caseInputById?.[String(caseId)] ??
      props.caseInputById?.[caseId] ??
      '—';
    const feedback = row.ragasFeedback ?? row.ragas_feedback ?? '';
    const traceJson = row.traceJson ?? row.trace_json ?? null;
    return {
      key: row.id ?? `r-${idx}`,
      caseId,
      inputQuery: String(inputQuery || '—'),
      faithfulness: faith,
      relevancy: rel,
      feedback: String(feedback || '').trim(),
      traceJson
    };
  });
});

const caseOptions = computed(() =>
  normalizedRows.value.map((r) => ({
    value: r.caseId,
    label: `Case #${r.caseId}`
  }))
);

watch(
  normalizedRows,
  (rows) => {
    if (!rows.length) {
      selectedCaseId.value = null;
      return;
    }
    const exists = rows.some((r) => String(r.caseId) === String(selectedCaseId.value));
    if (!exists) {
      selectedCaseId.value = rows[0].caseId;
    }
  },
  { immediate: true }
);

const currentRow = computed(
  () =>
    normalizedRows.value.find((r) => String(r.caseId) === String(selectedCaseId.value)) ?? null
);

const currentInput = computed(() => currentRow.value?.inputQuery ?? '—');

const timelineSteps = computed(() => parseTraceSteps(currentRow.value?.traceJson));

const feedbackText = computed(() => {
  const t = currentRow.value?.feedback;
  if (t) return t;
  return '当前用例未返回 Ragas 文字反馈。若评测服务提供扣分理由，将显示在此处。';
});

function pickNum(raw) {
  if (raw == null || raw === '') return null;
  const n = Number(raw);
  return Number.isFinite(n) ? n : null;
}

function parseTraceSteps(raw) {
  if (raw == null || raw === '') return [];
  if (typeof raw === 'object') {
    return normalizeSteps(Array.isArray(raw) ? raw : []);
  }
  try {
    const v = JSON.parse(String(raw));
    return normalizeSteps(Array.isArray(v) ? v : []);
  } catch {
    return [];
  }
}

function normalizeSteps(arr) {
  return arr
    .map((s) => {
      const type = String(s.type || s.kind || s.step || 'thought').toLowerCase();
      const content = s.content ?? s.text ?? s.message ?? s.body ?? '';
      return { type, content: String(content || '') };
    })
    .filter((s) => s.content);
}

function stepLabel(step) {
  const t = step.type;
  if (t === 'action') return 'Action';
  if (t === 'observation') return 'Observation';
  return 'Thought';
}

function timelineType(step) {
  const t = step.type;
  if (t === 'action') return 'warning';
  if (t === 'observation') return 'success';
  return 'primary';
}

function toPercent(v) {
  if (v == null || !Number.isFinite(v)) return 0;
  return Math.min(100, Math.max(0, Math.round(v * 1000) / 10));
}

function formatBar(v) {
  if (v == null || !Number.isFinite(v)) return '无';
  return v.toFixed(2);
}
</script>

<style scoped>
.trace-panel {
  color: #cbd5e1;
}

.trace-toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.trace-label {
  font-size: 13px;
  color: #94a3b8;
  font-weight: 600;
}

.case-select {
  min-width: 220px;
}

.trace-grid {
  display: grid;
  grid-template-columns: minmax(200px, 1fr) minmax(280px, 1.2fr) minmax(240px, 1fr);
  gap: 16px;
}

@media (max-width: 960px) {
  .trace-grid {
    grid-template-columns: 1fr;
  }
}

.glass-block {
  border-radius: 14px;
  border: 1px solid rgba(51, 65, 85, 0.85);
  background: rgba(2, 6, 23, 0.55);
  padding: 14px 16px;
  backdrop-filter: blur(10px);
}

.col-title {
  margin: 0 0 12px;
  font-size: 14px;
  font-weight: 700;
  color: #e2e8f0;
}

.col-title.sub {
  margin-top: 18px;
}

.input-block {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 13px;
  line-height: 1.55;
  color: #e2e8f0;
  font-family: ui-sans-serif, system-ui, sans-serif;
}

.trace-placeholder {
  font-size: 13px;
  color: #64748b;
  line-height: 1.6;
}

.trace-placeholder code {
  font-size: 12px;
  color: #a5b4fc;
}

.agent-timeline {
  padding-left: 4px;
}

.step-card {
  border-radius: 10px;
  padding: 8px 10px;
  background: rgba(15, 23, 42, 0.65);
  border: 1px solid rgba(51, 65, 85, 0.65);
}

.step-kind {
  display: inline-block;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: #94a3b8;
  margin-bottom: 6px;
}

.step-body {
  margin: 0;
  font-size: 13px;
  line-height: 1.55;
  color: #cbd5e1;
}

.gauge-row {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  justify-content: space-between;
}

.gauge-item {
  flex: 1;
  min-width: 120px;
  text-align: center;
}

.gauge-caption {
  display: block;
  font-size: 12px;
  color: #94a3b8;
  margin-bottom: 8px;
  font-weight: 600;
}

.bar-fallback {
  margin-top: 14px;
}

.bar-mini-label {
  display: block;
  font-size: 11px;
  color: #64748b;
  margin: 8px 0 4px;
}

.feedback-box {
  font-size: 13px;
  line-height: 1.6;
  color: #fca5a5;
  background: rgba(127, 29, 29, 0.12);
  border: 1px solid rgba(248, 113, 113, 0.25);
  border-radius: 10px;
  padding: 10px 12px;
  min-height: 72px;
}

.trace-empty {
  padding: 24px 0;
}

:deep(.gauge--faith .el-progress-circle__track) {
  stroke: rgba(30, 41, 59, 0.95);
}

:deep(.gauge--faith .el-progress-circle__path) {
  stroke: #22d3ee;
}

:deep(.gauge--rel .el-progress-circle__path) {
  stroke: #c084fc;
}

:deep(.bar-faith .el-progress-bar__inner) {
  background: linear-gradient(90deg, #0891b2, #22d3ee);
}

:deep(.bar-rel .el-progress-bar__inner) {
  background: linear-gradient(90deg, #6366f1, #c084fc);
}
</style>
