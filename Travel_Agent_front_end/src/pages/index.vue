<template>
  <section class="home-page">
    <div class="tech-bg">
      <div class="grid-overlay"></div>
    </div>

    <div class="hero-container">
      <div class="hero-layout">
        <div class="hero-text-content">
          <div class="status-badge">
            <span class="pulse-dot"></span>
            Agent v1.0 Live: 24h 实时规划中
          </div>
          <h1 class="main-title">
            智能旅行规划<br/>
            <span class="highlight">Agent 引擎</span>
          </h1>
          <p class="sub-text">
            基于多维数据源的自主决策系统。输入一段需求，见证 Agent 如何像人类规划师一样
            <span class="code-span">思考 Thought</span>、
            <span class="code-span">行动 Action</span> 并
            <span class="code-span">观测 Observation</span>。
          </p>

          <div class="cta-group">
            <el-button type="primary" class="primary-btn" @click="router.push('/plan')">
              开启规划
              <el-icon><Monitor /></el-icon>
            </el-button>
            <el-button class="secondary-btn" @click="router.push('/evaluation')">
              评测任务
            </el-button>
            <el-button class="secondary-btn" @click="router.push('/dataset')">
              数据集
            </el-button>
          </div>

          <div class="api-capabilities">
            <div class="cap-item"><el-icon><Connection /></el-icon> SSE 流式推送</div>
            <div class="cap-item"><el-icon><Compass /></el-icon> 景点搜索 / 酒店查询 / 天气查询</div>
            <div class="cap-item"><el-icon><Odometer /></el-icon> RAGAS 自动评估</div>
          </div>
        </div>

        <div class="hero-terminal-visual">
          <div class="terminal-window">
            <div class="terminal-header">
              <span class="dot red"></span>
              <span class="dot yellow"></span>
              <span class="dot green"></span>
              <span class="title-text">Agent Reasoning Trace</span>
            </div>
            <div class="terminal-content">
              <div class="log-line thought">
                <span class="tag">Thought:</span> 用户想去上海玩3天，预算3000元。需先查询交通...
              </div>
              <div class="log-line action">
                <span class="tag">Action:</span> call FlightQueryTool(from="北京", to="上海")
              </div>
              <div class="log-line observation">
                <span class="tag">Observation:</span> 找到 5 架航班，最低价格 ￥850.0
              </div>
              <div class="log-line thought">
                <span class="tag">Thought:</span> 交通已确定，下一步调用 HotelQueryTool 寻找 500 元以下酒店...
              </div>
              <div class="cursor">_</div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div class="features-grid">
      <div class="feature-card">
        <div class="icon-box blue"><el-icon><Cpu /></el-icon></div>
        <h3>自主规划引擎</h3>
        <p>通过 /api/agent/plan 发起任务，Agent 自动拆解多级规划目标，完成从交通到住宿的全流程编排。</p>
      </div>

      <div class="feature-card">
        <div class="icon-box green"><el-icon><Tickets /></el-icon></div>
        <h3>推理轨迹追踪</h3>
        <p>完整记录每一个决策步骤（plan_traces）。支持回溯 Agent 的自我修正过程，实现规划链路透明化 。</p>
      </div>

      <div class="feature-card">
        <div class="icon-box orange"><el-icon><DataAnalysis /></el-icon></div>
        <h3>多维评测体系</h3>
        <p>集成 Ragas 忠实度、相关性评分及 LLM Judge 机制。支持大规模测试集（evaluation_datasets）自动跑测。</p>
      </div>
    </div>
  </section>
</template>

<script setup>
import { useRouter } from 'vue-router';
import {
  Monitor, Connection, Compass, Odometer,
  Cpu, Tickets, DataAnalysis
} from '@element-plus/icons-vue';

const router = useRouter();
</script>

<style scoped>
.home-page {
  background-color: #020617;
  color: #f8fafc;
  min-height: 100vh;
  position: relative;
  overflow: hidden;
  padding: 80px 20px;
}

/* 科技感背景 */
.tech-bg {
  position: absolute;
  inset: 0;
  background: radial-gradient(circle at 50% 50%, #1e293b 0%, #020617 100%);
}
.grid-overlay {
  position: absolute;
  inset: 0;
  background-image: linear-gradient(rgba(255,255,255,0.05) 1px, transparent 1px),
  linear-gradient(90deg, rgba(255,255,255,0.05) 1px, transparent 1px);
  background-size: 50px 50px;
  mask-image: radial-gradient(ellipse at center, black, transparent 80%);
}

.hero-container {
  position: relative;
  max-width: 1300px;
  margin: 0 auto;
  z-index: 10;
}

.hero-layout {
  display: flex;
  align-items: center;
  gap: 60px;
  margin-bottom: 100px;
}

/* 左侧文字 */
.hero-text-content { flex: 1; }

.status-badge {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  background: rgba(30, 41, 59, 0.5);
  border: 1px solid rgba(79, 70, 229, 0.3);
  padding: 6px 16px;
  border-radius: 99px;
  font-size: 14px;
  color: #818cf8;
  margin-bottom: 24px;
}

.pulse-dot {
  width: 8px; height: 8px;
  background: #4f46e5;
  border-radius: 50%;
  animation: pulse 2s infinite;
}

@keyframes pulse {
  0% { transform: scale(1); opacity: 1; }
  100% { transform: scale(2.5); opacity: 0; }
}

.main-title {
  font-size: 64px;
  font-weight: 800;
  line-height: 1.1;
  margin-bottom: 24px;
}
.highlight {
  background: linear-gradient(90deg, #6366f1, #a855f7);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
}

.sub-text {
  font-size: 18px;
  color: #94a3b8;
  line-height: 1.6;
  margin-bottom: 40px;
  max-width: 600px;
}

.code-span {
  font-family: monospace;
  background: #1e293b;
  color: #e2e8f0;
  padding: 2px 6px;
  border-radius: 4px;
}

.cta-group {
  display: flex;
  gap: 20px;
  margin-bottom: 50px;
}

.primary-btn {
  height: 54px !important;
  padding: 0 32px !important;
  border-radius: 12px !important;
  background: #4f46e5 !important;
  font-weight: 600 !important;
}

.secondary-btn {
  height: 54px !important;
  padding: 0 32px !important;
  border-radius: 12px !important;
  background: transparent !important;
  border: 1px solid #334155 !important;
  color: #fff !important;
}

.api-capabilities {
  display: flex;
  gap: 30px;
  color: #64748b;
  font-size: 14px;
}
.cap-item { display: flex; align-items: center; gap: 8px; }

/* 右侧终端窗口 */
.hero-terminal-visual {
  flex: 1;
  perspective: 1000px;
}

.terminal-window {
  background: #0f172a;
  border: 1px solid #334155;
  border-radius: 16px;
  box-shadow: 0 25px 50px -12px rgba(0,0,0,0.8);
  transform: rotateY(-10deg) rotateX(5deg);
  overflow: hidden;
}

.terminal-header {
  background: #1e293b;
  padding: 12px 16px;
  display: flex;
  align-items: center;
  gap: 8px;
}
.dot { width: 12px; height: 12px; border-radius: 50%; }
.red { background: #ef4444; }
.yellow { background: #fbbf24; }
.green { background: #10b981; }
.title-text {
  margin-left: 10px;
  font-size: 12px;
  color: #94a3b8;
  font-family: monospace;
}

.terminal-content {
  padding: 24px;
  font-family: 'Fira Code', monospace;
  font-size: 14px;
  height: 320px;
}

.log-line { margin-bottom: 12px; line-height: 1.5; }
.tag { font-weight: bold; margin-right: 8px; }
.thought { color: #818cf8; }
.action { color: #fbbf24; }
.observation { color: #10b981; }

.cursor {
  display: inline-block;
  width: 8px;
  background: #fff;
  animation: blink 1s infinite;
}

@keyframes blink { 50% { opacity: 0; } }

/* 功能卡片区 */
.features-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 30px;
  max-width: 1300px;
  margin: 0 auto;
}

.feature-card {
  background: rgba(30, 41, 59, 0.4);
  border: 1px solid #1e293b;
  padding: 40px;
  border-radius: 24px;
  transition: all 0.3s;
}
.feature-card:hover {
  background: rgba(30, 41, 59, 0.6);
  border-color: #4f46e5;
  transform: translateY(-5px);
}

.icon-box {
  width: 50px; height: 50px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  margin-bottom: 24px;
}
.blue { background: rgba(79, 70, 229, 0.1); color: #818cf8; }
.green { background: rgba(16, 185, 129, 0.1); color: #34d399; }
.orange { background: rgba(251, 191, 36, 0.1); color: #fbbf24; }

.feature-card h3 { font-size: 20px; margin-bottom: 16px; color: #fff; }
.feature-card p { font-size: 15px; color: #94a3b8; line-height: 1.6; }

@media (max-width: 1100px) {
  .hero-layout { flex-direction: column; text-align: center; }
  .sub-text { margin-left: auto; margin-right: auto; }
  .cta-group { justify-content: center; }
  .api-capabilities { justify-content: center; }
  .features-grid { grid-template-columns: 1fr; }
  .hero-terminal-visual { width: 100%; }
}
</style>