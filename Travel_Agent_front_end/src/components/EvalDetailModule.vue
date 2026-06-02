<template>
  <div class="eval-detail-module">
    <section v-if="hasTaskMeta" class="summary-board" aria-label="评测概览">
      <div class="summary-item summary-item--agent">
        <span class="summary-label">Agent 版本</span>
        <span class="summary-value summary-value--hero">{{ taskMeta.agentVersion || '—' }}</span>
      </div>
      <div class="summary-divider" />
      <div class="summary-item summary-item--dataset">
        <span class="summary-label">数据集</span>
        <span class="summary-value" :title="taskMeta.datasetName">{{ taskMeta.datasetName || '—' }}</span>
      </div>
      <div class="summary-divider" />
      <div class="summary-item summary-item--ragas">
        <span class="summary-label">平均 Ragas</span>
        <div class="ragas-pair">
          <div class="ragas-block">
            <span class="summary-micro">Faithfulness</span>
            <span class="summary-score" :class="scoreToneClass(avgFaithfulness)">{{ formatScore(avgFaithfulness) }}</span>
          </div>
          <div class="ragas-block">
            <span class="summary-micro">Relevancy</span>
            <span class="summary-score" :class="scoreToneClass(avgRelevancy)">{{ formatScore(avgRelevancy) }}</span>
          </div>
        </div>
      </div>
      <div class="summary-divider" />
      <div class="summary-item summary-item--duration">
        <span class="summary-label">推理总耗时</span>
        <span class="summary-value">{{ totalInferLabel }}</span>
      </div>
      <div class="summary-divider" />
      <div class="summary-item summary-item--time">
        <span class="summary-label">评估时间</span>
        <span class="summary-value">{{ evalCompletedAtLabel }}</span>
      </div>
    </section>

    <template v-if="normalizedRows.length === 0">
      <el-empty description="暂无评测结果数据" :image-size="72" class="detail-empty" />
    </template>

    <template v-else>
      <section class="viz-section">
        <h3 class="section-title">用例得分对比</h3>
        <p class="section-desc">每条为一次 Case 评测；进度条长度对应该项 Ragas 分数（0–1）。</p>
        <div class="case-viz-list">
          <div v-for="row in normalizedRows" :key="row.key" class="case-viz-card">
            <div class="case-viz-head">
              <span class="case-id">Case #{{ row.caseId }}</span>
              <el-tag v-if="row.success != null" :type="row.success ? 'success' : 'danger'" size="small" effect="plain">
                {{ row.success ? '成功' : '失败' }}
              </el-tag>
            </div>
            <div class="bar-row">
              <span class="bar-label bar-label--cyan">忠实性</span>
              <el-progress
                :percentage="toPercent(row.faithfulness)"
                :stroke-width="12"
                :show-text="true"
                :format="() => formatBarText(row.faithfulness)"
                class="bar bar--faith"
              />
            </div>
            <div class="bar-row">
              <span class="bar-label bar-label--violet">相关性</span>
              <el-progress
                :percentage="toPercent(row.relevancy)"
                :stroke-width="12"
                :show-text="true"
                :format="() => formatBarText(row.relevancy)"
                class="bar bar--rel"
              />
            </div>
          </div>
        </div>
      </section>

      <section class="table-section">
        <h3 class="section-title">结果对比表</h3>
        <el-table :data="normalizedRows" class="detail-table" stripe max-height="360">
          <el-table-column label="输入问题" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="cell-query">{{ row.inputQuery }}</span>
            </template>
          </el-table-column>
          <el-table-column label="Agent 输出规划" min-width="260" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="cell-plan">{{ row.outputPlan }}</span>
            </template>
          </el-table-column>
          <el-table-column label="Faithfulness" width="130" align="center">
            <template #default="{ row }">
              <span class="metric-cyan">{{ formatCellScore(row.faithfulness) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="Relevancy" width="120" align="center">
            <template #default="{ row }">
              <span class="metric-violet">{{ formatCellScore(row.relevancy) }}</span>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </template>
  </div>
</template>

<script setup>
import { computed } from 'vue';

const props = defineProps({
  /** GET /eval/results 返回的列表项，可为 camelCase 或 snake_case */
  results: {
    type: Array,
    default: () => []
  },
  /** caseId -> 输入问题文案（可由数据集用例接口拼装） */
  caseInputById: {
    type: Object,
    default: () => ({})
  },
  /**
   * 任务级概览（来自列表行 / 任务详情）
   * 传入后会在顶部展示「评测概览」看板
   */
  taskMeta: {
    type: Object,
    default: null
  }
});

const hasTaskMeta = computed(() => props.taskMeta != null && typeof props.taskMeta === 'object');

const taskMeta = computed(() => props.taskMeta || {});

function pickScore(raw) {
  if (raw == null || raw === '') return null;
  const n = Number(raw);
  if (!Number.isFinite(n)) return null;
  return n;
}

function resolveInputQuery(row, caseIdKey) {
  const fromRow = row.inputQuery ?? row.input_query ?? row.query ?? row.question;
  if (fromRow != null && String(fromRow).trim() !== '') return String(fromRow).trim();
  const map = props.caseInputById || {};
  const v = map[caseIdKey] ?? map[String(caseIdKey)] ?? map[Number(caseIdKey)];
  if (v != null && String(v).trim() !== '') return String(v).trim();
  return '—';
}

const normalizedRows = computed(() => {
  const list = Array.isArray(props.results) ? props.results : [];
  return list.map((row, idx) => {
    const caseId = row.caseId ?? row.case_id ?? idx;
    const faithfulness = pickScore(row.ragasFaithfulness ?? row.ragas_faithfulness);
    const relevancy = pickScore(row.ragasRelevancy ?? row.ragas_relevancy);
    const outputPlan = String(row.outputPlan ?? row.output_plan ?? '').trim() || '—';
    return {
      key: row.id ?? row.evalResultId ?? `r-${idx}-${caseId}`,
      caseId,
      inputQuery: resolveInputQuery(row, caseId),
      outputPlan,
      faithfulness,
      relevancy,
      success: row.success
    };
  });
});

function meanScores(getter) {
  const vals = normalizedRows.value.map(getter).filter((n) => n != null && Number.isFinite(n));
  if (!vals.length) return null;
  return vals.reduce((a, b) => a + b, 0) / vals.length;
}

const avgFaithfulness = computed(() => meanScores((r) => r.faithfulness));
const avgRelevancy = computed(() => meanScores((r) => r.relevancy));

function formatScore(v) {
  if (v == null || !Number.isFinite(v)) return '—';
  return v.toFixed(3);
}

function formatCellScore(v) {
  if (v == null || !Number.isFinite(v)) return '—';
  return v.toFixed(3);
}

function toPercent(v) {
  if (v == null || !Number.isFinite(v)) return 0;
  const p = Math.round(Math.min(1, Math.max(0, v)) * 1000) / 10;
  return Math.min(100, Math.max(0, p));
}

function formatBarText(v) {
  if (v == null || !Number.isFinite(v)) return '无数据';
  return v.toFixed(2);
}

/** >0.8 偏高绿，<0.5 偏低红，其余琥珀中性 */
function scoreToneClass(v) {
  if (v == null || !Number.isFinite(v)) return 'score-tone--muted';
  if (v > 0.8) return 'score-tone--good';
  if (v < 0.5) return 'score-tone--bad';
  return 'score-tone--mid';
}

function formatDateTimeFull(v) {
  if (!v) return '—';
  const d = v instanceof Date ? v : new Date(v);
  if (Number.isNaN(d.getTime())) return String(v);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(
    d.getSeconds()
  )}`;
}

const totalInferLabel = computed(() => {
  const m = taskMeta.value;
  const st = m.startedTime ?? m.started_time;
  const ft = m.finishedTime ?? m.finished_time;
  if (!st || !ft) return '—';
  const a = new Date(st).getTime();
  const b = new Date(ft).getTime();
  if (!Number.isFinite(a) || !Number.isFinite(b) || b < a) return '—';
  return `${((b - a) / 1000).toFixed(2)} 秒`;
});

const evalCompletedAtLabel = computed(() => {
  const m = taskMeta.value;
  const t = m.finishedTime ?? m.finished_time ?? m.createdTime ?? m.created_time;
  return formatDateTimeFull(t);
});
</script>

<style scoped>
.eval-detail-module {
  color: #cbd5e1;
}

.summary-board {
  display: flex;
  flex-wrap: wrap;
  align-items: stretch;
  gap: 0;
  padding: 18px 20px;
  margin-bottom: 24px;
  border-radius: 14px;
  background: #0f172a;
  border: 1px solid rgba(51, 65, 85, 0.95);
  box-shadow: 0 12px 32px rgba(0, 0, 0, 0.35);
  user-select: none;
}

.summary-item {
  flex: 1 1 120px;
  min-width: 0;
  padding: 4px 16px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 6px;
}

.summary-item--agent {
  flex: 1.15 1 140px;
}

.summary-item--ragas {
  flex: 1.35 1 200px;
}

.summary-divider {
  width: 1px;
  margin: 4px 0;
  background: rgba(71, 85, 105, 0.85);
  flex: 0 0 auto;
  align-self: stretch;
}

.summary-label {
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  color: #64748b;
}

.summary-micro {
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: #64748b;
}

.summary-value {
  font-size: 15px;
  font-weight: 700;
  color: #f8fafc;
  line-height: 1.35;
  word-break: break-word;
}

.summary-value--hero {
  font-size: 18px;
  font-weight: 800;
  font-family: ui-monospace, 'Cascadia Code', 'Fira Code', monospace;
  color: #e2e8f0;
  letter-spacing: -0.02em;
}

.ragas-pair {
  display: flex;
  gap: 20px;
  flex-wrap: wrap;
}

.ragas-block {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.summary-score {
  font-size: 26px;
  font-weight: 800;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.03em;
}

.score-tone--good {
  color: #4ade80;
  text-shadow: 0 0 20px rgba(74, 222, 128, 0.35);
}

.score-tone--bad {
  color: #f87171;
  text-shadow: 0 0 18px rgba(248, 113, 113, 0.35);
}

.score-tone--mid {
  color: #fbbf24;
}

.score-tone--muted {
  color: #94a3b8;
}

.detail-empty {
  margin-top: 8px;
}

.section-title {
  margin: 0 0 8px;
  font-size: 16px;
  font-weight: 700;
  color: #f1f5f9;
}

.section-desc {
  margin: 0 0 16px;
  font-size: 13px;
  color: #64748b;
  line-height: 1.5;
}

.viz-section {
  margin-bottom: 28px;
}

.case-viz-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.case-viz-card {
  border-radius: 14px;
  padding: 14px 16px;
  border: 1px solid #1e293b;
  background: rgba(2, 6, 23, 0.45);
}

.case-viz-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.case-id {
  font-size: 13px;
  font-weight: 700;
  color: #94a3b8;
  font-family: ui-monospace, monospace;
}

.bar-row {
  display: grid;
  grid-template-columns: 64px 1fr;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
}

.bar-row:last-child {
  margin-bottom: 0;
}

.bar-label {
  font-size: 12px;
  font-weight: 600;
}

.bar-label--cyan {
  color: #22d3ee;
}

.bar-label--violet {
  color: #a78bfa;
}

.metric-cyan {
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: #2dd4bf;
  text-shadow: 0 0 24px rgba(45, 212, 191, 0.35);
}

.metric-violet {
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: #c084fc;
  text-shadow: 0 0 24px rgba(192, 132, 252, 0.35);
}

.cell-query {
  color: #e2e8f0;
  font-size: 13px;
  line-height: 1.5;
}

.cell-plan {
  color: #94a3b8;
  font-size: 13px;
  line-height: 1.55;
}

:deep(.detail-table) {
  --el-table-bg-color: transparent;
  --el-table-tr-bg-color: rgba(30, 41, 59, 0.35);
  --el-table-header-bg-color: rgba(15, 23, 42, 0.98);
  --el-table-row-hover-bg-color: rgba(79, 70, 229, 0.08);
  --el-table-border-color: #1e293b;
  --el-table-text-color: #e2e8f0;
  --el-table-header-text-color: #94a3b8;
  background: transparent;
  border-radius: 12px;
}

:deep(.detail-table .el-table__inner-wrapper::before) {
  display: none;
}

:deep(.bar--faith .el-progress-bar__outer) {
  background-color: rgba(30, 41, 59, 0.9);
  border-radius: 999px;
}

:deep(.bar--faith .el-progress-bar__inner) {
  border-radius: 999px;
  background: linear-gradient(90deg, #0891b2, #22d3ee, #5eead4);
}

:deep(.bar--rel .el-progress-bar__outer) {
  background-color: rgba(30, 41, 59, 0.9);
  border-radius: 999px;
}

:deep(.bar--rel .el-progress-bar__inner) {
  border-radius: 999px;
  background: linear-gradient(90deg, #6366f1, #a855f7, #c084fc);
}

:deep(.bar .el-progress__text) {
  color: #cbd5e1 !important;
  font-size: 12px !important;
  font-weight: 600;
  min-width: 3em;
}
</style>
