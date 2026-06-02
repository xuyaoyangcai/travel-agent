<template>
  <section class="auth-container">
    <div class="auth-wrapper">
      <div class="auth-aside">
        <div class="overlay"></div>
        <div class="aside-content">
          <h1 class="brand-logo" @click="router.push('/')">SmartPath</h1>
          <div class="quotes">
            <p class="quote-main">身份定义视角</p>
            <p class="quote-sub">作为管理者或探索者，开启您的专属旅程。</p>
          </div>
        </div>
      </div>

      <div class="auth-main">
        <div class="login-box">
          <header class="login-header">
            <h2>创建账号</h2>
            <p>请选择您的身份并完善资料</p>
          </header>

          <el-form ref="formRef" :model="form" :rules="rules" class="modern-form">
            <div class="form-scroll-area">

              <div class="identity-selector" :class="form.role">
                <div class="avatar-preview-box">
                  <el-avatar :size="70" :src="displayAvatar" class="role-avatar" />
                  <div class="role-badge">{{ form.role === 'admin' ? '系统管理' : '探索用户' }}</div>
                </div>

                <div class="role-radio-group">
                  <label class="section-label">选择身份</label>
                  <div class="custom-radio-group">
                    <div
                        class="radio-item"
                        :class="{ active: form.role === 'user' }"
                        @click="form.role = 'user'"
                    >
                      <el-icon><User /></el-icon> <span>普通用户</span>
                    </div>
                    <div
                        class="radio-item"
                        :class="{ active: form.role === 'admin' }"
                        @click="form.role = 'admin'"
                    >
                      <el-icon><Operation /></el-icon> <span>管理员</span>
                    </div>
                  </div>
                </div>
              </div>

              <div class="input-group">
                <label>用户名</label>
                <el-input v-model="form.username" placeholder="建议使用英文" :prefix-icon="UserIcon" />
              </div>

              <div class="input-group">
                <label>密码</label>
                <el-input v-model="form.password" type="password" show-password placeholder="不少于6位" :prefix-icon="Lock" />
              </div>

              <div class="input-group">
                <label>姓名</label>
                <el-input v-model="form.name" placeholder="资料显示的称呼" :prefix-icon="EditPen" />
              </div>

              <div class="form-row">
                <el-form-item class="input-group half" prop="telephone">
                  <label>手机号</label>
                  <el-input v-model="form.telephone" placeholder="手机号" />
                </el-form-item>
              </div>

              <div class="form-row">
                <el-form-item class="input-group half" prop="email">
                  <label>邮箱</label>
                  <el-input v-model="form.email" placeholder="邮箱" />
                </el-form-item>
              </div>


              <div class="input-group">
                <label>所在地</label>
                <el-input v-model="form.location" placeholder="所在城市" :prefix-icon="Location" />
              </div>


            </div>

            <el-button type="primary" class="login-btn" :loading="loading" @click="handleRegister">
              立即注册
            </el-button>

            <div class="register-guide">
              已经有账号？<span @click="router.push('/login')">直接登录</span>
            </div>
          </el-form>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup>
import { reactive, ref, computed } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { User as UserIcon, Lock, EditPen, Location, Operation, User } from '@element-plus/icons-vue';
import { registerAccount } from '../api/account';

const router = useRouter();
const loading = ref(false);
const formRef = ref();

const form = reactive({
  username: '',
  password: '',
  name: '',
  avatar: '',
  role: 'user', // user 或 admin
  telephone: '',
  email: '',
  location: ''
});

// 核心逻辑：根据身份动态计算默认头像
const displayAvatar = computed(() => {
  if (form.avatar) return form.avatar;

  const seed = form.username || 'default';
  // 管理员使用像素艺术风格(更硬朗)，普通用户使用抽象风格(更亲和)
  return form.role === 'admin'
      ? `https://api.dicebear.com/7.x/pixel-art/svg?seed=${seed}&backgroundColor=b6e3f4`
      : `https://api.dicebear.com/7.x/notionists/svg?seed=${seed}&backgroundColor=ffdfbf`;
});

const rules = {
  username: [{ required: true, message: '必填', trigger: 'blur' }],
  password: [{ required: true, min: 6, message: '最少6位', trigger: 'blur' }],
  name: [{ required: true, message: '必填', trigger: 'blur' }]
};

async function handleRegister() {
  const valid = await formRef.value.validate().catch(() => false);
  if (!valid) return;

  loading.value = true;
  const submitData = { ...form };
  // 如果没填头像，强制使用计算出的身份头像
  if (!submitData.avatar) {
    submitData.avatar = displayAvatar.value;
  }

  try {
    const res = await registerAccount(submitData);
    if (String(res.code) === '200') {
      ElMessage.success(`注册成功，欢迎加入 SmartPath`);
      router.push('/login');
    } else {
      ElMessage.error(res.msg || '注册失败');
    }
  } finally {
    loading.value = false;
  }
}
</script>

<style scoped>
/* 继承之前的 auth 基础样式，以下为新增和覆盖样式 */

.identity-selector {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 20px;
  border-radius: 16px;
  margin-bottom: 24px;
  transition: all 0.3s ease;
  border: 1px solid #e2e8f0;
}

/* 身份颜色区分 */
.identity-selector.user { background: rgba(79, 70, 229, 0.04); border-color: rgba(79, 70, 229, 0.2); }
.identity-selector.admin { background: rgba(15, 23, 42, 0.04); border-color: rgba(15, 23, 42, 0.2); }

.avatar-preview-box {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.role-avatar {
  border: 3px solid #fff;
  box-shadow: 0 4px 12px rgba(0,0,0,0.1);
  background: #fff;
}

.role-badge {
  position: absolute;
  bottom: -10px;
  background: #111827;
  color: #fff;
  font-size: 10px;
  padding: 2px 8px;
  border-radius: 10px;
  white-space: nowrap;
}

.identity-selector.user .role-badge { background: #4f46e5; }

.role-radio-group { flex: 1; }
.section-label { font-size: 12px; color: #64748b; font-weight: 700; margin-bottom: 8px; display: block; }

.custom-radio-group {
  display: flex;
  gap: 12px;
}

.radio-item {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 10px;
  border-radius: 10px;
  background: #fff;
  border: 1px solid #e2e8f0;
  cursor: pointer;
  font-size: 14px;
  font-weight: 600;
  color: #64748b;
  transition: all 0.2s;
}

.radio-item:hover { border-color: #4f46e5; color: #4f46e5; }

.radio-item.active {
  background: #4f46e5;
  color: #fff;
  border-color: #4f46e5;
  box-shadow: 0 4px 10px rgba(79, 70, 229, 0.3);
}

.identity-selector.admin .radio-item.active {
  background: #1e293b;
  border-color: #1e293b;
  box-shadow: 0 4px 10px rgba(15, 23, 42, 0.3);
}

.form-row { display: flex; gap: 16px; }
.half { flex: 1; }

.form-scroll-area {
  max-height: 440px;
  overflow-y: auto;
  padding-right: 8px;
}
/* 保持你原有的 style，新增/修改以下部分 */

.avatar-selection {
  display: flex;
  align-items: center;
  gap: 20px;
  background: #f8fafc;
  padding: 15px;
  border-radius: 16px;
  margin-bottom: 24px;
  border: 1px dashed #cbd5e1;
}

.avatar-inputs {
  flex: 1;
}

.avatar-inputs label {
  display: block;
  font-size: 13px;
  font-weight: 700;
  color: #475569;
  margin-bottom: 6px;
}

.preview-avatar {
  border: 2px solid #fff;
  box-shadow: 0 4px 12px rgba(0,0,0,0.1);
  background: #fff;
}

.form-scroll-area {
  max-height: 420px;
  overflow-y: auto;
  padding-right: 12px;
  margin-bottom: 20px;
  /* 隐藏滚动条但保留功能 (可选) */
  scrollbar-width: thin;
}
.auth-container {
  height: 100vh;
  width: 100vw;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f3f4f6;
  overflow: hidden;
}

.auth-wrapper {
  display: flex;
  width: 1000px;
  height: 680px;
  background: #fff;
  border-radius: 24px;
  box-shadow: 0 40px 100px -20px rgba(0, 0, 0, 0.15);
  overflow: hidden;
}

.auth-aside {
  flex: 1.2;
  position: relative;
  background: url('https://images.unsplash.com/photo-1469854523086-cc02fe5d8800?auto=format&fit=crop&q=80&w=1000') center/cover;
}

.overlay {
  position: absolute;
  inset: 0;
  background: linear-gradient(225deg, rgba(79, 70, 229, 0.7) 0%, rgba(30, 58, 138, 0.8) 100%);
}

.aside-content {
  position: relative;
  z-index: 2;
  padding: 40px;
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  color: white;
}

.brand-logo { font-size: 24px; font-weight: 800; letter-spacing: 1px; cursor: pointer; }
.quote-main { font-size: 36px; font-weight: 700; margin-bottom: 12px; }
.quote-sub { opacity: 0.8; font-size: 16px; }

.auth-main {
  flex: 1;
  padding: 40px 60px;
  display: flex;
  align-items: center;
}

.login-box { width: 100%; height: 100%; display: flex; flex-direction: column; justify-content: center; }
.login-header h2 { font-size: 28px; font-weight: 700; color: #111827; margin-bottom: 8px; }
.login-header p { color: #6b7280; margin-bottom: 24px; font-size: 14px; }

.form-scroll-area {
  max-height: 420px;
  overflow-y: auto;
  padding-right: 12px;
  margin-bottom: 20px;
}

/* 滚动条美化 */
.form-scroll-area::-webkit-scrollbar { width: 4px; }
.form-scroll-area::-webkit-scrollbar-thumb { background: #e5e7eb; border-radius: 4px; }

.input-group { margin-bottom: 20px; }
.input-group label {
  display: block;
  font-size: 14px;
  font-weight: 600;
  color: #374151;
  margin-bottom: 8px;
}

:deep(.el-input__wrapper) {
  background: #f9fafb !important;
  box-shadow: none !important;
  border: 1px solid #e5e7eb !important;
  border-radius: 12px !important;
  padding: 8px 12px !important;
  transition: all 0.2s;
}

:deep(.el-input__wrapper.is-focus) {
  background: #fff !important;
  border-color: #4f46e5 !important;
  box-shadow: 0 0 0 4px rgba(79, 70, 229, 0.1) !important;
}

.login-btn {
  width: 100%;
  height: 50px !important;
  border-radius: 12px !important;
  background: #4f46e5 !important;
  border: none !important;
  font-size: 16px !important;
  font-weight: 600 !important;
  box-shadow: 0 4px 6px -1px rgba(79, 70, 229, 0.2);
  transition: all 0.3s;
}

.login-btn:hover {
  background: #4338ca !important;
  transform: translateY(-2px);
}

.register-guide {
  margin-top: 20px;
  text-align: center;
  font-size: 14px;
  color: #6b7280;
}

.register-guide span {
  color: #4f46e5;
  font-weight: 600;
  cursor: pointer;
}

@media (max-width: 850px) {
  .auth-aside { display: none; }
  .auth-wrapper { width: 90%; height: auto; }
}
</style>