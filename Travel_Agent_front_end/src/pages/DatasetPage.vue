<template>
  <section class="dataset-page">
    <div class="tech-bg">
      <div class="grid-overlay" />
    </div>

    <div class="page-inner">
      <header class="page-header">
        <h1 class="page-title">评测数据集</h1>
        <p class="page-desc">
          管理用于 Agent 评测的数据集与测试用例，支持批量导入。
        </p>
      </header>

      <div class="glass-card" v-loading="listLoading" element-loading-background="rgba(2, 6, 23, 0.65)">
        <div class="toolbar">
          <span class="toolbar-hint">数据集列表</span>
          <el-button type="primary" class="primary-action" @click="openCreateDialog">
            <el-icon><Plus /></el-icon> 新建数据集
          </el-button>
        </div>

        <el-table :data="datasets" class="dataset-table" stripe empty-text="暂无数据集，点击右上角新建">
          <el-table-column label="名称" min-width="160">
            <template #default="{ row }">
              <el-button type="primary" link class="name-link" @click="openDatasetCases(row)">
                {{ row.name ?? '—' }}
              </el-button>
            </template>
          </el-table-column>
          <el-table-column label="描述" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">{{ row.description || '—' }}</template>
          </el-table-column>
          <el-table-column label="用例数" width="90" align="center">
            <template #default="{ row }">{{ row.caseCount ?? row.case_count ?? '—' }}</template>
          </el-table-column>
          <el-table-column label="创建时间" min-width="160">
            <template #default="{ row }">{{ formatTime(row.createdTime ?? row.created_time) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="160" align="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEditDialog(row)">编辑</el-button>
              <el-button link type="danger" @click="confirmDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <!-- 创建/编辑数据集对话框 -->
    <el-dialog
        v-model="formVisible"
        :title="isEditing ? '编辑数据集' : '新建数据集'"
        width="480px"
        class="eval-dialog"
        destroy-on-close
        @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" placeholder="数据集名称" maxlength="80" show-word-limit />
        </el-form-item>
        <el-form-item label="描述" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="可选描述" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button class="dialog-cancel" @click="formVisible = false">取消</el-button>
        <el-button type="primary" class="dialog-ok" :loading="formSubmitting" @click="submitForm">
          {{ isEditing ? '保存' : '创建' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 用例管理对话框 -->
    <el-dialog
        v-model="casesVisible"
        :title="`用例管理 · ${currentDataset?.name ?? ''}`"
        width="900px"
        class="eval-dialog"
        destroy-on-close
    >
      <div v-loading="casesLoading" element-loading-background="rgba(2, 6, 23, 0.65)">
        <div class="case-toolbar">
          <el-button type="primary" @click="openAddCaseDialog">添加单个用例</el-button>
          <el-upload
              class="inline-upload"
              :auto-upload="false"
              :show-file-list="false"
              :on-change="handleBatchUpload"
              accept=".json"
          >
            <el-button>批量导入 JSON</el-button>
          </el-upload>
        </div>

        <el-table :data="cases" stripe max-height="400" class="case-table">
          <el-table-column label="ID" width="70" prop="caseId" />
          <el-table-column label="输入问题" min-width="200" show-overflow-tooltip prop="inputQuery" />
          <el-table-column label="预期目的地" width="120" prop="expectedDestination" />
          <el-table-column label="预期天数" width="90" prop="expectedDays" />
          <el-table-column label="难度" width="90" prop="difficulty" />
          <el-table-column label="操作" width="80" align="right">
            <template #default="{ row }">
              <el-button link type="danger" @click="deleteCaseItem(row.caseId)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </el-dialog>

    <!-- 添加单个用例对话框 -->
    <el-dialog
        v-model="addCaseVisible"
        title="添加单个用例"
        width="520px"
        class="eval-dialog"
        destroy-on-close
    >
      <el-form ref="addCaseFormRef" :model="addCaseForm" :rules="addCaseRules" label-position="top">
        <el-form-item label="输入问题" prop="inputQuery">
          <el-input v-model="addCaseForm.inputQuery" type="textarea" :rows="3" placeholder="模拟用户输入" />
        </el-form-item>
        <el-form-item label="预期目的地（可选）">
          <el-input v-model="addCaseForm.expectedDestination" placeholder="苏州" />
        </el-form-item>
        <el-form-item label="预期天数（可选）">
          <el-input-number v-model="addCaseForm.expectedDays" :min="0" />
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="addCaseForm.difficulty" class="full-width">
            <el-option label="简单" value="easy" />
            <el-option label="中等" value="medium" />
            <el-option label="困难" value="hard" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button class="dialog-cancel" @click="addCaseVisible = false">取消</el-button>
        <el-button type="primary" class="dialog-ok" :loading="addCaseSubmitting" @click="submitAddCase">添加</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Plus } from '@element-plus/icons-vue';
import {
  getDatasets,
  createDataset,
  updateDataset,
  deleteDataset,
  getDatasetCases,
  addCase,
  batchAddCases,
  deleteCase
} from '@/api/dataset';

const router = useRouter();
const listLoading = ref(false);
const datasets = ref([]);

// 获取当前用户 ID（从 token 解析）
function tryGetUserId() {
  try {
    const t = localStorage.getItem('token');
    if (!t) return null;
    const parts = t.split('.');
    if (parts.length < 2) return null;
    let b64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    while (b64.length % 4) b64 += '=';
    const json = JSON.parse(atob(b64));
    const aud = json.aud ?? json.userId ?? json.user_id;
    const n = Number(aud);
    return Number.isFinite(n) ? n : null;
  } catch {
    return null;
  }
}

function formatTime(v) {
  if (!v) return '—';
  const d = v instanceof Date ? v : new Date(v);
  if (Number.isNaN(d.getTime())) return String(v);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

// ---------- 数据集列表 ----------
async function loadDatasets() {
  if (!localStorage.getItem('token')) {
    router.push('/login');
    return;
  }
  listLoading.value = true;
  try {
    const res = await getDatasets();
    if (String(res.code) === '200') {
      datasets.value = res.data || [];
    } else if (String(res.code) === '401') {
      router.push('/login');
    } else {
      ElMessage.error(res.msg || '加载失败');
    }
  } catch {
    ElMessage.error('网络异常');
  } finally {
    listLoading.value = false;
  }
}

// ---------- 创建 / 编辑 ----------
const formVisible = ref(false);
const isEditing = ref(false);
const formRef = ref(null);
const formSubmitting = ref(false);
const form = reactive({ datasetId: null, name: '', description: '' });
const formRules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }]
};

function openCreateDialog() {
  isEditing.value = false;
  form.datasetId = null;
  form.name = '';
  form.description = '';
  formVisible.value = true;
}

function openEditDialog(row) {
  isEditing.value = true;
  form.datasetId = row.datasetId ?? row.dataset_id;
  form.name = row.name ?? '';
  form.description = row.description ?? '';
  formVisible.value = true;
}

function resetForm() {
  formRef.value?.resetFields?.();
}

async function submitForm() {
  const valid = await formRef.value.validate().catch(() => false);
  if (!valid) return;
  const uid = tryGetUserId();
  if (!uid) { ElMessage.warning('请重新登录'); router.push('/login'); return; }
  formSubmitting.value = true;
  try {
    let res;
    if (isEditing.value) {
      res = await updateDataset({ datasetId: form.datasetId, name: form.name, description: form.description });
    } else {
      res = await createDataset({ name: form.name, description: form.description, createdBy: uid });
    }
    if (String(res.code) === '200') {
      ElMessage.success(isEditing.value ? '已更新' : '已创建');
      formVisible.value = false;
      await loadDatasets();
    } else if (String(res.code) === '401') {
      router.push('/login');
    } else {
      ElMessage.error(res.msg || '操作失败');
    }
  } catch {
    ElMessage.error('网络异常');
  } finally {
    formSubmitting.value = false;
  }
}

// ---------- 删除数据集 ----------
async function confirmDelete(row) {
  const id = row.datasetId ?? row.dataset_id;
  try {
    await ElMessageBox.confirm(`确定删除数据集 "${row.name}" 吗？此操作不可恢复。`, '警告', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    });
  } catch {
    return;
  }
  try {
    const res = await deleteDataset(id);
    if (String(res.code) === '200') {
      ElMessage.success('已删除');
      await loadDatasets();
    } else if (String(res.code) === '401') {
      router.push('/login');
    } else {
      ElMessage.error(res.msg || '删除失败');
    }
  } catch {
    ElMessage.error('网络异常');
  }
}

// ---------- 用例管理 ----------
const casesVisible = ref(false);
const currentDataset = ref(null);
const cases = ref([]);
const casesLoading = ref(false);

async function openDatasetCases(row) {
  currentDataset.value = row;
  casesVisible.value = true;
  await loadCases(row.datasetId ?? row.dataset_id);
}

async function loadCases(datasetId) {
  casesLoading.value = true;
  try {
    const res = await getDatasetCases(datasetId);
    if (String(res.code) === '200') {
      cases.value = res.data || [];
    } else if (String(res.code) === '401') {
      router.push('/login');
    } else {
      ElMessage.error(res.msg || '加载用例失败');
    }
  } catch {
    ElMessage.error('网络异常');
  } finally {
    casesLoading.value = false;
  }
}

// 添加单个用例
const addCaseVisible = ref(false);
const addCaseFormRef = ref(null);
const addCaseSubmitting = ref(false);
const addCaseForm = reactive({
  inputQuery: '',
  expectedDestination: '',
  expectedDays: null,
  difficulty: 'medium'
});
const addCaseRules = {
  inputQuery: [{ required: true, message: '请输入问题', trigger: 'blur' }]
};

function openAddCaseDialog() {
  addCaseForm.inputQuery = '';
  addCaseForm.expectedDestination = '';
  addCaseForm.expectedDays = null;
  addCaseForm.difficulty = 'medium';
  addCaseVisible.value = true;
}

async function submitAddCase() {
  const valid = await addCaseFormRef.value.validate().catch(() => false);
  if (!valid) return;
  const dsId = currentDataset.value?.datasetId ?? currentDataset.value?.dataset_id;
  if (!dsId) return;
  addCaseSubmitting.value = true;
  try {
    const res = await addCase({
      datasetId: dsId,
      inputQuery: addCaseForm.inputQuery,
      expectedDestination: addCaseForm.expectedDestination || undefined,
      expectedDays: addCaseForm.expectedDays || undefined,
      difficulty: addCaseForm.difficulty
    });
    if (String(res.code) === '200') {
      ElMessage.success('用例已添加');
      addCaseVisible.value = false;
      await loadCases(dsId);
    } else if (String(res.code) === '401') {
      router.push('/login');
    } else {
      ElMessage.error(res.msg || '添加失败');
    }
  } catch {
    ElMessage.error('网络异常');
  } finally {
    addCaseSubmitting.value = false;
  }
}

// 批量导入 JSON 文件
async function handleBatchUpload(uploadFile) {
  const file = uploadFile.raw;
  if (!file) return;
  const reader = new FileReader();
  reader.onload = async (e) => {
    try {
      const text = e.target.result;
      const json = JSON.parse(text);
      // 支持直接数组或 { cases: [] }
      const casesArray = Array.isArray(json) ? json : (json.cases || []);
      if (casesArray.length === 0) {
        ElMessage.warning('未解析到用例数据');
        return;
      }
      const dsId = currentDataset.value?.datasetId ?? currentDataset.value?.dataset_id;
      if (!dsId) return;
      // 适配字段名
      const payload = casesArray.map(item => ({
        inputQuery: item.inputQuery ?? item.input_query ?? item.query ?? item.question ?? '',
        expectedDestination: item.expectedDestination ?? item.expected_destination,
        expectedDays: item.expectedDays ?? item.expected_days,
        difficulty: item.difficulty || 'medium'
      }));
      const res = await batchAddCases(payload);
      if (String(res.code) === '200') {
        ElMessage.success(`成功导入 ${payload.length} 个用例`);
        await loadCases(dsId);
      } else if (String(res.code) === '401') {
        router.push('/login');
      } else {
        ElMessage.error(res.msg || '批量导入失败');
      }
    } catch {
      ElMessage.error('文件解析失败，请检查 JSON 格式');
    }
  };
  reader.readAsText(file);
}

// 删除单个用例
async function deleteCaseItem(caseId) {
  try {
    await ElMessageBox.confirm('确认删除该用例？', '提示', { type: 'warning' });
  } catch { return; }
  try {
    const res = await deleteCase(caseId);
    if (String(res.code) === '200') {
      ElMessage.success('已删除');
      const dsId = currentDataset.value?.datasetId ?? currentDataset.value?.dataset_id;
      if (dsId) await loadCases(dsId);
    } else if (String(res.code) === '401') {
      router.push('/login');
    } else {
      ElMessage.error(res.msg || '删除失败');
    }
  } catch {
    ElMessage.error('网络异常');
  }
}

onMounted(loadDatasets);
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
  position: absolute; inset: 0;
  background: radial-gradient(circle at 50% 40%, #1e293b 0%, #020617 72%);
  pointer-events: none;
}

.grid-overlay {
  position: absolute; inset: 0;
  background-image: linear-gradient(rgba(255,255,255,0.04) 1px, transparent 1px),
  linear-gradient(90deg, rgba(255,255,255,0.04) 1px, transparent 1px);
  background-size: 48px 48px;
  mask-image: radial-gradient(ellipse 70% 60% at 50% 35%, black, transparent 100%);
}

.page-inner { position: relative; z-index: 1; max-width: 1240px; margin: 0 auto; }
.page-header { margin-bottom: 24px; }
.page-title {
  margin: 0 0 10px; font-size: 28px; font-weight: 800; letter-spacing: -0.02em;
  background: linear-gradient(90deg, #e2e8f0, #a5b4fc);
  -webkit-background-clip: text; -webkit-text-fill-color: transparent;
}
.page-desc { margin: 0; font-size: 15px; color: #94a3b8; }

.glass-card {
  border-radius: 20px; padding: 22px 22px 16px;
  background: rgba(15,23,42,0.55); border: 1px solid rgba(51,65,85,0.85);
  box-shadow: 0 24px 60px rgba(0,0,0,0.45); backdrop-filter: blur(14px) saturate(160%);
}

.toolbar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.toolbar-hint { font-size: 13px; font-weight: 600; letter-spacing: 0.06em; text-transform: uppercase; color: #64748b; }

.primary-action {
  height: 40px !important; border-radius: 12px !important; font-weight: 600 !important;
  background: #4f46e5 !important; border: none !important;
}

.name-link { font-weight: 700; padding: 0 !important; }

.case-toolbar { display: flex; gap: 10px; margin-bottom: 16px; }
.inline-upload { display: inline-block; }

/* 表格暗色适配 */
:deep(.dataset-table), :deep(.case-table) {
  --el-table-bg-color: transparent;
  --el-table-tr-bg-color: rgba(30,41,59,0.35);
  --el-table-header-bg-color: rgba(15,23,42,0.95);
  --el-table-row-hover-bg-color: rgba(79,70,229,0.06);
  --el-table-border-color: #1e293b;
  --el-table-text-color: #e2e8f0;
  --el-table-header-text-color: #94a3b8;
  background: transparent;
}

:deep(.dataset-table .el-table__inner-wrapper::before) { display: none; }
:deep(.case-table .el-table__inner-wrapper::before) { display: none; }

.full-width { width: 100%; }
</style>

<style>
.eval-dialog.el-dialog {
  background: rgba(15,23,42,0.96); border: 1px solid #334155;
  border-radius: 16px; box-shadow: 0 24px 64px rgba(0,0,0,0.65);
}
.eval-dialog .el-dialog__title { color: #f8fafc; font-weight: 700; font-size: 17px; }
.eval-dialog .el-form-item__label { color: #94a3b8 !important; }
.eval-dialog .el-input__wrapper, .eval-dialog .el-select__wrapper {
  background: #0f172a !important; box-shadow: 0 0 0 1px #334155 inset !important;
}
.eval-dialog .el-input__inner { color: #f1f5f9 !important; }
.eval-dialog .dialog-cancel { background: transparent !important; border: 1px solid #334155 !important; color: #e2e8f0 !important; }
.eval-dialog .dialog-ok { border-radius: 10px !important; font-weight: 600 !important; }
</style>