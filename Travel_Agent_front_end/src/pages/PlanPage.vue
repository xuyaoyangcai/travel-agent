<template>
  <section class="plan-page">
    <div class="plan-layout">
      <!-- 历史侧边栏 -->
      <aside class="history-sidebar">
        <div class="sidebar-header">
          <span class="sidebar-title">规划会话</span>
        </div>
        <el-button type="primary" class="new-chat-btn" @click="startNewChat">
          <el-icon class="btn-icon"><Plus /></el-icon>
          新建对话
        </el-button>
        <el-scrollbar class="history-scroll">
          <div v-if="sessions.length === 0" class="history-empty">
            <el-empty description="暂无历史会话" :image-size="72" />
          </div>
          <ul v-else class="history-list">
            <li
              v-for="s in sessions"
              :key="s.sessionId"
              class="history-item"
              :class="{ active: s.sessionId === activeSessionId }"
              @click="selectSession(s.sessionId)"
            >
              <span class="history-preview">{{ previewQuery(s) }}</span>
            </li>
          </ul>
        </el-scrollbar>
      </aside>

      <!-- 对话主区域 -->
      <div
        class="chat-area"
        v-loading="historyLoading"
        element-loading-text="加载历史对话…"
        element-loading-background="rgba(2, 6, 23, 0.65)"
      >
        <header class="chat-header">
          <div class="header-left">
            <h1 class="chat-title">旅行规划助手</h1>
            <p class="chat-sub">描述你的行程需求，查看 Agent 的规划过程</p>
          </div>
          <div class="header-actions">
            <el-button class="action-chip" @click="openSkillDialog">
              <el-icon><Setting /></el-icon>
              Skill ({{ skillIds.length }})
            </el-button>
            <el-button class="action-chip" @click="openKnowledgeDialog">
              <el-icon><Collection /></el-icon>
              知识 ({{ knowledgeIds.length }})
            </el-button>
          </div>
        </header>

        <el-scrollbar ref="msgScrollRef" class="messages-scroll">
          <div class="messages-inner">
            <div v-if="!activeSession || activeSession.messages.length === 0" class="chat-empty">
              <div class="empty-hint">
                <el-icon :size="40" class="empty-icon"><ChatDotRound /></el-icon>
                <p>在下方输入目的地、天数或预算，开始一次新规划</p>
              </div>
            </div>
            <template v-else>
              <div
                v-for="(m, idx) in activeSession.messages"
                :key="idx"
                class="msg-row"
                :class="m.role === 'user' ? 'row-user' : 'row-ai'"
              >
                <div v-if="m.role === 'user'" class="bubble user-bubble">
                  <span class="bubble-label">你</span>
                  <p class="bubble-text">{{ m.content }}</p>
                </div>
                <div
                  v-else-if="m.role === 'ai' && Array.isArray(m.blocks)"
                  class="bubble ai-bubble stream-bubble"
                >
                  <span class="bubble-label ai-label">AI 规划过程</span>
                  <div class="stream-blocks">
                    <template v-for="(b, bi) in m.blocks" :key="bi">
                      <div v-if="b.type === 'start'" class="stream-line stream-start">
                        <span class="trace-tag start-tag">Start</span>
                        <span class="start-msg">{{ b.message }}</span>
                      </div>
                      <!-- 在 .stream-blocks 循环内 -->
                      <div v-else-if="b.type === 'thought'" class="stream-line trace thought-trace">
                        <div class="trace-header">
                          <span class="trace-tag">Thought</span>
                          <span v-if="b.step != null" class="trace-step">#{{ b.step }}</span>
                          <!-- 添加思考中的动态小点 -->
                          <span class="thinking-dot" v-if="idx === activeSession.messages.length - 1 && bi === m.blocks.length - 1">...</span>
                        </div>
                        <p class="trace-body">{{ b.content }}</p>
                      </div>
                      <div v-else-if="b.type === 'intent'" class="stream-line trace thought-trace">
                        <div class="trace-header">
                          <span class="trace-tag">Intent</span>
                        </div>
                        <pre class="tool-io">{{ b.content }}</pre>
                      </div>
                      <div v-else-if="b.type === 'action'" class="stream-line trace action-trace">
                        <span class="trace-tag">Action</span>
                        <span class="tool-name">{{ b.tool }}</span>
                        <pre class="tool-io">{{ b.input }}</pre>
                      </div>
                      <!-- 找到 v-else-if="b.type === 'observation'" 这一块 -->
                      <div v-else-if="b.type === 'observation'" class="stream-line trace observation-trace">
                        <div class="trace-header">
                          <span class="trace-tag">Observation</span>
                          <span class="tool-name">{{ b.tool }}</span>
                        </div>
                        <!-- 确保这里使用了专门的 wrapper 类名 -->
                        <div class="observation-result-wrapper md-body" v-html="b.html" />
                      </div>
                      <div v-else-if="b.type === 'final'" class="stream-line final-wrap">
                        <span class="trace-tag final-tag">行程方案</span>
                        <div class="md-body" v-html="b.html" />
                      </div>
                      <div v-else-if="b.type === 'streamError'" class="stream-line">
                        <el-alert type="error" :closable="false" :title="b.message" />
                      </div>
                    </template>
                  </div>
                </div>
                <div v-else class="bubble ai-bubble">
                  <span class="bubble-label ai-label">AI 规划过程</span>
                  <div class="ai-content" v-html="formatAiContent(m.content)" />
                </div>
              </div>
            </template>
          </div>
        </el-scrollbar>

        <footer class="composer">
          <div class="composer-row">
            <el-input
              v-model="draft"
              type="textarea"
              :rows="2"
              resize="none"
              placeholder="例如：北京出发，上海 3 天，预算 4000 元…"
              class="composer-input"
              @keydown.enter.exact.prevent="sendMessage"
            />
            <div class="composer-options">
              <el-tooltip content="开启后将自动检索你的历史偏好知识辅助规划" placement="top">
                <span class="rag-toggle-label">全局记忆</span>
              </el-tooltip>
              <el-switch v-model="ragEnabled" size="small" />
            </div>
            <el-button
              type="primary"
              class="send-btn"
              :loading="sending"
              :disabled="!draft.trim() || sending"
              @click="sendMessage"
            >
              <el-icon><Promotion /></el-icon>
              发送
            </el-button>
          </div>
        </footer>
      </div>
    </div>
  </section>

  <!-- Skill 选择弹窗 -->
  <el-dialog v-model="skillDialogVisible" title="选择当前会话使用的 Skill" width="520px" :close-on-click-modal="false" class="dark-dialog" @open="loadSkillList">
    <div v-if="skillList.length === 0" class="dialog-empty">暂无可用 Skill，请先在技能管理页创建</div>
    <el-scrollbar max-height="400px" v-else>
      <el-checkbox-group v-model="skillChecked" class="checkbox-group">
        <div v-for="s in skillList" :key="s.id" class="check-item">
          <el-checkbox :label="s.id" :value="s.id">
            <span class="check-name">{{ s.name }}</span>
            <span class="check-desc">{{ s.description || '' }}</span>
          </el-checkbox>
        </div>
      </el-checkbox-group>
    </el-scrollbar>
    <template #footer>
      <el-button @click="skillDialogVisible = false">取消</el-button>
      <el-button type="primary" @click="onSkillConfirm">确认</el-button>
    </template>
  </el-dialog>

  <!-- 知识选择弹窗 -->
  <el-dialog v-model="knowledgeDialogVisible" title="选择当前会话引用的知识" width="520px" :close-on-click-modal="false" class="dark-dialog" @open="loadKnowledgeList">
    <div v-if="knowledgeList.length === 0" class="dialog-empty">暂无知识条目，请先在知识库页从历史会话提取</div>
    <el-scrollbar max-height="400px" v-else>
      <el-checkbox-group v-model="knowledgeChecked" class="checkbox-group">
        <div v-for="k in knowledgeList" :key="k.id" class="check-item">
          <el-checkbox :label="k.id" :value="k.id">
            <span class="check-name">{{ k.title || '无标题' }}</span>
            <span class="check-desc">{{ k.category || '' }}</span>
          </el-checkbox>
        </div>
      </el-checkbox-group>
    </el-scrollbar>
    <template #footer>
      <el-button @click="knowledgeDialogVisible = false">取消</el-button>
      <el-button type="primary" @click="onKnowledgeConfirm">确认</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, computed, reactive, nextTick, watch, onMounted, onBeforeUnmount, triggerRef } from 'vue';
import { useRouter, useRoute } from 'vue-router';
import { ElMessage } from 'element-plus';
import { Plus, Promotion, ChatDotRound, Setting, Collection } from '@element-plus/icons-vue';
import MarkdownIt from 'markdown-it';
import { createPlan, getHistory, getHistoryDetail, getSessionTasks } from '@/api/agent';
import { getSkills, getSessionSkills, saveSessionSkills } from '@/api/skill';
import { getKnowledgeList, getSessionKnowledge, saveSessionKnowledge } from '@/api/knowledge';

const router = useRouter();
const route = useRoute();
const md = new MarkdownIt({ html: false, linkify: true, breaks: true });

const msgScrollRef = ref(null);
const draft = ref('');
const activeSessionId = ref(null);
const sessions = ref([]);
const sending = ref(false);
const streamAbort = ref(null);
const historyLoading = ref(false);
const skillIds = ref([]);
const knowledgeIds = ref([]);
const ragEnabled = ref(true);

// Skill / Knowledge 弹窗
const skillDialogVisible = ref(false);
const skillList = ref([]);
const skillChecked = ref([]);

const knowledgeDialogVisible = ref(false);
const knowledgeList = ref([]);
const knowledgeChecked = ref([]);
let historyLoadSeq = 0;

const activeSession = computed(() =>
  sessions.value.find((s) => s.sessionId === activeSessionId.value) ?? null
);

function generateSessionId() {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  const ymd = `${y}${m}${d}`;
  const rand =
    typeof crypto !== 'undefined' && crypto.getRandomValues
      ? Array.from(crypto.getRandomValues(new Uint8Array(4)))
          .map((b) => b.toString(16).padStart(2, '0'))
          .join('')
      : Math.random().toString(36).slice(2, 10);
  return `session_${ymd}_${rand}`;
}

function previewQuery(session) {
  const q = session.inputQuery?.trim() || '新对话';
  return q.length > 15 ? q.slice(0, 15) + '…' : q;
}

function startNewChat() {
  closePlanStream();
  sending.value = false;
  skillIds.value = [];
  knowledgeIds.value = [];
  const sessionId = generateSessionId();
  sessions.value.unshift({
    sessionId,
    inputQuery: '',
    messages: []
  });
  activeSessionId.value = sessionId;
  draft.value = '';
}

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

function normalizeEventsArray(events) {
  if (events == null) return [];
  if (Array.isArray(events)) return events;
  if (typeof events === 'string') {
    try {
      const p = JSON.parse(events);
      return Array.isArray(p) ? p : [];
    } catch {
      return [];
    }
  }
  return [];
}

function normalizeToolResult(rawResult) {
  if (typeof rawResult === 'string') {
    try {
      return normalizeToolResult(JSON.parse(rawResult));
    } catch {
      return rawResult;
    }
  }
  if (Array.isArray(rawResult)) {
    return rawResult;
  }
  if (rawResult && typeof rawResult === 'object') {
    const merged = [];
    for (const value of Object.values(rawResult)) {
      const normalized = normalizeToolResult(value);
      if (Array.isArray(normalized)) {
        merged.push(...normalized);
      }
    }
    return merged.length > 0 ? merged : JSON.stringify(rawResult, null, 2);
  }
  return rawResult ?? '';
}

/** 将历史 trace 中的单条事件写入 streamMsg.blocks（不触发流式 finish） */
function pushTraceEvent(streamMsg, ev) {
  const effectiveType = ev?.type;
  if (!effectiveType) return;
  const payload = ev?.data;
  const data =
    payload && typeof payload === 'object' && 'data' in payload && !('content' in payload)
      ? payload.data
      : payload;

  if (effectiveType === 'start') {
    appendStreamBlock(streamMsg, {
      type: 'start',
      message: data?.message || '',
      taskId: data?.task_id || data?.taskId
    });
    return;
  }
  if (effectiveType === 'thought') {
    appendStreamBlock(streamMsg, {
      type: 'thought',
      step: data?.step,
      content:
        typeof data === 'object' ? data?.content || data?.thought || '' : String(data ?? '')
    });
    return;
  }
  if (effectiveType === 'intent') {
    const content = data?.content ?? data;
    appendStreamBlock(streamMsg, {
      type: 'intent',
      content: typeof content === 'object' ? JSON.stringify(content, null, 2) : String(content ?? '')
    });
    return;
  }
  if (effectiveType === 'action') {
    let toolName = data?.tool || 'tool';
    let toolInput = data?.input || '';
    if (typeof data === 'string') {
      const match = data.match(/^(\w+)\s*(.*)$/s);
      if (match) {
        toolName = match[1];
        toolInput = match[2];
      }
    }
    appendStreamBlock(streamMsg, {
      type: 'action',
      tool: toolName,
      input: typeof toolInput === 'object' ? JSON.stringify(toolInput, null, 2) : toolInput
    });
    return;
  }
  if (effectiveType === 'observation') {
    let rawResult = data?.result ?? data;
    let listData = normalizeToolResult(rawResult);
    let finalHtml = '';
    if (Array.isArray(listData)) {
      const markdown = listData
        .map((item) => {
          const name = item.name || '未知名称';
          const addr = item.address && item.address !== '[]' ? item.address : '暂无地址';
          const tel = item.phone && item.phone !== '[]' ? ` | ${item.phone}` : '';
          const zone = item.adname ? `[${item.adname}] ` : '';
          return `#### ${name}\n> ${zone}${addr}${tel}`;
        })
        .join('\n\n');
      finalHtml = md.render(markdown);
    } else {
      finalHtml = `<pre class="tool-io">${String(listData)}</pre>`;
    }
    appendStreamBlock(streamMsg, {
      type: 'observation',
      tool: data?.tool || '搜索结果',
      html: finalHtml
    });
    return;
  }
  if (effectiveType === 'final') {
    const raw = data?.finalPlan || data?.final_plan || (typeof data === 'string' ? data : '');
    appendStreamBlock(streamMsg, { type: 'final', html: md.render(raw || '') });
    return;
  }
  if (effectiveType === 'error') {
    const errMsg = data?.error || payload?.msg || '规划失败';
    appendStreamBlock(streamMsg, { type: 'streamError', message: errMsg });
  }
}

async function loadSessionConversation(sessionId) {
  const session = sessions.value.find((x) => x.sessionId === sessionId);
  if (!session) return;

  if (!localStorage.getItem('token')) {
    ElMessage.warning('请先登录后查看历史');
    return;
  }

  const seq = ++historyLoadSeq;

  closePlanStream();
  sending.value = false;
  historyLoading.value = true;

  try {
    const uid = tryGetUserIdFromToken();
    const listRes = await getSessionTasks(sessionId, uid);
    if (String(listRes.code) !== '200') {
      ElMessage.error(listRes.msg || '加载会话任务失败');
      return;
    }

    const tasks = Array.isArray(listRes.data) ? listRes.data : [];
    if (tasks.length === 0) {
      if (seq !== historyLoadSeq || activeSessionId.value !== sessionId) return;
      if (session.messages.length > 0) {
        return;
      }
      session.messages = [];
      triggerRef(sessions);
      return;
    }

    const messages = [];
    const detailResults = await Promise.all(
      tasks.map((task) => {
        const tid = task.taskId ?? task.task_id;
        return getHistoryDetail(tid).then((r) => ({ tid, task, res: r }));
      })
    );

    for (const { tid, task, res } of detailResults) {
      const input =
        (task.inputQuery ??
          task.input_query ??
          res.data?.task?.inputQuery ??
          res.data?.task?.input_query) ||
        '';
      messages.push({ role: 'user', content: input });

      const aiMsg = reactive({
        role: 'ai',
        kind: 'history',
        blocks: []
      });

      if (String(res.code) !== '200' || !res.data) {
        aiMsg.blocks.push({
          type: 'streamError',
          message: res.msg || `无法加载任务 ${tid}`
        });
        messages.push(aiMsg);
        continue;
      }

      const detail = res.data;
      const taskBean = detail.task || {};
      const events = normalizeEventsArray(detail.events);

      for (const ev of events) {
        pushTraceEvent(aiMsg, ev);
      }

      const finalPlan =
        taskBean.finalPlan ??
        taskBean.final_plan ??
        task.finalPlan ??
        task.final_plan ??
        '';
      const hasFinal = aiMsg.blocks.some((b) => b.type === 'final');
      if (finalPlan && !hasFinal) {
        appendStreamBlock(aiMsg, { type: 'final', html: md.render(finalPlan) });
      }

      const status = taskBean.status ?? task.status;
      const errText = taskBean.errorMessage ?? task.error_message;
      if (status === 'failed' && errText && !aiMsg.blocks.some((b) => b.type === 'streamError' || b.type === 'final')) {
        appendStreamBlock(aiMsg, { type: 'streamError', message: errText });
      }

      messages.push(aiMsg);
    }

    if (seq !== historyLoadSeq || activeSessionId.value !== sessionId) return;
    session.messages = messages;
    session.historyHydrated = true;
    triggerRef(sessions);
    scrollToBottom();
  } catch {
    ElMessage.error('加载历史失败');
  } finally {
    if (seq === historyLoadSeq) historyLoading.value = false;
  }
}

async function selectSession(sessionId) {
  activeSessionId.value = sessionId;
  await Promise.all([
    loadSessionConversation(sessionId),
    loadSessionConfig(sessionId)
  ]);
}

function formatAiContent(text) {
  if (!text) return '';
  let html = md.render(text);
  // 将裸URL转为可点击链接（不破坏已有<a>标签）
  html = html.replace(/(?<!href=")(?<!")(https?:\/\/[^\s<>\[\]()]+)/g,
    '<a href="$1" target="_blank" rel="noopener" class="source-link">$1</a>');
  return html;
}

function formatToolResult(result) {
  if (result == null) return '';
  if (typeof result === 'string') return result;
  try {
    return JSON.stringify(result, null, 2);
  } catch {
    return String(result);
  }
}

function closePlanStream() {
  const ac = streamAbort.value;
  if (ac) {
    ac.abort();
    streamAbort.value = null;
  }
}

function planStreamOrigin() {
  const explicit = import.meta.env.VITE_API_ORIGIN;
  if (explicit) return String(explicit).replace(/\/$/, '');
  return typeof window !== 'undefined' ? window.location.origin : '';
}

function appendStreamBlock(streamMsg, block) {
  streamMsg.blocks.push(block);
  triggerRef(sessions);
  scrollToBottom();
}

function applySsePayload(streamMsg, effectiveType, payload, parsed, finish) {
  // 统一提取数据，适配 {type: 'thought', data: {content: '...'}} 或 {type: 'thought', content: '...'}
  const data = (payload && typeof payload === 'object' && 'data' in payload) ? payload.data : payload;

  if (effectiveType === 'start') {
    appendStreamBlock(streamMsg, {
      type: 'start',
      message: data?.message || '开始规划行程...',
      taskId: data?.task_id || data?.taskId
    });
    return false;
  }

  if (effectiveType === 'thought') {
    appendStreamBlock(streamMsg, {
      type: 'thought',
      step: data?.step,
      // 确保 content 是字符串，如果是对象则取其内部字段
      content: typeof data === 'object' ? (data.content || data.thought || '') : data
    });
    return false;
  }

  if (effectiveType === 'intent') {
    const content = data?.content ?? data;
    appendStreamBlock(streamMsg, {
      type: 'intent',
      content: typeof content === 'object' ? JSON.stringify(content, null, 2) : String(content ?? '')
    });
    return false;
  }

  // --- 处理 Action (工具调用) ---
  if (effectiveType === 'action') {
    // 逻辑：如果 data 是字符串 "attractions city=北京..."，则手动解析
    let toolName = data?.tool || 'Searching...';
    let toolInput = data?.input || '';

    // 兼容后端直接返回原始字符串的情况
    if (typeof data === 'string') {
      const match = data.match(/^(\w+)\s*(.*)$/s);
      if (match) {
        toolName = match[1]; // 例如: attractions
        toolInput = match[2]; // 例如: city=北京, keyword=景点
      }
    }

    appendStreamBlock(streamMsg, {
      type: 'action',
      tool: toolName,
      input: typeof toolInput === 'object' ? JSON.stringify(toolInput, null, 2) : toolInput
    });
    return false;
  }

  if (effectiveType === 'observation') {
    let rawResult = data?.result || data;
    let listData = normalizeToolResult(rawResult);

    let finalHtml = '';
    if (Array.isArray(listData)) {
      // 结构化提取：只拿用户关心的信息，并用 Markdown 格式化
      const markdown = listData.map(item => {
        const name = item.name || '未知名称';
        const addr = item.address && item.address !== '[]' ? item.address : '暂无地址';
        const tel = item.phone && item.phone !== '[]' ? ` | 📞 ${item.phone}` : '';
        const zone = item.adname ? `[${item.adname}] ` : '';
        return `#### ${name}\n> ${zone}${addr}${tel}`;
      }).join('\n\n');
      finalHtml = md.render(markdown);
    } else {
      finalHtml = `<pre class="tool-io">${String(listData)}</pre>`;
    }

    appendStreamBlock(streamMsg, {
      type: 'observation',
      tool: data?.tool || '搜索结果',
      html: finalHtml // 存储渲染后的 HTML
    });
    return false;
  }

  if (effectiveType === 'final') {
    const raw = data?.finalPlan || data?.final_plan || (typeof data === 'string' ? data : '');
    appendStreamBlock(streamMsg, { type: 'final', html: md.render(raw || '') });
    finish();
    return true;
  }

  if (effectiveType === 'error') {
    const errMsg = payload?.error ?? parsed?.msg ?? '规划失败';
    ElMessage.error(errMsg);
    appendStreamBlock(streamMsg, { type: 'streamError', message: errMsg });
    finish();
    return true;
  }
  return false;
}

function parseOneSseEventBlock(rawBlock, streamMsg, finish) {
  const lines = rawBlock.split(/\r?\n/).filter((l) => l.length > 0);
  let eventName = 'message';
  const dataLines = [];
  for (const line of lines) {
    if (line.startsWith('event:')) {
      eventName = line.slice(6).trim();
    } else if (line.startsWith('data:')) {
      dataLines.push(line.slice(5).replace(/^\s/, ''));
    }
  }
  const dataStr = dataLines.join('\n');
  if (!dataStr) return false;

  let parsed;
  try {
    parsed = JSON.parse(dataStr.replace(/^\uFEFF/, '').trim());
  } catch {
    if (import.meta.env.DEV) {
      console.warn('[SSE] JSON parse failed, raw length=', dataStr.length, dataStr.slice(0, 200));
    }
    return false;
  }

  let effectiveType = eventName;
  if (
    (effectiveType === 'message' || !effectiveType) &&
    parsed &&
    typeof parsed === 'object' &&
    parsed.type
  ) {
    effectiveType = parsed.type;
  }

  const payload =
    parsed && typeof parsed === 'object' && 'data' in parsed ? parsed.data : parsed;

  return applySsePayload(streamMsg, effectiveType, payload, parsed, finish);
}

function processSseTextBuffer(buffer, streamMsg, finish) {
  const parts = buffer.split(/\r?\n\r?\n/);
  const rest = parts.pop() ?? '';
  for (const block of parts) {
    if (!block.trim()) continue;
    const stop = parseOneSseEventBlock(block, streamMsg, finish);
    if (stop) return rest;
  }
  return rest;
}

async function openPlanStream(taskId, streamMsg) {
  closePlanStream();

  const controller = new AbortController();
  streamAbort.value = controller;

  appendStreamBlock(streamMsg, {
    type: 'start',
    message: '正在连接流式输出…',
    taskId
  });

  const baseOrigin = planStreamOrigin();
  const u = new URL(`/api/agent/plan/${encodeURIComponent(taskId)}/stream`, baseOrigin);
  u.searchParams.set('token', localStorage.getItem('token') || '');
  const url = u.toString();

  let finished = false;
  function finish() {
    if (finished) return;
    finished = true;
    sending.value = false;
    controller.abort();
    if (streamAbort.value === controller) streamAbort.value = null;
    triggerRef(sessions);
    scrollToBottom();
  }

  try {
    const res = await fetch(url, {
      method: 'GET',
      headers: { Accept: 'text/event-stream' },
      signal: controller.signal,
      cache: 'no-store'
    });

    if (!res.ok) {
      const t = await res.text().catch(() => '');
      throw new Error(t || `HTTP ${res.status}`);
    }

    if (!res.body) {
      throw new Error('响应不支持流式读取');
    }

    const reader = res.body.getReader();
    const decoder = new TextDecoder();
    let carry = '';

    while (!finished) {
      let readResult;
      try {
        readResult = await reader.read();
      } catch (e) {
        if (controller.signal.aborted || e?.name === 'AbortError') break;
        throw e;
      }
      const { done, value } = readResult;
      carry += decoder.decode(value || new Uint8Array(), { stream: !done });
      carry = processSseTextBuffer(carry, streamMsg, finish);
      if (done) break;
    }

    if (carry.trim()) {
      carry = processSseTextBuffer(`${carry}\n\n`, streamMsg, finish);
    }

    if (!finished) {
      const hasEnd = streamMsg.blocks.some(
        (x) => x.type === 'final' || x.type === 'streamError'
      );
      if (!hasEnd) {
        ElMessage.error('流式连接已结束，但未收到完整结果');
        appendStreamBlock(streamMsg, {
          type: 'streamError',
          message: '流式连接已结束，但未收到完整结果'
        });
      }
      finish();
    }
  } catch (e) {
    if (e?.name === 'AbortError' || controller.signal.aborted) return;
    const msg = e?.message || '读取规划流失败';
    ElMessage.error(msg);
    appendStreamBlock(streamMsg, { type: 'streamError', message: msg });
    finish();
  }
}

function scrollToBottom() {
  nextTick(() => {
    const wrap = msgScrollRef.value?.wrapRef;
    if (wrap) wrap.scrollTop = wrap.scrollHeight;
  });
}

watch(
  () => activeSession.value?.messages,
  () => scrollToBottom(),
  { deep: true }
);

// ---- Skill / Knowledge 弹窗 ----
async function loadSkillList() {
  try {
    const res = await getSkills(1, 200);
    if (String(res.code) === '200' && res.data) {
      skillList.value = res.data.list || [];
    }
  } catch { /* ignore */ }
}

function openSkillDialog() {
  skillChecked.value = [...skillIds.value];
  skillDialogVisible.value = true;
}

async function onSkillConfirm() {
  skillIds.value = [...skillChecked.value];
  skillDialogVisible.value = false;
  if (activeSessionId.value) {
    await saveSessionSkills(activeSessionId.value, skillIds.value).catch(() => {});
  }
}

async function loadKnowledgeList() {
  try {
    const res = await getKnowledgeList(1, 200);
    if (String(res.code) === '200' && res.data) {
      knowledgeList.value = res.data.list || [];
    }
  } catch { /* ignore */ }
}

function openKnowledgeDialog() {
  knowledgeChecked.value = [...knowledgeIds.value];
  knowledgeDialogVisible.value = true;
}

async function onKnowledgeConfirm() {
  knowledgeIds.value = [...knowledgeChecked.value];
  knowledgeDialogVisible.value = false;
  if (activeSessionId.value) {
    await saveSessionKnowledge(activeSessionId.value, knowledgeIds.value).catch(() => {});
  }
}

async function loadSessionConfig(sessionId) {
  try {
    const [skRes, kwRes] = await Promise.all([
      getSessionSkills(sessionId),
      getSessionKnowledge(sessionId)
    ]);
    if (String(skRes.code) === '200') {
      skillIds.value = Array.isArray(skRes.data) ? skRes.data : [];
    } else {
      skillIds.value = [];
    }
    if (String(kwRes.code) === '200') {
      knowledgeIds.value = Array.isArray(kwRes.data) ? kwRes.data : [];
    } else {
      knowledgeIds.value = [];
    }
  } catch {
    skillIds.value = [];
    knowledgeIds.value = [];
  }
}

async function sendMessage() {
  const text = draft.value.trim();
  if (!text || sending.value) return;

  closePlanStream();
  sending.value = false;

  if (!localStorage.getItem('token')) {
    ElMessage.warning('请先登录后再发起规划');
    await router.push('/login');
    return;
  }

  if (
    !activeSessionId.value ||
    !sessions.value.some((s) => s.sessionId === activeSessionId.value)
  ) {
    startNewChat();
  }

  const s = sessions.value.find((x) => x.sessionId === activeSessionId.value);
  if (!s) return;

  if (!s.inputQuery) s.inputQuery = text;

  s.messages.push({ role: 'user', content: text });
  draft.value = '';
  sending.value = true;

  try {
    const res = await createPlan(text, s.sessionId, skillIds.value, knowledgeIds.value, ragEnabled.value);
    if (String(res.code) === '200' && res.data) {
      const taskId = res.data.task_id ?? res.data.taskId;
      if (!taskId) {
        ElMessage.error('未返回 task_id');
        sending.value = false;
        return;
      }
      const streamMsg = reactive({
        role: 'ai',
        kind: 'stream',
        blocks: []
      });
      s.messages.push(streamMsg);
      triggerRef(sessions);
      openPlanStream(taskId, streamMsg).catch(() => {
        sending.value = false;
      });
    } else {
      sending.value = false;
      ElMessage.error(res.msg || '规划请求失败');
      if (String(res.code) === '401') {
        await router.push('/login');
      }
    }
  } catch {
    sending.value = false;
    ElMessage.error('网络异常，请稍后重试');
  }
  scrollToBottom();
}

async function loadServerSessions() {
  if (!localStorage.getItem('token')) return;
  try {
    const res = await getHistory(1, 50);
    if (String(res.code) !== '200' || !res.data?.list?.length) return;
    const seen = new Set(sessions.value.map((x) => x.sessionId));
    const serverRows = [];
    for (const row of res.data.list) {
      const sid = row.sessionId;
      if (!sid || seen.has(sid)) continue;
      seen.add(sid);
      serverRows.push({
        sessionId: sid,
        inputQuery: row.inputQuery || '',
        messages: []
      });
    }
    sessions.value = [...serverRows, ...sessions.value];
  } catch {
    /* 静默失败，不影响本地新建对话 */
  }
}

onMounted(async () => {
  await loadServerSessions();
  const qSessionId = route.query.sessionId;
  if (qSessionId) {
    if (!sessions.value.some((s) => s.sessionId === qSessionId)) {
      sessions.value.unshift({ sessionId: qSessionId, inputQuery: '', messages: [] });
    }
    await selectSession(qSessionId);
  }
});

onBeforeUnmount(() => {
  closePlanStream();
});
</script>

<style scoped>
.observation-result-wrapper {
  margin-top: 10px;
  padding: 12px 16px;
  background: rgba(16, 185, 129, 0.03);
  border-radius: 8px;
  border-left: 2px solid #10b981;
  max-height: 280px;
  overflow-y: auto;
  scrollbar-width: thin;
  overscroll-behavior: contain;
}

.observation-result-wrapper::-webkit-scrollbar {
  width: 5px;
}

.observation-result-wrapper::-webkit-scrollbar-track {
  background: transparent;
}

.observation-result-wrapper::-webkit-scrollbar-thumb {
  background: rgba(148, 163, 184, 0.2);
  border-radius: 10px;
}

.observation-result-wrapper::-webkit-scrollbar-thumb:hover {
  background: rgba(16, 185, 129, 0.4);
}

/* 思考头部的布局 */
.trace-header {
  display: flex;
  align-items: center;
  margin-bottom: 4px;
}

/* 思考中的动画 */
.thinking-dot {
  margin-left: 8px;
  color: #818cf8;
  animation: pulse 1.5s infinite;
  font-size: 12px;
}

@keyframes pulse {
  0% { opacity: 0.4; }
  50% { opacity: 1; }
  100% { opacity: 0.4; }
}

/* 统一 Trace 的间距 */
.stream-line.trace {
  margin: 4px 0;
  transition: all 0.3s ease;
}
.plan-page {
  /* 占满导航下剩余视口，禁止整页变长把侧栏/输入框顶走 */
  height: calc(100vh - 72px);
  max-height: calc(100vh - 72px);
  width: 100%;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  background: #020617;
  color: #f8fafc;
}

.plan-layout {
  flex: 1 1 0;
  min-height: 0;
  display: flex;
  max-width: 1400px;
  width: 100%;
  margin: 0 auto;
  overflow: hidden;
}

/* —— 侧边栏 —— */
.history-sidebar {
  width: 280px;
  flex-shrink: 0;
  align-self: stretch;
  height: auto;
  min-height: 0;
  display: flex;
  flex-direction: column;
  padding: 20px 16px;
  border-right: 1px solid #1e293b;
  background: rgba(15, 23, 42, 0.85);
  overflow: hidden;
}

.sidebar-header {
  margin-bottom: 14px;
}

.sidebar-title {
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: #64748b;
}

.new-chat-btn {
  width: 100%;
  height: 44px !important;
  border-radius: 12px !important;
  font-weight: 600 !important;
  background: #4f46e5 !important;
  border: none !important;
  margin-bottom: 16px;
}

.btn-icon {
  margin-right: 6px;
}

.history-scroll {
  flex: 1 1 0;
  min-height: 0;
  overflow: hidden;
}

:deep(.history-scroll.el-scrollbar) {
  height: 100%;
}

:deep(.history-scroll .el-scrollbar__wrap) {
  max-height: 100%;
}

:deep(.history-scroll .el-scrollbar__view) {
  padding-right: 4px;
}

.history-empty {
  padding: 24px 0;
}

:deep(.history-empty .el-empty__description) {
  color: #64748b;
}

.history-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.history-item {
  padding: 12px 14px;
  margin-bottom: 8px;
  border-radius: 10px;
  cursor: pointer;
  border: 1px solid transparent;
  background: rgba(30, 41, 59, 0.45);
  color: #e2e8f0;
  font-size: 14px;
  line-height: 1.4;
  transition: border-color 0.2s, background 0.2s;
}

.history-item:hover {
  background: rgba(51, 65, 85, 0.5);
  border-color: #334155;
}

.history-item.active {
  border-color: rgba(79, 70, 229, 0.55);
  background: rgba(79, 70, 229, 0.12);
}

.history-preview {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  word-break: break-all;
}

/* —— 对话区 —— */
.chat-area {
  flex: 1 1 0;
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.chat-header {
  flex-shrink: 0;
  padding: 20px 28px 12px;
  border-bottom: 1px solid #1e293b;
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}

.header-left { flex: 1; }

.header-actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
  margin-top: 4px;
}

.action-chip {
  border-radius: 8px !important;
  border: 1px solid #334155 !important;
  background: rgba(30, 41, 59, 0.5) !important;
  color: #cbd5e1 !important;
  font-size: 13px !important;
  height: 34px !important;
}
.action-chip:hover {
  border-color: #4f46e5 !important;
  background: rgba(79, 70, 229, 0.12) !important;
}

.chat-title {
  margin: 0 0 6px;
  font-size: 20px;
  font-weight: 700;
  color: #f8fafc;
}

.chat-sub {
  margin: 0;
  font-size: 14px;
  color: #94a3b8;
}

.messages-scroll {
  flex: 1 1 0;
  min-height: 0;
  overflow: hidden;
}

:deep(.messages-scroll.el-scrollbar) {
  height: 100%;
}

:deep(.messages-scroll .el-scrollbar__wrap) {
  overflow-x: hidden;
  max-height: 100%;
}

.messages-inner {
  padding: 20px 28px 28px;
  max-width: 880px;
}

.chat-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 280px;
}

.empty-hint {
  text-align: center;
  color: #64748b;
  font-size: 15px;
  max-width: 360px;
}

.empty-icon {
  color: #475569;
  margin-bottom: 12px;
}

.msg-row {
  margin-bottom: 18px;
  display: flex;
}

.row-user {
  justify-content: flex-end;
}

.row-ai {
  justify-content: flex-start;
}

.bubble {
  max-width: min(92%, 640px);
  border-radius: 14px;
  padding: 12px 16px;
}

.bubble-label {
  display: block;
  font-size: 11px;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.06em;
  margin-bottom: 8px;
  opacity: 0.85;
}

.bubble-text {
  margin: 0;
  font-size: 15px;
  line-height: 1.55;
  white-space: pre-wrap;
  word-break: break-word;
}

/* 用户消息：右侧、高对比紫系 */
.user-bubble {
  background: linear-gradient(135deg, #4f46e5 0%, #6366f1 100%);
  color: #fff;
  border: 1px solid rgba(255, 255, 255, 0.12);
  box-shadow: 0 8px 24px rgba(79, 70, 229, 0.25);
}

.user-bubble .bubble-label {
  color: rgba(255, 255, 255, 0.75);
}

/* AI 规划：左侧、终端感、与首页 trace 一致 */
.ai-bubble {
  background: #0f172a;
  border: 1px solid #334155;
  color: #cbd5e1;
  box-shadow: 0 12px 40px rgba(0, 0, 0, 0.35);
}

.ai-label {
  color: #818cf8;
}

.ai-content {
  font-family: ui-monospace, 'Cascadia Code', 'Fira Code', monospace;
  font-size: 13px;
  line-height: 1.65;
  color: #94a3b8;
}

.stream-bubble {
  max-width: min(96%, 720px);
}

.stream-blocks {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.stream-line {
  font-size: 13px;
  line-height: 1.55;
}

.stream-start {
  color: #64748b;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.start-tag {
  color: #22d3ee;
}

.start-msg {
  color: #94a3b8;
}

.trace {
  border-left: 3px solid #334155;
  padding: 8px 0 8px 12px;
  margin: 0;
}

.trace-tag {
  display: inline-block;
  font-weight: 700;
  font-size: 11px;
  text-transform: uppercase;
  letter-spacing: 0.05em;
  margin-right: 8px;
}

.trace-step {
  font-size: 11px;
  color: #64748b;
}

.thought-trace .trace-tag {
  color: #818cf8;
}
.thought-trace {
  border-left-color: #6366f1;
}

.action-trace .trace-tag {
  color: #fbbf24;
}
.action-trace {
  border-left-color: #f59e0b;
}

.action-trace .tool-io {
  color: #fbbf24;
  font-family: 'Cascadia Code', monospace;
  font-size: 12px;
}

.action-trace .tool-name {
  border: 1px solid rgba(251, 191, 36, 0.3);
  color: #fbbf24;
}

.observation-trace .trace-tag {
  color: #34d399;
}
.observation-trace {
  border-left-color: #10b981;
  margin-top: 8px;
}

.trace-body {
  margin: 6px 0 0;
  color: #cbd5e1;
  white-space: pre-wrap;
  word-break: break-word;
}

.tool-name {
  display: inline-block;
  font-family: ui-monospace, monospace;
  color: #e2e8f0;
  background: #1e293b;
  padding: 2px 8px;
  border-radius: 6px;
  font-size: 12px;
  margin-left: 4px;
}

.tool-io {
  margin: 8px 0 0;
  padding: 10px 12px;
  background: #020617;
  border: 1px solid #1e293b;
  border-radius: 8px;
  color: #94a3b8;
  font-size: 12px;
  overflow-x: auto;
  white-space: pre-wrap;
  word-break: break-word;
}

.final-wrap {
  margin-top: 4px;
}

.final-tag {
  color: #a78bfa;
  display: block;
  margin-bottom: 10px;
}

/* markdown-it 输出（深色可读） */
:deep(.md-body) {
  font-family: system-ui, -apple-system, sans-serif;
  font-size: 14px;
  line-height: 1.65;
  color: #e2e8f0;
}

:deep(.md-body h1),
:deep(.md-body h2),
:deep(.md-body h3) {
  color: #f8fafc;
  margin: 1em 0 0.5em;
  font-weight: 700;
}

:deep(.md-body h1) {
  font-size: 1.35rem;
}
:deep(.md-body h2) {
  font-size: 1.2rem;
}
:deep(.md-body h3) {
  font-size: 1.05rem;
}

:deep(.md-body p) {
  margin: 0.5em 0;
}

:deep(.md-body ul),
:deep(.md-body ol) {
  margin: 0.5em 0;
  padding-left: 1.35em;
  color: #cbd5e1;
}

:deep(.md-body li) {
  margin: 0.25em 0;
}

:deep(.md-body a) {
  color: #818cf8;
}

:deep(.md-body code) {
  font-family: ui-monospace, monospace;
  background: #1e293b;
  padding: 0.15em 0.4em;
  border-radius: 4px;
  font-size: 0.88em;
  color: #fbbf24;
}

:deep(.md-body pre) {
  background: #020617;
  border: 1px solid #334155;
  border-radius: 8px;
  padding: 12px;
  overflow-x: auto;
  margin: 0.75em 0;
}

:deep(.md-body pre code) {
  background: none;
  padding: 0;
  color: #e2e8f0;
  font-size: 12px;
}

:deep(.md-body strong) {
  color: #f1f5f9;
}

:deep(.md-body blockquote) {
  margin: 0.75em 0;
  padding-left: 12px;
  border-left: 3px solid #4f46e5;
  color: #94a3b8;
}

:deep(.source-link) {
  color: #60a5fa;
  text-decoration: underline;
  word-break: break-all;
}
:deep(.source-link:hover) {
  color: #93c5fd;
}

/* —— 输入区（固定在对话区底部，不随消息长度被顶出视口） —— */
.composer {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 16px 28px 24px;
  border-top: 1px solid #1e293b;
  background: rgba(2, 6, 23, 0.92);
  backdrop-filter: blur(8px);
}

.composer-row {
  display: flex;
  align-items: flex-end;
  gap: 12px;
}

.composer-options {
  display: flex;
  align-items: center;
  padding-left: 4px;
}

.rag-toggle-label {
  font-size: 12px;
  color: #94a3b8;
}

.composer-input {
  flex: 1;
}

:deep(.composer-input .el-textarea__inner) {
  background: #0f172a !important;
  border: 1px solid #334155 !important;
  border-radius: 12px !important;
  color: #f1f5f9 !important;
  box-shadow: none !important;
  padding: 12px 14px !important;
  font-size: 14px;
  line-height: 1.5;
}

:deep(.composer-input .el-textarea__inner::placeholder) {
  color: #64748b;
}

:deep(.composer-input .el-textarea__inner:focus) {
  border-color: #4f46e5 !important;
  box-shadow: 0 0 0 1px rgba(79, 70, 229, 0.35) !important;
}

.send-btn {
  height: 44px !important;
  padding: 0 22px !important;
  border-radius: 12px !important;
  font-weight: 600 !important;
  flex-shrink: 0;
}

/* ---- 弹窗 checkbox ---- */
.dialog-empty {
  text-align: center;
  color: #64748b;
  padding: 30px 0;
}
.checkbox-group {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.check-item {
  padding: 10px 14px;
  background: rgba(30, 41, 59, 0.3);
  border: 1px solid #1e293b;
  border-radius: 10px;
}
.check-name {
  font-size: 14px;
  color: #e2e8f0;
  font-weight: 500;
}
.check-desc {
  display: block;
  font-size: 12px;
  color: #64748b;
  margin-top: 2px;
}

@media (max-width: 768px) {
  .plan-layout {
    flex-direction: column;
  }

  .history-sidebar {
    width: 100%;
    flex-shrink: 0;
    align-self: stretch;
    height: auto;
    max-height: min(220px, 32vh);
    border-right: none;
    border-bottom: 1px solid #1e293b;
  }
}
</style>
