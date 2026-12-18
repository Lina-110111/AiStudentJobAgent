export interface DictionaryItem {
  id?: number
  dictCode?: string
  itemValue: string
  itemLabel: string
  sortNo: number
  status: number
  remark?: string | null
}

export interface DictionaryDetail {
  dictCode: string
  dictName: string
  description?: string | null
  status: number
  items: DictionaryItem[]
}

export interface DictionaryTypeRow {
  id: number
  dictCode: string
  dictName: string
  description?: string | null
  status: number
  itemCount: number
}

export interface DictionaryTypePayload {
  dictCode: string
  dictName: string
  description?: string
}

export interface DictionaryItemPayload {
  itemValue: string
  itemLabel: string
  sortNo: number
  status: number
  remark?: string
}
