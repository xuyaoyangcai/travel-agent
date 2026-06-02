<template>
  <div class="profile-container">
    <aside class="profile-aside" :class="form.role">
      <div class="user-preview">
        <div class="avatar-wrapper">
          <el-avatar :size="90" :src="form.avatar" class="large-avatar">
            {{ form.name ? form.name.charAt(0).toUpperCase() : 'U' }}
          </el-avatar>
          <div class="role-badge" :class="form.role">
            {{ form.role === 'admin' ? '系统管理员' : '探索用户' }}
          </div>
        </div>
        <h3 class="preview-name">{{ form.name || '未设置姓名' }}</h3>
        <p class="preview-username">@{{ form.username }}</p>
      </div>

      <nav class="aside-menu">
        <div class="menu-item active">
          <el-icon><User /></el-icon> 账号设置
        </div>
<!--        <div class="menu-item" @click="ElMessage.info('功能开发中...')">-->
<!--          <el-icon><Calendar /></el-icon> 旅行行程-->
<!--        </div>-->
      </nav>
    </aside>

    <main class="profile-main">
      <div class="glass-card">
        <header class="card-header">
          <div class="title-group">
            <h2>基本资料</h2>
            <p>管理您的个人信息及联系方式</p>
          </div>
          <el-button class="refresh-btn" circle @click="loadProfile">
            <el-icon><Refresh /></el-icon>
          </el-button>
        </header>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="modern-form">
          <div class="form-grid">
            <el-form-item label="用户名" class="grid-item">
              <el-input v-model="form.username" disabled placeholder="账号 ID" />
            </el-form-item>

            <el-form-item label="当前身份" class="grid-item">
              <el-tag :type="form.role === 'admin' ? 'danger' : 'success'" effect="dark" class="role-tag">
                {{ form.role === 'admin' ? '管理员 (Admin)' : '普通用户 (User)' }}
              </el-tag>
            </el-form-item>

            <el-form-item label="真实姓名" class="grid-item">
              <el-input v-model="form.name" placeholder="请输入您的姓名" />
            </el-form-item>

            <el-form-item label="所在地" class="grid-item">
              <el-input v-model="form.location" placeholder="所在城市" />
            </el-form-item>

            <el-form-item label="手机号码" prop="telephone" class="grid-item full-width">
              <el-input v-model="form.telephone" placeholder="11 位手机号" />
            </el-form-item>

            <el-form-item label="电子邮箱" prop="email" class="grid-item full-width">
              <el-input v-model="form.email" placeholder="接收行程单的邮箱" />
            </el-form-item>
          </div>

          <div class="form-footer">
            <el-button
                type="primary"
                class="save-btn"
                :loading="saving"
                @click="saveProfile"
                :class="form.role"
            >
              保存所有更改
            </el-button>
          </div>
        </el-form>
      </div>
    </main>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { User, Calendar, Refresh } from '@element-plus/icons-vue';
import { getAccountDetail, updateAccount } from '../api/account';

const router = useRouter();
const saving = ref(false);
const formRef = ref();
const form = reactive({
  username: '',
  name: '',
  avatar: '',
  role: '', // admin 或 user
  telephone: '',
  email: '',
  location: ''
});

const rules = {
  telephone: [{ pattern: /^1\d{10}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
};

async function loadProfile() {
  const username = localStorage.getItem('username');
  if (!username) {
    ElMessage.warning('请先登录');
    router.push('/login');
    return;
  }
  try {
    const res = await getAccountDetail(username);
    if (String(res.code) === '200' && res.data) {
      Object.assign(form, res.data);
      // 同步到本地，这样导航栏刷新就能看到
      localStorage.setItem('avatar', res.data.avatar);
      localStorage.setItem('role', res.data.role);
      window.dispatchEvent(new Event('login-status-changed')); // 强制导航栏重绘
    } else if (String(res.code) === '401') {
      router.push('/login');
    }
  } catch (e) {
    ElMessage.error('获取信息失败');
  }
}

async function saveProfile() {
  const valid = await formRef.value.validate().catch(() => false);
  if (!valid) return;

  saving.value = true;
  try {
    const { name, avatar, role, telephone, email, location } = form;
    const res = await updateAccount({ name, avatar, role, telephone, email, location });

    if (String(res.code) === '200') {
      ElMessage.success('个人资料已更新');
      // 如果改了名字，更新本地存储以便导航栏同步
      localStorage.setItem('username', form.username);
    } else {
      ElMessage.error(res.msg || '更新失败');
    }
  } finally {
    saving.value = false;
  }
}

onMounted(loadProfile);
</script>

<style scoped>
.profile-container {
  display: flex;
  max-width: 1100px;
  margin: 40px auto;
  gap: 30px;
  padding: 0 20px;
  min-height: 80vh;
}

/* 左侧栏增强 */
.profile-aside {
  width: 280px;
  background: #fff;
  border-radius: 24px;
  padding: 40px 20px;
  box-shadow: 0 10px 40px rgba(0,0,0,0.04);
  display: flex;
  flex-direction: column;
  align-items: center;
  transition: all 0.4s ease;
}

/* 身份背景联动 */
.profile-aside.admin { background: linear-gradient(to bottom, #f8fafc, #ffffff); border-top: 4px solid #1e293b; }
.profile-aside.user { background: linear-gradient(to bottom, #f5f3ff, #ffffff); border-top: 4px solid #4f46e5; }

.avatar-wrapper {
  position: relative;
  margin-bottom: 25px;
}

.large-avatar {
  border: 4px solid #fff;
  box-shadow: 0 8px 24px rgba(0,0,0,0.12);
}

.role-badge {
  position: absolute;
  bottom: -5px;
  left: 50%;
  transform: translateX(-50%);
  padding: 4px 12px;
  border-radius: 20px;
  font-size: 11px;
  font-weight: 800;
  color: white;
  white-space: nowrap;
  box-shadow: 0 4px 10px rgba(0,0,0,0.1);
}

.role-badge.admin { background: #1e293b; }
.role-badge.user { background: #4f46e5; }

.preview-name { font-size: 22px; color: #111827; font-weight: 700; margin-bottom: 4px; }
.preview-username { font-size: 14px; color: #94a3b8; margin-bottom: 30px; }

.aside-menu { width: 100%; margin-top: 10px; }
.menu-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 18px;
  border-radius: 14px;
  cursor: pointer;
  color: #64748b;
  transition: all 0.2s;
  margin-bottom: 8px;
  font-weight: 500;
}

.menu-item:hover { background: #f1f5f9; color: #1e293b; }
.menu-item.active { background: #1e293b; color: white; }
.profile-aside.user .menu-item.active { background: #4f46e5; }

/* 右侧表单区保持玻璃感 */
.glass-card {
  background: white;
  border-radius: 24px;
  padding: 40px;
  box-shadow: 0 10px 40px rgba(0,0,0,0.04);
}

.role-tag {
  height: 40px;
  padding: 0 20px;
  font-weight: 600;
  border-radius: 10px;
  display: flex;
  align-items: center;
}

.form-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 24px; }
.full-width { grid-column: span 2; }

:deep(.el-form-item__label) {
  font-weight: 700 !important;
  color: #1e293b !important;
  font-size: 14px !important;
  margin-bottom: 10px !important;
}

:deep(.el-input__wrapper) {
  background: #f8fafc !important;
  box-shadow: none !important;
  border: 1px solid #e2e8f0 !important;
  border-radius: 12px !important;
  padding: 8px 16px !important;
}

.save-btn {
  padding: 14px 40px !important;
  border-radius: 14px !important;
  font-weight: 700 !important;
  transition: all 0.3s;
}

.save-btn.admin { background: #1e293b !important; border: none !important; }
.save-btn.user { background: #4f46e5 !important; border: none !important; }

.save-btn:hover { transform: translateY(-2px); box-shadow: 0 8px 20px rgba(0,0,0,0.15); }

@media (max-width: 768px) {
  .profile-container { flex-direction: column; }
  .profile-aside { width: 100%; }
  .form-grid { grid-template-columns: 1fr; }
  .full-width { grid-column: span 1; }
}
</style>