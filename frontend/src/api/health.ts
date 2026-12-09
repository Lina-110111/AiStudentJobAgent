import { http } from './http'

import type { HealthData } from '@/types/api'

export const healthApi = {
  check() {
    return http.get<HealthData>('/health')
  }
}
