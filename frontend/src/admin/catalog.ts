export type AdminStatus = '已通过' | '待审核' | '未通过' | '待处理' | '已处理' | '正常' | '已封禁' | '已启用' | '未启用' | '未配置'
export type AdminRecord = { id: string; cells: string[]; status: AdminStatus }
export type AdminSection = {
  id: string; label: string; icon: string; description: string; columns: string[]; rows: AdminRecord[]
}

const record = (id: string, cells: string[], status: AdminStatus): AdminRecord => ({ id, cells, status })

export const adminSections: AdminSection[] = [
  {
    id: 'content', label: '作品与评论', icon: '▤', description: '查看广场作品、评论及审核状态。',
    columns: ['内容', '类型', '作者', '提交时间'],
    rows: [
      record('W-1048', ['春风入户，瑞雪临窗', '作品', '迎春小集', '12-10 14:32'], '已通过'),
      record('C-338', ['这一联有山居的清闲感。', '评论', '松窗', '12-10 14:15'], '待审核'),
      record('W-1045', ['清秋望月', '作品', '桂影诗社', '12-10 11:46'], '已通过'),
      record('C-334', ['这副对联很有新春气息。', '评论', '兰亭客', '12-10 10:25'], '已通过'),
    ],
  },
  {
    id: 'users', label: '用户管理', icon: '◎', description: '查看账号信息及使用状态。',
    columns: ['用户昵称', '账号', '角色', '注册时间'],
    rows: [
      record('U-328', ['迎春小集', 'chunji', '普通用户', '12-10 09:18'], '正常'),
      record('U-327', ['山窗闲客', 'shan_chuang', '普通用户', '12-10 08:42'], '正常'),
      record('U-324', ['兰亭客', 'lanting', '普通用户', '12-09 17:13'], '正常'),
      record('U-319', ['示例账号', 'sample319', '普通用户', '12-09 10:05'], '已封禁'),
    ],
  },
  {
    id: 'reports', label: '举报记录', icon: '⚑', description: '查看举报原因、关联内容与处理结果。',
    columns: ['关联内容', '类型', '举报原因', '提交时间'],
    rows: [
      record('R-012', ['春到人间', '作品', '作品署名有误', '12-10 14:05'], '待处理'),
      record('R-011', ['评论 #C-331', '评论', '与作品主题无关', '12-10 11:23'], '待处理'),
      record('R-010', ['江上晚晴', '作品', '疑似重复发布', '12-10 09:10'], '已处理'),
    ],
  },
  {
    id: 'reviews', label: '自动审核记录', icon: '✓', description: '查看作品发布、内容修改、评论与举报复核的审核记录。',
    columns: ['关联内容', '审核类型', '触发用户', '提交时间'],
    rows: [
      record('A-058', ['春风入户，瑞雪临窗', '首次发布', '迎春小集', '12-10 14:32'], '已通过'),
      record('A-057', ['山窗听雨 · 修改稿', '作品修改', '山窗闲客', '12-10 14:20'], '待审核'),
      record('A-056', ['这一联有山居的清闲感。', '新评论', '松窗', '12-10 14:15'], '待审核'),
      record('A-055', ['评论 #C-330', '举报复核', '兰亭客', '12-10 13:42'], '未通过'),
    ],
  },
  {
    id: 'words', label: '违规词配置', icon: '⊘', description: '查看参与自动审核的词条和启用状态。',
    columns: ['词条', '类别', '匹配方式', '最近更新时间'],
    rows: [
      record('K-012', ['示例词条 01', '广告引流', '精确匹配', '12-10 09:20'], '已启用'),
      record('K-011', ['示例词条 02', '不友善内容', '包含匹配', '12-09 16:42'], '已启用'),
      record('K-010', ['示例词条 03', '其他', '精确匹配', '12-09 11:30'], '未启用'),
    ],
  },
  {
    id: 'models', label: '大模型配置', icon: '◈', description: '查看创作与审核所用的模型服务配置。',
    columns: ['配置名称', '服务协议', '用途', '密钥'],
    rows: [
      record('M-001', ['创作模型', 'Chat Completions', '续写、扩写、标题', '未设置'], '未配置'),
      record('M-002', ['审核模型', 'Chat Completions', '内容自动审核', '未设置'], '未配置'),
    ],
  },
  {
    id: 'templates', label: '生肖模板管理', icon: '▧', description: '查看十二生肖模板的版式、版本和启用状态。',
    columns: ['模板名称', '用途', '素材版本', '最近更新时间'],
    rows: ['鼠', '牛', '虎', '兔', '龙', '蛇', '马', '羊', '猴', '鸡', '狗', '猪'].map((animal, index) =>
      record('T-' + String(index + 1).padStart(2, '0'), [animal + '年模板', '上下联竖排', '—', '—'], '未配置'),
    ),
  },
]

export function statusTone(status: AdminStatus) {
  if (['已通过', '已处理', '正常', '已启用'].includes(status)) return 'success'
  if (['待审核', '待处理'].includes(status)) return 'warning'
  if (['未通过', '已封禁'].includes(status)) return 'danger'
  return 'neutral'
}
