<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ElAlert,
  ElForm,
  ElFormItem,
  ElInput,
  ElLoading,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElPagination,
  ElProgress,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
  ElUpload,
  type UploadFile,
  type UploadUserFile
} from 'element-plus'

import { resumeApi } from '@/api/resume'
import { usersApi } from '@/api/users'
import AppButton from '@/components/common/AppButton.vue'
import AppDialog from '@/components/common/AppDialog.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppSearch from '@/components/common/AppSearch.vue'
import AppStatusTag from '@/components/common/AppStatusTag.vue'
import { useAuthStore } from '@/stores/auth'
import {
  RESUME_PARSE_STATUS_OPTIONS,
  RESUME_STATUS_OPTIONS,
  type ResumeListItem
} from '@/types/resume'
import type { UserListItem } from '@/types/user'
import {
  chunkPhaseText,
  uploadFileInChunks,
  type ChunkUploadProgress
} from '@/utils/chunkUpload'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const canUpload = computed(() => authStore.hasPermission('button.resume.upload'))
const canParse = computed(() => authStore.hasPermission('button.resume.parse'))
const canDelete = computed(() => authStore.hasPermission('button.resume.delete'))
const isStudent = computed(() => authStore.hasRole('STUDENT'))

/** 辅导员 / 院系管理员进入时通过 ?studentId= 指定学生，后端按数据范围校验 */
function parseStudentId(value: unknown) {
  const parsed = Number(value)
  return Number.isFinite(parsed) && parsed > 0 ? parsed : undefined
}

const studentId = ref<number | undefined>(parseStudentId(route.query.studentId))
const needStudent = computed(() => !isStudent.value && !studentId.value)

/** 学生下拉：辅导员 / 院系管理员按数据范围搜索学生后查看其简历 */
const studentOptions = ref<UserListItem[]>([])
const studentLoading = ref(false)

async function loadStudentOptions(keyword = '') {
  if (isStudent.value) {
    return
  }
  studentLoading.value = true
  try {
    const result = await usersApi.page({
      page: 1,
      size: 20,
      roleCode: 'STUDENT',
      realName: keyword.trim() || undefined
    })
    studentOptions.value = result.records
  } catch {
    studentOptions.value = []
  } finally {
    studentLoading.value = false
  }
}

function handleStudentChange(value: number | undefined) {
  const query: Record<string, string> = {}
  Object.entries(route.query).forEach(([key, item]) => {
    if (typeof item === 'string' && key !== 'studentId') {
      query[key] = item
    }
  })
  if (value) {
    query.studentId = String(value)
  }
  page.value = 1
  void router.replace({ query })
  // v-model 已先更新 studentId，路由 watch 会判定为同一个学生，这里直接触发加载
  void loadResumes()
}

const vLoading = ElLoading.directive

const loading = ref(false)
const resumes = ref<ResumeListItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')

const uploadVisible = ref(false)
const uploading = ref(false)
const uploadTitle = ref('')
const selectedFile = ref<File | null>(null)
const fileList = ref<UploadUserFile[]>([])

/** 分片上传进度（成员2：分片上传 / 断点续传 / 秒传） */
const uploadProgress = ref<ChunkUploadProgress | null>(null)
const progressPercent = computed(() => uploadProgress.value?.percent ?? 0)
const progressText = computed(() =>
  uploadProgress.value ? chunkPhaseText(uploadProgress.value) : ''
)
const isInstantUpload = computed(() => uploadProgress.value?.phase === 'instant')

const parseLoadingId = ref<number | null>(null)

function formatTime(value: string | null) {
  if (!value) {
    return '-'
  }
  return value.replace('T', ' ').slice(0, 16)
}

async function loadResumes() {
  // 辅导员 / 院系管理员必须指定学生，未指定时不做请求，直接提示选择学生
  if (needStudent.value) {
    resumes.value = []
    total.value = 0
    return
  }
  loading.value = true
  try {
    const result = await resumeApi.pageResumes({
      keyword: keyword.value || undefined,
      studentId: studentId.value,
      page: page.value,
      size: size.value
    })
    resumes.value = result.records
    total.value = result.total
  } catch {
    resumes.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  void loadResumes()
}

function handleReset() {
  keyword.value = ''
  page.value = 1
  void loadResumes()
}

function handlePageChange(currentPage: number, pageSize: number) {
  page.value = currentPage
  size.value = pageSize
  void loadResumes()
}

function openUpload() {
  uploadTitle.value = ''
  selectedFile.value = null
  fileList.value = []
  uploadProgress.value = null
  uploadVisible.value = true
}

function handleFileChange(file: UploadFile) {
  selectedFile.value = file.raw ?? null
}

function handleFileRemove() {
  selectedFile.value = null
}

function handleExceed(files: File[]) {
  const latest = files[0]
  if (latest) {
    fileList.value = [{ name: latest.name, raw: latest } as UploadUserFile]
    selectedFile.value = latest
  }
  ElMessage.info('一次只能上传一份简历，已替换为最新选择的文件')
}

async function submitUpload() {
  if (!selectedFile.value) {
    ElMessage.warning('请先选择简历文件')
    return
  }
  uploading.value = true
  uploadProgress.value = null
  try {
    // 1. 分片上传到文件中心：算指纹 → 秒传判定 → 传分片（可续传）→ 合并校验
    const record = await uploadFileInChunks(selectedFile.value, {
      onProgress: (progress) => {
        uploadProgress.value = progress
      }
    })
    if (record.instant) {
      ElMessage.success('秒传命中：该文件之前已上传过，直接复用，未重复保存')
      // 停一下让用户看清“秒传成功”，再继续创建简历记录
      await new Promise((resolve) => setTimeout(resolve, 1200))
    }
    // 2. 用 fileId 创建简历记录（服务端从文件中心复制一份给简历模块用）
    // 秒传时保留“秒传成功”文案给用户看，普通分片上传则推进到最后一步
    if (!record.instant) {
      uploadProgress.value = {
        phase: 'done',
        percent: 100,
        uploadedChunks: uploadProgress.value?.uploadedChunks ?? 0,
        totalChunks: uploadProgress.value?.totalChunks ?? 0,
        skippedChunks: uploadProgress.value?.skippedChunks ?? 0
      }
    }
    const detail = await resumeApi.uploadResumeByFile(record.fileId, uploadTitle.value.trim() || undefined)
    uploadVisible.value = false
    if (detail.parseStatus === 'FAILED') {
      ElMessage.warning(detail.parseMessage || '文件已保存，但自动解析失败，可在详情页重新解析')
    } else {
      ElMessage.success('简历上传并解析成功')
    }
    await loadResumes()
    void router.push(`/resumes/${detail.id}`)
  } catch {
    // 具体错误提示由请求拦截器统一弹出，这里保留进度条方便核对停在哪一步
  } finally {
    uploading.value = false
  }
}

async function handleParse(row: ResumeListItem) {
  parseLoadingId.value = row.id
  try {
    await resumeApi.parseResume(row.id)
    ElMessage.success('简历解析完成，已生成新的结构化版本')
    await loadResumes()
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    parseLoadingId.value = null
  }
}

async function handleDelete(row: ResumeListItem) {
  try {
    await ElMessageBox.confirm(
      `确认删除简历「${row.title}」吗？删除后历史版本与诊断记录将不再展示。`,
      '删除简历',
      { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await resumeApi.deleteResume(row.id)
    ElMessage.success('简历已删除')
    await loadResumes()
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

function openDetail(row: ResumeListItem) {
  void router.push(`/resumes/${row.id}`)
}

function openEdit(row: ResumeListItem) {
  void router.push(`/resumes/${row.id}/edit`)
}

onMounted(() => {
  void loadResumes()
  void loadStudentOptions()
})

/** 从学生管理页带 ?studentId= 跳进来时同步筛选并刷新列表 */
watch(
  () => route.query.studentId,
  (value) => {
    const next = parseStudentId(value)
    if (next === studentId.value) {
      return
    }
    studentId.value = next
    page.value = 1
    void loadResumes()
  }
)
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      :title="isStudent ? '智能简历' : '学生简历'"
      :description="
        isStudent
          ? '上传 PDF / Word 简历后自动完成结构化解析，可在线编辑模板并生成 AI 诊断报告。'
          : '在数据范围内只读查看学生简历与诊断报告，不支持编辑和诊断。'
      "
    >
      <template #actions>
        <AppButton v-if="canUpload && isStudent" type="primary" @click="openUpload">上传简历</AppButton>
        <AppButton :loading="loading" @click="loadResumes">刷新列表</AppButton>
      </template>
    </AppPageHeader>

    <AppSearch :loading="loading" @search="handleSearch" @reset="handleReset">
      <el-form-item v-if="!isStudent" label="学生">
        <el-select
          v-model="studentId"
          filterable
          remote
          clearable
          :remote-method="loadStudentOptions"
          :loading="studentLoading"
          placeholder="搜索姓名，选择要查看的学生"
          style="width: 260px"
          @change="handleStudentChange"
        >
          <el-option
            v-for="item in studentOptions"
            :key="item.userId"
            :label="`${item.realName}（${item.username}）`"
            :value="item.userId"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="关键词">
        <el-input v-model="keyword" placeholder="简历标题 / 原文件名" clearable style="width: 240px" />
      </el-form-item>
    </AppSearch>

    <el-alert
      v-if="needStudent"
      type="info"
      show-icon
      :closable="false"
      title="请先选择学生"
      description="辅导员与院系管理员只能查看数据范围内学生的简历，请在上方「学生」下拉中选择要查看的学生。"
      style="margin-bottom: 12px"
    />

    <el-table v-loading="loading" :data="resumes" stripe border>
      <el-table-column prop="title" label="简历标题" min-width="180" />
      <el-table-column prop="fileName" label="原文件" min-width="200" show-overflow-tooltip />
      <el-table-column label="格式" width="80" align="center">
        <template #default="{ row }">
          <el-tag effect="plain" size="small">{{ row.fileType }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="版本" width="80" align="center">
        <template #default="{ row }">v{{ row.latestVersionNo ?? '-' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <AppStatusTag :status="row.status" :options="RESUME_STATUS_OPTIONS" size="small" />
        </template>
      </el-table-column>
      <el-table-column label="解析状态" width="110">
        <template #default="{ row }">
          <AppStatusTag
            v-if="row.parseStatus"
            :status="row.parseStatus"
            :options="RESUME_PARSE_STATUS_OPTIONS"
            size="small"
          />
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="诊断得分" width="100" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.latestScore !== null" type="warning" effect="light" size="small">
            {{ row.latestScore }}
          </el-tag>
          <span v-else>未诊断</span>
        </template>
      </el-table-column>
      <el-table-column label="更新时间" width="150">
        <template #default="{ row }">{{ formatTime(row.updatedAt || row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="220" align="center" fixed="right">
        <template #default="{ row }">
          <AppButton text type="primary" @click="openDetail(row)">详情</AppButton>
          <AppButton
            v-if="canParse && isStudent"
            text
            type="primary"
            :loading="parseLoadingId === row.id"
            @click="handleParse(row)"
          >
            重新解析
          </AppButton>
          <AppButton v-if="isStudent" text type="primary" @click="openEdit(row)">编辑</AppButton>
          <AppButton v-if="canDelete && isStudent" text type="danger" @click="handleDelete(row)">
            删除
          </AppButton>
        </template>
      </el-table-column>
    </el-table>

    <div class="list-pagination">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="size"
        background
        layout="total, sizes, prev, pager, next"
        :total="total"
        :page-sizes="[10, 20, 50]"
        @current-change="handlePageChange"
        @size-change="handlePageChange"
      />
    </div>

    <AppDialog
      v-model="uploadVisible"
      title="上传简历"
      width="560px"
      confirm-text="分片上传并解析"
      :confirm-loading="uploading"
      @confirm="submitUpload"
    >
      <el-form label-width="90px">
        <el-form-item label="简历标题">
          <el-input
            v-model="uploadTitle"
            placeholder="不填写则使用文件名"
            maxlength="100"
            show-word-limit
          />
        </el-form-item>
        <el-form-item label="简历文件">
          <el-upload
            v-model:file-list="fileList"
            drag
            :auto-upload="false"
            :limit="1"
            :disabled="uploading"
            accept=".pdf,.doc,.docx,.txt"
            :on-change="handleFileChange"
            :on-remove="handleFileRemove"
            :on-exceed="handleExceed"
          >
            <div class="upload-hint">
              <p>将简历拖到此处，或点击选择文件</p>
              <p class="upload-hint__sub">
                支持 PDF、DOC、DOCX、TXT，单个文件不超过 10 MB；文件按 5 MB 分片上传，支持秒传与断点续传；
                服务端按文件头校验真实格式，改后缀无法绕过
              </p>
            </div>
          </el-upload>
        </el-form-item>

        <el-form-item v-if="uploadProgress" label="上传进度">
          <div class="chunk-progress">
            <el-progress
              :percentage="progressPercent"
              :status="isInstantUpload ? 'success' : undefined"
              :stroke-width="10"
            />
            <p class="chunk-progress__text" :class="{ 'is-instant': isInstantUpload }">
              {{ progressText }}
            </p>
            <p v-if="uploadProgress.totalChunks > 0" class="chunk-progress__meta">
              分片总数 {{ uploadProgress.totalChunks }} · 已传 {{ uploadProgress.uploadedChunks }}
              <span v-if="uploadProgress.skippedChunks > 0">
                · 断点续传跳过 {{ uploadProgress.skippedChunks }}
              </span>
            </p>
          </div>
        </el-form-item>
      </el-form>
    </AppDialog>
  </div>
</template>

<style scoped>
.list-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}

.upload-hint {
  padding: 12px 0;
  color: #344054;
  font-size: 14px;
}

.upload-hint__sub {
  margin-top: 6px;
  color: var(--app-text-secondary);
  font-size: 12px;
}

.chunk-progress {
  width: 100%;
}

.chunk-progress__text {
  margin-top: 8px;
  color: var(--app-text-secondary);
  font-size: 12px;
  line-height: 1.6;
}

.chunk-progress__text.is-instant {
  color: #079455;
  font-weight: 600;
}

.chunk-progress__meta {
  margin-top: 2px;
  color: #98a2b3;
  font-size: 12px;
}
</style>