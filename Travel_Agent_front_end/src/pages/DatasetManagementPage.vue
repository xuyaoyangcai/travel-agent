<template>
  <section class="dataset-page">
    <div class="tech-bg">
      <div class="grid-overlay" />
    </div>

    <div class="page-inner">
      <header class="page-header">
        <h1 class="page-title">数据集管理</h1>
        <p class="page-desc">
          管理评测数据集，添加/编辑/删除测试用例，为 Agent 批量评测准备数据。
        </p>
      </header>

      <div
        class="glass-card"
        v-loading="listLoading"
        element-loading-background="rgba(2, 6, 23, 0.65)"
      >
        <div class="toolbar">
          <span class="toolbar-hint">数据集列表</span>
          <el-button type="primary" class="primary-action" @click="openCreateDialog">
            <el-icon><Plus /></el-icon>
            创建数据集
          </el-button>
        </div>

        <div class="filter-bar">
          <el-input
            v-model="keyword"
            class="search-input"
            clearable
            placeholder="按数据集名称搜索"
            @clear="loadDatasets"
            @input="onSearchImmediate"
          >
            <template #suffix>
              <el-icon class="search-ico"><Search /></el-icon>
            </template>
          </el-input>
        </div>

        <el-table
          :data="filteredDatasets"
          class="dataset-table dataset-table--compact"
          row-class-name="dataset-table-row"
          empty-text="暂无数据集，点击右上角创建"
          stripe
        >
          <el-table-column label="ID" width="80" align="center">
            <template #default="{ row }">
              <span class="cell-id">{{ datasetId(row) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="数据集名称" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="cell-name">{{ row.name ?? '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="描述" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="cell-desc">{{ row.description ?? '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="用例数" width="100" align="center">
            <template #default="{ row }">
              <el-tag size="small" type="info">{{ caseCount(row) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="160">
            <template #default="{ row }">
              {{ formatDate(row.createdTime ?? row.created_time) }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="200" align="right">
            <template #default="{ row }">
              <el-button type="primary" link class="link-btn" @click="openDetailDialog(row)">
                查看用例
              </el-button>
              <el-button type="primary" link class="link-btn" @click="openEditDialog(row)">
                编辑
              </el-button>
              <el-button type="danger" link class="link-btn danger" @click="confirmDelete(row)">
                删除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <!-- 创建/编辑数据集对话框 -->
    <el-dialog
      v-model="createEditVisible"
      :title="isEdit ? '编辑数据集' : '创建数据集'"
      width="520px"
      class="eval-dialog dataset-dialog"
      destroy-on-close
      align-center
      @closed="resetCreateEditForm"
    >
      <el-form ref="createEditFormRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="数据集名称" prop="name">
          <el-input v-model="form.name" placeholder="例如：苏州园林测试集" clearable maxlength="120" show-word-limit />
        </el-form-item>
        <el-form-item label="描述" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            placeholder="简要描述这个数据集的用途"
            maxlength="500"
            show-word-limit
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button class="dialog-cancel" @click="createEditVisible = false">取消</el-button>
        <el-button type="primary" class="dialog-ok" :loading="submitting" @click="submitCreateEdit">
          {{ isEdit ? '保存修改' : '创建' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 数据集详情 / 用例管理对话框 -->
    <el-dialog
      v-model="detailVisible"
      :title="`数据集详情 · ${currentDetail?.name ?? '—'}`"
      width="1080px"
      class="eval-dialog detail-dialog"
      destroy-on-close
      align-center
    >
      <div class="detail-toolbar">
        <span class="case-count-info">共 <strong>{{ cases.length }}</strong> 条测试用例</span>
        <el-button type="primary" class="detail-tool-btn" @click="openAddCaseDialog">
          <el-icon><Plus /></el-icon>
          添加用例
        </el-button>
      </div>

      <el-table
        :data="cases"
        class="case-table"
        stripe
        max-height="480"
        empty-text="暂无测试用例，请添加"
      >
        <el-table-column label="ID" width="60" align="center">
          <template #default="{ row }">
            <span class="cell-id-small">{{ caseId(row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="用户输入问题" min-width="280" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="cell-query">{{ inputQuery(row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="目的地" width="120" align="center">
          <template #default="{ row }">
            {{ expectedDestination(row) ?? '—' }}
          </template>
        </el-table-column>
        <el-table-column label="天数" width="80" align="center">
          <template #default="{ row }">
            {{ expectedDays(row) ?? '—' }}
          </template>
        </el-table-column>
        <el-table-column label="难度" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="difficultyTagType(difficulty(row))" size="small" effect="plain">
              {{ difficulty(row) ?? '—' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center">
          <template #default="{ row }">
            <el-button type="danger" link class="link-btn-sm" @click="confirmDeleteCase(row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <!-- 添加单个用例对话框 -->
    <el-dialog
      v-model="addCaseVisible"
      title="添加测试用例"
      width="560px"
      class="eval-dialog"
      destroy-on-close
      align-center
      @closed="resetAddCaseForm"
    >
      <el-form ref="addCaseFormRef" :model="addCaseForm" :rules="addCaseRules" label-position="top">
        <el-form-item label="用户输入问题" prop="inputQuery">
          <el-input
            v-model="addCaseForm.inputQuery"
            type="textarea"
            :rows="4"
            placeholder="用户的旅行规划问题，例如：帮我规划苏州3天园林之旅"
            maxlength="500"
            show-word-limit
          />
        </el-form-item>
        <el-form-item label="期望目的地" prop="expectedDestination">
          <el-input v-model="addCaseForm.expectedDestination" placeholder="例如：苏州" clearable />
        </el-form-item>
        <el-form-item label="期望天数" prop="expectedDays">
          <el-input-number v-model="addCaseForm.expectedDays" :min="0" :max="30" placeholder="天数" />
          <div class="form-hint">0 表示不指定</div>
        </el-form-item>
        <el-form-item label="难度" prop="difficulty">
          <el-select v-model="addCaseForm.difficulty" placeholder="选择难度">
            <el-option label="简单" value="easy" />
            <el-option label="中等" value="medium" />
            <el-option label="困难" value="hard" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button class="dialog-cancel" @click="addCaseVisible = false">取消</el-button>
        <el-button type="primary" class="dialog-ok" :loading="addingCase" @click="submitAddCase">
          添加
        </el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Plus, Search } from '@element-plus/icons-vue';
import {
  getAllDatasets,
  createDataset,
  updateDataset,
  deleteDataset,
  getDatasetCases,
  addDatasetCase,
  deleteDatasetCase
} from '@/api/dataset';

const router = useRouter();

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

const listLoading = ref(false);
const submitting = ref(false);
const datasets = ref([]);
const keyword = ref('');

const filteredDatasets = computed(() => {
  const kw = String(keyword.value || '').trim().toLowerCase();
  if (!kw) return datasets.value;
  return datasets.value.filter(r => {
    const name = String(r.name || '').toLowerCase();
    const desc = String(r.description || '').toLowerCase();
    return name.includes(kw) || desc.includes(kw);
  });
});

async function loadDatasets() {
  if (!localStorage.getItem('token')) {
    datasets.value = [];
    return;
  }
  listLoading.value = true;
  try {
    const res = await getAllDatasets();
    if (String(res.code) === '200' && Array.isArray(res.data)) {
      datasets.value = res.data;
    } else if (String(res.code) === '401') {
      ElMessage.warning('登录已过期，请重新登录');
      await router.push('/login');
    } else {
      ElMessage.error(res.msg || '加载数据集失败');
    }
  } catch {
    ElMessage.error('网络异常，请稍后重试');
  } finally {
    listLoading.value = false;
  }
}

let keywordTimer = null;
function onSearchImmediate() {
  // 过滤已经在computed中处理，不需要重新加载
}

// 创建/编辑
const createEditVisible = ref(false);
const isEdit = ref(false);
const createEditFormRef = ref(null);
const form = reactive({
  datasetId: null,
  name: '',
  description: ''
});

const rules = {
  name: [{ required: true, message: '请输入数据集名称', trigger: 'blur' }]
};

function resetCreateEditForm() {
  form.datasetId = null;
  form.name = '';
  form.description = '';
  isEdit.value = false;
  createEditFormRef.value?.resetFields?.();
}

function openCreateDialog() {
  if (!localStorage.getItem('token')) {
    ElMessage.warning('请先登录后再创建数据集');
    router.push('/login');
    return;
  }
  resetCreateEditForm();
  createEditVisible.value = true;
}

function openEditDialog(row) {
  resetCreateEditForm();
  isEdit.value = true;
  form.datasetId = datasetId(row);
  form.name = row.name || '';
  form.description = row.description || '';
  createEditVisible.value = true;
}

async function submitCreateEdit() {
  const formEl = createEditFormRef.value;
  if (!formEl) return;
  try {
    await formEl.validate();
  } catch {
    return;
  }

  const uid = tryGetUserIdFromToken();
  if (uid == null) {
    ElMessage.error('无法解析用户身份，请重新登录');
    await router.push('/login');
    return;
  }

  submitting.value = true;
  try {
    if (isEdit.value) {
      // 更新
      const res = await updateDataset({
        datasetId: form.datasetId,
        name: form.name.trim(),
        description: form.description.trim()
      });
      if (String(res.code) === '200') {
        ElMessage.success('更新成功');
        createEditVisible.value = false;
        await loadDatasets();
      } else {
        ElMessage.error(res.msg || '更新失败');
      }
    } else {
      // 创建
      const res = await createDataset({
        name: form.name.trim(),
        description: form.description.trim(),
        createdBy: uid
      });
      if (String(res.code) === '200') {
        ElMessage.success('数据集创建成功');
        createEditVisible.value = false;
        await loadDatasets();
      } else {
        ElMessage.error(res.msg || '创建失败');
      }
    }
  } catch {
    ElMessage.error('网络异常，请稍后重试');
  } finally {
    submitting.value = false;
  }
}

async function confirmDelete(row) {
  const id = datasetId(row);
  if (id == null) return;
  try {
    await ElMessageBox.confirm(
      `确定删除数据集 "${row.name || id}" 吗？这会级联删除所有测试用例，此操作不可恢复。`,
      '删除数据集',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' }
    );
  } catch {
    return;
  }
  try {
    const res = await deleteDataset(id);
    if (String(res.code) === '200') {
      ElMessage.success('已删除');
      await loadDatasets();
      if (detailVisible.value && currentDetail.value && datasetId(currentDetail.value) === id) {
        detailVisible.value = false;
      }
    } else {
      ElMessage.error(res.msg || '删除失败');
    }
  } catch {
    ElMessage.error('删除请求失败');
  }
}

// 详情对话框（用例管理）
const detailVisible = ref(false);
const currentDetail = ref(null);
const cases = ref([]);
const casesLoading = ref(false);

function datasetId(row) {
  return row.datasetId ?? row.dataset_id;
}

function caseId(row) {
  return row.caseId ?? row.case_id;
}

function inputQuery(row) {
  return row.inputQuery ?? row.input_query ?? row.query ?? row.question ?? '—';
}

function expectedDestination(row) {
  return row.expectedDestination ?? row.expected_destination;
}

function expectedDays(row) {
  return row.expectedDays ?? row.expected_days;
}

function difficulty(row) {
  return row.difficulty ?? null;
}

function caseCount(row) {
  return row.caseCount ?? row.case_count ?? '—';
}

function difficultyTagType(d) {
  const map = { easy: 'success', medium: 'warning', hard: 'danger' };
  return map[d] || 'info';
}

async function openDetailDialog(row) {
  currentDetail.value = row;
  detailVisible.value = true;
  cases.value = [];
  const id = datasetId(row);
  if (id == null) return;
  casesLoading.value = true;
  try {
    const res = await getDatasetCases(id);
    if (String(res.code) === '200' && Array.isArray(res.data)) {
      cases.value = res.data;
    }
  } catch {
    ElMessage.error('加载用例失败');
  } finally {
    casesLoading.value = false;
  }
}

// 添加用例
const addCaseVisible = ref(false);
const addingCase = ref(false);
const addCaseFormRef = ref(null);
const addCaseForm = reactive({
  datasetId: null,
  inputQuery: '',
  expectedDestination: '',
  expectedDays: null,
  difficulty: ''
});

const addCaseRules = {
  inputQuery: [{ required: true, message: '请输入用户问题', trigger: 'blur' }]
};

function resetAddCaseForm() {
  addCaseForm.datasetId = null;
  addCaseForm.inputQuery = '';
  addCaseForm.expectedDestination = '';
  addCaseForm.expectedDays = null;
  addCaseForm.difficulty = '';
  addCaseFormRef.value?.resetFields?.();
}

function openAddCaseDialog() {
  resetAddCaseForm();
  if (!currentDetail.value) return;
  addCaseForm.datasetId = datasetId(currentDetail.value);
  addCaseVisible.value = true;
}

async function submitAddCase() {
  const formEl = addCaseFormRef.value;
  if (!formEl) return;
  try {
    await formEl.validate();
  } catch {
    return;
  }

  addingCase.value = true;
  try {
    const res = await addDatasetCase({
      datasetId: addCaseForm.datasetId,
      inputQuery: addCaseForm.inputQuery.trim(),
      expectedDestination: (addCaseForm.expectedDestination || '').trim() || null,
      expectedDays: addCaseForm.expectedDays || null,
      difficulty: addCaseForm.difficulty || null
    });
    if (String(res.code) === '200') {
      ElMessage.success('添加成功');
      addCaseVisible.value = false;
      // 刷新用例列表
      if (currentDetail.value) {
        openDetailDialog(currentDetail.value);
      }
    } else {
      ElMessage.error(res.msg || '添加失败');
    }
  } catch {
    ElMessage.error('网络异常，请稍后重试');
  } finally {
    addingCase.value = false;
  }
}

async function confirmDeleteCase(row) {
  const id = caseId(row);
  if (id == null) return;
  const q = inputQuery(row);
  const preview = String(q).length > 30 ? q.slice(0, 30) + '…' : q;
  try {
    await ElMessageBox.confirm(
      `确定删除用例 "${preview}" 吗？此操作不可恢复。`,
      '删除测试用例',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' }
    );
  } catch {
    return;
  }
  try {
    const res = await deleteDatasetCase(id);
    if (String(res.code) === '200') {
      ElMessage.success('已删除');
      cases.value = cases.value.filter(c => caseId(c) !== id);
    } else {
      ElMessage.error(res.msg || '删除失败');
    }
  } catch {
    ElMessage.error('删除请求失败');
  }
}

function formatDate(v) {
  if (!v) return '—';
  const d = v instanceof Date ? v : new Date(v);
  if (Number.isNaN(d.getTime())) return String(v);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

onMounted(() => {
  loadDatasets();
});
</script>

<style scoped>
.dataset-page {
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

.cell-id {
  font-family: ui-monospace, monospace;
  font-size: 13px;
  color: #64748b;
  font-weight: 600;
}

.cell-name {
  font-weight: 600;
  color: #e2e8f0;
  font-size: 14px;
}

.cell-desc {
  color: #94a3b8;
  font-size: 13px;
  line-height: 1.5;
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

.link-btn-sm {
  font-weight: 600;
  font-size: 13px;
  padding: 4px 8px !important;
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

.detail-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 14px;
  padding-bottom: 12px;
  border-bottom: 1px solid rgba(30, 41, 59, 0.95);
  align-items: center;
  justify-content: space-between;
}

.case-count-info {
  color: #94a3b8;
  font-size: 14px;
}

.case-count-info strong {
  color: #e2e8f0;
  font-weight: 700;
}

.detail-tool-btn {
  border-radius: 10px !important;
  font-weight: 600 !important;
}

.full-width {
  width: 100%;
}

.form-hint {
  font-size: 12px;
  color: #64748b;
  margin-top: 6px;
}

.cell-id-small {
  font-family: ui-monospace, monospace;
  color: #64748b;
  font-size: 12px;
}

.cell-query {
  color: #e2e8f0;
  font-size: 13px;
  line-height: 1.5;
}

/* 表格暗色主题 */
:deep(.dataset-table) {
  --el-table-bg-color: transparent;
  --el-table-tr-bg-color: rgba(30, 41, 59, 0.35);
  --el-table-header-bg-color: rgba(15, 23, 42, 0.95);
  --el-table-row-hover-bg-color: rgba(79, 70, 229, 0.06);
  --el-table-border-color: #1e293b;
  --el-table-text-color: #e2e8f0;
  --el-table-header-text-color: #94a3b8;
  background: transparent;
  border-radius: 12px;
}

:deep(.dataset-table .el-table__inner-wrapper::before) {
  display: none;
}

:deep(.dataset-table .cell) {
  padding-top: 10px;
  padding-bottom: 10px;
}

:deep(.dataset-table.el-table--striped .el-table__body tr.el-table__row--striped td.el-table__cell) {
  background: rgba(2, 6, 23, 0.35);
}

:deep(.dataset-table .el-table__empty-text) {
  color: #64748b;
}

:deep(.dataset-table tbody tr:hover > td.el-table__cell) {
  box-shadow: inset 0 0 0 1px rgba(129, 140, 248, 0.55);
}

:deep(.dataset-table tbody tr:hover) {
  filter: drop-shadow(0 0 10px rgba(99, 102, 241, 0.25));
}

:deep(.case-table) {
  --el-table-bg-color: transparent;
  --el-table-tr-bg-color: rgba(30, 41, 59, 0.35);
  --el-table-header-bg-color: rgba(15, 23, 42, 0.95);
  --el-table-row-hover-bg-color: rgba(79, 70, 229, 0.06);
  --el-table-border-color: #1e293b;
  --el-table-text-color: #e2e8f0;
  --el-table-header-text-color: #94a3b8;
  background: transparent;
  border-radius: 12px;
}

:deep(.case-table .el-table__inner-wrapper::before) {
  display: none;
}

:deep(.case-table .cell) {
  padding-top: 8px;
  padding-bottom: 8px;
}

:deep(.case-table.el-table--striped .el-table__body tr.el-table__row--striped td.el-table__cell) {
  background: rgba(2, 6, 23, 0.35);
}

:deep(.case-table .el-table__empty-text) {
  color: #64748b;
}

:deep(.case-table tbody tr:hover > td.el-table__cell) {
  box-shadow: inset 0 0 0 1px rgba(129, 140, 248, 0.55);
}

:deep(.case-table tbody tr:hover) {
  filter: drop-shadow(0 0 10px rgba(99, 102, 241, 0.25));
}
</style>

<style>
.dataset-dialog.el-dialog,
.detail-dialog.el-dialog {
  background: rgba(15, 23, 42, 0.96);
  border: 1px solid #334155;
  border-radius: 16px;
  box-shadow: 0 24px 64px rgba(0, 0, 0, 0.65);
}

.dataset-dialog .el-dialog__header,
.detail-dialog .el-dialog__header {
  border-bottom: 1px solid #1e293b;
  padding-bottom: 14px;
}

.dataset-dialog .el-dialog__title,
.detail-dialog .el-dialog__title {
  color: #f8fafc;
  font-weight: 700;
  font-size: 17px;
}

.dataset-dialog .el-dialog__body,
.detail-dialog .el-dialog__body {
  color: #cbd5e1;
  padding-top: 16px;
}

.dataset-dialog .el-form-item__label,
.detail-dialog .el-form-item__label {
  color: #94a3b8 !important;
  font-weight: 600;
}

.dataset-dialog .el-input__wrapper,
.dataset-dialog .el-textarea__inner,
.dataset-dialog .el-select__wrapper {
  background: #0f172a !important;
  box-shadow: 0 0 0 1px #334155 inset !important;
}

.dataset-dialog .el-input__inner {
  color: #f1f5f9 !important;
}

.dataset-dialog .dialog-cancel {
  background: transparent !important;
  border: 1px solid #334155 !important;
  color: #e2e8f0 !important;
  border-radius: 10px !important;
}

.dataset-dialog .dialog-ok {
  border-radius: 10px !important;
  font-weight: 600 !important;
}

.dataset-dialog .el-empty__description {
  color: #64748b;
}
</style>
