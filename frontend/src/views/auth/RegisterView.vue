<script setup lang="ts">
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import axios from 'axios'
import {
  ElAlert,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElMessage,
  type FormRules
} from 'element-plus'

import { authApi } from '@/api/auth'
import AppButton from '@/components/common/AppButton.vue'
import AppForm from '@/components/common/AppForm.vue'
import type {
  CaptchaChallenge,
  CaptchaScene,
  CaptchaType,
  RegisterPayload
} from '@/types/auth'
import AuthShell from '@/views/auth/components/AuthShell.vue'
import MathCaptcha from '@/views/auth/components/MathCaptcha.vue'

interface RegisterForm {
  username: string
  password: string
  realName: string
  email: string
  emailCode: string
  phone: string
  studentNo: string
  classId: number | undefined
  education: string
  graduationYear: number | undefined
  skills: string
  jobIntention: string
  registerCaptchaAnswer: string
}

const router = useRouter()
const formRef = ref<InstanceType<typeof AppForm>>()
const form = reactive<RegisterForm>({
  username: '',
  password: '',
  realName: '',
  email: '',
  emailCode: '',
  phone: '',
  studentNo: '',
  classId: undefined,
  education: '',
  graduationYear: undefined,
  skills: '',
  jobIntention: '',
  registerCaptchaAnswer: ''
})
const formModel = form as unknown as Record<string, unknown>

const emailCaptcha = ref<CaptchaChallenge | null>(null)
const registerCaptcha = ref<CaptchaChallenge | null>(null)
const emailCaptchaAnswer = ref('')
const emailCaptchaLoading = ref(false)
const registerCaptchaLoading = ref(false)
const emailCodeLoading = ref(false)
const submitting = ref(false)
const countdown = ref(0)
const emailServiceUnavailable = ref(false)
const emailCodeSent = ref(false)
let countdownTimer: ReturnType<typeof setInterval> | undefined

const rules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9_]{4,50}$/,
      message: '用户名为 4-50 位字母、数字或下划线',
      trigger: 'blur'
    }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, max: 72, message: '密码长度为 8-72 位', trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' }
  ],
  emailCode: [
    { required: true, message: '请输入邮箱验证码', trigger: 'blur' },
    { pattern: /^\d{6}$/, message: '邮箱验证码为 6 位数字', trigger: 'blur' }
  ],
  studentNo: [{ required: true, message: '请输入学号', trigger: 'blur' }],
  classId: [{ required: true, message: '请输入班级 ID', trigger: 'change' }],
  registerCaptchaAnswer: [
    { required: true, message: '请完成注册验证码', trigger: 'change' }
  ]
}

async function loadCaptcha(
  scene: CaptchaScene,
  type: CaptchaType = 'MATH'
): Promise<CaptchaChallenge> {
  return authApi.captcha({ type, scene })
}

async function loadEmailCaptcha() {
  emailCaptchaLoading.value = true
  emailCaptchaAnswer.value = ''
  try {
    emailCaptcha.value = await loadCaptcha('EMAIL_CODE')
  } catch {
    emailCaptcha.value = null
  } finally {
    emailCaptchaLoading.value = false
  }
}

async function loadRegisterCaptcha() {
  registerCaptchaLoading.value = true
  form.registerCaptchaAnswer = ''
  try {
    registerCaptcha.value = await loadCaptcha('REGISTER')
  } catch {
    registerCaptcha.value = null
  } finally {
    registerCaptchaLoading.value = false
  }
}

function startCountdown(seconds: number) {
  countdown.value = seconds
  if (countdownTimer) {
    clearInterval(countdownTimer)
  }
  countdownTimer = setInterval(() => {
    countdown.value = Math.max(0, countdown.value - 1)
    if (countdown.value === 0 && countdownTimer) {
      clearInterval(countdownTimer)
      countdownTimer = undefined
      void loadEmailCaptcha()
    }
  }, 1000)
}

async function sendEmailCode() {
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) {
    ElMessage.warning('请先填写正确邮箱')
    return
  }
  if (!emailCaptcha.value || !emailCaptchaAnswer.value.trim()) {
    ElMessage.warning('请先完成邮箱验证码前置验证')
    return
  }
  emailCodeLoading.value = true
  try {
    const result = await authApi.emailCode({
      email: form.email.trim(),
      purpose: 'REGISTER',
      captchaChallengeId: emailCaptcha.value.challengeId,
      captchaAnswer: emailCaptchaAnswer.value
    })
    emailCodeSent.value = true
    emailServiceUnavailable.value = false
    startCountdown(result.resendAfterSeconds)
    ElMessage.success('邮箱验证码已发送')
  } catch (error) {
    emailCodeSent.value = false
    if (axios.isAxiosError(error) && error.response?.status === 503) {
      emailServiceUnavailable.value = true
    } else {
      await loadEmailCaptcha()
    }
  } finally {
    emailCodeLoading.value = false
  }
}

async function submit() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  if (!registerCaptcha.value) {
    ElMessage.warning('注册验证码未加载')
    return
  }
  if (form.classId === undefined) {
    ElMessage.warning('请输入班级 ID')
    return
  }

  const payload: RegisterPayload = {
    username: form.username.trim(),
    password: form.password,
    realName: form.realName.trim(),
    email: form.email.trim(),
    emailCode: form.emailCode.trim(),
    captchaChallengeId: registerCaptcha.value.challengeId,
    captchaAnswer: form.registerCaptchaAnswer,
    phone: form.phone.trim() || undefined,
    studentNo: form.studentNo.trim(),
    classId: form.classId,
    education: form.education.trim() || undefined,
    graduationYear: form.graduationYear ?? undefined,
    skills: form.skills.trim() || undefined,
    jobIntention: form.jobIntention.trim() || undefined
  }

  submitting.value = true
  try {
    await authApi.register(payload)
    ElMessage.success('注册成功，请登录')
    await router.replace({ name: 'login' })
  } catch {
    await loadRegisterCaptcha()
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadEmailCaptcha(), loadRegisterCaptcha()])
})

onUnmounted(() => {
  if (countdownTimer) {
    clearInterval(countdownTimer)
  }
})
</script>

<template>
  <AuthShell title="学生注册" subtitle="公开注册仅创建学生账号，其他角色由管理员创建">
    <ElAlert
      v-if="emailServiceUnavailable"
      title="邮件发送服务暂不可用，当前无法完成邮箱验证码注册"
      type="warning"
      :closable="false"
      show-icon
      class="register-alert"
    />

    <AppForm
      ref="formRef"
      :model="formModel"
      :rules="rules"
      label-position="top"
      @submit="submit"
    >
      <div class="register-grid">
        <ElFormItem label="用户名" prop="username">
          <ElInput v-model="form.username" placeholder="4-50 位字母、数字或下划线" />
        </ElFormItem>
        <ElFormItem label="姓名" prop="realName">
          <ElInput v-model="form.realName" placeholder="真实姓名" />
        </ElFormItem>
      </div>

      <ElFormItem label="邮箱" prop="email">
        <div class="email-row">
          <ElInput v-model="form.email" placeholder="用于接收注册验证码" />
          <AppButton
            native-type="button"
            :loading="emailCodeLoading"
            :disabled="
              countdown > 0 ||
              emailServiceUnavailable ||
              !emailCaptcha
            "
            @click="sendEmailCode"
          >
            {{ countdown > 0 ? `${countdown}s 后重发` : '发送验证码' }}
          </AppButton>
        </div>
      </ElFormItem>

      <ElFormItem label="邮箱前置验证" required>
        <div class="captcha-row">
          <MathCaptcha
            :image-svg="emailCaptcha?.imageSvg"
            :prompt="emailCaptcha?.prompt"
            :loading="emailCaptchaLoading"
            @refresh="loadEmailCaptcha"
          />
          <ElInput
            v-model="emailCaptchaAnswer"
            placeholder="计算结果"
            maxlength="128"
          />
        </div>
      </ElFormItem>

      <div class="register-grid">
        <ElFormItem label="邮箱验证码" prop="emailCode">
          <ElInput
            v-model="form.emailCode"
            placeholder="6 位数字"
            maxlength="6"
          />
        </ElFormItem>
        <ElFormItem label="手机号" prop="phone">
          <ElInput v-model="form.phone" placeholder="可选" />
        </ElFormItem>
      </div>

      <div class="register-grid">
        <ElFormItem label="学号" prop="studentNo">
          <ElInput v-model="form.studentNo" placeholder="学生学号" />
        </ElFormItem>
        <ElFormItem label="班级 ID" prop="classId">
          <ElInputNumber
            v-model="form.classId"
            :min="1"
            :controls="false"
            placeholder="由管理员提供"
            style="width: 100%"
          />
        </ElFormItem>
      </div>
      <p class="form-hint">当前后端未提供公开班级列表接口，班级 ID 需由管理员提供。</p>

      <div class="register-grid">
        <ElFormItem label="学历" prop="education">
          <ElInput v-model="form.education" placeholder="例如：本科" />
        </ElFormItem>
        <ElFormItem label="毕业年份" prop="graduationYear">
          <ElInputNumber
            v-model="form.graduationYear"
            :min="2000"
            :max="2100"
            :controls="false"
            placeholder="例如：2028"
            style="width: 100%"
          />
        </ElFormItem>
      </div>

      <ElFormItem label="技能说明" prop="skills">
        <ElInput
          v-model="form.skills"
          type="textarea"
          :rows="2"
          maxlength="5000"
          show-word-limit
        />
      </ElFormItem>
      <ElFormItem label="求职意向" prop="jobIntention">
        <ElInput
          v-model="form.jobIntention"
          type="textarea"
          :rows="2"
          maxlength="5000"
          show-word-limit
        />
      </ElFormItem>

      <ElFormItem label="密码" prop="password">
        <ElInput
          v-model="form.password"
          type="password"
          show-password
          autocomplete="new-password"
          placeholder="至少 8 位"
        />
      </ElFormItem>

      <ElFormItem label="注册验证码" prop="registerCaptchaAnswer">
        <div class="captcha-row">
          <MathCaptcha
            :image-svg="registerCaptcha?.imageSvg"
            :prompt="registerCaptcha?.prompt"
            :loading="registerCaptchaLoading"
            @refresh="loadRegisterCaptcha"
          />
          <ElInput
            v-model="form.registerCaptchaAnswer"
            placeholder="计算结果"
            maxlength="128"
          />
        </div>
      </ElFormItem>

      <AppButton
        type="primary"
        native-type="submit"
        block
        :loading="submitting"
        :disabled="emailServiceUnavailable"
      >
        注册学生账号
      </AppButton>
    </AppForm>

    <div class="auth-links">
      <RouterLink to="/login">已有账号，返回登录</RouterLink>
      <span v-if="emailCodeSent">验证码已发送至邮箱</span>
    </div>
  </AuthShell>
</template>

<style scoped>
.register-alert {
  margin-bottom: 16px;
}

.register-grid,
.captcha-row {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.email-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 8px;
  width: 100%;
}

.form-hint {
  margin: -8px 0 14px;
  color: var(--app-text-secondary);
  font-size: 12px;
}

.auth-links {
  display: flex;
  justify-content: space-between;
  margin-top: 18px;
  color: var(--app-primary);
  font-size: 13px;
}

@media (max-width: 520px) {
  .register-grid,
  .captcha-row,
  .email-row {
    grid-template-columns: 1fr;
  }
}
</style>
