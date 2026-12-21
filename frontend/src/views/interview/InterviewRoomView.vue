<!--
  【AI 面试训练模块】面试答题页
  功能：逐题展示题目、保存答案并提交单题评分。
  逻辑：进入时并行加载场次与题目并定位第一道未答题；保存答案后更新进度，评分成功后弹出反馈，最后一题完成可跳转报告页。
-->

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElAlert, ElDialog, ElEmpty, ElInput, ElMessage, ElProgress, ElTag } from 'element-plus'

import { interviewApi } from '@/api/interview'
import AppButton from '@/components/common/AppButton.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppStatusTag from '@/components/common/AppStatusTag.vue'
import {
  INTERVIEW_SCENE_LABELS,
  INTERVIEW_STATUS_OPTIONS,
  type InterviewEvaluation,
  type InterviewQuestion,
  type InterviewSession
} from '@/types/interview'

const route = useRoute()
const router = useRouter()

const sessionId = computed(() => Number(route.params.id))
const loading = ref(false)
const session = ref<InterviewSession | null>(null)
const questions = ref<InterviewQuestion[]>([])
const currentIndex = ref(0)
const answerText = ref('')
const saving = ref(false)
const evaluating = ref(false)
const evaluation = ref<InterviewEvaluation | null>(null)
const dialogVisible = ref(false)

const currentQuestion = computed(() => questions.value[currentIndex.value] ?? null)
const answeredCount = computed(() => questions.value.filter((item) => item.answered).length)
const progress = computed(() =>
  questions.value.length === 0
    ? 0
    : Math.round((answeredCount.value / questions.value.length) * 100)
)
const isLast = computed(() => currentIndex.value === questions.value.length - 1)
const sceneLabel = computed(() =>
  session.value ? INTERVIEW_SCENE_LABELS[session.value.sceneType] : ''
)
const suggestionList = computed(() =>
  (evaluation.value?.suggestions ?? '').split('\n').filter((item) => item.trim().length > 0)
)

async function load() {
  if (!sessionId.value) {
    return
  }
  loading.value = true
  try {
    const [sessionData, questionList] = await Promise.all([
      interviewApi.detail(sessionId.value),
      interviewApi.questions(sessionId.value)
    ])
    session.value = sessionData
    questions.value = questionList
    const firstUnanswered = questionList.findIndex((item) => !item.answered)
    currentIndex.value = firstUnanswered === -1 ? 0 : firstUnanswered
    syncAnswer()
  } finally {
    loading.value = false
  }
}

function syncAnswer() {
  answerText.value = currentQuestion.value?.answerContent ?? ''
}

watch(currentIndex, syncAnswer)

function selectQuestion(index: number) {
  currentIndex.value = index
}

async function submitCurrent() {
  const question = currentQuestion.value
  if (!question) {
    return
  }
  const content = answerText.value.trim()
  if (!content) {
    ElMessage.warning('请先输入回答内容')
    return
  }
  saving.value = true
  try {
    const answer = await interviewApi.submitAnswer(sessionId.value, {
      questionId: question.id,
      answerContent: content
    })
    question.answered = true
    question.answerContent = content
    ElMessage.success('回答已保存，正在生成评分')
    evaluating.value = true
    evaluation.value = await interviewApi.evaluate(sessionId.value, answer.id)
    dialogVisible.value = true
    session.value = await interviewApi.detail(sessionId.value)
  } finally {
    saving.value = false
    evaluating.value = false
  }
}

function goPrev() {
  if (currentIndex.value > 0) {
    currentIndex.value -= 1
  }
}

function goNext() {
  if (isLast.value) {
    ElMessage.info('已到最后一题，全部作答并评分后可查看报告')
    return
  }
  currentIndex.value += 1
}

function goReport() {
  router.push({ name: 'interview-report', params: { id: sessionId.value } })
}

onMounted(load)
</script>

<template>
  <section v-loading="loading">
    <AppPageHeader
      title="面试作答"
      :description="sceneLabel ? `面试场景：${sceneLabel}${session?.position ? ` · 目标岗位：${session.position}` : ''}` : '按顺序作答，每题提交后立即获得三维评分与改进建议。'"
      show-back
      @back="router.push({ name: 'interview-history' })"
    >
      <template #actions>
        <AppStatusTag
          v-if="session"
          :status="session.status"
          :options="INTERVIEW_STATUS_OPTIONS"
        />
        <AppButton v-if="session" type="primary" plain @click="goReport">查看报告</AppButton>
      </template>
    </AppPageHeader>

    <el-alert
      v-if="session?.status === 'FINISHED'"
      title="本次训练已完成，全部题目均已作答并评分，可查看完整报告。"
      type="success"
      :closable="false"
      show-icon
      class="finish-tip"
    />

    <el-empty v-if="!loading && questions.length === 0" description="暂无面试题目" />

    <div v-else class="room-layout">
      <aside class="question-nav">
        <div class="question-nav__title">
          题目进度
          <span>{{ answeredCount }} / {{ questions.length }}</span>
        </div>
        <el-progress :percentage="progress" :stroke-width="8" :show-text="false" />
        <ul class="question-nav__list">
          <li v-for="(question, index) in questions" :key="question.id">
            <button
              type="button"
              class="question-nav__item"
              :class="{
                'is-active': index === currentIndex,
                'is-answered': question.answered
              }"
              @click="selectQuestion(index)"
            >
              <span class="question-nav__index">第 {{ question.questionOrder }} 题</span>
              <el-tag v-if="question.answered" size="small" type="success" effect="plain">已答</el-tag>
              <el-tag v-else size="small" type="info" effect="plain">未答</el-tag>
            </button>
          </li>
        </ul>
      </aside>

      <div v-if="currentQuestion" class="question-main">
        <div class="question-main__head">
          <span class="question-main__order">第 {{ currentQuestion.questionOrder }} 题</span>
          <span class="question-main__count">共 {{ questions.length }} 题</span>
        </div>
        <h2 class="question-main__content">{{ currentQuestion.questionContent }}</h2>

        <el-input
          v-model="answerText"
          type="textarea"
          :rows="10"
          maxlength="5000"
          show-word-limit
          placeholder="请结合具体经历与结果作答，建议使用“首先、其次、最后”的结构。"
          :disabled="session?.status === 'FINISHED'"
        />

        <div class="question-main__actions">
          <AppButton :disabled="currentIndex === 0" @click="goPrev">上一题</AppButton>
          <AppButton @click="goNext">下一题</AppButton>
          <AppButton
            type="primary"
            :loading="saving || evaluating"
            :disabled="saving || evaluating || session?.status === 'FINISHED'"
            @click="submitCurrent"
          >
            提交并评分
          </AppButton>
        </div>
      </div>
    </div>

    <el-dialog v-model="dialogVisible" title="本题评分结果" width="560px">
      <div v-if="evaluation" class="evaluation">
        <div class="evaluation__total">
          <span class="evaluation__score">{{ evaluation.totalScore }}</span>
          <span class="evaluation__unit">/ 100 综合得分</span>
          <el-tag size="small" effect="plain">
            {{ evaluation.sourceType === 'AI' ? 'AI 评分' : '规则评分' }}
          </el-tag>
        </div>

        <div class="evaluation__dimension">
          <span>逻辑性</span>
          <el-progress :percentage="Number(evaluation.logicScore)" :stroke-width="10" />
        </div>
        <div class="evaluation__dimension">
          <span>完整性</span>
          <el-progress :percentage="Number(evaluation.completenessScore)" :stroke-width="10" />
        </div>
        <div class="evaluation__dimension">
          <span>表达力</span>
          <el-progress :percentage="Number(evaluation.expressionScore)" :stroke-width="10" />
        </div>

        <p v-if="evaluation.evaluation" class="evaluation__text">{{ evaluation.evaluation }}</p>

        <ul v-if="suggestionList.length" class="evaluation__suggestions">
          <li v-for="item in suggestionList" :key="item">{{ item }}</li>
        </ul>
      </div>

      <template #footer>
        <AppButton @click="dialogVisible = false">继续作答</AppButton>
        <AppButton type="primary" @click="goReport">查看报告</AppButton>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.finish-tip {
  margin-bottom: 16px;
}

.room-layout {
  display: grid;
  grid-template-columns: 240px minmax(0, 1fr);
  gap: 20px;
}

.question-nav {
  padding: 18px;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background: #fff;
  align-self: start;
}

.question-nav__title {
  display: flex;
  justify-content: space-between;
  margin-bottom: 12px;
  color: #182230;
  font-size: 14px;
  font-weight: 600;
}

.question-nav__title span {
  color: var(--app-text-secondary);
  font-weight: 400;
}

.question-nav__list {
  margin: 16px 0 0;
  padding: 0;
  list-style: none;
}

.question-nav__item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  padding: 10px 12px;
  margin-bottom: 8px;
  border: 1px solid var(--app-border);
  border-radius: 8px;
  background: #fff;
  color: #344054;
  font-size: 13px;
  cursor: pointer;
}

.question-nav__item.is-answered {
  border-color: #b7e4c7;
  background: #f4fbf7;
}

.question-nav__item.is-active {
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
  font-weight: 600;
}

.question-main {
  padding: 24px 26px;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background: #fff;
}

.question-main__head {
  display: flex;
  justify-content: space-between;
  color: var(--app-text-secondary);
  font-size: 13px;
}

.question-main__content {
  margin: 12px 0 20px;
  color: #182230;
  font-size: 18px;
  line-height: 1.6;
}

.question-main__actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 18px;
}

.evaluation__total {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 18px;
}

.evaluation__score {
  color: var(--el-color-primary);
  font-size: 34px;
  font-weight: 700;
}

.evaluation__unit {
  color: var(--app-text-secondary);
  font-size: 13px;
}

.evaluation__dimension {
  display: grid;
  grid-template-columns: 64px minmax(0, 1fr);
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
  font-size: 13px;
}

.evaluation__text {
  margin: 16px 0 8px;
  padding: 12px 14px;
  border-radius: 8px;
  background: #f7f9fc;
  color: #344054;
  font-size: 13px;
  line-height: 1.7;
}

.evaluation__suggestions {
  margin: 0;
  padding-left: 18px;
  color: #344054;
  font-size: 13px;
  line-height: 1.9;
}

@media (max-width: 900px) {
  .room-layout {
    grid-template-columns: 1fr;
  }
}
</style>
