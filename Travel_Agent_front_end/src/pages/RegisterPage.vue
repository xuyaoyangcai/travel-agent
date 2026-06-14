<template>
  <section class="auth-container">
    <div class="auth-wrapper">
      <div class="auth-aside">
        <div class="overlay"></div>
        <div class="aside-content">
          <h1 class="brand-logo" @click="router.push('/')">SmartPath</h1>
          <div class="quotes">
            <p class="quote-main">身份定义视角</p>
            <p class="quote-sub">开启您的专属旅程。</p>
          </div>
        </div>
      </div>

      <div class="auth-main">
        <div class="login-box">
          <header class="login-header">
            <h2>创建账号</h2>
            <p>完善以下资料完成注册</p>
          </header>

          <el-form ref="formRef" :model="form" :rules="rules" class="modern-form">
            <div class="form-scroll-area">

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
import { User as UserIcon, Lock, EditPen } from '@element-plus/icons-vue';
import { registerAccount } from '../api/account';

const router = useRouter();
const loading = ref(false);
const formRef = ref();

const selectedProvince = ref('');
const provinceCityMap = {
  '北京': ['东城区', '西城区', '朝阳区', '海淀区', '丰台区', '通州区', '大兴区', '昌平区'],
  '上海': ['黄浦区', '徐汇区', '静安区', '浦东新区', '闵行区', '宝山区', '松江区', '嘉定区'],
  '广东': ['广州', '深圳', '珠海', '东莞', '佛山', '中山', '惠州', '汕头', '湛江'],
  '江苏': ['南京', '苏州', '无锡', '常州', '南通', '扬州', '徐州', '镇江', '盐城'],
  '浙江': ['杭州', '宁波', '温州', '嘉兴', '湖州', '绍兴', '金华', '台州', '舟山'],
  '四川': ['成都', '绵阳', '德阳', '宜宾', '南充', '泸州', '乐山', '达州'],
  '湖北': ['武汉', '宜昌', '襄阳', '荆州', '黄石', '十堰', '孝感', '鄂州'],
  '湖南': ['长沙', '株洲', '湘潭', '衡阳', '岳阳', '常德', '张家界', '郴州'],
  '山东': ['济南', '青岛', '淄博', '烟台', '潍坊', '威海', '临沂', '泰安', '日照'],
  '福建': ['福州', '厦门', '泉州', '漳州', '龙岩', '莆田', '三明', '宁德'],
  '河南': ['郑州', '洛阳', '开封', '南阳', '许昌', '新乡', '安阳', '信阳'],
  '河北': ['石家庄', '唐山', '保定', '邯郸', '廊坊', '秦皇岛', '沧州', '邢台'],
  '陕西': ['西安', '咸阳', '宝鸡', '渭南', '延安', '汉中', '榆林'],
  '辽宁': ['沈阳', '大连', '鞍山', '抚顺', '锦州', '营口', '丹东', '盘锦'],
  '安徽': ['合肥', '芜湖', '蚌埠', '马鞍山', '安庆', '黄山', '滁州', '六安'],
  '江西': ['南昌', '九江', '景德镇', '赣州', '上饶', '宜春', '吉安'],
  '重庆': ['渝中区', '江北区', '南岸区', '沙坪坝区', '九龙坡区', '渝北区', '巴南区'],
  '天津': ['和平区', '河西区', '南开区', '河东区', '河北区', '滨海新区', '武清区'],
  '贵州': ['贵阳', '遵义', '六盘水', '安顺', '毕节', '铜仁'],
  '云南': ['昆明', '大理', '丽江', '曲靖', '玉溪', '西双版纳', '香格里拉'],
  '广西': ['南宁', '桂林', '柳州', '北海', '玉林', '梧州', '防城港'],
  '海南': ['海口', '三亚', '儋州', '琼海', '文昌', '万宁'],
  '黑龙江': ['哈尔滨', '齐齐哈尔', '牡丹江', '大庆', '佳木斯', '鸡西'],
  '吉林': ['长春', '吉林', '延边', '四平', '通化', '白城', '松原'],
  '山西': ['太原', '大同', '长治', '晋中', '临汾', '运城', '忻州'],
  '甘肃': ['兰州', '天水', '敦煌', '嘉峪关', '张掖', '酒泉'],
  '内蒙古': ['呼和浩特', '包头', '鄂尔多斯', '呼伦贝尔', '赤峰', '通辽'],
  '新疆': ['乌鲁木齐', '克拉玛依', '喀什', '伊犁', '吐鲁番', '库尔勒'],
  '西藏': ['拉萨', '日喀则', '林芝', '山南', '那曲'],
  '宁夏': ['银川', '石嘴山', '吴忠', '固原', '中卫'],
  '青海': ['西宁', '海东', '格尔木', '玉树'],
  '台湾': ['台北', '高雄', '台中', '台南', '新竹', '花莲'],
  '香港': ['中西区', '湾仔区', '东区', '南区', '油尖旺区', '深水埗区'],
  '澳门': ['花地玛堂区', '圣安多尼堂区', '大堂区', '望德堂区', '路氹城']
};
const provinces = Object.keys(provinceCityMap);
const currentCities = computed(() => provinceCityMap[selectedProvince.value] || []);


const form = reactive({
  username: '',
  password: '',
  name: '',
  avatar: '',
  role: 'user',
  telephone: '',
  email: '',
  location: ''
});

const displayAvatar = computed(() => {
  if (form.avatar) return form.avatar;
  const seed = form.username || 'default';
  return `https://api.dicebear.com/7.x/notionists/svg?seed=${seed}&backgroundColor=ffdfbf`;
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
  if (!submitData.avatar) {
    submitData.avatar = displayAvatar.value;
  }

  try {
    const res = await registerAccount(submitData);
    if (String(res.code) === '200') {
      ElMessage.success('注册成功，欢迎加入 SmartPath');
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
  padding-right: 8px;
  margin-bottom: 20px;
  scrollbar-width: thin;
}

.form-scroll-area::-webkit-scrollbar { width: 4px; }
.form-scroll-area::-webkit-scrollbar-thumb { background: #e5e7eb; border-radius: 4px; }

.form-row { display: flex; gap: 16px; }
.location-row { display: flex; gap: 12px; }
.location-half { flex: 1; }

.custom-select { position: relative; }
.native-select {
  width: 100%;
  height: 40px;
  padding: 0 32px 0 12px;
  background: #f9fafb;
  color: #374151;
  border: 1px solid #e5e7eb;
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
  width: 0; height: 0;
  border-left: 5px solid transparent;
  border-right: 5px solid transparent;
  border-top: 6px solid #9ca3af;
  pointer-events: none;
}
.half { flex: 1; }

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
