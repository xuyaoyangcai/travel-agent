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
          <el-button link class="nav-link-btn" @click="router.push('/login')">登录</el-button>
          <el-button type="primary" class="nav-reg-btn" @click="router.push('/register')">
            免费注册
          </el-button>
        </template>

        <template v-else>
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
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { User, SwitchButton } from '@element-plus/icons-vue';

const router = useRouter();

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
  background: rgba(255, 255, 255, 0.75);
  backdrop-filter: blur(12px) saturate(180%);
  border-bottom: 1px solid rgba(0, 0, 0, 0.05);
}

.nav-bar {
  max-width: 1200px;
  margin: 0 auto;
  height: 48px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

/* Logo 动画 */
.logo-group { position: relative; width: 12px; height: 12px; }
.brand-dot { position: absolute; inset: 0; border-radius: 50%; background: linear-gradient(135deg, #4f46e5, #06b6d4); z-index: 2; }
.brand-dot-pulse {
  position: absolute; inset: 0; border-radius: 50%; background: #4f46e5; opacity: 0.5; z-index: 1;
  animation: pulse 2s infinite;
}

@keyframes pulse {
  0% { transform: scale(1); opacity: 0.5; }
  50% { transform: scale(2.5); opacity: 0; }
  100% { transform: scale(1); opacity: 0; }
}

.brand { display: flex; align-items: center; gap: 12px; cursor: pointer; }
.brand-text { font-size: 20px; font-weight: 800; color: #111827; }
.ai-tag { font-size: 10px; vertical-align: top; background: #4f46e5; color: white; padding: 1px 4px; border-radius: 4px; }

.nav-actions { display: flex; align-items: center; gap: 16px; }

/* 用户信息区 */
.user-info { display: flex; align-items: center; gap: 10px; padding: 4px 8px; border-radius: 20px; transition: all 0.3s; }
.name-box { display: flex; flex-direction: column; }

.user-avatar {
  background: linear-gradient(135deg, #6366f1, #a855f7) !important;
  font-weight: bold;
  border: 2px solid #fff;
  box-shadow: 0 2px 8px rgba(0,0,0,0.1);
}

/* 管理员头像边框色微调 */
.user-info.admin .user-avatar { border-color: #1e293b; }

.user-name { font-size: 14px; font-weight: 600; color: #374151; line-height: 1.2; }

.admin-badge {
  font-size: 10px;
  color: #ef4444;
  font-weight: 700;
  text-transform: uppercase;
}

.icon-btn { border: none !important; background: transparent !important; font-size: 18px !important; color: #6b7280 !important; }
.icon-btn:hover { background: #f3f4f6 !important; color: #4f46e5 !important; }
.logout-hover:hover { color: #ef4444 !important; background: #fef2f2 !important; }

.nav-link-btn { color: #4b5563 !important; font-weight: 500; }
.nav-reg-btn { background: #111827 !important; border: none !important; border-radius: 10px !important; padding: 8px 20px !important; }
</style>