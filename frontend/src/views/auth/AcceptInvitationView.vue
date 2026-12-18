<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

import { usersApi } from '@/api/users'
import AppButton from '@/components/common/AppButton.vue'
import AuthShell from '@/views/auth/components/AuthShell.vue'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const accepted = ref(false)
const form = reactive({
  token: typeof route.query.token === 'string' ? route.query.token : '',
  newPassword: '',
  confirmPassword: ''
})

async function submit() {
  if (!form.token.trim()) {
    ElMessage.warning('请输入邀请令牌')
    return
  }
  if (form.newPassword.length < 8) {
    ElMessage.warning('密码至少 8 位')
    return
  }
  if (form.newPassword !== form.confirmPassword) {
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  loading.value = true
  try {
    await usersApi.acceptInvitation({
      token: form.token.trim(),
      newPassword: form.newPassword
    })
    accepted.value = true
    form.token = ''
    form.newPassword = ''
    form.confirmPassword = ''
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthShell title="接受账号邀请" subtitle="非学生账号由管理员邀请创建，接受后即可使用新密码登录。">
    <el-result v-if="accepted" icon="success" title="邀请已接受" sub-title="账号已启用，请使用新密码登录。">
      <template #extra>
        <AppButton type="primary" @click="router.replace('/login')">前往登录</AppButton>
      </template>
    </el-result>
    <el-form v-else label-position="top" @submit.prevent="submit">
      <el-form-item label="邀请令牌" required>
        <el-input v-model="form.token" type="textarea" :rows="3" maxlength="256" />
      </el-form-item>
      <el-form-item label="设置密码" required>
        <el-input v-model="form.newPassword" type="password" show-password maxlength="72" />
      </el-form-item>
      <el-form-item label="确认密码" required>
        <el-input v-model="form.confirmPassword" type="password" show-password maxlength="72" />
      </el-form-item>
      <AppButton type="primary" native-type="submit" :loading="loading" block>接受邀请并启用账号</AppButton>
    </el-form>
  </AuthShell>
</template>
