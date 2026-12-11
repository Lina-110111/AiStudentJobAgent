<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue'
import {
  ElAlert,
  ElDrawer,
  ElInput,
  ElMessage,
  ElTag
} from 'element-plus'

import { policiesApi } from '@/api/policies'
import AppButton from '@/components/common/AppButton.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppTable, {
  type AppTableColumn
} from '@/components/common/AppTable.vue'
import type {
  PolicyCitation,
  PolicyQaRecord
} from '@/types/policy'

interface ChatMessage {
  id: number
  role: 'user' | 'assistant'
  content: string
  sourceType?: string
  modelName?: string | null
  notice?: string | null
  citations?: PolicyCitation[]
}

const SAMPLE_QUESTIONS = [
  '求职创业补贴的申请条件和材料有哪些',
  '高校毕业生档案如何转递',
  '试用期的期限和工资有什么规定',
  '创业担保贷款最高可以申请多少额度'
]

const messages = ref<ChatMessage[]>([])
const question = ref('')
const conversationId = ref('')
const sending = ref(false)
const chatRef = ref<HTMLDivElement>()

const historyVisible = ref(false)
const historyLoading = ref(false)
const historyRecords = ref<PolicyQaRecord[]>([])
const historyTotal = ref(0)
const historyPage = ref(1)
const historySize = ref(5)
let messageSeed = 1

const historyColumns: AppTableColumn[] = [
  { prop: 'question', label: '问题', minWidth: 260 },
  { prop: 'sourceType', label: '回答方式', width: 110 },
  { prop: 'createdAt', label: '提问时间', minWidth: 165 }
]
async function scrollToBottom() {
  await nextTick()
  if (chatRef.value) {
    chatRef.value.scrollTop = chatRef.value.scrollHeight
  }
}

function newConversation() {
  conversationId.value = ''
  messages.value = []
}

async function send() {
  const content = question.value.trim()
  if (!content) {
    ElMessage.warning('请输入要咨询的政策问题')
    return
  }
  if (sending.value) {
    return
  }
  messages.value.push({
    id: messageSeed++,
    role: 'user',
    content
  })
  question.value = ''
  await scrollToBottom()

  sending.value = true
  try {
    const answer = await policiesApi.ask({
      question: content,
      conversationId: conversationId.value || undefined
    })
    conversationId.value = answer.conversationId
    messages.value.push({
      id: messageSeed++,
      role: 'assistant',
      content: answer.answer,
      sourceType: answer.sourceType,
      modelName: answer.modelName,
      notice: answer.notice,
      citations: answer.citations
    })
  } finally {
    sending.value = false
    await scrollToBottom()
  }
}

function useSample(sample: string) {
  question.value = sample
}

async function openHistory() {
  historyVisible.value = true
  historyPage.value = 1
  await loadHistory()
}

async function loadHistory() {
  historyLoading.value = true
  try {
    const result = await policiesApi.history(
      historyPage.value,
      historySize.value
    )
    historyRecords.value = result.records
    historyTotal.value = result.total
    historyPage.value = result.page
    historySize.value = result.size
  } finally {
    historyLoading.value = false
  }
}

function continueConversation(record: PolicyQaRecord) {
  conversationId.value = record.conversationId
  messages.value = [
    {
      id: messageSeed++,
      role: 'user',
      content: record.question
    },
    {
      id: messageSeed++,
      role: 'assistant',
      content: record.answer,
      sourceType: record.sourceType,
      modelName: record.modelName,
      citations: record.citations
    }
  ]
  historyVisible.value = false
  void scrollToBottom()
}

async function copyAnswer(content: string) {
  try {
    await navigator.clipboard.writeText(content)
    ElMessage.success('回答已复制')
  } catch {
    ElMessage.warning('浏览器未允许自动复制，请手动选择复制')
  }
}

onMounted(() => {
  messages.value.push({
    id: messageSeed++,
    role: 'assistant',
    content:
      '您好，我是就业政策问答助手。请描述您想了解的政策问题，我会先检索政策知识库，再给出带来源的回答。'
  })
})
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="政策智能问答"
      description="采用检索增强方式回答就业政策问题：先检索政策知识库，再组织答案并给出政策来源。未检索到依据时会明确提示，不编造政策条款。"
    >
      <template #actions>
        <AppButton @click="openHistory">问答历史</AppButton>
        <AppButton type="primary" @click="newConversation">新建会话</AppButton>
      </template>
    </AppPageHeader>

    <div class="qa-layout">
      <section class="qa-panel">
        <div ref="chatRef" v-loading="sending" class="qa-messages">
          <div
            v-for="message in messages"
            :key="message.id"
            class="qa-message"
            :class="`qa-message--${message.role}`"
          >
            <div class="qa-bubble">
              <p class="qa-bubble__text">{{ message.content }}</p>
              <div
                v-if="message.role === 'assistant' && message.sourceType"
                class="qa-bubble__meta"
              >
                <ElTag size="small" :type="message.sourceType === 'MODEL' ? 'success' : 'info'">
                  {{ message.sourceType === 'MODEL' ? '大模型回答' : '规则抽取回答' }}
                </ElTag>
                <span v-if="message.modelName" class="qa-model">{{ message.modelName }}</span>
              </div>
              <ElAlert
                v-if="message.notice"
                class="qa-notice"
                type="warning"
                :closable="false"
                :title="message.notice"
              />
              <div
                v-if="message.citations && message.citations.length"
                class="qa-citations"
              >
                <p class="qa-citations__title">政策来源</p>
                <div
                  v-for="(citation, index) in message.citations"
                  :key="`${citation.policyId}-${index}`"
                  class="qa-citation"
                >
                  <p class="qa-citation__title">
                    [{{ index + 1 }}] {{ citation.title }}
                  </p>
                  <p class="qa-citation__meta">
                    {{ citation.issuingDepartment || '发布部门未标注' }}
                    · {{ citation.publishDate || '发布日期未标注' }}
                    <span v-if="citation.chunkNo"> · 片段 {{ citation.chunkNo }}</span>
                  </p>
                  <p class="qa-citation__snippet">{{ citation.snippet }}</p>
                </div>
              </div>
              <div
                v-if="message.role === 'assistant' && message.sourceType"
                class="qa-bubble__actions"
              >
                <AppButton text type="primary" @click="copyAnswer(message.content)">
                  复制回答
                </AppButton>
              </div>
            </div>
          </div>
        </div>

        <div class="qa-samples">
          <ElTag
            v-for="sample in SAMPLE_QUESTIONS"
            :key="sample"
            class="qa-sample"
            effect="plain"
            @click="useSample(sample)"
          >
            {{ sample }}
          </ElTag>
        </div>

        <div class="qa-input">
          <ElInput
            v-model="question"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="请输入就业政策问题，例如：求职创业补贴怎么申请？"
            @keydown.enter.exact.prevent="send"
          />
          <AppButton
            type="primary"
            :loading="sending"
            class="qa-send"
            @click="send"
          >
            发送问题
          </AppButton>
        </div>
      </section>
    </div>

    <ElDrawer v-model="historyVisible" title="问答历史" size="720px">
      <AppTable
        :columns="historyColumns"
        :data="historyRecords as unknown as Record<string, unknown>[]"
        :loading="historyLoading"
        row-key="id"
        show-pagination
        :total="historyTotal"
        :page="historyPage"
        :size="historySize"
        :page-sizes="[5, 10, 20]"
        @page-change="(page, size) => { historyPage = page; historySize = size; loadHistory() }"
      >
        <template #cell-question="{ row }">
          <span class="history-question">{{ row.question }}</span>
        </template>
        <template #cell-sourceType="{ value }">
          <ElTag size="small" :type="value === 'MODEL' ? 'success' : 'info'">
            {{ value === 'MODEL' ? '大模型' : '规则抽取' }}
          </ElTag>
        </template>
        <template #actions="{ row }">
          <AppButton
            text
            type="primary"
            @click="continueConversation(row as unknown as PolicyQaRecord)"
          >
            继续会话
          </AppButton>
        </template>
      </AppTable>
    </ElDrawer>
  </div>
</template>

<style scoped>
.qa-layout {
  display: grid;
  gap: 16px;
}

.qa-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 18px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fff;
}

.qa-messages {
  display: flex;
  flex-direction: column;
  gap: 16px;
  height: 460px;
  padding-right: 6px;
  overflow-y: auto;
}

.qa-message {
  display: flex;
}

.qa-message--user {
  justify-content: flex-end;
}

.qa-bubble {
  max-width: 78%;
  padding: 12px 16px;
  border-radius: 10px;
  background: var(--app-primary-soft);
}

.qa-message--user .qa-bubble {
  background: var(--app-primary);
  color: #fff;
}

.qa-bubble__text {
  margin: 0;
  font-size: 14px;
  line-height: 1.8;
  white-space: pre-wrap;
}

.qa-bubble__meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 10px;
}

.qa-model {
  color: var(--app-text-secondary);
  font-size: 12px;
}

.qa-notice {
  margin-top: 10px;
}

.qa-citations {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed var(--app-border);
}

.qa-citations__title {
  margin: 0 0 8px;
  color: #182230;
  font-size: 13px;
  font-weight: 600;
}

.qa-citation {
  padding: 8px 10px;
  margin-bottom: 8px;
  border-radius: 8px;
  background: #f7fafd;
}

.qa-citation__title {
  margin: 0;
  color: #182230;
  font-size: 13px;
  font-weight: 600;
}

.qa-citation__meta {
  margin: 4px 0;
  color: var(--app-text-secondary);
  font-size: 12px;
}

.qa-citation__snippet {
  margin: 0;
  color: #475467;
  font-size: 12px;
  line-height: 1.7;
}

.qa-bubble__actions {
  margin-top: 8px;
  text-align: right;
}

.qa-samples {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.qa-sample {
  cursor: pointer;
}

.qa-input {
  display: flex;
  align-items: flex-end;
  gap: 12px;
}

.qa-send {
  height: 40px;
}

.history-question {
  display: inline-block;
  max-width: 360px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

@media (max-width: 760px) {
  .qa-input {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
