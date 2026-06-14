<template>
  <section class="page-shell know-page">
    <div class="page-inner">
      <header class="page-header">
        <el-button class="back-btn" text @click="router.back()"><el-icon><ArrowLeft /></el-icon></el-button>
        <div class="header-text">
          <h1 class="page-title">知识库</h1>
          <p class="page-desc">从历史对话中提取知识，跨会话复用旅行偏好与经验</p>
        </div>
      </header>

      <div class="glass-card" v-loading="loading" element-loading-background="rgba(2, 6, 23, 0.65)">
        <div class="toolbar">
          <span class="toolbar-hint">共 {{ total }} 条知识</span>
          <el-button type="primary" class="primary-action" @click="openExtractDialog">
            <el-icon><Plus /></el-icon>
            提取知识
          </el-button>
        </div>

        <div class="filter-bar">
          <el-input
            v-model="keyword"
            class="search-input"
            clearable
            placeholder="按标题搜索"
            @clear="loadList(1)"
            @keydown.enter="loadList(1)"
          >
            <template #suffix>
              <el-icon class="search-ico" @click="loadList(1)"><Search /></el-icon>
            </template>
          </el-input>
          <el-select v-model="sourceTypeFilter" class="source-filter" clearable placeholder="来源类型" @change="loadList(1)">
            <el-option label="全部" value="" />
            <el-option label="手动录入" value="MANUAL" />
            <el-option label="会话提取" value="SESSION_EXTRACT" />
            <el-option label="外部爬取" value="EXTERNAL_CRAWL" />
          </el-select>
        </div>

        <el-table :data="list" class="dark-table" empty-text="暂无知识，点击右上角从历史对话提取" stripe>
          <el-table-column label="#" width="60" align="center">
            <template #default="{ $index }">{{ (page - 1) * size + $index + 1 }}</template>
          </el-table-column>
          <el-table-column label="标题" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="cell-name">{{ row.title || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="分类" width="100" align="center">
            <template #default="{ row }">
              <el-tag size="small" type="info">{{ row.category || '未分类' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="来源" width="110" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="sourceTagType(row.sourceType)">{{ sourceTypeLabel(row.sourceType) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="来源会话" width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <code class="cell-mono">{{ row.sourceSessionId || '—' }}</code>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="170" align="center">
            <template #default="{ row }">{{ formatTime(row.createdTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="260" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button link type="primary" @click="openShareDialog(row)">共享</el-button>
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

    <!-- 提取知识弹窗 -->
    <el-dialog v-model="extractVisible" title="选择历史会话提取知识" width="500px" :close-on-click-modal="false" class="dark-dialog">
      <div class="dialog-filter-bar">
        <el-input v-model="sessionKeyword" placeholder="搜索会话名称" clearable @keydown.enter="loadSessionList" />
      </div>
      <el-scrollbar max-height="360px">
        <div v-if="sessionList.length === 0" class="dialog-empty">暂无历史会话</div>
        <div
          v-for="s in sessionList"
          :key="s.sessionId"
          class="session-row"
          :class="{ selected: selectedSessionId === s.sessionId }"
          @click="selectedSessionId = s.sessionId"
        >
          <span class="session-name">{{ s.name || s.sessionId }}</span>
          <span class="session-time">{{ formatTime(s.createdTime) }}</span>
        </div>
      </el-scrollbar>
      <template #footer>
        <el-button @click="extractVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!selectedSessionId" :loading="extractLoading" @click="doExtract">
          提取所选会话
        </el-button>
      </template>
    </el-dialog>

    <!-- 共享弹窗 -->
    <el-dialog v-model="shareVisible" title="共享知识到目标会话" width="500px" :close-on-click-modal="false" class="dark-dialog">
      <div class="dialog-filter-bar">
        <el-input v-model="sessionKeyword" placeholder="搜索会话名称" clearable @keydown.enter="loadSessionList" />
      </div>
      <el-scrollbar max-height="360px">
        <div v-if="sessionList.length === 0" class="dialog-empty">暂无其他会话</div>
        <div
          v-for="s in sessionList"
          :key="s.sessionId"
          class="session-row"
          :class="{ selected: shareTargetSessionId === s.sessionId }"
          @click="shareTargetSessionId = s.sessionId"
        >
          <span class="session-name">{{ s.name || s.sessionId }}</span>
          <span class="session-time">{{ formatTime(s.createdTime) }}</span>
        </div>
      </el-scrollbar>
      <template #footer>
        <el-button @click="shareVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!shareTargetSessionId" :loading="shareLoading" @click="doShare">
          共享到此会话
        </el-button>
      </template>
    </el-dialog>

    <!-- 详情弹窗 -->
    <el-dialog v-model="detailVisible" title="知识详情" width="560px" :close-on-click-modal="false" class="dark-dialog">
      <template v-if="detailItem">
        <div class="detail-field"><label>标题</label><p>{{ detailItem.title || '—' }}</p></div>
        <div class="detail-field"><label>分类</label><p>{{ detailItem.category || '—' }}</p></div>
        <div class="detail-field"><label>来源会话</label><code>{{ detailItem.sourceSessionId || '—' }}</code></div>
        <div class="detail-field" v-if="detailItem.sourceUrl"><label>来源URL</label><code>{{ detailItem.sourceUrl }}</code></div>
        <div class="detail-field"><label>来源类型</label><p>{{ sourceTypeLabel(detailItem.sourceType) }}</p></div>
        <div class="detail-field" v-if="detailItem.updatedAt"><label>更新时间</label><p>{{ formatTime(detailItem.updatedAt) }}</p></div>
        <div class="detail-field"><label>内容</label><pre class="detail-content">{{ detailItem.content || '—' }}</pre></div>
      </template>
    </el-dialog>

    <!-- 重命名弹窗 -->
    <el-dialog v-model="renameVisible" title="重命名知识" width="450px" :close-on-click-modal="false" class="dark-dialog">
      <el-input v-model="renameValue" placeholder="输入新的标题" maxlength="100" />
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
import { Plus, Search, ArrowLeft } from '@element-plus/icons-vue';
import { getKnowledgeList, extractKnowledge, shareKnowledge, deleteKnowledge, renameKnowledge } from '@/api/knowledge';
import { getConversations } from '@/api/conversation';

const router = useRouter();
const list = ref([]);
const loading = ref(false);
const keyword = ref('');
const sourceTypeFilter = ref('');
const page = ref(1);
const size = ref(20);
const total = ref(0);

// 提取弹窗
const extractVisible = ref(false);
const extractLoading = ref(false);
const selectedSessionId = ref(null);

// 共享弹窗
const shareVisible = ref(false);
const shareLoading = ref(false);
const shareTargetSessionId = ref(null);
let shareKnowledgeId = null;

// 重命名
const renameVisible = ref(false);
const renameValue = ref('');
const renameLoading = ref(false);
let renameTarget = null;

// 会话列表（提取/共享共用）
const sessionList = ref([]);
const sessionKeyword = ref('');

// 详情
const detailVisible = ref(false);
const detailItem = ref(null);

function formatTime(str) {
  if (!str) return '—';
  try { return new Date(str).toLocaleString('zh-CN'); } catch { return str; }
}

function sourceTypeLabel(type) {
  if (type === 'MANUAL') return '手动录入';
  if (type === 'SESSION_EXTRACT') return '会话提取';
  if (type === 'EXTERNAL_CRAWL') return '外部爬取';
  return type || '—';
}

function sourceTagType(type) {
  if (type === 'MANUAL') return 'info';
  if (type === 'SESSION_EXTRACT') return 'success';
  if (type === 'EXTERNAL_CRAWL') return '';
  return 'info';
}

async function loadList(p = 1) {
  page.value = p;
  loading.value = true;
  try {
    const res = await getKnowledgeList(p, size.value, keyword.value.trim(), sourceTypeFilter.value.trim());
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

async function loadSessionList() {
  try {
    const res = await getConversations(1, 100, sessionKeyword.value.trim());
    if (String(res.code) === '200' && res.data) {
      sessionList.value = res.data.list || [];
    } else {
      sessionList.value = [];
    }
  } catch {
    sessionList.value = [];
  }
}

function openExtractDialog() {
  sessionKeyword.value = '';
  selectedSessionId.value = null;
  loadSessionList();
  extractVisible.value = true;
}

async function doExtract() {
  if (!selectedSessionId.value) return;
  extractLoading.value = true;
  try {
    const res = await extractKnowledge(selectedSessionId.value);
    if (String(res.code) === '200') {
      ElMessage.success('知识提取成功');
      extractVisible.value = false;
      loadList(1);
    } else {
      ElMessage.error(res.msg || '提取失败');
    }
  } catch {
    ElMessage.error('网络异常');
  } finally {
    extractLoading.value = false;
  }
}

function openShareDialog(row) {
  shareKnowledgeId = row.id;
  sessionKeyword.value = '';
  shareTargetSessionId.value = null;
  loadSessionList();
  shareVisible.value = true;
}

async function doShare() {
  if (!shareKnowledgeId || !shareTargetSessionId.value) return;
  shareLoading.value = true;
  try {
    const res = await shareKnowledge(shareKnowledgeId, shareTargetSessionId.value);
    if (String(res.code) === '200') {
      ElMessage.success('共享成功');
      shareVisible.value = false;
    } else {
      ElMessage.error(res.msg || '共享失败');
    }
  } catch {
    ElMessage.error('网络异常');
  } finally {
    shareLoading.value = false;
  }
}

function openRename(row) {
  renameTarget = row;
  renameValue.value = row.title || '';
  renameVisible.value = true;
}

async function doRename() {
  if (!renameTarget || !renameValue.value.trim()) return;
  renameLoading.value = true;
  try {
    const res = await renameKnowledge(renameTarget.id, renameValue.value.trim());
    if (String(res.code) === '200') {
      ElMessage.success('重命名成功');
      renameVisible.value = false;
      renameTarget.title = renameValue.value.trim();
    } else {
      ElMessage.error(res.msg || '重命名失败');
    }
  } catch {
    ElMessage.error('网络异常');
  } finally {
    renameLoading.value = false;
  }
}

function openDetail(row) {
  detailItem.value = row;
  detailVisible.value = true;
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除知识「${row.title || '无标题'}」？`, '确认删除', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
      confirmButtonClass: 'el-button--danger'
    });
    const res = await deleteKnowledge(row.id);
    if (String(res.code) === '200') {
      ElMessage.success('已删除');
      loadList(page.value);
    } else {
      ElMessage.error(res.msg || '删除失败');
    }
  } catch { /* 取消 */ }
}

onMounted(() => loadList(1));
</script>

<style scoped>
.cell-name { color: #e2e8f0; }
.cell-mono { font-family: monospace; font-size: 11px; color: #64748b; }

.dialog-filter-bar { margin-bottom: 12px; }
.dialog-empty { text-align: center; color: #64748b; padding: 40px 0; }
.session-row {
  padding: 12px 16px;
  border: 1px solid #1e293b;
  border-radius: 8px;
  margin-bottom: 8px;
  cursor: pointer;
  display: flex;
  justify-content: space-between;
  align-items: center;
  transition: border-color 0.2s, background 0.2s;
}
.session-row:hover { border-color: #334155; background: rgba(79, 70, 229, 0.06); }
.session-row.selected { border-color: #4f46e5; background: rgba(79, 70, 229, 0.12); }
.session-name {
  font-size: 14px; color: #e2e8f0;
  flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.session-time { font-size: 12px; color: #64748b; flex-shrink: 0; margin-left: 12px; }

.detail-field { margin-bottom: 14px; }
.detail-field label {
  display: block; font-size: 12px; color: #64748b;
  margin-bottom: 4px; font-weight: 600; text-transform: uppercase;
}
.detail-field p { margin: 0; color: #e2e8f0; }
.detail-field code { font-family: monospace; font-size: 12px; color: #94a3b8; }
.detail-content {
  margin: 0; padding: 12px;
  background: #0f172a;
  border: 1px solid #1e293b;
  border-radius: 8px;
  color: #cbd5e1; font-size: 13px;
  white-space: pre-wrap; word-break: break-word;
  max-height: 300px; overflow-y: auto;
}

.source-filter { width: 150px; margin-left: 12px; }

</style>
