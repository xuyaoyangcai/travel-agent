<template>
  <header class="nav-bar-wrapper">
    <nav class="nav-bar">
      <div class="brand" @click="router.push('/')">
        <div class="logo-group">
          <span class="brand-dot" />
          <span class="brand-dot-pulse" />
        </div>
        <span class="brand-text">SmartPath <span class="ai-tag">AI</span></span>
      </div>

      <div class="nav-actions">
        <template v-if="!isLoggedIn">
          <el-button class="nav-login-btn" @click="router.push('/login')">登录</el-button>
          <el-button type="primary" class="nav-reg-btn" @click="router.push('/register')">
            注册
          </el-button>
        </template>

        <template v-else>
          <div class="nav-links">
            <el-button link class="nav-link-btn" :class="{ active: isActive('/plan') }" @click="router.push('/plan')">规划</el-button>
            <el-button link class="nav-link-btn" :class="{ active: isActive('/conversations') }" @click="router.push('/conversations')">对话</el-button>
            <el-button link class="nav-link-btn" :class="{ active: isActive('/tools') }" @click="router.push('/tools')">工具</el-button>
            <el-button link class="nav-link-btn" :class="{ active: isActive('/skills') }" @click="router.push('/skills')">技能</el-button>
            <el-button link class="nav-link-btn" :class="{ active: isActive('/knowledge') }" @click="router.push('/knowledge')">知识库</el-button>
            <el-button link class="nav-link-btn" :class="{ active: isActive('/datasources') }" @click="router.push('/datasources')">数据源</el-button>
          </div>

          <div class="user-info" :class="userRole">
            <el-avatar
                :size="32"
                :src="userAvatar"
                class="user-avatar"
            >
              {{ displayUsername.charAt(0).toUpperCase() }}
            </el-avatar>
            <div class="name-box">
              <span class="user-name">{{ displayUsername }}</span>
              <span v-if="userRole === 'admin'" class="admin-badge">Admin</span>
            </div>
          </div>

          <el-divider direction="vertical" />

          <el-tooltip content="个人中心" placement="bottom">
            <el-button circle class="icon-btn" @click="router.push('/profile')">
              <el-icon><User /></el-icon>
            </el-button>
          </el-tooltip>

          <el-tooltip content="退出登录" placement="bottom">
            <el-button circle class="icon-btn logout-hover" @click="handleLogout">
              <el-icon><SwitchButton /></el-icon>
            </el-button>
          </el-tooltip>
        </template>
      </div>
    </nav>
  </header>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue';
import { useRouter, useRoute } from 'vue-router';
import { ElMessage } from 'element-plus';
import { User, SwitchButton } from '@element-plus/icons-vue';

const router = useRouter();
const route = useRoute();

function isActive(path) {
  return route.path === path || route.path.startsWith(path + '/');
}

// 刷新开关
const authUpdateKey = ref(0);

// 是否登录
const isLoggedIn = computed(() => {
  authUpdateKey.value;
  return !!localStorage.getItem('token');
});

// 用户名显示
const displayUsername = computed(() => {
  authUpdateKey.value;
  const name = localStorage.getItem('username');
  return (!name || name === 'undefined') ? 'User' : name;
});

// 用户头像显示
const userAvatar = computed(() => {
  authUpdateKey.value;
  // 从 localStorage 获取头像 URL，由于后端登录接口没返，
  // 我们依赖注册时存入或 Profile 页面加载后的数据
  return localStorage.getItem('avatar') || '';
});

// 用户身份逻辑
const userRole = computed(() => {
  authUpdateKey.value;
  return localStorage.getItem('role') || 'user';
});

// 定义更新函数
const refreshAuthStatus = () => {
  authUpdateKey.value++;
};

onMounted(() => {
  window.addEventListener('login-status-changed', refreshAuthStatus);
});

onUnmounted(() => {
  window.removeEventListener('login-status-changed', refreshAuthStatus);
});

async function handleLogout() {
  localStorage.clear(); // 清除所有缓存
  refreshAuthStatus();
  ElMessage.success({ message: '期待您的下次旅行', plain: true });
  await router.push('/login');
}


</script>

<style scoped>
.nav-bar-wrapper {
  position: sticky;
  top: 0;
  z-index: 1000;
  padding: 12px 24px;
  /* Dark glass — matches App.vue background */
  background: rgba(15, 23, 42, 0.78);
  backdrop-filter: blur(14px) saturate(180%);
  -webkit-backdrop-filter: blur(14px) saturate(180%);
  border-bottom: 1px solid #1e293b;
}

.nav-bar {
  max-width: 1200px;
  margin: 0 auto;
  height: 48px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

/* Logo animation */
.logo-group { position: relative; width: 12px; height: 12px; }
.brand-dot {
  position: absolute; inset: 0; border-radius: 50%;
  background: linear-gradient(135deg, #6366f1, #06b6d4); z-index: 2;
}
.brand-dot-pulse {
  position: absolute; inset: 0; border-radius: 50%;
  background: #6366f1; opacity: 0.6; z-index: 1;
  animation: pulse 2s infinite;
}

@keyframes pulse {
  0%   { transform: scale(1);   opacity: 0.6; }
  50%  { transform: scale(2.8); opacity: 0; }
  100% { transform: scale(1);   opacity: 0; }
}

.brand { display: flex; align-items: center; gap: 12px; cursor: pointer; }
.brand-text { font-size: 20px; font-weight: 800; color: #f8fafc; }
.ai-tag {
  font-size: 10px; vertical-align: top;
  background: linear-gradient(135deg, #4f46e5, #06b6d4);
  color: white; padding: 1px 5px; border-radius: 4px;
}

.nav-actions { display: flex; align-items: center; gap: 16px; }

.nav-links { display: flex; align-items: center; gap: 4px; }

/* User info area */
.user-info {
  display: flex; align-items: center; gap: 10px;
  padding: 4px 8px; border-radius: 20px; transition: all 0.3s;
}
.user-info:hover {
  background: rgba(79, 70, 229, 0.08);
}
.name-box { display: flex; flex-direction: column; }

.user-avatar {
  background: linear-gradient(135deg, #6366f1, #a855f7) !important;
  font-weight: bold;
  border: 2px solid #334155;
  box-shadow: 0 0 12px rgba(99, 102, 241, 0.25);
}

/* Admin avatar accent */
.user-info.admin .user-avatar { border-color: #f59e0b; }

.user-name { font-size: 14px; font-weight: 600; color: #e2e8f0; line-height: 1.2; }

.admin-badge {
  font-size: 10px; color: #f59e0b; font-weight: 700; text-transform: uppercase;
}

/* Icon buttons */
.icon-btn {
  border: none !important; background: transparent !important;
  font-size: 18px !important; color: #94a3b8 !important;
  transition: all 0.2s;
}
.icon-btn:hover {
  background: rgba(79, 70, 229, 0.12) !important;
  color: #e2e8f0 !important;
}
.logout-hover:hover {
  color: #ef4444 !important;
  background: rgba(239, 68, 68, 0.12) !important;
}

/* Nav links */
.nav-link-btn {
  color: #94a3b8 !important; font-weight: 500; transition: color 0.2s;
}
.nav-link-btn:hover {
  color: #f8fafc !important;
}
.nav-link-btn.active {
  color: #818cf8 !important;
  background: rgba(79, 70, 229, 0.15) !important;
  border-radius: 6px;
}

/* Login button — outlined */
.nav-login-btn {
  background: transparent !important;
  border: 1px solid #334155 !important;
  border-radius: 10px !important;
  padding: 8px 20px !important;
  color: #cbd5e1 !important;
  font-weight: 500 !important;
  transition: border-color 0.2s, color 0.2s;
}
.nav-login-btn:hover {
  border-color: #4f46e5 !important;
  color: #f8fafc !important;
}

/* Register button — accent */
.nav-reg-btn {
  background: linear-gradient(135deg, #4f46e5, #6366f1) !important;
  border: none !important; border-radius: 10px !important;
  padding: 8px 20px !important; color: #fff !important;
  font-weight: 600 !important;
  box-shadow: 0 2px 12px rgba(79, 70, 229, 0.35);
  transition: box-shadow 0.2s, transform 0.2s;
}
.nav-reg-btn:hover {
  box-shadow: 0 4px 20px rgba(79, 70, 229, 0.5);
  transform: translateY(-1px);
}

/* Vertical divider */
:deep(.el-divider--vertical) {
  border-color: #334155;
}
</style>