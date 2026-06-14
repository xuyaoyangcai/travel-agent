<template>
  <section class="page-shell skill-page">
    <div class="page-inner">
      <header class="page-header">
        <el-button class="back-btn" text @click="router.back()"><el-icon><ArrowLeft /></el-icon></el-button>
        <div class="header-text">
          <h1 class="page-title">技能管理</h1>
          <p class="page-desc">创建和管理 Skill，在规划对话中注入自定义提示词模板</p>
        </div>
      </header>

      <div class="glass-card" v-loading="loading" element-loading-background="rgba(2, 6, 23, 0.65)">
        <div class="toolbar">
          <span class="toolbar-hint">共 {{ total }} 个 Skill</span>
          <el-button type="primary" class="primary-action" @click="openCreate">
            <el-icon><Plus /></el-icon>
            创建 Skill
          </el-button>
        </div>

        <el-table :data="list" class="dark-table" empty-text="暂无 Skill" stripe>
          <el-table-column label="#" width="60" align="center">
            <template #default="{ $index }">{{ (page - 1) * size + $index + 1 }}</template>
          </el-table-column>
          <el-table-column label="名称" min-width="140" show-overflow-tooltip>
            <template #default="{ row }"><span class="cell-name">{{ row.name }}</span></template>
          </el-table-column>
          <el-table-column label="分类" width="100" align="center">
            <template #default="{ row }">
              <el-tag size="small" type="info">{{ row.category || '未分类' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="可见性" width="90" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.isPublic ? 'success' : 'warning'">
                {{ row.isPublic ? '公开' : '私有' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="创建者" width="120" align="center">
            <template #default="{ row }">{{ row.createdUsername || '—' }}</template>
          </el-table-column>
          <el-table-column label="创建时间" width="170" align="center">
            <template #default="{ row }">{{ formatTime(row.createdTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="160" align="center" fixed="right">
            <template #default="{ row }">
              <template v-if="row.createdByMe">
                <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
                <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
              </template>
              <span v-else class="text-muted">—</span>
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

    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑 Skill' : '创建 Skill'"
      width="560px"
      :close-on-click-modal="false"
      class="dark-dialog"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" placeholder="如：美食推荐" maxlength="50" />
        </el-form-item>
        <el-form-item label="描述" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="2" placeholder="简要描述 Skill 的用途" maxlength="200" />
        </el-form-item>
        <el-form-item label="分类" prop="category">
          <el-input v-model="form.category" placeholder="如：饮食、景点、交通" maxlength="30" />
        </el-form-item>
        <el-form-item label="提示词模板" prop="promptTemplate">
          <el-input v-model="form.promptTemplate" type="textarea" :rows="4" placeholder="你是一个专注于推荐美食的旅行助手…" />
        </el-form-item>
        <el-form-item label="可见性">
          <el-switch v-model="form.isPublic" active-text="公开" inactive-text="私有" />
          <span class="form-hint">公开后所有用户可见和使用</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="doSubmit">
          {{ isEdit ? '保存' : '创建' }}
        </el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Plus, ArrowLeft } from '@element-plus/icons-vue';
import { getSkills, createSkill, updateSkill, deleteSkill } from '@/api/skill';

const router = useRouter();
const list = ref([]);
const loading = ref(false);
const page = ref(1);
const size = ref(20);
const total = ref(0);

const dialogVisible = ref(false);
const isEdit = ref(false);
const submitLoading = ref(false);
const formRef = ref(null);
let editId = null;

const defaultForm = {
  name: '',
  description: '',
  category: '',
  promptTemplate: '',
  isPublic: true
};
const form = reactive({ ...defaultForm });

const rules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  description: [{ required: true, message: '请输入描述', trigger: 'blur' }],
  promptTemplate: [{ required: true, message: '请输入提示词模板', trigger: 'blur' }]
};

function formatTime(str) {
  if (!str) return '—';
  try { return new Date(str).toLocaleString('zh-CN'); } catch { return str; }
}

async function loadList(p = 1) {
  page.value = p;
  loading.value = true;
  try {
    const res = await getSkills(p, size.value);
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

function openCreate() {
  isEdit.value = false;
  editId = null;
  resetForm();
  dialogVisible.value = true;
}

function openEdit(row) {
  isEdit.value = true;
  editId = row.id;
  form.name = row.name || '';
  form.description = row.description || '';
  form.category = row.category || '';
  form.promptTemplate = row.promptTemplate || '';
  form.isPublic = row.isPublic ?? true;
  dialogVisible.value = true;
}

function resetForm() {
  Object.assign(form, { ...defaultForm });
  formRef.value?.resetFields();
}

async function doSubmit() {
  const valid = await formRef.value?.validate().catch(() => false);
  if (!valid) return;
  submitLoading.value = true;
  try {
    const payload = { ...form };
    const res = isEdit.value
      ? await updateSkill(editId, payload)
      : await createSkill(payload);
    if (String(res.code) === '200') {
      ElMessage.success(isEdit.value ? '已更新' : '已创建');
      dialogVisible.value = false;
      loadList(page.value);
    } else {
      ElMessage.error(res.msg || '操作失败');
    }
  } catch {
    ElMessage.error('网络异常');
  } finally {
    submitLoading.value = false;
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除 Skill「${row.name}」？`, '确认删除', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
      confirmButtonClass: 'el-button--danger'
    });
    const res = await deleteSkill(row.id);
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
.text-muted { color: #475569; }
.form-hint { margin-left: 10px; font-size: 12px; color: #64748b; }
</style>
