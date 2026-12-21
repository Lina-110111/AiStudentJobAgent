import { http } from './http'

/** 分片初始化结果（与后端 ChunkInitView 对应） */
export interface ChunkInitResult {
  /** 是否秒传：服务端已有同内容文件，无需再传分片 */
  instant: boolean
  /** 分片会话 id（非秒传时后续上传/续传/合并都用它） */
  uploadId: string | null
  /** 秒传命中时的文件 id */
  fileId: number | null
  fileName: string
  fileSize: number
  /** 服务端确认的分片大小 */
  chunkSize: number
  totalChunks: number
  /** 已存在的分片下标（断点续传时前端据此跳过） */
  uploadedChunks: number[]
  url: string | null
}

/** 分片进度（与后端 ChunkStatusView 对应） */
export interface ChunkStatus {
  uploadId: string
  fileName: string
  fileSize: number
  chunkSize: number
  totalChunks: number
  uploadedChunks: number[]
  uploadedCount: number
  completed: boolean
}

/** 文件元信息（与后端 FileRecordView 对应） */
export interface FileRecord {
  fileId: number
  fileName: string
  fileSize: number
  fileHash: string
  contentType: string | null
  url: string
  /** 本次是否由秒传/去重命中（未真正上传字节） */
  instant: boolean
}

export interface ChunkInitPayload {
  fileName: string
  fileSize: number
  /** 整文件 SHA-256，64 位十六进制 */
  fileHash: string
  /** 分片大小，256KB ~ 10MB，不传后端默认 5MB */
  chunkSize?: number
  contentType?: string
}

/**
 * 文件中心接口（成员2：文件安全与日志）。
 * 分片上传 → 断点续传 → 合并校验 → 秒传，全部由后端 FileService 保证。
 */
export const fileApi = {
  initChunk(payload: ChunkInitPayload) {
    return http.post<ChunkInitResult>('/files/chunk/init', payload)
  },

  /** 上传单个分片；chunkHash 为分片 MD5（选填），用于坏片即时拦截 */
  uploadChunk(uploadId: string, chunkIndex: number, chunk: Blob, chunkHash?: string) {
    const formData = new FormData()
    formData.append('chunk', chunk, `chunk-${chunkIndex}`)
    if (chunkHash) {
      formData.append('chunkHash', chunkHash)
    }
    return http.post<ChunkStatus>(`/files/chunk/${uploadId}/${chunkIndex}`, formData)
  },

  /** 查询已上传分片，用于断点续传 */
  chunkStatus(uploadId: string) {
    return http.get<ChunkStatus>(`/files/chunk/${uploadId}`)
  },

  /** 合并分片并做整文件 SHA-256 校验 */
  complete(uploadId: string, fileHash?: string) {
    return http.post<FileRecord>(`/files/chunk/${uploadId}/complete`, fileHash ? { fileHash } : {})
  },

  /** 文件元信息 */
  meta(fileId: number) {
    return http.get<FileRecord>(`/files/${fileId}`)
  },

  /** 预览/下载地址 */
  contentUrl(fileId: number) {
    return `/api/v1/files/${fileId}/content`
  }
}
