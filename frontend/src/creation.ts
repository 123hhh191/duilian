import { api, ApiError } from './api'
import type { RhymeStandard } from './works'

export type CoupletType = 'NORMAL' | 'WUQING'
export const matchLabels = { STRICT: "完整格律", STRUCTURE: "词性与结构相应", CLAUSES: "分句等长", LENGTH: "总字数相等" } as const
export type GeneratedCouplet = { matchLevel?: keyof typeof matchLabels; upperLine: string; lowerLine: string }
export type Appreciation = { theme: string; imagery: string; technique: string }
export type Expansion = { groups: { longer: GeneratedCouplet[]; richer: GeneratedCouplet[] } }

type RhymeOptions = { rhymeStandard: RhymeStandard; coupletType?: CoupletType }
type Requests = {
  KEYWORDS: RhymeOptions & { keywords: string[]; theme?: string }
  CONTINUE: RhymeOptions & { upperLine: string; excludeLowerLines?: string[] }
  EXPAND: RhymeOptions & { upperLine: string; lowerLine?: string }
  ANALYZE: { upperLine: string; lowerLine: string }
}
type Results = {
  KEYWORDS: { couplets: GeneratedCouplet[] }
  CONTINUE: { couplets: GeneratedCouplet[] }
  EXPAND: Expansion
  ANALYZE: Appreciation
}
type Job<T> = {
  status: 'PENDING' | 'RUNNING' | 'SUCCEEDED' | 'FAILED'
  result: T | null
  failure: { code: string; detail: string } | null
}

export class CreationFailure extends Error {
  constructor(public code: string, detail: string) {
    super(detail)
  }
}

export async function createAndWait<M extends keyof Requests>(
  body: { mode: M } & Requests[M], signal: AbortSignal,
): Promise<Results[M]> {
  const task = await api<{ jobId: string }>('/creation/jobs', 'POST', body, signal)
  let failedPolls = 0
  for (let attempt = 0; attempt < 180; attempt++) {
    signal.throwIfAborted()
    try {
      const job = await api<Job<Results[M]>>('/creation/jobs/' + encodeURIComponent(task.jobId), 'GET', undefined, signal)
      failedPolls = 0
      if (job.status === 'SUCCEEDED' && job.result) return job.result
      if (job.status === 'FAILED') {
        throw new CreationFailure(job.failure?.code ?? 'CREATION_FAILED', job.failure?.detail ?? '生成失败。')
      }
    } catch (cause) {
      const transient = cause instanceof TypeError || (cause instanceof ApiError && cause.status >= 500)
      // 查询失败时继续查询已受理的任务，避免重复提交创作请求。
      if (signal.aborted || !transient || ++failedPolls > 3) throw cause
    }
    await new Promise(resolve => window.setTimeout(resolve, 1500))
  }
  throw new CreationFailure('POLL_TIMEOUT', '任务尚未结束，后台会继续处理。')
}

export function creationMessage(cause: unknown): string {
  if (cause instanceof ApiError && cause.code === 'MODEL_NOT_CONFIGURED') {
    return '创作模型尚未启用，请联系管理员启用后再试。'
  }
  if (cause instanceof CreationFailure && cause.code === 'MODEL_UNAVAILABLE') {
    return '模型服务暂时不可用，请稍后重试。'
  }
  return cause instanceof Error && !(cause instanceof TypeError || cause instanceof SyntaxError)
    ? cause.message : '暂时无法连接创作服务，请稍后重试。'
}
