<!--
  【AI 面试训练模块】面试创建页
  功能：学生选择面试场景、岗位与题目数量，发起一次模拟面试训练。
  逻辑：进入页面加载可选岗位，选岗位自动带出岗位名；提交成功后跳转到答题页，未登录或无 api.interview.create 权限时只展示提示。
-->

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ElAlert,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElOption,
  ElRadioButton,
  ElRadioGroup,
  ElSelect,
  ElSlider,
  type FormInstance,
  type FormRules
} from 'element-plus'

import { interviewApi } from '@/api/interview'
import { jobApi } from '@/api/job'
import AppButton from '@/components/common/AppButton.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import { useAuthStore } from '@/stores/auth'
import { INTERVIEW_SCENE_OPTIONS, type InterviewSceneType } from '@/types/interview'
import type { JobPostItem } from '@/types/job'

const router = useRouter()
const authStore = useAuthStore()

const canCreate = computed(() => authStore.hasPermission('api.interview.create'))

const formRef = ref<FormInstance>()
const creating = ref(false)
const form = reactive({
  sceneType: 'TECH' as InterviewSceneType,
  position: '',
  questionCount: 5,
  jobId: null as number | null
})
const jobs = ref<JobPostItem[]>([])
const jobsLoading = ref(false)

const rules: FormRules = {
  sceneType: [{ required: true, message: '请选择面试场景', trigger: 'change' }]
}

const currentScene = computed(() =>
  INTERVIEW_SCENE_OPTIONS.find((item) => item.value === form.sceneType)
)

function handleJobChange(jobId: number | null) {
  form.position = jobs.value.find((item) => item.id === jobId)?.jobName ?? ''
}

async function loadJobs() {
  jobsLoading.value = true
  try {
    const result = await jobApi.pageJobs({ page: 1, size: 200 })
    jobs.value = result.records
  } catch {
    jobs.value = []
  } finally {
    jobsLoading.value = false
  }
}

async function submit() {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  creating.value = true
  try {
    const session = await interviewApi.create({
      sceneType: form.sceneType,
      position: form.jobId === null ? form.position.trim() || null : null,
      questionCount: form.questionCount,
      jobId: form.jobId
    })
    ElMessage.success('面试训练已创建，开始作答吧')
    await router.push({ name: 'interview-room', params: { id: session.id } })
  } finally {
    creating.value = false
  }
}

onMounted(loadJobs)
</script>

<template>
  <section>
    <AppPageHeader
      title="新建面试训练"
      description="选择面试场景与目标岗位，系统将按场景生成结构化问题，作答后由 AI 给出逻辑性、完整性、表达力三维评分与改进建议。"
    >
      <template #actions>
        <AppButton @click="router.push({ name: 'interview-history' })">历史记录</AppButton>
      </template>
    </AppPageHeader>

    <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" class="create-form">
      <el-form-item label="面试场景" prop="sceneType">
        <el-radio-group v-model="form.sceneType">
          <el-radio-button
            v-for="option in INTERVIEW_SCENE_OPTIONS"
            :key="option.value"
            :value="option.value"
          >
            {{ option.label }}
          </el-radio-button>
        </el-radio-group>
      </el-form-item>

      <el-alert
        v-if="currentScene"
        :title="currentScene.description"
        type="info"
        :closable="false"
        show-icon
        class="scene-tip"
      />

      <el-form-item label="关联岗位">
        <el-select
          v-model="form.jobId"
          filterable
          clearable
          :loading="jobsLoading"
          placeholder="选填，选择已发布岗位；不选则为自主训练"
          style="width: 100%"
          @change="handleJobChange"
        >
          <el-option
            v-for="item in jobs"
            :key="item.id"
            :label="item.companyName ? item.jobName + '｜' + item.companyName : item.jobName"
            :value="item.id"
          />
        </el-select>
      </el-form-item>

      <el-form-item label="目标岗位">
        <el-input
          v-model="form.position"
          maxlength="150"
          show-word-limit
          :disabled="form.jobId !== null"
          placeholder="未关联岗位时可自由填写（可留空）"
        />
      </el-form-item>

      <el-form-item label="题目数量">
        <el-slider v-model="form.questionCount" :min="3" :max="10" :step="1" show-stops />
        <span class="count-tip">共 {{ form.questionCount }} 题，预计用时 {{ form.questionCount * 3 }} 分钟</span>
      </el-form-item>

      <el-form-item>
        <AppButton type="primary" :loading="creating" :disabled="!canCreate" @click="submit">
          开始面试训练
        </AppButton>
      </el-form-item>
    </el-form>
  </section>
</template>

<style scoped>
.create-form {
  max-width: 720px;
  padding: 24px 28px;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background: #fff;
}

.scene-tip {
  margin: 0 0 18px;
}

.count-tip {
  margin-left: 16px;
  color: var(--app-text-secondary);
  font-size: 13px;
}
</style>
