export type AdminStatus = '已通过' | '待审核' | '未通过' | '待处理' | '已处理' | '正常' | '已封禁' | '已启用' | '未启用' | '未配置'
export type AdminRecord = { id: string; cells: string[]; status: AdminStatus }
export type AdminSection = { id: string; label: string; icon: string; description: string }

export const adminSections: AdminSection[] = [
  { id: 'content', label: '作品与评论', icon: '▤', description: '查看广场作品、评论及审核状态。' },
  { id: 'users', label: '用户管理', icon: '◎', description: '查看账号信息及使用状态。' },
  { id: 'reports', label: '举报记录', icon: '⚑', description: '查看举报原因、关联内容与处理结果。' },
  { id: 'reviews', label: '自动审核记录', icon: '✓', description: '查看作品发布、内容修改、评论与举报复核的审核记录。' },
  { id: 'words', label: '违规词配置', icon: '⊘', description: '查看参与自动审核的词条和启用状态。' },
  { id: 'models', label: '大模型配置', icon: '◈', description: '查看创作与审核所用的模型服务配置。' },
  { id: 'templates', label: '生肖模板管理', icon: '▧', description: '查看十二生肖模板的版式、版本和启用状态。' },
]

export function statusTone(status: AdminStatus) {
  if (['已通过', '已处理', '正常', '已启用'].includes(status)) return 'success'
  if (['待审核', '待处理'].includes(status)) return 'warning'
  if (['未通过', '已封禁'].includes(status)) return 'danger'
  return 'neutral'
}
