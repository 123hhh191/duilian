export const zodiacNames = {
  RAT: '鼠', OX: '牛', TIGER: '虎', RABBIT: '兔', DRAGON: '龙', SNAKE: '蛇',
  HORSE: '马', GOAT: '羊', MONKEY: '猴', ROOSTER: '鸡', DOG: '狗', PIG: '猪',
} as const

export type ZodiacCode = keyof typeof zodiacNames

export interface TemplateOption {
  templateId: string
  zodiacCode: ZodiacCode
  templateVersionId: string
  canvasWidth: number
  canvasHeight: number
}

export interface AdminTemplate {
  templateId: string | null
  zodiacCode: ZodiacCode
  enabled: boolean
  currentVersionId: string | null
  canvasWidth: number | null
  canvasHeight: number | null
  updatedAt: string | null
}

export function downloadPng(image: Blob, filename: string) {
  const url = URL.createObjectURL(image)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.append(link)
  link.click()
  link.remove()
  window.setTimeout(() => URL.revokeObjectURL(url), 1000)
}
