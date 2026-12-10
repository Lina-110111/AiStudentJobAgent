<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter, RouterLink } from 'vue-router'
import {
  ElAlert,
  ElFormItem,
  ElInput,
  ElMessage,
  type FormRules
} from 'element-plus'

import { authApi } from '@/api/auth'
import AppButton from '@/components/common/AppButton.vue'
import AppForm from '@/components/common/AppForm.vue'
import { useAuthStore } from '@/stores/auth'
import type {
  CaptchaChallenge,
  CaptchaType
} from '@/types/auth'
import AuthShell from '@/views/auth/components/AuthShell.vue'
import MathCaptcha from '@/views/auth/components/MathCaptcha.vue'
import SequenceCaptcha from '@/views/auth/components/SequenceCaptcha.vue'

interface LoginForm {
  account: string
  password: string
  captchaAnswer: string
}

const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()

const formRef = ref<InstanceType<typeof AppForm>>()
const form = reactive<LoginForm>({
  account: '',
  password: '',
  captchaAnswer: ''
})
const formModel = form as unknown as Record<string, unknown>
const captchaType = ref<CaptchaType>('MATH')
const captcha = ref<CaptchaChallenge | null>(null)
const captchaLoading = ref(false)
const submitting = ref(false)
const errorMessage = ref('')

const rules: FormRules = {
  account: [{ required: true, message: '请输入用户名或邮箱', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  captchaAnswer: [{ required: true, message: '请输入或完成验证码', trigger: 'change' }]
}

const challengeId = computed(() => captcha.value?.challengeId ?? '')

async function loadCaptcha() {
  captchaLoading.value = true
  form.captchaAnswer = ''
  try {
    captcha.value = await authApi.captcha({
      type: captchaType.value,
      scene: 'LOGIN'
    })
  } catch {
    captcha.value = null
  } finally {
    captchaLoading.value = false
  }
}

async function switchCaptchaType() {
  captchaType.value = captchaType.value === 'MATH' ? 'SEQUENCE' : 'MATH'
  await loadCaptcha()
}

async function submit() {
  errorMessage.value = ''
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  if (!challengeId.value) {
    errorMessage.value = '验证码未加载，请刷新验证码'
    return
  }
  submitting.value = true
  try {
    await authStore.login({
      account: form.account.trim(),
      password: form.password,
      captchaChallengeId: challengeId.value,
      captchaAnswer: form.captchaAnswer
    })
    ElMessage.success('登录成功')
    if (authStore.user?.mustChangePassword) {
      await router.replace({ name: 'profile' })
      return
    }
    const redirect =
      typeof route.query.redirect === 'string' &&
      route.query.redirect.startsWith('/') &&
      !route.query.redirect.startsWith('//')
        ? route.query.redirect
        : '/'
    await router.replace(redirect)
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '登录失败'
    await loadCaptcha()
  } finally {
    submitting.value = false
  }
}

onMounted(loadCaptcha)
</script>

<template>
  <AuthShell title="登录" subtitle="使用统一账号进入就业服务系统">
    <ElAlert
      v-if="errorMessage"
      :title="errorMessage"
      type="error"
      :closable="false"
      show-icon
      class="auth-alert"
    />

    <AppForm
      ref="formRef"
      :model="formModel"
      :rules="rules"
      label-position="top"
      @submit="submit"
    >
      <ElFormItem label="账号" prop="account">
        <ElInput
          v-model="form.account"
          autocomplete="username"
          placeholder="用户名或邮箱"
        />
      </ElFormItem>
      <ElFormItem label="密码" prop="password">
        <ElInput
          v-model="form.password"
          type="password"
          show-password
          autocomplete="current-password"
          placeholder="请输入密码"
        />
      </ElFormItem>
      <ElFormItem label="验证码" prop="captchaAnswer">
        <div class="captcha-block">
          <MathCaptcha
            v-if="captchaType === 'MATH'"
            :image-svg="captcha?.imageSvg"
            :prompt="captcha?.prompt"
            :loading="captchaLoading"
            @refresh="loadCaptcha"
          />
          <SequenceCaptcha
            v-else
            :options="captcha?.options ?? []"
            :prompt="captcha?.prompt"
            :loading="captchaLoading"
            @refresh="loadCaptcha"
            @update:answer="form.captchaAnswer = $event"
          />
          <ElInput
            v-if="captchaType === 'MATH'"
            v-model="form.captchaAnswer"
            placeholder="请输入计算结果"
            maxlength="128"
          />
          <AppButton text native-type="button" @click="switchCaptchaType">
            切换为{{ captchaType === 'MATH' ? '图片顺序' : '算术' }}验证
          </AppButton>
        </div>
      </ElFormItem>

      <AppButton
        type="primary"
        native-type="submit"
        block
        :loading="submitting"
      >
        登录
      </AppButton>
    </AppForm>

    <div class="auth-links">
      <RouterLink to="/register">学生注册</RouterLink>
      <RouterLink to="/">返回首页</RouterLink>
    </div>
  </AuthShell>
</template>

<style scoped>
.auth-alert {
  margin-bottom: 16px;
}

.captcha-block {
  display: grid;
  width: 100%;
  gap: 10px;
}

.auth-links {
  display: flex;
  justify-content: space-between;
  margin-top: 18px;
  color: var(--app-primary);
  font-size: 13px;
}
</style>
