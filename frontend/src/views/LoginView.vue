<template>
  <div class="login-page">
    <section class="login-hero">
      <div class="hero-grid"></div>
      <div class="hero-top">
        <div class="hero-brand">
          <span class="hero-mark">青</span>
          <span class="hero-brand-name">青简</span>
        </div>
        <span class="hero-tag">TEAM DOCS · 私有化</span>
      </div>

      <div class="hero-copy">
        <p class="hero-eyebrow">轻盈地记录，安静地协作</p>
        <h1>把团队的知识，<br />收进一间自己的书房。</h1>
        <p class="hero-desc">
          多人在线文档、版本历史、评论与附件，一个安装包即可私有化部署。数据留在自己的服务器，协作却像执笔一样自然。
        </p>
      </div>

      <div class="hero-visual" aria-hidden="true">
        <div class="paper-card paper-back">
          <span class="paper-label">版本 v6</span>
          <div class="sk-line w-60"></div>
          <div class="sk-line w-90"></div>
          <div class="sk-line w-75"></div>
        </div>
        <div class="paper-card paper-mid">
          <span class="paper-label">评论 · 2</span>
          <div class="sk-comment"><span class="sk-dot"></span><div class="sk-line w-80"></div></div>
          <div class="sk-comment"><span class="sk-dot dot-2"></span><div class="sk-line w-65"></div></div>
          <div class="sk-line w-45 faint"></div>
        </div>
        <div class="paper-card paper-front">
          <span class="paper-label accent">团队空间 / 产品手册</span>
          <div class="sk-title"></div>
          <div class="sk-line w-95"></div>
          <div class="sk-line w-85"></div>
          <div class="sk-line w-70"></div>
          <div class="sk-code">
            <div class="sk-line w-55 light"></div>
            <div class="sk-line w-75 light"></div>
          </div>
        </div>
      </div>

      <div class="hero-foot">
        <span>所见即所得编辑</span>
        <i></i>
        <span>版本回滚</span>
        <i></i>
        <span>空间权限</span>
        <i></i>
        <span>本地附件存储</span>
      </div>
    </section>

    <section class="login-panel">
      <div class="login-card">
        <div class="card-head">
          <span class="card-mark">青</span>
          <div class="card-head-text">
            <h2>登录青简</h2>
            <p>进入团队的文档空间</p>
          </div>
        </div>

        <transition name="fade">
          <div v-if="errorMessage" class="login-error">
            <el-icon><WarningFilled /></el-icon>
            <span>{{ errorMessage }}</span>
          </div>
        </transition>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
          <el-form-item label="用户名" prop="username">
            <el-input
              v-model="form.username"
              size="large"
              placeholder="请输入用户名"
              autocomplete="username"
              clearable
              @keyup.enter="submit"
            >
              <template #prefix>
                <el-icon><User /></el-icon>
              </template>
            </el-input>
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              size="large"
              type="password"
              placeholder="请输入密码"
              show-password
              autocomplete="current-password"
              @keyup.enter="submit"
            >
              <template #prefix>
                <el-icon><Lock /></el-icon>
              </template>
            </el-input>
          </el-form-item>

          <el-button class="submit-btn" type="primary" size="large" :loading="submitting" @click="submit">
            {{ submitting ? '正在登录…' : '进入工作台' }}
          </el-button>
        </el-form>

        <p class="card-tip">
          账号由团队管理员创建。首次部署请使用管理员账号登录，并在「用户管理」中为成员开通账号。
        </p>
      </div>

      <footer class="panel-foot">
        <span>青简 TeamDocs</span>
        <span>数据仅保存在你的服务器</span>
      </footer>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { extractErrorMessage } from '../utils/format'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const formRef = ref()
const submitting = ref(false)
const errorMessage = ref('')
const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

async function submit() {
  if (submitting.value) return
  errorMessage.value = ''
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await auth.login({ username: form.username.trim(), password: form.password })
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/app'
    router.replace(redirect.startsWith('/') ? redirect : '/app')
  } catch (error) {
    errorMessage.value = extractErrorMessage(error, '登录失败，请稍后重试')
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.login-page {
  height: 100%;
  min-height: 640px;
  display: flex;
  background: var(--paper);
}

.login-hero {
  position: relative;
  flex: 1.12;
  min-width: 0;
  padding: 42px 54px 34px;
  display: flex;
  flex-direction: column;
  background: radial-gradient(circle at 18% 12%, #2d444a 0%, transparent 46%), linear-gradient(150deg, #1b2a2f 0%, #1f3237 55%, #17252a 100%);
  color: #eef2ee;
  overflow: hidden;
}

.hero-grid {
  position: absolute;
  inset: 0;
  background-image: linear-gradient(rgba(255, 255, 255, 0.035) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.035) 1px, transparent 1px);
  background-size: 48px 48px;
  mask-image: linear-gradient(to bottom, rgba(0, 0, 0, 0.9), transparent 80%);
  pointer-events: none;
}

.hero-top,
.hero-copy,
.hero-visual,
.hero-foot {
  position: relative;
  z-index: 1;
}

.hero-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.hero-brand {
  display: flex;
  align-items: center;
  gap: 10px;
}

.hero-mark {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: #f7f2e8;
  color: #1b2a2f;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-serif);
  font-weight: 800;
  font-size: 20px;
}

.hero-brand-name {
  font-family: var(--font-serif);
  font-size: 21px;
  font-weight: 700;
  letter-spacing: 0.12em;
}

.hero-tag {
  font-size: 11px;
  letter-spacing: 0.18em;
  color: rgba(238, 242, 238, 0.55);
  border: 1px solid rgba(238, 242, 238, 0.18);
  padding: 4px 10px;
  border-radius: 999px;
}

.hero-copy {
  margin-top: 7vh;
  max-width: 540px;
}

.hero-eyebrow {
  margin: 0 0 14px;
  font-size: 12px;
  letter-spacing: 0.22em;
  color: #e2a488;
}

.hero-copy h1 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: clamp(32px, 3.5vw, 48px);
  line-height: 1.34;
  font-weight: 700;
  letter-spacing: 0.01em;
  color: #fbf9f3;
}

.hero-desc {
  margin: 22px 0 0;
  font-size: 14.5px;
  line-height: 1.9;
  color: rgba(238, 242, 238, 0.68);
  max-width: 470px;
}

.hero-visual {
  position: relative;
  flex: 1;
  min-height: 220px;
  margin-top: 22px;
}

.paper-card {
  position: absolute;
  width: 262px;
  height: 176px;
  border-radius: 12px;
  padding: 16px 18px;
  box-shadow: 0 20px 40px rgba(5, 15, 18, 0.32);
}

.paper-back {
  left: 4%;
  top: 36px;
  background: rgba(244, 241, 233, 0.36);
  border: 1px solid rgba(255, 255, 255, 0.14);
  transform: rotate(-7deg);
}

.paper-mid {
  left: 24%;
  top: 58px;
  background: #e9e2d4;
  transform: rotate(2.5deg);
}

.paper-front {
  left: 46%;
  top: 24px;
  width: 292px;
  height: 196px;
  background: #fbfaf6;
  transform: rotate(-2deg);
}

.paper-label {
  display: inline-block;
  font-size: 10px;
  letter-spacing: 0.08em;
  color: #7b8787;
  background: rgba(27, 42, 47, 0.07);
  border-radius: 4px;
  padding: 2px 7px;
  margin-bottom: 14px;
}

.paper-front .paper-label.accent {
  background: var(--accent-soft);
  color: var(--accent-dark);
}

.sk-line {
  height: 7px;
  border-radius: 4px;
  background: rgba(27, 42, 47, 0.13);
  margin: 9px 0;
}

.paper-back .sk-line,
.paper-mid .sk-line {
  background: rgba(27, 42, 47, 0.16);
}

.sk-line.w-95 { width: 95%; }
.sk-line.w-90 { width: 90%; }
.sk-line.w-85 { width: 85%; }
.sk-line.w-80 { width: 80%; }
.sk-line.w-75 { width: 75%; }
.sk-line.w-70 { width: 70%; }
.sk-line.w-65 { width: 65%; }
.sk-line.w-60 { width: 60%; }
.sk-line.w-55 { width: 55%; }
.sk-line.w-45 { width: 45%; }
.sk-line.faint { opacity: 0.55; }
.sk-line.light { background: rgba(255, 255, 255, 0.32); }

.sk-title {
  height: 12px;
  width: 58%;
  border-radius: 4px;
  background: #24373d;
  margin: 4px 0 14px;
}

.sk-comment {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 10px 0;
}

.sk-comment .sk-line {
  margin: 0;
  flex: 1;
}

.sk-dot {
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: var(--accent);
  flex-shrink: 0;
}

.sk-dot.dot-2 {
  background: #3f7d64;
}

.sk-code {
  background: #223338;
  border-radius: 7px;
  padding: 8px 10px;
  margin-top: 12px;
}

.sk-code .sk-line {
  margin: 6px 0;
  height: 5px;
}

.hero-foot {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 12px;
  color: rgba(238, 242, 238, 0.5);
  flex-wrap: wrap;
}

.hero-foot i {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: rgba(238, 242, 238, 0.35);
}

.login-panel {
  flex: 0.88;
  min-width: 440px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px 36px 26px;
  background:
    radial-gradient(circle at 80% 12%, rgba(197, 103, 67, 0.08), transparent 38%),
    radial-gradient(circle at 12% 90%, rgba(63, 125, 100, 0.07), transparent 40%),
    var(--paper);
}

.login-card {
  width: 100%;
  max-width: 384px;
}

.card-head {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 28px;
}

.card-mark {
  width: 46px;
  height: 46px;
  border-radius: 13px;
  background: var(--ink);
  color: #fbfaf6;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-serif);
  font-weight: 800;
  font-size: 24px;
  box-shadow: 0 8px 18px rgba(27, 42, 47, 0.22);
}

.card-head-text h2 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: 25px;
  font-weight: 700;
  letter-spacing: 0.02em;
}

.card-head-text p {
  margin: 2px 0 0;
  font-size: 13px;
  color: var(--text-3);
}

.login-error {
  display: flex;
  align-items: center;
  gap: 8px;
  background: var(--danger-soft);
  color: var(--danger);
  border: 1px solid rgba(193, 75, 64, 0.22);
  border-radius: 9px;
  padding: 10px 12px;
  font-size: 13px;
  margin-bottom: 16px;
}

.submit-btn {
  width: 100%;
  height: 46px;
  margin-top: 6px;
  font-size: 15px;
  letter-spacing: 0.04em;
  border-radius: 10px;
  box-shadow: 0 10px 22px rgba(197, 103, 67, 0.25);
}

.card-tip {
  margin: 22px 0 0;
  font-size: 12.5px;
  line-height: 1.8;
  color: var(--text-3);
  padding-left: 12px;
  border-left: 2px solid var(--line-strong);
}

.panel-foot {
  margin-top: 44px;
  display: flex;
  gap: 18px;
  font-size: 12px;
  color: var(--text-3);
}

@media (max-width: 980px) {
  .login-hero {
    display: none;
  }

  .login-panel {
    flex: 1;
    min-width: 0;
    padding: 32px 22px;
  }
}
</style>