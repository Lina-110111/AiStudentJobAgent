import { http } from './http'

import type { PageResult } from '@/types/api'
import type {
  DictionaryDetail,
  DictionaryItemPayload,
  DictionaryTypePayload,
  DictionaryTypeRow
} from '@/types/dictionary'

export const dictionariesApi = {
  runtime(dictCode: string) {
    return http.get<DictionaryDetail>(`/dictionaries/${encodeURIComponent(dictCode)}`)
  },
  page(params: { page: number; size: number; keyword?: string; status?: number }) {
    return http.get<PageResult<DictionaryTypeRow>>('/dictionaries/page', { params })
  },
  createType(payload: DictionaryTypePayload) {
    return http.post<DictionaryDetail>('/dictionaries', payload)
  },
  updateType(dictCode: string, payload: DictionaryTypePayload) {
    return http.put<DictionaryDetail>(
      `/dictionaries/${encodeURIComponent(dictCode)}`,
      payload
    )
  },
  updateStatus(dictCode: string, status: number) {
    return http.put<DictionaryDetail>(
      `/dictionaries/${encodeURIComponent(dictCode)}/status`,
      { status }
    )
  },
  items(dictCode: string) {
    return http.get<DictionaryDetail>(
      `/dictionaries/${encodeURIComponent(dictCode)}/items`,
      { params: { includeDisabled: true } }
    )
  },
  createItem(dictCode: string, payload: DictionaryItemPayload) {
    return http.post<DictionaryDetail>(
      `/dictionaries/${encodeURIComponent(dictCode)}/items`,
      payload
    )
  },
  updateItem(id: number, payload: DictionaryItemPayload) {
    return http.put<DictionaryDetail>(`/dictionary-items/${id}`, payload)
  },
  deleteItem(id: number) {
    return http.delete<void>(`/dictionary-items/${id}`)
  }
}
