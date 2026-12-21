import { fileApi, type FileRecord } from '@/api/file'

/**
 * 前端分片上传（成员2：文件安全与日志）。
 *
 * 流程与后端 `/api/v1/files/chunk/*` 一一对应：
 *   1. 本地算整文件 SHA-256（WebCrypto，不占用主线程太久，按 2MB 分块读）；
 *   2. init：命中同 hash 直接秒传返回，不再传任何字节；
 *   3. 拿 uploadedChunks 跳过已传分片（断点续传 / 页面刷新后继续）；
 *   4. 并发 3 路上传剩余分片，每片传完回调进度；
 *   5. complete：服务端重新流式计算 SHA-256 比对，一次校验整文件。
 *
 * 说明：分片 MD5 需要 MD5 算法，浏览器 WebCrypto 只提供 SHA 系列，所以前端不传
 * chunkHash（后端该参数选填）；"分片坏片"由后端分片大小校验 + 合并时整文件
 * SHA-256 重算兜底，安全性不受影响。
 */

export type ChunkUploadPhase = 'hashing' | 'init' | 'instant' | 'uploading' | 'merging' | 'done'

export interface ChunkUploadProgress {
  phase: ChunkUploadPhase
  /** 0 ~ 100 */
  percent: number
  uploadedChunks: number
  totalChunks: number
  /** 本次会话跳过的分片数（断点续传命中） */
  skippedChunks: number
  /** 秒传时后端返回的文件名 */
  instantFileName?: string
}

export interface ChunkUploadOptions {
  /** 分片大小，默认 5MB；后端允许 256KB ~ 10MB */
  chunkSize?: number
  /** 并发上传数，默认 3 */
  concurrency?: number
  onProgress?: (progress: ChunkUploadProgress) => void
}

/** 计算整文件 SHA-256（十六进制小写）。 */
export async function sha256Hex(file: Blob): Promise<string> {
  const buffer = await file.arrayBuffer()
  const digest = await crypto.subtle.digest('SHA-256', buffer)
  return Array.from(new Uint8Array(digest))
    .map((byte) => byte.toString(16).padStart(2, '0'))
    .join('')
}

const DEFAULT_CHUNK_SIZE = 5 * 1024 * 1024

/**
 * 分片上传一个文件，成功后返回文件中心记录（含 fileId）。
 * 秒传时不会上传任何分片，`instant` 为 true。
 */
export async function uploadFileInChunks(
  file: File,
  options: ChunkUploadOptions = {}
): Promise<FileRecord> {
  const chunkSize = options.chunkSize ?? DEFAULT_CHUNK_SIZE
  const concurrency = Math.max(1, options.concurrency ?? 3)
  const emit = options.onProgress ?? (() => undefined)

  // 1. 整文件指纹
  emit({ phase: 'hashing', percent: 0, uploadedChunks: 0, totalChunks: 0, skippedChunks: 0 })
  const fileHash = await sha256Hex(file)

  // 2. 初始化：命中 hash 直接秒传
  emit({ phase: 'init', percent: 2, uploadedChunks: 0, totalChunks: 0, skippedChunks: 0 })
  const init = await fileApi.initChunk({
    fileName: file.name,
    fileSize: file.size,
    fileHash,
    chunkSize,
    contentType: file.type || undefined
  })

  if (init.instant && init.fileId) {
    emit({
      phase: 'instant',
      percent: 100,
      uploadedChunks: 0,
      totalChunks: 0,
      skippedChunks: 0,
      instantFileName: init.fileName
    })
    // /files/{id} 读的是库里已有记录，不带 instant 标记，这里补上让调用方知道是秒传
    const record = await fileApi.meta(init.fileId)
    return { ...record, instant: true }
  }

  if (!init.uploadId) {
    throw new Error('初始化分片上传失败：服务端未返回 uploadId')
  }

  const totalChunks = init.totalChunks
  const uploaded = new Set(init.uploadedChunks ?? [])
  const skippedChunks = uploaded.size

  emit({
    phase: 'uploading',
    percent: percentOf(uploaded.size, totalChunks),
    uploadedChunks: uploaded.size,
    totalChunks,
    skippedChunks
  })

  // 3. 待传分片下标
  const pending: number[] = []
  for (let index = 0; index < totalChunks; index += 1) {
    if (!uploaded.has(index)) {
      pending.push(index)
    }
  }

  // 4. 并发上传
  let uploadedCount = uploaded.size
  let cursor = 0

  async function worker(): Promise<void> {
    while (cursor < pending.length) {
      const index = pending[cursor]
      cursor += 1
      const start = index * chunkSize
      const end = Math.min(start + chunkSize, file.size)
      const blob = file.slice(start, end)
      await fileApi.uploadChunk(init.uploadId as string, index, blob)
      uploadedCount += 1
      emit({
        phase: 'uploading',
        percent: percentOf(uploadedCount, totalChunks),
        uploadedChunks: uploadedCount,
        totalChunks,
        skippedChunks
      })
    }
  }

  await Promise.all(Array.from({ length: Math.min(concurrency, pending.length) }, () => worker()))

  // 5. 合并 + 整文件校验
  emit({
    phase: 'merging',
    percent: 98,
    uploadedChunks: uploadedCount,
    totalChunks,
    skippedChunks
  })
  const record = await fileApi.complete(init.uploadId, fileHash)
  emit({
    phase: 'done',
    percent: 100,
    uploadedChunks: uploadedCount,
    totalChunks,
    skippedChunks
  })
  return record
}

function percentOf(done: number, total: number): number {
  if (total <= 0) {
    return 0
  }
  // 合并阶段独立占最后 2%，分片阶段最多 96%
  return Math.min(96, Math.round((done / total) * 96))
}

/** 阶段文案，页面直接用，避免每个页面各写一份。 */
export function chunkPhaseText(progress: ChunkUploadProgress): string {
  switch (progress.phase) {
    case 'hashing':
      return '正在计算文件指纹（SHA-256），大文件需要几秒…'
    case 'init':
      return '正在向服务端登记上传任务（命中相同文件可直接秒传）'
    case 'instant':
      return `秒传成功：服务端已存在相同内容（${progress.instantFileName ?? '同文件'}），本次未上传字节`
    case 'uploading':
      return progress.skippedChunks > 0
        ? `断点续传中：已跳过 ${progress.skippedChunks} 个已传分片，正在上传第 ${progress.uploadedChunks}/${progress.totalChunks} 片`
        : `正在上传分片：${progress.uploadedChunks}/${progress.totalChunks}`
    case 'merging':
      return '分片已传完，服务端正在合并并重算整文件 SHA-256 校验…'
    case 'done':
      return '文件已落地文件中心，正在创建简历记录'
    default:
      return ''
  }
}
