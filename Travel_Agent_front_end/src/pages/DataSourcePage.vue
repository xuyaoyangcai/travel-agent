<template>
  <section class="page-shell ds-page">
    <div class="page-inner">
      <header class="page-header">
        <el-button class="back-btn" text @click="router.back()"><el-icon><ArrowLeft /></el-icon></el-button>
        <div class="header-text">
          <h1 class="page-title">数据源管理</h1>
          <p class="page-desc">管理外部知识数据源，支持手动触发爬取和定时更新</p>
        </div>
      </header>

      <div class="glass-card" v-loading="loading" element-loading-background="rgba(2, 6, 23, 0.65)">
        <div class="toolbar">
          <span class="toolbar-hint">共 {{ list.length }} 个数据源</span>
          <el-button type="primary" class="primary-action" @click="openCreateDialog">
            <el-icon><Plus /></el-icon>
            新增数据源
          </el-button>
        </div>

        <el-table :data="list" class="dark-table" empty-text="暂无数据源" stripe>
          <el-table-column label="#" width="60" align="center">
            <template #default="{ $index }">{{ $index + 1 }}</template>
          </el-table-column>
          <el-table-column label="名称" min-width="150" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="cell-name">{{ row.name || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="起始URL" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">
              <code class="cell-mono">{{ row.baseUrl || '—' }}</code>
            </template>
          </el-table-column>
          <el-table-column label="更新周期" width="120" align="center">
            <template #default="{ row }">{{ row.cronExpression || '—' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="上次爬取" width="170" align="center">
            <template #default="{ row }">{{ formatTime(row.lastCrawlAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="280" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" :disabled="row.status === 'RUNNING'" @click="handleCrawl(row)">爬取</el-button>
              <el-button link type="primary" @click="openEditDialog(row)">编辑</el-button>
              <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑数据源' : '新增数据源'" width="520px" :close-on-click-modal="false" class="dark-dialog">
      <el-form :model="form" label-position="top" class="dark-form">
        <el-form-item label="数据源名称" required>
          <el-input v-model="form.name" placeholder="如：苏州园林百科" maxlength="100" />
        </el-form-item>
        <el-form-item label="起始URL" required>
          <el-input v-model="form.baseUrl" placeholder="https://baike.baidu.com/item/xxx" />
        </el-form-item>
        <el-form-item label="更新周期（cron表达式）">
          <el-input v-model="form.cronExpression" placeholder="0 0 3 * * ? （每天凌晨3点）" />
        </el-form-item>
        <el-form-item label="爬取规则（JSON）">
          <el-input v-model="form.crawlRule" type="textarea" :rows="3" placeholder='{"selector":".para","depth":1}' />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.enabled" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="doSubmit">确认</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { ref, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Plus, ArrowLeft } from '@element-plus/icons-vue';
import { getDataSourceList, createDataSource, updateDataSource, deleteDataSource, triggerCrawl } from '@/api/dataSource';

const router = useRouter();
const list = ref([]);
const loading = ref(false);

const dialogVisible = ref(false);
const isEdit = ref(false);
const submitLoading = ref(false);
let editId = null;
const form = ref({ name: '', baseUrl: '', cronExpression: '', crawlRule: '', enabled: true });

function formatTime(str) {
  if (!str) return '—';
  try { return new Date(str).toLocaleString('zh-CN'); } catch { return str; }
}

function statusType(status) {
  if (status === 'RUNNING') return 'warning';
  if (status === 'ERROR') return 'danger';
  return 'success';
}

function statusLabel(status) {
  if (status === 'RUNNING') return '运行中';
  if (status === 'ERROR') return '异常';
  return '空闲';
}

async function loadList() {
  loading.value = true;
  try {
    const res = await getDataSourceList();
    if (String(res.code) === '200') {
      list.value = res.data || [];
    } else if (String(res.code) === '401') {
      router.push('/login');
    }
  } catch {
    ElMessage.error('网络异常');
  } finally {
    loading.value = false;
  }
}

function openCreateDialog() {
  isEdit.value = false;
  editId = null;
  form.value = { name: '', baseUrl: '', cronExpression: '', crawlRule: '', enabled: true };
  dialogVisible.value = true;
}

function openEditDialog(row) {
  isEdit.value = true;
  editId = row.id;
  form.value = { ...row };
  dialogVisible.value = true;
}

async function doSubmit() {
  if (!form.value.name || !form.value.baseUrl) {
    ElMessage.warning('名称和URL不能为空');
    return;
  }
  submitLoading.value = true;
  try {
    const res = isEdit.value
      ? await updateDataSource(editId, form.value)
      : await createDataSource(form.value);
    if (String(res.code) === '200') {
      ElMessage.success(isEdit.value ? '已更新' : '已创建');
      dialogVisible.value = false;
      loadList();
    } else {
      ElMessage.error(res.msg || '操作失败');
    }
  } catch {
    ElMessage.error('网络异常');
  } finally {
    submitLoading.value = false;
  }
}

async function handleCrawl(row) {
  try {
    await ElMessageBox.confirm(`确定立即爬取「${row.name}」？`, '确认爬取', {
      confirmButtonText: '开始爬取',
      cancelButtonText: '取消',
      type: 'info'
    });
    row.status = 'RUNNING';
    const res = await triggerCrawl(row.id);
    if (String(res.code) === '200') {
      ElMessage.success(res.data || res.msg || '爬取完成');
      loadList();
    } else {
      ElMessage.error(res.msg || '爬取失败');
      loadList();
    }
  } catch { /* 取消 */ }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除数据源「${row.name}」？`, '确认删除', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
      confirmButtonClass: 'el-button--danger'
    });
    const res = await deleteDataSource(row.id);
    if (String(res.code) === '200') {
      ElMessage.success('已删除');
      loadList();
    } else {
      ElMessage.error(res.msg || '删除失败');
    }
  } catch { /* 取消 */ }
}

onMounted(() => loadList());
</script>

<style scoped>
.cell-name { color: #e2e8f0; }
.cell-mono { font-family: monospace; font-size: 11px; color: #64748b; }
</style>
