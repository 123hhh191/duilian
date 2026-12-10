export type RhymeStandard = 'PINGSHUI' | 'ZHONGHUA_NEW'

export interface Work {
  id: string
  upperLine: string
  lowerLine: string
  title: string | null
  description: string | null
  theme: string | null
  rhymeStandard: RhymeStandard
  draftVersion: string
  createdAt: string
  updatedAt: string
}

export interface WorkPage {
  items: Work[]
  nextCursor: string | null
}
