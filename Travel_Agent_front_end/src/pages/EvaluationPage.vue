<template>
  <section class="evaluation-page">
    <div class="tech-bg">
      <div class="grid-overlay" />
    </div>

    <div class="page-inner">
      <header class="page-header">
        <h1 class="page-title">评估平台</h1>
        <p class="page-desc">
          对旅行规划 Agent 进行批量评测，查看 RAGAS 与任务级指标，管理评测任务生命周期。
        </p>
      </header>

      <div
        class="glass-card"
        v-loading="listLoading"
        element-loading-background="rgba(2, 6, 23, 0.65)"
      >
        <div class="toolbar">
          <span class="toolbar-hint">评测任务</span>
          <div class="toolbar-buttons">
            <el-button class="secondary-action" @click="goToDataset">
              <el-icon><DataLine /></el-icon>
              数据集管理
            </el-button>
            <el-button type="primary" class="primary-action" @click="openCreateDialog">
              <el-icon><Plus /></el-icon>
              发起新评测
            </el-button>
          </div>
        </div>

        <div class="filter-bar">
          <el-input
            v-model="keyword"
            class="search-input"
            clearable
            placeholder="按任务名称或 Agent 版本搜索"
            @clear="onSearchImmediate"
          >
            <template #suffix>
              <el-icon class="search-ico"><Search /></el-icon>
            </template>
          </el-input>
          <el-select v-model="statusFilter" class="status-select" @change="onFilterChange">
            <el-option label="全部状态" value="all" />
            <el-option label="进行中 (Running)" value="running" />
            <el-option label="已完成 (Completed)" value="completed" />
            <el-option label="失败 (Failed)" value="failed" />
          </el-select>
        </div>

        <el-table
          :data="tasks"
          class="eval-table eval-table--compact"
          row-class-name="eval-table-row"
          empty-text="暂无评测任务，点击右上角发起新评测"
          stripe
        >
          <el-table-column label="任务名称" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <el-button type="primary" link class="name-link" @click="openDetail(row)">
                {{ row.name ?? '—' }}
              </el-button>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="140" align="center">
            <template #default="{ row }">
              <el-tag :type="statusTagType(row.status)" effect="dark" class="status-tag status-tag-pulse">
                <span class="status-dot" :class="`status-dot--${normStatus(row.status)}`" />
                {{ formatStatus(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="评估时间" min-width="168">
            <template #default="{ row }">
              {{ formatEvalListTime(row) }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="148" align="right">
            <template #default="{ row }">
              <el-button
                v-if="isPendingStatus(row.status)"
                type="primary"
                link
                class="link-btn"
                @click="startEvalRow(row)"
              >
                开始评测
              </el-button>
              <el-button type="danger" link class="link-btn danger" @click="confirmDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="pagination-bar">
          <el-pagination
            v-model:current-page="page"
            v-model:page-size="pageSize"
            :page-sizes="[10, 20, 50]"
            layout="prev, pager, next, sizes, total"
            :total="total"
            background
            @current-change="loadTasks"
            @size-change="onPageSizeChange"
          />
        </div>
      </div>
    </div>

    <el-dialog
      v-model="createVisible"
      title="发起新评测"
      width="520px"
      class="eval-dialog"
      destroy-on-close
      align-center
      @closed="resetCreateForm"
    >
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-position="top">
        <el-form-item label="任务名称" prop="taskName">
          <el-input v-model="createForm.taskName" placeholder="例如：五一华东评测" clearable maxlength="120" show-word-limit />
        </el-form-item>
        <el-form-item label="模型 / Agent 版本" prop="agentVersion">
          <el-select v-model="createForm.agentVersion" placeholder="请选择模型版本" class="full-width" filterable>
            <el-option v-for="opt in modelOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="数据集来源" prop="datasetMode">
          <el-radio-group v-model="createForm.datasetMode" class="dataset-mode" @change="onDatasetModeChange">
            <el-radio-button label="existing">选择已有数据集</el-radio-button>
            <el-radio-button label="upload">上传新数据集</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <template v-if="createForm.datasetMode === 'existing'">
          <el-form-item label="数据集" prop="datasetId">
            <el-select
              v-model="createForm.datasetId"
              placeholder="选择评测数据集"
              class="full-width"
              filterable
              :loading="datasetsLoading"
            >
              <el-option
                v-for="d in datasets"
                :key="d.datasetId ?? d.dataset_id"
                :label="d.name"
                :value="d.datasetId ?? d.dataset_id"
              />
            </el-select>
          </el-form-item>
        </template>
        <template v-else>
          <el-form-item label="新数据集名称（可选）" prop="uploadDatasetName">
            <el-input v-model="createForm.uploadDatasetName" placeholder="默认使用文件名/时间戳" clearable maxlength="80" />
          </el-form-item>
          <el-form-item label="上传文件" prop="uploadFile">
            <el-upload
              class="upload-block"
              drag
              :auto-upload="false"
              :limit="1"
              accept=".json,.csv"
              :on-change="onDatasetFileChange"
              :on-remove="onDatasetFileRemove"
            >
              <el-icon class="upload-ico"><UploadFilled /></el-icon>
              <div class="el-upload__text">拖拽 .json / .csv 到此处，或 <em>点击选择</em></div>
              <template #tip>
                <p class="upload-tip">需包含用例字段：input_query / query / question 等（JSON 可为数组或 { cases: [] }）</p>
              </template>
            </el-upload>
          </el-form-item>
        </template>
      </el-form>
      <template #footer>
        <el-button class="dialog-cancel" @click="createVisible = false">取消</el-button>
        <el-button type="primary" class="dialog-ok" :loading="createSubmitting" @click="submitCreate"> 创建任务 </el-button>
      </template>
    </el-dialog>

    <el-drawer
      v-model="logDrawerVisible"
      :title="logDrawerTitle"
      direction="rtl"
      size="min(520px, 92vw)"
      class="log-drawer"
      destroy-on-close
      @closed="stopLogPolling"
    >
      <div v-loading="logLoading" class="log-drawer-body" element-loading-background="rgba(13,17,23,0.8)">
        <div class="terminal-container" ref="logTerminalRef">
          <div
            v-for="(row, idx) in logRows"
            :key="idx"
            :class="['log-line', logLevelClass(row.message)]"
          >
            <span class="log-time">{{ row.time }}</span>
            <span class="log-msg">{{ row.message }}</span>
          </div>
          <div v-if="logRows.length === 0 && !logLoading" class="log-empty">暂无日志输出</div>
        </div>
        <p v-if="logPollHint" class="log-hint">{{ logPollHint }}</p>
      </div>
    </el-drawer>

    <el-dialog
      v-model="detailVisible"
      :title="detailTitle"
      width="1080px"
      class="eval-dialog report-dialog detail-dialog"
      destroy-on-close
      align-center
      @closed="stopLogPolling"
    >
      <div class="detail-toolbar">
        <el-button class="detail-tool-btn" @click="openLogDrawerFromDetail">
          <el-icon><Document /></el-icon>
          执行日志
        </el-button>
        <el-button type="primary" class="detail-tool-btn detail-tool-btn--primary" plain :loading="exportingPdf" @click="exportEvalReportPdf">
          导出 PDF 报告
        </el-button>
      </div>
      <el-tabs v-model="detailTab" class="detail-tabs">
        <el-tab-pane label="总览" name="summary">
          <div
            v-loading="detailLoading"
            class="report-dialog-body"
            element-loading-background="rgba(2, 6, 23, 0.65)"
          >
            <EvalDetailModule
              :results="detailRows"
              :case-input-by-id="detailCaseInputs"
              :task-meta="detailTaskMeta"
            />
          </div>
        </el-tab-pane>
        <el-tab-pane label="用例轨迹与 Ragas" name="trace">
          <div
            v-loading="detailLoading"
            class="report-dialog-body trace-body"
            element-loading-background="rgba(2, 6, 23, 0.65)"
          >
            <EvalCaseTracePanel :results="detailRows" :case-input-by-id="detailCaseInputs" />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-dialog>
  </section>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted, watch } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Plus, Search, Document, UploadFilled, DataLine } from '@element-plus/icons-vue';
import EvalDetailModule from '@/components/EvalDetailModule.vue';
import EvalCaseTracePanel from '@/components/EvalCaseTracePanel.vue';
import { exportEvalPdf } from '@/utils/pdfExport';
import {
  getEvalTasksPage,
  getEvalTasks,
  createEvalTask,
  startEvalTask,
  getEvalResults,
  deleteEvalTask,
  getEvalLogs,
  getEvalAgents
} from '@/api/eval';
import { getAllDatasets, getDatasetCases, uploadDatasetImport } from '@/api/dataset';

const router = useRouter();

const modelOptions = ref([]);
const agentsLoading = ref(false);

async function loadAgents() {
  if (!localStorage.getItem('token')) return;
  agentsLoading.value = true;
  try {
    const res = await getEvalAgents();
    if (String(res.code) === '200' && Array.isArray(res.data)) {
      modelOptions.value = res.data.map((a) => ({
        label: `${a.name} (${a.model})`,
        value: a.id
      }));
    }
  } catch {
    // 静默失败，保留空列表
  } finally {
    agentsLoading.value = false;
  }
}

const listLoading = ref(false);
const datasetsLoading = ref(false);
const createSubmitting = ref(false);
const detailLoading = ref(false);

const tasks = ref([]);
const datasets = ref([]);

const keyword = ref('');
const statusFilter = ref('all');
const page = ref(1);
const pageSize = ref(20);
const total = ref(0);
/** 为 false 时表示后端无 /eval/page，已在本地对 /eval/list 做筛选与分页 */
const serverPageSupported = ref(true);

let keywordTimer = null;
watch(keyword, () => {
  clearTimeout(keywordTimer);
  keywordTimer = setTimeout(() => {
    page.value = 1;
    loadTasks();
  }, 380);
});

const createVisible = ref(false);
const createFormRef = ref(null);
const createForm = reactive({
  taskName: '',
  agentVersion: '',
  datasetMode: 'existing',
  datasetId: null,
  uploadDatasetName: '',
  uploadRawFile: null,
  /** 供 el-form prop 绑定，配合上传校验 */
  uploadFile: ''
});

const validateExistingDataset = (_rule, _value, callback) => {
  if (createForm.datasetMode !== 'existing') {
    callback();
    return;
  }
  if (createForm.datasetId == null || createForm.datasetId === '') {
    callback(new Error('请选择数据集'));
  } else {
    callback();
  }
};

const validateUploadFileField = (_rule, _value, callback) => {
  if (createForm.datasetMode !== 'upload') {
    callback();
    return;
  }
  if (!createForm.uploadRawFile) {
    callback(new Error('请上传 .json 或 .csv 文件'));
  } else {
    callback();
  }
};

const createRules = {
  taskName: [{ required: true, message: '请输入任务名称', trigger: 'blur' }],
  agentVersion: [{ required: true, message: '请选择模型版本', trigger: 'change' }],
  datasetMode: [{ required: true, message: '请选择数据集来源', trigger: 'change' }],
  datasetId: [{ validator: validateExistingDataset, trigger: 'change' }],
  uploadFile: [{ validator: validateUploadFileField, trigger: 'change' }]
};

const detailVisible = ref(false);
const detailTab = ref('summary');
const detailTaskId = ref(null);
const detailRows = ref([]);
const detailCaseInputs = ref({});
/** 详情页「评测概览」看板数据（来自列表行） */
const detailTaskMeta = reactive({
  taskName: '',
  agentVersion: '',
  datasetName: '',
  startedTime: null,
  finishedTime: null,
  createdTime: null,
  status: ''
});

const logDrawerVisible = ref(false);
const logTaskId = ref(null);
const logTaskStatus = ref('');
const logRows = ref([]);
const logLoading = ref(false);
const logTerminalRef = ref(null);
let logPollTimer = null;

/** 根据日志内容返回 CSS 类名，用于颜色区分 */
function logLevelClass(message) {
  const m = String(message || '').toUpperCase();
  if (m.includes('[ERROR]') || m.includes('失败') || m.includes('异常') || m.includes('ERROR')) return 'log-error';
  if (m.includes('[DEBUG]')) return 'log-debug';
  if (m.includes('[INFO]') || m.includes('开始') || m.includes('完成') || m.includes('INFO')) return 'log-info';
  if (m.includes('[PROGRESS]') || m.includes('PROGRESS')) return 'log-progress';
  if (m.includes('[RESULT]') || m.includes('RESULT')) return 'log-result';
  if (m.includes('[WARN]') || m.includes('WARN')) return 'log-warn';
  return '';
}

/** 日志更新后自动滚到底部 */
watch(logRows, () => {
  setTimeout(() => {
    const el = logTerminalRef.value;
    if (el) el.scrollTop = el.scrollHeight;
  }, 50);
}, { deep: false });

const detailTitle = computed(() =>
  detailTaskId.value ? `评测详情 · 任务 #${detailTaskId.value}` : '评测详情'
);

const logDrawerTitle = computed(() =>
  logTaskId.value ? `执行日志 · 任务 #${logTaskId.value}` : '执行日志'
);

const logPollHint = computed(() => {
  const s = String(logTaskStatus.value || '').toLowerCase();
  if (s === 'running' || s === 'pending') {
    return '任务进行中：每 2 秒自动刷新日志。';
  }
  return '';
});

const datasetMap = computed(() => {
  const m = new Map();
  for (const d of datasets.value) {
    const id = d.datasetId ?? d.dataset_id;
    if (id != null) m.set(Number(id), d.name ?? `数据集 ${id}`);
  }
  return m;
});

function tryGetUserIdFromToken() {
  try {
    const t = localStorage.getItem('token');
    if (!t) return null;
    const parts = t.split('.');
    if (parts.length < 2) return null;
    let b64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    while (b64.length % 4) b64 += '=';
    const json = JSON.parse(atob(b64));
    const aud = json.aud ?? json.userId ?? json.user_id;
    if (aud == null || aud === '') return null;
    const n = Number(aud);
    return Number.isFinite(n) ? n : null;
  } catch {
    return null;
  }
}

function datasetName(datasetId) {
  if (datasetId == null) return '—';
  return datasetMap.value.get(Number(datasetId)) ?? `数据集 #${datasetId}`;
}

function formatTime(v) {
  if (!v) return '—';
  const d = v instanceof Date ? v : new Date(v);
  if (Number.isNaN(d.getTime())) return String(v);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(
    d.getMinutes()
  )}`;
}

/** 主列表「评估时间」：优先任务完成时刻，含秒 */
function formatEvalListTime(row) {
  const t = row.finishedTime ?? row.finished_time ?? row.createdTime ?? row.created_time;
  if (!t) return '—';
  const d = t instanceof Date ? t : new Date(t);
  if (Number.isNaN(d.getTime())) return String(t);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
}

function formatStatus(s) {
  const raw = String(s || 'unknown').toLowerCase();
  const map = {
    pending: '待开始',
    running: '进行中',
    completed: '已完成',
    failed: '失败',
    cancelled: '已取消'
  };
  return map[raw] ?? raw;
}

function normStatus(s) {
  return String(s || '').toLowerCase() || 'unknown';
}

function isPendingStatus(s) {
  return normStatus(s) === 'pending';
}

async function startEvalRow(row) {
  const id = row.id ?? row.evalTaskId ?? row.eval_task_id;
  if (id == null) return;
  try {
    const sr = await startEvalTask(id);
    if (String(sr.code) === '200') {
      ElMessage.success('已启动评测，请稍后刷新查看状态与结果');
      await loadTasks();
    } else {
      ElMessage.error(sr.msg || '启动失败');
      if (String(sr.code) === '401') await router.push('/login');
    }
  } catch {
    ElMessage.error('启动请求失败');
  }
}

function statusTagType(s) {
  const raw = String(s || '').toLowerCase();
  if (raw === 'running') return 'warning';
  if (raw === 'completed') return 'success';
  if (raw === 'failed' || raw === 'cancelled') return 'danger';
  if (raw === 'pending') return 'info';
  return '';
}

async function loadDatasets() {
  if (!localStorage.getItem('token')) return;
  datasetsLoading.value = true;
  try {
    const res = await getAllDatasets();
    if (String(res.code) === '200' && Array.isArray(res.data)) {
      datasets.value = res.data;
    } else if (String(res.code) === '401') {
      ElMessage.warning('登录已过期，请重新登录');
      await router.push('/login');
    }
  } catch {
    ElMessage.error('加载数据集失败');
  } finally {
    datasetsLoading.value = false;
  }
}

function filterTasksClientSide(allRows) {
  let rows = Array.isArray(allRows) ? [...allRows] : [];
  const kw = String(keyword.value || '').trim().toLowerCase();
  if (kw) {
    rows = rows.filter((r) => {
      const name = String(r.name ?? '').toLowerCase();
      const ver = String(r.agentVersion ?? r.agent_version ?? '').toLowerCase();
      return name.includes(kw) || ver.includes(kw);
    });
  }
  const st = String(statusFilter.value || 'all').trim().toLowerCase();
  if (st && st !== 'all') {
    rows = rows.filter((r) => String(r.status ?? '').toLowerCase() === st);
  }
  return rows;
}

function slicePage(rows) {
  const totalCount = rows.length;
  const start = (page.value - 1) * pageSize.value;
  const slice = rows.slice(start, start + pageSize.value);
  return { slice, totalCount };
}

async function loadTasks() {
  if (!localStorage.getItem('token')) {
    tasks.value = [];
    total.value = 0;
    return;
  }
  listLoading.value = true;
  try {
    if (serverPageSupported.value) {
      const res = await getEvalTasksPage({
        page: page.value,
        size: pageSize.value,
        keyword: keyword.value,
        status: statusFilter.value
      });
      const pageOk =
        String(res.code) === '200' &&
        res.data != null &&
        Array.isArray(res.data.content) &&
        typeof res.data.total !== 'undefined';
      if (pageOk) {
        tasks.value = res.data.content;
        total.value = Number(res.data.total) || 0;
        listLoading.value = false;
        return;
      }
      if (String(res.code) === '401') {
        ElMessage.warning('登录已过期，请重新登录');
        await router.push('/login');
        return;
      }
      serverPageSupported.value = false;
    }

    const listRes = await getEvalTasks();
    if (String(listRes.code) === '200' && Array.isArray(listRes.data)) {
      const filtered = filterTasksClientSide(listRes.data);
      const { slice, totalCount } = slicePage(filtered);
      tasks.value = slice;
      total.value = totalCount;
    } else if (String(listRes.code) === '401') {
      ElMessage.warning('登录已过期，请重新登录');
      await router.push('/login');
    } else {
      ElMessage.error(listRes.msg || '加载任务列表失败');
    }
  } catch {
    ElMessage.error('网络异常，请稍后重试');
  } finally {
    listLoading.value = false;
  }
}

function onSearchImmediate() {
  page.value = 1;
  loadTasks();
}

function onFilterChange() {
  page.value = 1;
  loadTasks();
}

function onPageSizeChange() {
  page.value = 1;
  loadTasks();
}

function openCreateDialog() {
  if (!localStorage.getItem('token')) {
    ElMessage.warning('请先登录后再发起评测');
    router.push('/login');
    return;
  }
  createVisible.value = true;
  loadDatasets();
}

function goToDataset() {
  router.push('/dataset');
}

function resetCreateForm() {
  createForm.taskName = '';
  createForm.agentVersion = '';
  createForm.datasetMode = 'existing';
  createForm.datasetId = null;
  createForm.uploadDatasetName = '';
  createForm.uploadRawFile = null;
  createForm.uploadFile = '';
  createFormRef.value?.resetFields?.();
}

function onDatasetModeChange() {
  createFormRef.value?.clearValidate?.(['datasetId', 'uploadFile']);
}

function onDatasetFileChange(uploadFile) {
  const f = uploadFile?.raw;
  const name = f?.name?.toLowerCase() ?? '';
  if (f && !name.endsWith('.json') && !name.endsWith('.csv')) {
    ElMessage.warning('仅支持 .json 或 .csv');
    createForm.uploadRawFile = null;
    createForm.uploadFile = '';
    return;
  }
  createForm.uploadRawFile = f ?? null;
  createForm.uploadFile = f ? 'ok' : '';
  createFormRef.value?.validateField?.('uploadFile');
}

function onDatasetFileRemove() {
  createForm.uploadRawFile = null;
  createForm.uploadFile = '';
}

async function submitCreate() {
  const form = createFormRef.value;
  if (!form) return;
  try {
    await form.validate();
  } catch {
    return;
  }

  const uid = tryGetUserIdFromToken();
  if (uid == null) {
    ElMessage.error('无法解析用户身份，请重新登录');
    await router.push('/login');
    return;
  }

  createSubmitting.value = true;
  try {
    let datasetId = null;
    if (createForm.datasetMode === 'existing') {
      datasetId = Number(createForm.datasetId);
    } else {
      const up = await uploadDatasetImport(
        createForm.uploadRawFile,
        createForm.uploadDatasetName || undefined,
        uid
      );
      if (String(up.code) !== '200' || !up.data) {
        ElMessage.error(up.msg || '数据集上传失败');
        if (String(up.code) === '401') await router.push('/login');
        return;
      }
      datasetId = Number(up.data.datasetId ?? up.data.dataset_id);
      await loadDatasets();
    }

    const body = {
      name: createForm.taskName.trim(),
      agentVersion: createForm.agentVersion,
      datasetId,
      metrics: {},
      config: {},
      createdBy: uid
    };
    const res = await createEvalTask(body);
    if (String(res.code) === '200') {
      const tid = res.data?.id ?? res.data?.evalTaskId;
      if (tid != null) {
        const sr = await startEvalTask(tid);
        if (String(sr.code) === '200') {
          ElMessage.success('评测任务已创建并已启动（按 API：create → start → 后台批跑）');
        } else {
          ElMessage.warning(`任务已创建，但启动评测失败：${sr.msg || sr.code || '未知错误'}。可在列表中点击「开始评测」。`);
        }
      } else {
        ElMessage.success('评测任务已创建');
      }
      createVisible.value = false;
      page.value = 1;
      await loadTasks();
    } else {
      ElMessage.error(res.msg || '创建失败');
      if (String(res.code) === '401') await router.push('/login');
    }
  } catch {
    ElMessage.error('网络异常，请稍后重试');
  } finally {
    createSubmitting.value = false;
  }
}

async function loadDetailData(row) {
  const id = row.id ?? row.evalTaskId ?? row.eval_task_id;
  if (id == null) {
    ElMessage.warning('无效的任务 ID');
    return;
  }
  detailTaskId.value = id;
  detailRows.value = [];
  detailCaseInputs.value = {};
  Object.assign(detailTaskMeta, {
    taskName: row.name ?? '',
    agentVersion: row.agentVersion ?? row.agent_version ?? '—',
    datasetName: datasetName(row.datasetId ?? row.dataset_id),
    startedTime: row.startedTime ?? row.started_time ?? null,
    finishedTime: row.finishedTime ?? row.finished_time ?? null,
    createdTime: row.createdTime ?? row.created_time ?? null,
    status: row.status ?? ''
  });
  detailVisible.value = true;
  detailLoading.value = true;
  const datasetId = row.datasetId ?? row.dataset_id;
  try {
    const resultsPromise = getEvalResults(id);
    const casesPromise =
      datasetId != null
        ? getDatasetCases(datasetId)
        : Promise.resolve({ code: 'skip', data: [] });

    const [res, casesRes] = await Promise.all([resultsPromise, casesPromise]);

    if (String(casesRes.code) === '200' && Array.isArray(casesRes.data)) {
      const map = {};
      for (const c of casesRes.data) {
        const cid = c.caseId ?? c.case_id;
        const q = c.inputQuery ?? c.input_query;
        if (cid != null && q != null) map[String(cid)] = String(q);
      }
      detailCaseInputs.value = map;
    }

    if (String(res.code) === '200' && Array.isArray(res.data)) {
      detailRows.value = res.data;
    } else {
      ElMessage.error(res.msg || '加载详情失败');
      if (String(res.code) === '401') await router.push('/login');
    }
  } catch {
    ElMessage.error('加载详情失败');
  } finally {
    detailLoading.value = false;
  }
}

function openDetail(row) {
  detailTab.value = 'summary';
  loadDetailData(row);
}

function stopLogPolling() {
  if (logPollTimer) {
    clearInterval(logPollTimer);
    logPollTimer = null;
  }
}

async function fetchLogsOnce() {
  if (logTaskId.value == null) return;
  logLoading.value = true;
  try {
    const res = await getEvalLogs(logTaskId.value);
    if (String(res.code) === '200' && Array.isArray(res.data)) {
      logRows.value = res.data;
    }
  } catch {
    /* ignore */
  } finally {
    logLoading.value = false;
  }
}

function openLogDrawerFromDetail() {
  if (detailTaskId.value == null) return;
  logTaskId.value = detailTaskId.value;
  logTaskStatus.value = detailTaskMeta.status ?? '';
  logRows.value = [];
  logDrawerVisible.value = true;
  stopLogPolling();
  fetchLogsOnce();
  const s = String(detailTaskMeta.status || '').toLowerCase();
  if (s === 'running' || s === 'pending') {
    logPollTimer = setInterval(fetchLogsOnce, 2000);
  }
}

const exportingPdf = ref(false);
async function exportEvalReportPdf() {
  if (exportingPdf.value) return;
  if (!detailRows.value || detailRows.value.length === 0) {
    ElMessage.warning('暂无评测结果数据，无法导出报告');
    return;
  }
  exportingPdf.value = true;
  try {
    await exportEvalPdf(
      {
        taskName: detailTaskMeta.taskName,
        agentVersion: detailTaskMeta.agentVersion,
        datasetName: detailTaskMeta.datasetName,
        startedTime: detailTaskMeta.startedTime,
        finishedTime: detailTaskMeta.finishedTime
      },
      detailRows.value
    );
    ElMessage.success('PDF 报告已导出');
  } catch (e) {
    console.error('PDF export error:', e);
    ElMessage.error('PDF 导出失败: ' + (e.message || '未知错误'));
  } finally {
    exportingPdf.value = false;
  }
}

async function confirmDelete(row) {
  const id = row.id ?? row.evalTaskId ?? row.eval_task_id;
  if (id == null) return;
  try {
    await ElMessageBox.confirm(`确定删除任务 #${id} 吗？此操作不可恢复。`, '删除评测任务', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
      confirmButtonClass: 'eval-delete-confirm'
    });
  } catch {
    return;
  }
  try {
    const res = await deleteEvalTask(id);
    if (String(res.code) === '200') {
      ElMessage.success('已删除');
      await loadTasks();
    } else {
      ElMessage.error(res.msg || '删除失败');
      if (String(res.code) === '401') await router.push('/login');
    }
  } catch {
    ElMessage.error('删除请求失败');
  }
}

onMounted(() => {
  loadDatasets();
  loadTasks();
  loadAgents();
});

onUnmounted(() => {
  stopLogPolling();
  clearTimeout(keywordTimer);
});
</script>

<style scoped>
.evaluation-page {
  position: relative;
  min-height: calc(100vh - 72px);
  width: 100%;
  color: #f8fafc;
  overflow-x: hidden;
  padding: 28px 20px 48px;
  box-sizing: border-box;
  background: #020617;
}

.tech-bg {
  position: absolute;
  inset: 0;
  background: radial-gradient(circle at 50% 40%, #1e293b 0%, #020617 72%);
  pointer-events: none;
}

.grid-overlay {
  position: absolute;
  inset: 0;
  background-image: linear-gradient(rgba(255, 255, 255, 0.04) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.04) 1px, transparent 1px);
  background-size: 48px 48px;
  mask-image: radial-gradient(ellipse 70% 60% at 50% 35%, black, transparent 100%);
}

.page-inner {
  position: relative;
  z-index: 1;
  max-width: 1240px;
  margin: 0 auto;
}

.page-header {
  margin-bottom: 24px;
}

.page-title {
  margin: 0 0 10px;
  font-size: 28px;
  font-weight: 800;
  letter-spacing: -0.02em;
  background: linear-gradient(90deg, #e2e8f0, #a5b4fc);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
}

.page-desc {
  margin: 0;
  max-width: 640px;
  font-size: 15px;
  line-height: 1.65;
  color: #94a3b8;
}

.glass-card {
  border-radius: 20px;
  padding: 22px 22px 16px;
  background: rgba(15, 23, 42, 0.55);
  border: 1px solid rgba(51, 65, 85, 0.85);
  box-shadow: 0 24px 60px rgba(0, 0, 0, 0.45);
  backdrop-filter: blur(14px) saturate(160%);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
  padding-bottom: 4px;
  border-bottom: 1px solid rgba(30, 41, 59, 0.9);
}

.toolbar-hint {
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: #64748b;
}

.toolbar-buttons {
  display: flex;
  gap: 10px;
  align-items: center;
}

.secondary-action {
  height: 40px !important;
  border-radius: 12px !important;
  font-weight: 600 !important;
  background: transparent !important;
  border: 1px solid #334155 !important;
  color: #e2e8f0 !important;
}

.primary-action {
  height: 40px !important;
  border-radius: 12px !important;
  font-weight: 600 !important;
  background: #4f46e5 !important;
  border: none !important;
}

.filter-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;
  align-items: center;
}

.search-input {
  flex: 1;
  min-width: 220px;
  max-width: 420px;
}

.search-input :deep(.el-input__wrapper) {
  border-radius: 12px;
  background: rgba(2, 6, 23, 0.45);
  box-shadow: 0 0 0 1px rgba(51, 65, 85, 0.9) inset;
}

.search-ico {
  color: #64748b;
}

.status-select {
  width: 220px;
}

.status-select :deep(.el-select__wrapper) {
  border-radius: 12px;
  background: rgba(2, 6, 23, 0.45);
  box-shadow: 0 0 0 1px rgba(51, 65, 85, 0.9) inset;
}

.name-link {
  font-weight: 700;
  padding: 0 !important;
}

.status-tag {
  text-transform: none;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  gap: 0;
  border-radius: 999px;
  padding: 4px 12px 4px 8px !important;
}

.status-tag-pulse .status-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  margin-right: 8px;
  flex-shrink: 0;
  animation: status-breathe 2.2s ease-in-out infinite;
  box-shadow: 0 0 0 0 rgba(129, 140, 248, 0.45);
}

.status-dot--running {
  background: #fbbf24;
  box-shadow: 0 0 12px rgba(251, 191, 36, 0.55);
}

.status-dot--pending {
  background: #38bdf8;
}

.status-dot--completed {
  background: #4ade80;
  box-shadow: 0 0 10px rgba(74, 222, 128, 0.45);
}

.status-dot--failed,
.status-dot--cancelled {
  background: #f87171;
  animation: none;
}

@keyframes status-breathe {
  0%,
  100% {
    transform: scale(1);
    opacity: 1;
    box-shadow: 0 0 0 0 rgba(129, 140, 248, 0.35);
  }
  50% {
    transform: scale(1.15);
    opacity: 0.85;
    box-shadow: 0 0 0 6px rgba(129, 140, 248, 0);
  }
}

.detail-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 14px;
  padding-bottom: 12px;
  border-bottom: 1px solid rgba(30, 41, 59, 0.95);
}

.detail-tool-btn {
  border-radius: 10px !important;
  font-weight: 600 !important;
}

.detail-tool-btn--primary {
  border-color: rgba(99, 102, 241, 0.65) !important;
}

.link-btn {
  font-weight: 600;
}

.link-btn.danger {
  color: #f87171 !important;
}

.link-btn.danger:hover {
  color: #fca5a5 !important;
}

.pagination-bar {
  display: flex;
  justify-content: flex-end;
  padding: 14px 4px 6px;
}

.pagination-bar :deep(.el-pagination) {
  --el-pagination-bg-color: rgba(2, 6, 23, 0.5);
  --el-pagination-text-color: #94a3b8;
  --el-pagination-button-color: #cbd5e1;
}

.report-dialog-body {
  max-height: min(72vh, 800px);
  overflow-y: auto;
  padding-right: 4px;
}

.trace-body {
  min-height: 360px;
}

.full-width {
  width: 100%;
}

.dataset-mode {
  width: 100%;
}

.upload-block {
  width: 100%;
}

.upload-block :deep(.el-upload-dragger) {
  background: rgba(2, 6, 23, 0.45);
  border-color: rgba(51, 65, 85, 0.95);
}

.upload-ico {
  font-size: 40px;
  color: #6366f1;
}

.upload-tip {
  margin: 8px 0 0;
  font-size: 12px;
  color: #64748b;
  line-height: 1.5;
}

/* ---- 终端风格日志容器 ---- */
.log-drawer-body {
  min-height: 200px;
  display: flex;
  flex-direction: column;
}

.terminal-container {
  flex: 1;
  overflow-y: auto;
  background: #0d1117;
  border-radius: 10px;
  padding: 14px 16px;
  font-family: 'Fira Code', 'Cascadia Code', 'JetBrains Mono', 'Courier New', monospace;
  font-size: 12.5px;
  line-height: 1.65;
  color: #d1d5db;
  box-shadow:
    inset 0 4px 18px rgba(0, 0, 0, 0.55),
    0 0 0 1px rgba(51, 65, 85, 0.6);
  max-height: calc(100vh - 160px);
  min-height: 160px;
}

/* ---- 自定义滚动条 ---- */
.terminal-container::-webkit-scrollbar {
  width: 5px;
}
.terminal-container::-webkit-scrollbar-track {
  background: transparent;
  border-radius: 10px;
}
.terminal-container::-webkit-scrollbar-thumb {
  background: rgba(99, 102, 241, 0.35);
  border-radius: 10px;
}
.terminal-container::-webkit-scrollbar-thumb:hover {
  background: rgba(99, 102, 241, 0.6);
}

/* ---- 单行日志 ---- */
.log-line {
  display: flex;
  gap: 10px;
  padding: 2px 0;
  border-bottom: 1px solid rgba(255, 255, 255, 0.025);
  transition: background 0.15s;
}
.log-line:hover {
  background: rgba(99, 102, 241, 0.06);
}

.log-time {
  flex-shrink: 0;
  color: #6b7280;
  font-size: 11px;
  min-width: 150px;
}

.log-msg {
  flex: 1;
  color: #d1d5db;
  word-break: break-all;
}

/* ---- 日志级别颜色 ---- */
.log-error .log-msg {
  color: #f87171;
  font-weight: 700;
}

.log-info .log-msg {
  color: #4ade80;
}

.log-debug .log-msg {
  color: #a78bfa;
}

.log-progress .log-msg {
  color: #60a5fa;
  font-weight: 600;
}

.log-result .log-msg {
  color: #fbbf24;
}

.log-warn .log-msg {
  color: #fb923c;
}

.log-empty {
  color: #4b5563;
  text-align: center;
  padding: 40px 0;
  font-style: italic;
}

.log-hint {
  margin-top: 10px;
  font-size: 12px;
  color: #6b7280;
  font-family: 'Fira Code', 'Cascadia Code', monospace;
  padding-left: 4px;
}

.detail-tabs :deep(.el-tabs__header) {
  margin-bottom: 12px;
}

.detail-tabs :deep(.el-tabs__item) {
  color: #94a3b8;
  font-weight: 600;
}

.detail-tabs :deep(.el-tabs__item.is-active) {
  color: #e2e8f0;
}

/* 表格暗色 + 行悬停发光 */
:deep(.eval-table) {
  --el-table-bg-color: transparent;
  --el-table-tr-bg-color: rgba(30, 41, 59, 0.35);
  --el-table-header-bg-color: rgba(15, 23, 42, 0.95);
  --el-table-row-hover-bg-color: rgba(79, 70, 229, 0.06);
  --el-table-border-color: #1e293b;
  --el-table-text-color: #e2e8f0;
  --el-table-header-text-color: #94a3b8;
  background: transparent;
}

:deep(.eval-table .el-table__inner-wrapper::before) {
  display: none;
}

:deep(.eval-table .cell) {
  padding-top: 10px;
  padding-bottom: 10px;
}

:deep(.eval-table.el-table--striped .el-table__body tr.el-table__row--striped td.el-table__cell) {
  background: rgba(2, 6, 23, 0.35);
}

:deep(.eval-table .el-table__empty-text) {
  color: #64748b;
}

:deep(.eval-table tbody tr:hover > td.el-table__cell) {
  box-shadow: inset 0 0 0 1px rgba(129, 140, 248, 0.55);
}

:deep(.eval-table tbody tr:hover) {
  filter: drop-shadow(0 0 10px rgba(99, 102, 241, 0.25));
}

</style>

<style>
.eval-dialog.el-dialog {
  background: rgba(15, 23, 42, 0.96);
  border: 1px solid #334155;
  border-radius: 16px;
  box-shadow: 0 24px 64px rgba(0, 0, 0, 0.65);
}

.eval-dialog .el-dialog__header {
  border-bottom: 1px solid #1e293b;
  padding-bottom: 14px;
}

.eval-dialog .el-dialog__title {
  color: #f8fafc;
  font-weight: 700;
  font-size: 17px;
}

.eval-dialog .el-dialog__body {
  color: #cbd5e1;
}

.eval-dialog .el-form-item__label {
  color: #94a3b8 !important;
}

.eval-dialog .el-input__wrapper,
.eval-dialog .el-select__wrapper {
  background: #0f172a !important;
  box-shadow: 0 0 0 1px #334155 inset !important;
}

.eval-dialog .el-input__inner {
  color: #f1f5f9 !important;
}

.eval-dialog .dialog-cancel {
  background: transparent !important;
  border: 1px solid #334155 !important;
  color: #e2e8f0 !important;
}

.eval-dialog .dialog-ok {
  border-radius: 10px !important;
  font-weight: 600 !important;
}

.eval-delete-confirm {
  background: #b91c1c !important;
  border-color: #b91c1c !important;
}

.report-dialog.el-dialog,
.detail-dialog.el-dialog {
  max-width: 96vw;
}

.eval-dialog .el-empty__description {
  color: #64748b;
}

.log-drawer.el-drawer {
  background: rgba(15, 23, 42, 0.98);
  border-left: 1px solid #334155;
}

.log-drawer .el-drawer__title {
  color: #f1f5f9;
  font-weight: 700;
}

.log-drawer .el-drawer__body {
  padding: 12px 16px 20px;
  color: #cbd5e1;
}
</style>
