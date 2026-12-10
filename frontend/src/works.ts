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
  templateVersionId: string | null
  createdAt: string
  updatedAt: string
  publication: Publication
}

export interface WorkPage {
  items: Work[]
  nextCursor: string | null
}

export interface Publication {
  visible: boolean
  publicationRestricted: boolean
  publishRequested: boolean
  publicSubmissionId: string | null
  latestSubmission: { submissionId: string; draftVersion: string; reviewStatus: string; reviewedAt: string | null } | null
}

export interface PublicAuthor {
  id: string
  loginName: string
}

export interface SquareWork {
  squareCategory: string | null
  id: string
  author: PublicAuthor & { followedByMe: boolean; nickname: string; avatarUrl: string | null }
  title: string | null
  description: string | null
  upperLine: string
  lowerLine: string
  theme: string | null
  templateVersionId: string | null
  publicSubmissionId: string
  publishedAt: string
  likeCount: number
  likedByMe: boolean
  commentCount: number
}

export interface PublicComment {
  id: string
  author: PublicAuthor
  body: string
  createdAt: string
}

export interface SquarePage<T> {
  items: T[]
  nextCursor: string | null
}
