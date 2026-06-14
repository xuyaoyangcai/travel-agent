<template>
  <section class="page-shell">
    <div class="page-inner">
      <header class="page-header">
        <el-button class="back-btn" text @click="router.back()"><el-icon><ArrowLeft /></el-icon></el-button>
        <div class="header-text">
          <h1 class="page-title">工具管理</h1>
          <p class="page-desc">管理旅行规划 Agent 的内置工具，启用或禁用将影响后续规划流程</p>
        </div>
      </header>

      <div class="glass-card" v-loading="loading" element-loading-background="rgba(2, 6, 23, 0.65)">
        <div class="toolbar">
          <span class="toolbar-hint">内置工具（{{ tools.length }} 个）</span>
        </div>

        <div v-if="tools.length === 0 && !loading" class="empty-state">
          <el-empty description="暂无工具配置" :image-size="72" />
        </div>

        <div class="tool-cards" v-else>
          <div v-for="t in tools" :key="t.id" class="tool-card" :class="{ disabled: !t.enabled }">
            <div class="tool-icon" :style="{ background: iconBg(t.toolName) }">
              <component :is="iconFor(t.toolName)" :size="22" />
            </div>
            <div class="tool-body">
              <div class="tool-head">
                <span class="tool-name">{{ t.displayName || t.toolName }}</span>
                <el-tag size="small" :type="t.enabled ? 'success' : 'info'">
                  {{ t.enabled ? '已启用' : '已禁用' }}
                </el-tag>
              </div>
              <p class="tool-desc">{{ t.description || '暂无描述' }}</p>
              <div v-if="t.toolName" class="tool-meta">
                <span class="meta-label">标识</span>
                <code class="meta-code">{{ t.toolName }}</code>
                <span class="meta-label">类型</span>
                <code class="meta-code">{{ t.apiType || 'amap' }}</code>
              </div>
            </div>
            <div class="tool-action">
              <el-switch
                :model-value="t.enabled"
                size="large"
                inline-prompt
                active-text="开"
                inactive-text="关"
                @change="(val) => doToggle(t, val)"
              />
            </div>
          </div>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup>
import { ref, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { MapLocation, OfficeBuilding, Sunny, ArrowLeft } from '@element-plus/icons-vue';
import { getToolConfigs, toggleTool } from '@/api/toolConfig';

const router = useRouter();
const tools = ref([]);
const loading = ref(false);

const iconMap = {
  attractions: MapLocation,
  hotels: OfficeBuilding,
  weather: Sunny
};

function iconFor(toolName) {
  return iconMap[toolName] || MapLocation;
}

const bgMap = {
  attractions: 'rgba(79, 70, 229, 0.15)',
  hotels: 'rgba(16, 185, 129, 0.15)',
  weather: 'rgba(251, 191, 36, 0.15)'
};

function iconBg(toolName) {
  return bgMap[toolName] || 'rgba(79, 70, 229, 0.15)';
}

async function loadTools() {
  loading.value = true;
  try {
    const res = await getToolConfigs();
    if (String(res.code) === '200') {
      tools.value = Array.isArray(res.data) ? res.data : [];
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

async function doToggle(tool, newVal) {
  try {
    const res = await toggleTool(tool.id);
    if (String(res.code) === '200') {
      tool.enabled = newVal;
      ElMessage({
        message: newVal ? `${tool.displayName || tool.toolName} 已启用` : `${tool.displayName || tool.toolName} 已禁用`,
        type: newVal ? 'success' : 'warning'
      });
    } else {
      ElMessage.error(res.msg || '操作失败');
    }
  } catch {
    ElMessage.error('网络异常');
  }
}

onMounted(() => loadTools());
</script>

<style scoped>
/* Layout & shared card/table styles inherited from dark-patterns.css */
.page-inner { max-width: 800px; } /* narrower for card layout */
.toolbar { margin-bottom: 20px; }  /* override global: 16px → 20px for card spacing */

/* Tool cards */
.empty-state { padding: 40px 0; }
.tool-cards {
  display: flex; flex-direction: column; gap: 14px;
}
.tool-card {
  display: flex; align-items: center; gap: 16px;
  padding: 18px 20px;
  background: rgba(30, 41, 59, 0.3);
  border: 1px solid var(--glass-border);
  border-radius: 12px;
  transition: border-color 0.2s, opacity 0.2s;
}
.tool-card.disabled { opacity: 0.55; }
.tool-card:hover { border-color: var(--glass-border-hover); }
.tool-icon {
  width: 48px; height: 48px; border-radius: 12px;
  display: flex; align-items: center; justify-content: center;
  flex-shrink: 0; color: #818cf8;
}
.tool-body { flex: 1; min-width: 0; }
.tool-head { display: flex; align-items: center; gap: 10px; margin-bottom: 4px; }
.tool-name { font-size: 16px; font-weight: 600; color: var(--text-primary); }
.tool-desc { margin: 0 0 6px; font-size: 13px; color: var(--text-muted); }
.tool-meta { display: flex; align-items: center; gap: 6px; font-size: 12px; }
.meta-label { color: var(--text-subtle); }
.meta-code {
  font-family: var(--font-mono); color: #cbd5e1;
  background: var(--app-bg-elevated); padding: 1px 6px;
  border-radius: 4px; font-size: 11px;
}
.tool-action { flex-shrink: 0; }
:deep(.tool-action .el-switch.is-checked .el-switch__core) {
  background: var(--accent); border-color: var(--accent);
}
</style>
