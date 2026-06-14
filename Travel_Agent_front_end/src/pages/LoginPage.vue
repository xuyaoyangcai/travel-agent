<template>
  <section class="auth-container">
    <div class="auth-wrapper">
      <div class="auth-aside">
        <div class="overlay"></div>
        <div class="aside-content">
          <h1 class="brand-logo">SmartPath</h1>
          <div class="quotes">
            <p class="quote-main">下一场旅行，从这里开始</p>
            <p class="quote-sub">只需一句话，AI 为你规划整个世界。</p>
          </div>
        </div>
      </div>

      <div class="auth-main">
        <div class="login-box">
          <header class="login-header">
            <h2>登录</h2>
            <p>欢迎回来，请验证您的身份</p>
          </header>

          <el-form :model="form" class="modern-form">
            <div class="input-group">
              <label>用户名</label>
              <el-input
                  v-model="form.username"
                  placeholder="您的账户名"
                  :prefix-icon="User"
              />
            </div>

            <div class="input-group">
              <label>密码</label>
              <el-input
                  v-model="form.password"
                  type="password"
                  show-password
                  placeholder="请输入密码"
                  :prefix-icon="Lock"
              />
            </div>

            <div class="form-options">
              <el-checkbox label="记住我" />
              <el-button link class="forgot-pwd" @click="handleForgotPwd">忘记密码？</el-button>
            </div>

            <el-button
                type="primary"
                class="login-btn"
                :loading="loading"
                @click="handleLogin"
            >
              登 录
            </el-button>

            <div class="register-guide">
              还没有账号？<span @click="router.push('/register')">立即注册</span>
            </div>
          </el-form>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup>
import { reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus'; // 引入消息提示
import { User, Lock } from '@element-plus/icons-vue';
// 假设您的 api 文件路径如下，请根据实际情况调整
import { loginAccount } from '../api/account';

const router = useRouter();
const loading = ref(false);
const form = reactive({
  username: '',
  password: ''
});

const handleForgotPwd = () => {
  ElMessage.info('当前版本暂未开放密码找回，请联系管理员');
};

const handleLogin = async () => {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入用户名和密码');
    return;
  }

  loading.value = true;
  try {
    const res = await loginAccount(form);

    // API doc 格式：res.data = { token, userInfo: { id, username, name, avatar } }
    if (String(res.code) === '200') {
      const data = res.data;
      const token = data?.token;
      const userInfo = data?.userInfo;

      if (token) {
        localStorage.setItem('token', token);
        localStorage.setItem('username', userInfo?.username || form.username);
        if (userInfo?.name) localStorage.setItem('name', userInfo.name);

        window.dispatchEvent(new Event('login-status-changed'));

        ElMessage.success('登录成功');
        router.push('/');
      } else {
        ElMessage.error('登录响应异常：未获取到有效Token');
      }
    } else {
      ElMessage.error(res.msg || '登录失败');
    }
  } catch (error) {
    console.error('Login Error:', error);
    ElMessage.error('系统响应解析失败');
  } finally {
    loading.value = false;
  }
};
</script>

<style scoped>
/* 容器全屏铺满 */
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

/* 左侧意境区 */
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

.brand-logo { font-size: 24px; font-weight: 800; letter-spacing: 1px; }
.quote-main { font-size: 36px; font-weight: 700; margin-bottom: 12px; }
.quote-sub { opacity: 0.8; font-size: 16px; }

/* 右侧表单区 */
.auth-main {
  flex: 1;
  padding: 60px;
  display: flex;
  align-items: center;
}

.login-box { width: 100%; }

.login-header h2 { font-size: 28px; font-weight: 700; color: #111827; margin-bottom: 8px; }
.login-header p { color: #6b7280; margin-bottom: 32px; font-size: 14px; }

/* 现代感表单控件 */
.input-group { margin-bottom: 24px; }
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

.form-options {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 30px;
}

.forgot-pwd { font-size: 13px; color: #6b7280 !important; }

/* 登录按钮 */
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
  box-shadow: 0 10px 15px -3px rgba(79, 70, 229, 0.3);
}

.register-guide {
  margin-top: 24px;
  text-align: center;
  font-size: 14px;
  color: #6b7280;
}

.register-guide span {
  color: #4f46e5;
  font-weight: 600;
  cursor: pointer;
}

/* 适配移动端 */
@media (max-width: 850px) {
  .auth-aside { display: none; }
  .auth-wrapper { width: 90%; height: auto; }
}
</style>