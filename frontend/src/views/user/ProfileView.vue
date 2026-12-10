<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ElAlert,
  ElCard,
  ElDescriptions,
  ElDescriptionsItem,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElMessage,
  ElTag,
  type FormRules
} from 'element-plus'

import { usersApi } from '@/api/users'
import AppButton from '@/components/common/AppButton.vue'
import AppForm from '@/components/common/AppForm.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import { useAuthStore } from '@/stores/auth'
import type { SelfProfileUpdatePayload, UserProfile } from '@/types/user'

interface ProfileForm {
  realName: string
  phone: string
  education: string
  graduationYear: number | undefined
  skills: string
  jobIntention: string
}

interface PasswordForm {
  oldPassword: string
  newPassword: string
  confirmPassword: string
}

const router = useRouter()
const authStore = useAuthStore()
const profile = ref<UserProfile | null>(null)
const loading = ref(false)
const saving = ref(false)
const passwordSaving = ref(false)
const profileFormRef = ref<InstanceType<typeof AppForm>>()
const passwordFormRef = ref<InstanceType<typeof AppForm>>()

const profileForm = reactive<ProfileForm>(emptyProfileForm())
const profileModel = profileForm as unknown as Record<string, unknown>
const passwordForm = reactive<PasswordForm>({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})
const passwordModel = passwordForm as unknown as Record<string, unknown>

const canEdit = computed(() =>
  authStore.hasPermission('api.user.profile.update')
)
const isStudent = computed(() =>
  profile.value?.roles.some((role) => role.roleCode === 'STUDENT') ?? false
)

const profileRules: FormRules = {
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }]
}

const passwordRules: FormRules = {
  oldPassword: [{ required: true, message: '请输入旧密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 8, max: 72, message: '新密码长度为 8-72 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== passwordForm.newPassword) {
          callback(new Error('两次输入的新密码不一致'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ]
}

async function loadProfile() {
  loading.value = true
  try {
    const result = await usersApi.profile()
    profile.value = result
    Object.assign(profileForm, {
      realName: result.user.realName ?? '',
      phone: result.user.phone ?? '',
      education: result.studentProfile?.education ?? '',
      graduationYear: result.studentProfile?.graduationYear ?? undefined,
      skills: result.studentProfile?.skills ?? '',
      jobIntention: result.studentProfile?.jobIntention ?? ''
    })
  } finally {
    loading.value = false
  }
}

async function saveProfile() {
  if (!canEdit.value) {
    return
  }
  try {
    await profileFormRef.value?.validate()
  } catch {
    return
  }
  const payload: SelfProfileUpdatePayload = {
    realName: profileForm.realName.trim(),
    phone: profileForm.phone.trim() || undefined
  }
  if (isStudent.value) {
    payload.education = profileForm.education.trim() || undefined
    payload.graduationYear = profileForm.graduationYear ?? undefined
    payload.skills = profileForm.skills.trim() || undefined
    payload.jobIntention = profileForm.jobIntention.trim() || undefined
  }
  saving.value = true
  try {
    profile.value = await usersApi.updateProfile(payload)
    await authStore.refreshUser()
    await loadProfile()
    ElMessage.success('个人资料已更新')
  } finally {
    saving.value = false
  }
}

async function changePassword() {
  try {
    await passwordFormRef.value?.validate()
  } catch {
    return
  }
  passwordSaving.value = true
  try {
    await authStore.changePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword
    })
    ElMessage.success('密码修改成功，请重新登录')
    await router.replace({ name: 'login' })
  } finally {
    passwordSaving.value = false
  }
}

function emptyProfileForm(): ProfileForm {
  return {
    realName: '',
    phone: '',
    education: '',
    graduationYear: undefined,
    skills: '',
    jobIntention: ''
  }
}

onMounted(loadProfile)
</script>

<template>
  <div v-loading="loading" class="page-shell">
    <AppPageHeader
      title="个人资料"
      description="查看账号、角色和学生档案，仅维护后端允许自助修改的字段"
    />

    <ElAlert
      v-if="authStore.user?.mustChangePassword"
      title="当前账号需要先修改密码"
      description="管理员重置密码后，必须先修改密码才能继续使用其他功能。"
      type="warning"
      :closable="false"
      show-icon
      class="profile-alert"
    />

    <div class="profile-grid">
      <ElCard shadow="never" class="profile-card">
        <template #header>
          <div class="card-title">
            <span>账号信息</span>
            <ElTag type="info">{{ profile?.user.status === 1 ? '启用' : '停用' }}</ElTag>
          </div>
        </template>

        <ElDescriptions v-if="profile" :column="1" border>
          <ElDescriptionsItem label="用户名">{{ profile.user.username }}</ElDescriptionsItem>
          <ElDescriptionsItem label="姓名">{{ profile.user.realName }}</ElDescriptionsItem>
          <ElDescriptionsItem label="邮箱">{{ profile.user.email || '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="邮箱状态">
            {{ profile.user.emailVerifiedAt ? '已验证' : '未验证' }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="角色">
            <div class="tag-list">
              <ElTag
                v-for="role in profile.roles"
                :key="role.roleId"
                type="success"
              >
                {{ role.roleName }}
              </ElTag>
            </div>
          </ElDescriptionsItem>
          <ElDescriptionsItem v-if="isStudent" label="学号">
            {{ profile.studentProfile?.studentNo || '-' }}
          </ElDescriptionsItem>
          <ElDescriptionsItem v-if="isStudent" label="班级 ID">
            {{ profile.studentProfile?.classId ?? '-' }}
          </ElDescriptionsItem>
        </ElDescriptions>
      </ElCard>

      <ElCard shadow="never" class="profile-card">
        <template #header>
          <div class="card-title"><span>资料维护</span></div>
        </template>

        <AppForm
          ref="profileFormRef"
          :model="profileModel"
          :rules="profileRules"
          label-position="top"
          @submit="saveProfile"
        >
          <ElFormItem label="姓名" prop="realName">
            <ElInput v-model="profileForm.realName" :disabled="!canEdit" />
          </ElFormItem>
          <ElFormItem label="手机号" prop="phone">
            <ElInput v-model="profileForm.phone" :disabled="!canEdit" />
          </ElFormItem>

          <template v-if="isStudent">
            <ElFormItem label="学历">
              <ElInput v-model="profileForm.education" :disabled="!canEdit" />
            </ElFormItem>
            <ElFormItem label="毕业年份">
              <ElInputNumber
                v-model="profileForm.graduationYear"
                :min="2000"
                :max="2100"
                :disabled="!canEdit"
                :controls="false"
                style="width: 100%"
              />
            </ElFormItem>
            <ElFormItem label="技能说明">
              <ElInput
                v-model="profileForm.skills"
                type="textarea"
                :rows="3"
                :disabled="!canEdit"
              />
            </ElFormItem>
            <ElFormItem label="求职意向">
              <ElInput
                v-model="profileForm.jobIntention"
                type="textarea"
                :rows="3"
                :disabled="!canEdit"
              />
            </ElFormItem>
          </template>

          <AppButton
            type="primary"
            native-type="submit"
            :loading="saving"
            :disabled="!canEdit"
          >
            保存资料
          </AppButton>
        </AppForm>
      </ElCard>
    </div>

    <ElCard shadow="never" class="password-card">
      <template #header>
        <div class="card-title"><span>修改密码</span></div>
      </template>
      <AppForm
        ref="passwordFormRef"
        :model="passwordModel"
        :rules="passwordRules"
        label-position="top"
        @submit="changePassword"
      >
        <div class="password-grid">
          <ElFormItem label="旧密码" prop="oldPassword">
            <ElInput v-model="passwordForm.oldPassword" type="password" show-password />
          </ElFormItem>
          <ElFormItem label="新密码" prop="newPassword">
            <ElInput v-model="passwordForm.newPassword" type="password" show-password />
          </ElFormItem>
          <ElFormItem label="确认新密码" prop="confirmPassword">
            <ElInput
              v-model="passwordForm.confirmPassword"
              type="password"
              show-password
            />
          </ElFormItem>
        </div>
        <AppButton type="danger" plain native-type="submit" :loading="passwordSaving">
          修改密码并退出
        </AppButton>
      </AppForm>
    </ElCard>
  </div>
</template>

<style scoped>
.profile-alert {
  margin-bottom: 18px;
}

.profile-grid {
  display: grid;
  grid-template-columns: minmax(0, 0.9fr) minmax(0, 1.1fr);
  gap: 18px;
}

.profile-card,
.password-card {
  border: 1px solid var(--app-border);
  border-radius: 10px;
}

.password-card {
  margin-top: 18px;
}

.card-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}

.tag-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.password-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

@media (max-width: 900px) {
  .profile-grid,
  .password-grid {
    grid-template-columns: 1fr;
  }
}
</style>
