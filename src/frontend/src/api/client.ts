import type { ApiErrorResponse } from '../types/api'

const configuredApiUrl = import.meta.env.VITE_API_BASE_URL?.replace(/\/+$/, '')
export const API_BASE_URL = configuredApiUrl
  ? configuredApiUrl.replace(/\/elasticity$/, '')
  : 'http://localhost:8080/api'

export class ApiError extends Error {
  readonly status: number
  readonly fieldErrors: Record<string, string>

  constructor(message: string, status: number, fieldErrors: Record<string, string> = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

async function errorFrom(response: Response): Promise<ApiError> {
  let payload: Partial<ApiErrorResponse> | null = null
  try {
    payload = await response.json() as Partial<ApiErrorResponse>
  } catch {
    payload = null
  }
  const message = payload?.detail || payload?.message || payload?.error
    || `Request failed (${response.status})`
  const path = payload?.path ? ` ${payload.path}` : ''
  return new ApiError(`HTTP ${response.status}${path}: ${message}`, response.status, payload?.fieldErrors ?? {})
}

export async function apiRequest<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers)
  if (init.body && !(init.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }
  const response = await fetch(`${API_BASE_URL}${path}`, { ...init, headers })
  if (!response.ok) throw await errorFrom(response)
  if (response.status === 204) return undefined as T
  return await response.json() as T
}

export async function downloadCsv(path: string): Promise<Blob> {
  const response = await fetch(`${API_BASE_URL}${path}`)
  if (!response.ok) throw await errorFrom(response)
  return response.blob()
}

export function saveDownload(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}

export function errorMessage(error: unknown): string {
  if (error instanceof Error) return error.message
  return 'The request could not be completed. Check the backend connection and try again.'
}
