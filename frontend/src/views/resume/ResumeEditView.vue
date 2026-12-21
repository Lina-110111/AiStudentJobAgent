<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ElAlert,
  ElCol,
  ElForm,
  ElFormItem,
  ElInput,
  ElLoading,
  ElMessage,
  ElOption,
  ElRow,
  ElSelect,
  ElTag
} from 'element-plus'

import { resumeApi } from '@/api/resume'
import AppButton from '@/components/common/AppButton.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import {
  emptyBasicInfo,
  emptyEducation,
  emptyExperience,
  emptyProject,
  type ResumeContentPayload,
  type ResumeTemplate
} from '@/types/resume'

const route = useRoute()
const router = useRouter()

const vLoading = ElLoading.directive

const resumeId = computed(() => Number(route.params.id))
const loading = ref(false)
const saving = ref(false)
const templates = ref<ResumeTemplate[]>([])

const form = reactive<ResumeContentPayload>({
  title: '',
  templateCode: 'CLASSIC',
  basic: emptyBasicInfo(),
  education: [],
  experience: [],
  project: [],
  skills: [],
  selfEvaluation: ''
})

const degreeOptions = ['专科', '本科', '硕士', '博士', '其他']

async function loadData() {
  // 编辑页必须带合法简历 id；从菜单或手输占位路径进来时直接回列表，不发无效请求
  if (!Number.isInteger(resumeId.value) || resumeId.value <= 0) {
    ElMessage.warning('请先从「我的简历」列表里选择一份简历再编辑')
    void router.replace('/resumes')
    return
  }
  loading.value = true
  try {
    const [detail, templateList] = await Promise.all([
      resumeApi.getResume(resumeId.value),
      resumeApi.listTemplates()
    ])
    templates.value = templateList
    if (!detail.canEdit) {
      ElMessage.warning('当前账号只能查看该简历，不能在线编辑')
      void router.replace(`/resumes/${resumeId.value}`)
      return
    }
    form.title = detail.title
    form.templateCode = detail.templateCode || 'CLASSIC'
    form.basic = { ...emptyBasicInfo(), ...(detail.content?.basic ?? {}) }
    form.education = detail.content?.education?.map((item) => ({ ...emptyEducation(), ...item })) ?? []
    form.experience = detail.content?.experience?.map((item) => ({ ...emptyExperience(), ...item })) ?? []
    form.project = detail.content?.project?.map((item) => ({ ...emptyProject(), ...item })) ?? []
    form.skills = [...(detail.content?.skills ?? [])]
    form.selfEvaluation = detail.content?.selfEvaluation ?? ''
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    loading.value = false
  }
}

function selectTemplate(code: string) {
  form.templateCode = code
}

function addEducation() {
  form.education.push(emptyEducation())
}

function addExperience() {
  form.experience.push(emptyExperience())
}

function addProject() {
  form.project.push(emptyProject())
}

async function handleSave() {
  if (!form.title.trim()) {
    ElMessage.warning('请填写简历标题')
    return
  }
  saving.value = true
  try {
    const payload: ResumeContentPayload = {
      title: form.title.trim(),
      templateCode: form.templateCode,
      basic: { ...form.basic },
      education: form.education.filter((item) => item.school || item.major),
      experience: form.experience.filter((item) => item.company || item.position),
      project: form.project.filter((item) => item.projectName),
      skills: form.skills.map((item) => item.trim()).filter((item) => item),
      selfEvaluation: form.selfEvaluation
    }
    await resumeApi.updateResume(resumeId.value, payload)
    ElMessage.success('简历已保存为新版本')
    void router.push(`/resumes/${resumeId.value}`)
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    saving.value = false
  }
}

function goBack() {
  void router.push(`/resumes/${resumeId.value}`)
}

onMounted(() => {
  void loadData()
})
</script>

<template>
  <div v-loading="loading" class="page-shell">
    <AppPageHeader
      title="简历在线编辑"
      description="选择模板、补全结构化字段，保存后自动生成新的简历版本，历史版本可在详情页查看。"
      show-back
      @back="goBack"
    >
      <template #actions>
        <AppButton :loading="saving" type="primary" @click="handleSave">保存为新版本</AppButton>
      </template>
    </AppPageHeader>

    <section class="card">
      <h2 class="card__title">简历模板</h2>
      <div class="template-grid">
        <button
          v-for="template in templates"
          :key="template.code"
          type="button"
          class="template-card"
          :class="{ 'template-card--active': form.templateCode === template.code }"
          @click="selectTemplate(template.code)"
        >
          <span class="template-card__bar" :style="{ background: template.accentColor }" />
          <strong>{{ template.name }}</strong>
          <p>{{ template.description }}</p>
          <small>适合：{{ template.suitableFor }}</small>
        </button>
      </div>
    </section>

    <section class="card">
      <h2 class="card__title">基本信息</h2>
      <el-form label-width="90px">
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="简历标题" required>
              <el-input v-model="form.title" maxlength="100" show-word-limit />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="求职意向">
              <el-input v-model="form.basic.jobIntention" maxlength="100" placeholder="如：Java 后端开发实习生" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="姓名">
              <el-input v-model="form.basic.name" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="手机号">
              <el-input v-model="form.basic.phone" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="邮箱">
              <el-input v-model="form.basic.email" maxlength="60" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="所在城市">
              <el-input v-model="form.basic.city" maxlength="30" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </section>

    <section class="card">
      <div class="card__header">
        <h2 class="card__title">教育经历</h2>
        <AppButton size="small" @click="addEducation">新增教育经历</AppButton>
      </div>
      <el-alert
        v-if="!form.education.length"
        type="info"
        :closable="false"
        show-icon
        title="还没有教育经历"
        description="点击右上角「新增教育经历」补充学校、专业与学历。"
      />
      <div v-for="(item, index) in form.education" :key="`edu-${index}`" class="sub-card">
        <div class="sub-card__header">
          <span>教育经历 {{ index + 1 }}</span>
          <AppButton text type="danger" size="small" @click="form.education.splice(index, 1)">
            移除
          </AppButton>
        </div>
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="学校">
              <el-input v-model="item.school" maxlength="60" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="专业">
              <el-input v-model="item.major" maxlength="60" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="8">
            <el-form-item label="学历">
              <el-select v-model="item.degree" placeholder="请选择" clearable style="width: 100%">
                <el-option v-for="degree in degreeOptions" :key="degree" :label="degree" :value="degree" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="8">
            <el-form-item label="开始时间">
              <el-input v-model="item.startDate" placeholder="2023.09" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="8">
            <el-form-item label="结束时间">
              <el-input v-model="item.endDate" placeholder="2027.06" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="补充说明">
              <el-input
                v-model="item.description"
                type="textarea"
                :rows="2"
                maxlength="300"
                show-word-limit
                placeholder="主修课程、绩点、荣誉等"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </div>
    </section>

    <section class="card">
      <div class="card__header">
        <h2 class="card__title">实习 / 工作经历</h2>
        <AppButton size="small" @click="addExperience">新增经历</AppButton>
      </div>
      <el-alert
        v-if="!form.experience.length"
        type="info"
        :closable="false"
        show-icon
        title="还没有实习或工作经历"
        description="科研、社团、兼职都可以写，建议用“做了什么 + 达成什么结果”的结构。"
      />
      <div v-for="(item, index) in form.experience" :key="`exp-${index}`" class="sub-card">
        <div class="sub-card__header">
          <span>经历 {{ index + 1 }}</span>
          <AppButton text type="danger" size="small" @click="form.experience.splice(index, 1)">
            移除
          </AppButton>
        </div>
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="单位名称">
              <el-input v-model="item.company" maxlength="60" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="岗位">
              <el-input v-model="item.position" maxlength="40" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="开始时间">
              <el-input v-model="item.startDate" placeholder="2025.07" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="结束时间">
              <el-input v-model="item.endDate" placeholder="2025.09 或 至今" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="工作内容">
              <el-input
                v-model="item.description"
                type="textarea"
                :rows="3"
                maxlength="600"
                show-word-limit
              />
            </el-form-item>
          </el-col>
        </el-row>
      </div>
    </section>

    <section class="card">
      <div class="card__header">
        <h2 class="card__title">项目经历</h2>
        <AppButton size="small" @click="addProject">新增项目</AppButton>
      </div>
      <el-alert
        v-if="!form.project.length"
        type="info"
        :closable="false"
        show-icon
        title="还没有项目经历"
        description="课程设计、竞赛项目、开源仓库都可以作为项目经历。"
      />
      <div v-for="(item, index) in form.project" :key="`pro-${index}`" class="sub-card">
        <div class="sub-card__header">
          <span>项目 {{ index + 1 }}</span>
          <AppButton text type="danger" size="small" @click="form.project.splice(index, 1)">
            移除
          </AppButton>
        </div>
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="项目名称">
              <el-input v-model="item.projectName" maxlength="60" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="担任角色">
              <el-input v-model="item.role" maxlength="40" placeholder="如：后端负责人" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="开始时间">
              <el-input v-model="item.startDate" placeholder="2025.03" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="结束时间">
              <el-input v-model="item.endDate" placeholder="2025.06" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="项目描述">
              <el-input
                v-model="item.description"
                type="textarea"
                :rows="3"
                maxlength="600"
                show-word-limit
                placeholder="技术方案、个人职责、量化结果"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </div>
    </section>

    <section class="card">
      <h2 class="card__title">技能与自我评价</h2>
      <el-form label-width="90px">
        <el-form-item label="技能标签">
          <el-select
            v-model="form.skills"
            multiple
            filterable
            allow-create
            default-first-option
            placeholder="输入技能后回车，例如 Java"
            style="width: 100%"
          >
            <el-option v-for="skill in form.skills" :key="skill" :label="skill" :value="skill" />
          </el-select>
        </el-form-item>
        <el-form-item label="自我评价">
          <el-input
            v-model="form.selfEvaluation"
            type="textarea"
            :rows="4"
            maxlength="1000"
            show-word-limit
            placeholder="建议 3 到 5 句，说明优势、岗位理解与职业规划"
          />
        </el-form-item>
        <el-form-item>
          <AppButton type="primary" :loading="saving" @click="handleSave">保存为新版本</AppButton>
          <AppButton @click="goBack">取消</AppButton>
          <el-tag v-if="form.templateCode" type="info" effect="plain" size="small" class="template-tag">
            当前模板：{{ templates.find((item) => item.code === form.templateCode)?.name || form.templateCode }}
          </el-tag>
        </el-form-item>
      </el-form>
    </section>
  </div>
</template>

<style scoped>
.page-shell {
  min-height: 240px;
}

.card {
  padding: 20px;
  margin-bottom: 18px;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background: #fff;
}

.card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.card__title {
  margin: 0 0 14px;
  color: #182230;
  font-size: 17px;
}

.card__header .card__title {
  margin-bottom: 0;
}

.template-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 14px;
}

.template-card {
  position: relative;
  padding: 16px 16px 14px;
  text-align: left;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fff;
  cursor: pointer;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.template-card:hover {
  border-color: #9ab6d8;
}

.template-card--active {
  border-color: #1c7ed6;
  box-shadow: 0 0 0 2px rgba(28, 126, 214, 0.12);
}

.template-card__bar {
  display: block;
  width: 100%;
  height: 8px;
  margin-bottom: 10px;
  border-radius: 4px;
}

.template-card strong {
  color: #182230;
  font-size: 15px;
}

.template-card p {
  margin: 8px 0 4px;
  color: #344054;
  font-size: 13px;
  line-height: 1.7;
}

.template-card small {
  color: var(--app-text-secondary);
  font-size: 12px;
}

.sub-card {
  padding: 14px 16px 4px;
  margin-bottom: 14px;
  border: 1px dashed var(--app-border);
  border-radius: 10px;
  background: #fbfdff;
}

.sub-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  color: #344054;
  font-size: 13px;
  font-weight: 600;
}

.template-tag {
  margin-left: auto;
}
</style>