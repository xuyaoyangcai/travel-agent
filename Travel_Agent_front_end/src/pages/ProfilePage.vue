<template>
  <div class="profile-container">
    <aside class="profile-aside" :class="form.role">
      <div class="user-preview">
        <div class="avatar-wrapper" @click="triggerUpload">
          <el-avatar :size="90" :src="form.avatar" class="large-avatar avatar-clickable">
            {{ form.name ? form.name.charAt(0).toUpperCase() : 'U' }}
          </el-avatar>
          <div class="avatar-upload-overlay">
            <el-icon v-if="!uploading"><Camera /></el-icon>
            <el-icon v-else class="is-loading"><Loading /></el-icon>
            <span>{{ uploading ? '上传中' : '换头像' }}</span>
          </div>
          <div class="role-badge" :class="form.role">
            {{ form.role === 'admin' ? '系统管理员' : '探索用户' }}
          </div>
        </div>
        <input ref="fileInput" type="file" accept="image/*" style="display:none" @change="handleAvatarChange" />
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
      <el-button class="profile-back-btn" text @click="router.back()"><el-icon><ArrowLeft /></el-icon> 返回</el-button>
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
              <div class="location-row">
                <div class="custom-select location-half">
                  <select v-model="selectedProvince" class="native-select">
                    <option value="">请选择省/直辖市</option>
                    <option v-for="p in provinces" :key="p" :value="p">{{ p }}</option>
                  </select>
                </div>
                <div class="custom-select location-half">
                  <select v-model="form.location" class="native-select" :disabled="!selectedProvince">
                    <option value="">请选择市/区</option>
                    <option v-for="c in currentCities" :key="c" :value="c">{{ c }}</option>
                  </select>
                </div>
              </div>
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
import { onMounted, reactive, ref, watch, nextTick } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { User, Calendar, Refresh, ArrowLeft, Camera, Loading } from '@element-plus/icons-vue';
import { getAccountDetail, updateAccount, uploadAvatar } from '../api/account';

const router = useRouter();
const saving = ref(false);
const uploading = ref(false);
const formRef = ref();
const fileInput = ref(null);
const selectedProvince = ref('');

const provinceCityMap = {
  '北京': ['东城区','西城区','朝阳区','海淀区','丰台区','通州区','大兴区','昌平区'],
  '上海': ['黄浦区','徐汇区','静安区','浦东新区','闵行区','宝山区','松江区','嘉定区'],
  '广东': ['广州','深圳','珠海','东莞','佛山','中山','惠州','汕头','湛江'],
  '江苏': ['南京','苏州','无锡','常州','南通','扬州','徐州','镇江','盐城'],
  '浙江': ['杭州','宁波','温州','嘉兴','湖州','绍兴','金华','台州','舟山'],
  '四川': ['成都','绵阳','德阳','宜宾','南充','泸州','乐山','达州'],
  '湖北': ['武汉','宜昌','襄阳','荆州','黄石','十堰','孝感','鄂州'],
  '湖南': ['长沙','株洲','湘潭','衡阳','岳阳','常德','张家界','郴州'],
  '山东': ['济南','青岛','淄博','烟台','潍坊','威海','临沂','泰安','日照'],
  '福建': ['福州','厦门','泉州','漳州','龙岩','莆田','三明','宁德'],
  '河南': ['郑州','洛阳','开封','南阳','许昌','新乡','安阳','信阳'],
  '河北': ['石家庄','唐山','保定','邯郸','廊坊','秦皇岛','沧州','邢台'],
  '陕西': ['西安','咸阳','宝鸡','渭南','延安','汉中','榆林'],
  '辽宁': ['沈阳','大连','鞍山','抚顺','锦州','营口','丹东','盘锦'],
  '安徽': ['合肥','芜湖','蚌埠','马鞍山','安庆','黄山','滁州','六安'],
  '江西': ['南昌','九江','景德镇','赣州','上饶','宜春','吉安'],
  '重庆': ['渝中区','江北区','南岸区','沙坪坝区','九龙坡区','渝北区','巴南区'],
  '天津': ['和平区','河西区','南开区','河东区','河北区','滨海新区','武清区'],
  '贵州': ['贵阳','遵义','六盘水','安顺','毕节','铜仁'],
  '云南': ['昆明','大理','丽江','曲靖','玉溪','西双版纳','香格里拉'],
  '广西': ['南宁','桂林','柳州','北海','玉林','梧州','防城港'],
  '海南': ['海口','三亚','儋州','琼海','文昌','万宁'],
  '黑龙江': ['哈尔滨','齐齐哈尔','牡丹江','大庆','佳木斯','鸡西'],
  '吉林': ['长春','吉林','延边','四平','通化','白城','松原'],
  '山西': ['太原','大同','长治','晋中','临汾','运城','忻州'],
  '甘肃': ['兰州','天水','敦煌','嘉峪关','张掖','酒泉'],
  '内蒙古': ['呼和浩特','包头','鄂尔多斯','呼伦贝尔','赤峰','通辽'],
  '新疆': ['乌鲁木齐','克拉玛依','喀什','伊犁','吐鲁番','库尔勒'],
  '西藏': ['拉萨','日喀则','林芝','山南','那曲'],
  '宁夏': ['银川','石嘴山','吴忠','固原','中卫'],
  '青海': ['西宁','海东','格尔木','玉树'],
  '台湾': ['台北','高雄','台中','台南','新竹','花莲'],
  '香港': ['中西区','湾仔区','东区','南区','油尖旺区','深水埗区'],
  '澳门': ['花地玛堂区','圣安多尼堂区','大堂区','望德堂区','路氹城']
};
const provinces = Object.keys(provinceCityMap);
const currentCities = ref([]);

watch(selectedProvince, (prov) => {
  currentCities.value = provinceCityMap[prov] || [];
  form.location = '';
});

function syncProvinceFromLocation(location) {
  if (!location) return;
  for (const [prov, cities] of Object.entries(provinceCityMap)) {
    for (const city of cities) {
      if (location === city || location.includes(city)) {
        selectedProvince.value = prov;
        currentCities.value = cities;
        nextTick(() => { form.location = city; });
        return;
      }
    }
    if (location.includes(prov)) {
      selectedProvince.value = prov;
      return;
    }
  }
}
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
      syncProvinceFromLocation(form.location);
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

function triggerUpload() {
  fileInput.value?.click();
}

async function handleAvatarChange(e) {
  const file = e.target.files?.[0];
  if (!file) return;

  const allowed = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];
  if (!allowed.includes(file.type)) {
    ElMessage.warning('仅支持 JPG / PNG / GIF / WebP 格式');
    return;
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning('图片大小不能超过 5MB');
    return;
  }

  uploading.value = true;
  try {
    const res = await uploadAvatar(file);
    if (String(res.code) === '200' && res.data) {
      form.avatar = res.data;
      ElMessage.success('头像上传成功');
    } else {
      ElMessage.error(res.msg || '上传失败');
    }
  } catch (e) {
    ElMessage.error('上传头像失败，请检查网络');
  } finally {
    uploading.value = false;
    // 清空 input 以便重复选择同一文件
    if (fileInput.value) fileInput.value.value = '';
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
/* Dark-themed profile page — glass-card inherited from dark-patterns.css */

.profile-container {
  display: flex;
  max-width: 1100px;
  margin: 40px auto;
  gap: 30px;
  padding: 0 20px;
  min-height: 80vh;
}

/* ---- Left sidebar ---- */
.profile-aside {
  width: 280px;
  background: rgba(15, 23, 42, 0.75);
  border: 1px solid var(--glass-border);
  border-radius: 24px;
  padding: 40px 20px;
  box-shadow: 0 10px 40px rgba(0,0,0,0.25);
  display: flex;
  flex-direction: column;
  align-items: center;
  backdrop-filter: blur(12px);
  transition: all 0.4s ease;
}

.profile-aside.admin {
  background: linear-gradient(to bottom, rgba(15, 23, 42, 0.9), rgba(30, 41, 59, 0.8));
  border-top: 4px solid #f59e0b;
}
.profile-aside.user {
  background: linear-gradient(to bottom, rgba(15, 23, 42, 0.9), rgba(30, 41, 59, 0.8));
  border-top: 4px solid var(--accent);
}

.avatar-wrapper { position: relative; margin-bottom: 25px; cursor: pointer; }

.large-avatar {
  border: 4px solid var(--glass-border-hover);
  box-shadow: 0 8px 24px rgba(0,0,0,0.4);
  background: linear-gradient(135deg, #6366f1, #a855f7) !important;
  font-weight: bold;
  color: #fff;
  transition: filter 0.3s;
}
.avatar-clickable:hover { filter: brightness(0.7); }

.avatar-upload-overlay {
  position: absolute; top: 0; left: 0; width: 90px; height: 90px;
  border-radius: 50%; display: flex; flex-direction: column;
  align-items: center; justify-content: center; gap: 2px;
  background: rgba(0, 0, 0, 0.5); opacity: 0; transition: opacity 0.3s;
  pointer-events: none; z-index: 2; color: #fff; font-size: 12px;
}
.avatar-wrapper:hover .avatar-upload-overlay { opacity: 1; }

.role-badge {
  position: absolute; bottom: -5px; left: 50%;
  transform: translateX(-50%);
  padding: 4px 12px; border-radius: 20px;
  font-size: 11px; font-weight: 800; color: white;
  white-space: nowrap; box-shadow: 0 4px 10px rgba(0,0,0,0.3);
}
.role-badge.admin { background: #f59e0b; }
.role-badge.user  { background: var(--accent); }

.preview-name { font-size: 22px; color: var(--text-primary); font-weight: 700; margin-bottom: 4px; }
.preview-username { font-size: 14px; color: var(--text-muted); margin-bottom: 30px; }

/* ---- Sidebar menu ---- */
.aside-menu { width: 100%; margin-top: 10px; }
.menu-item {
  display: flex; align-items: center; gap: 12px;
  padding: 14px 18px; border-radius: 14px; cursor: pointer;
  color: var(--text-muted); transition: all 0.2s;
  margin-bottom: 8px; font-weight: 500;
}
.menu-item:hover { background: var(--accent-soft); color: var(--text-primary); }
.menu-item.active { background: var(--accent); color: white; }
.profile-aside.admin .menu-item.active { background: #f59e0b; }

/* ---- Right form area ---- */
/* .glass-card inherited from dark-patterns.css */
.profile-main { flex: 1; min-width: 0; }

.profile-back-btn {
  margin-bottom: 16px;
  color: var(--text-muted);
  font-size: 13px;
}
.profile-back-btn:hover {
  color: var(--text-primary);
}

.card-header {
  display: flex; justify-content: space-between; align-items: flex-start;
  margin-bottom: 28px;
}
.title-group h2 { margin: 0 0 6px; font-size: 20px; font-weight: 700; color: var(--text-primary); }
.title-group p  { margin: 0; font-size: 14px; color: var(--text-muted); }

.refresh-btn {
  border: 1px solid var(--glass-border) !important;
  background: transparent !important; color: var(--text-muted) !important;
  border-radius: 12px !important;
}
.refresh-btn:hover { border-color: var(--accent) !important; color: var(--accent) !important; }

.role-tag {
  height: 40px; padding: 0 20px; font-weight: 600;
  border-radius: 10px; display: flex; align-items: center;
}

.location-row { display: flex; gap: 12px; }
.location-half { flex: 1; }

.custom-select {
  position: relative;
}
.native-select {
  width: 100%;
  height: 40px;
  padding: 0 32px 0 12px;
  background: #0f172a;
  color: #f8fafc;
  border: 1px solid #1e293b;
  border-radius: 12px;
  font-size: 14px;
  appearance: none;
  -webkit-appearance: none;
  cursor: pointer;
  outline: none;
  transition: border-color 0.2s;
}
.native-select:focus { border-color: #4f46e5; }
.native-select:disabled { opacity: 0.4; cursor: not-allowed; }
.custom-select::after {
  content: '';
  position: absolute;
  right: 12px;
  top: 50%;
  transform: translateY(-50%);
  width: 0;
  height: 0;
  border-left: 5px solid transparent;
  border-right: 5px solid transparent;
  border-top: 6px solid #64748b;
  pointer-events: none;
}

.form-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 24px; }
.full-width { grid-column: span 2; }

/* Form item label — dark */
:deep(.el-form-item__label) {
  font-weight: 700 !important;
  color: var(--text-secondary) !important;
  font-size: 14px !important;
  margin-bottom: 10px !important;
}

/* Form inputs — dark */
:deep(.el-input__wrapper) {
  background: var(--app-bg) !important;
  box-shadow: 0 0 0 1px var(--glass-border) inset !important;
  border: none !important;
  border-radius: 12px !important;
  padding: 8px 16px !important;
}
:deep(.el-input__inner) { color: var(--text-primary) !important; }
:deep(.el-input.is-disabled .el-input__wrapper) {
  background: rgba(30, 41, 59, 0.4) !important;
  box-shadow: 0 0 0 1px var(--glass-border) inset !important;
}
:deep(.el-input.is-disabled .el-input__inner) { color: var(--text-subtle) !important; }

.form-footer { margin-top: 32px; display: flex; justify-content: flex-end; }

.save-btn {
  padding: 14px 40px !important; border-radius: 14px !important;
  font-weight: 700 !important; transition: all 0.3s;
}
.save-btn.admin { background: #f59e0b !important; border: none !important; color: #111 !important; }
.save-btn.user  { background: var(--accent) !important; border: none !important; }
.save-btn:hover { transform: translateY(-2px); box-shadow: 0 8px 20px rgba(0,0,0,0.35); }

/* ---- Responsive ---- */
@media (max-width: 768px) {
  .profile-container { flex-direction: column; margin: 20px auto; }
  .profile-aside { width: 100%; }
  .form-grid { grid-template-columns: 1fr; }
  .full-width { grid-column: span 1; }
}
</style>