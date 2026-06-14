<template>
  <section class="page-shell conv-page">
    <div class="page-inner">
      <header class="page-header">
        <el-button class="back-btn" text @click="router.back()"><el-icon><ArrowLeft /></el-icon></el-button>
        <div class="header-text">
          <h1 class="page-title">对话管理</h1>
          <p class="page-desc">查看和管理所有历史规划会话</p>
        </div>
      </header>

      <div class="glass-card" v-loading="loading" element-loading-background="rgba(2, 6, 23, 0.65)">
        <div class="filter-bar">
          <el-input
            v-model="keyword"
            class="search-input"
            clearable
            placeholder="按会话名称或 ID 搜索"
            @clear="loadList(1)"
            @keydown.enter="loadList(1)"
          >
            <template #suffix>
              <el-icon class="search-ico" @click="loadList(1)"><Search /></el-icon>
            </template>
          </el-input>
        </div>

        <el-table :data="list" class="dark-table" empty-text="暂无历史会话" stripe>
          <el-table-column label="#" width="70" align="center">
            <template #default="{ $index }">{{ (page - 1) * size + $index + 1 }}</template>
          </el-table-column>
          <el-table-column label="会话名称" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="cell-name">{{ row.name || '未命名会话' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="Session ID" width="220" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="cell-mono">{{ row.sessionId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="180" align="center">
            <template #default="{ row }">{{ formatTime(row.createdTime) }}</template>
          </el-table-column>
          <el-table-column label="更新时间" width="180" align="center">
            <template #default="{ row }">{{ formatTime(row.updatedTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="200" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="goToPlan(row.sessionId)">查看</el-button>
              <el-button link type="primary" @click="openRename(row)">重命名</el-button>
              <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="pagination-wrap" v-if="total > size">
          <el-pagination
            v-model:current-page="page"
            :page-size="size"
            :total="total"
            layout="prev, pager, next"
            @current-change="loadList"
          />
        </div>
      </div>
    </div>

    <el-dialog v-model="renameVisible" title="重命名会话" width="400px" :close-on-click-modal="false" class="dark-dialog">
      <el-input v-model="renameValue" placeholder="输入新的会话名称" maxlength="100" />
      <template #footer>
        <el-button @click="renameVisible = false">取消</el-button>
        <el-button type="primary" :loading="renameLoading" @click="doRename">确认</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { ref, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Search, ArrowLeft } from '@element-plus/icons-vue';
import { getConversations, renameConversation, deleteConversation } from '@/api/conversation';

const router = useRouter();
const list = ref([]);
const loading = ref(false);
const keyword = ref('');
const page = ref(1);
const size = ref(20);
const total = ref(0);

const renameVisible = ref(false);
const renameValue = ref('');
const renameLoading = ref(false);
let renameTarget = null;

function formatTime(str) {
  if (!str) return '—';
  try {
    return new Date(str).toLocaleString('zh-CN');
  } catch {
    return str;
  }
}

async function loadList(p = 1) {
  page.value = p;
  loading.value = true;
  try {
    const res = await getConversations(p, size.value, keyword.value.trim());
    if (String(res.code) === '200' && res.data) {
      list.value = res.data.list || [];
      total.value = res.data.total || 0;
    } else if (String(res.code) === '401') {
      router.push('/login');
    } else {
      ElMessage.error(res.msg || '加载失败');
    }
  } catch {
    ElMessage.error('网络异常');
  } finally {
    loading.value = false;
  }
}

function goToPlan(sessionId) {
  router.push({ path: '/plan', query: { sessionId } });
}

function openRename(row) {
  renameTarget = row;
  renameValue.value = row.name || '';
  renameVisible.value = true;
}

async function doRename() {
  if (!renameTarget || !renameValue.value.trim()) return;
  renameLoading.value = true;
  try {
    const res = await renameConversation(renameTarget.sessionId, renameValue.value.trim());
    if (String(res.code) === '200') {
      ElMessage.success('重命名成功');
      renameVisible.value = false;
      renameTarget.name = renameValue.value.trim();
    } else {
      ElMessage.error(res.msg || '重命名失败');
    }
  } catch {
    ElMessage.error('网络异常');
  } finally {
    renameLoading.value = false;
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除会话「${row.name || row.sessionId}」？删除后将同时清除该会话下的所有规划任务。`, '确认删除', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
      confirmButtonClass: 'el-button--danger'
    });
    const res = await deleteConversation(row.sessionId);
    if (String(res.code) === '200') {
      ElMessage.success('已删除');
      loadList(page.value);
    } else {
      ElMessage.error(res.msg || '删除失败');
    }
  } catch {
    // 用户取消
  }
}

onMounted(() => loadList(1));
</script>

<style scoped>
.cell-name { color: #e2e8f0; }
.cell-mono { font-family: monospace; font-size: 12px; color: #64748b; }
</style>
