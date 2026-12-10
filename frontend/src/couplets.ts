export const themes = [
  { id: 'vermilion', name: '朱砂' },
  { id: 'paper', name: '宣纸' },
  { id: 'jade', name: '青瓷' },
  { id: 'indigo', name: '夜蓝' },
  { id: 'amber', name: '金笺' },
  { id: 'rose', name: '海棠' },
] as const

export type ThemeId = typeof themes[number]['id']
export type Couplet = { title: string; upper: string; lower: string; theme: ThemeId }
export type CoupletDraft = Couplet & { description: string }
export type SquareCouplet = Couplet & { id: string; category: string; author: string; description: string }

export const sampleCouplets: SquareCouplet[] = [
  { id: 'spring', author: '迎春小集', description: '从春风入户、雪映灯窗写起，祝愿新岁家家团圆。', category: '新春', title: '春到人间', upper: '春风入户千门暖', lower: '瑞雪临窗万象新', theme: 'vermilion' },
  { id: 'rain', author: '山窗闲客', description: '借茶烟、竹雨与松风，写山居清闲。', category: '山水', title: '山窗听雨', upper: '半榻茶烟听竹雨', lower: '一窗山色入松风', theme: 'paper' },
  { id: 'river', author: '江岸集', description: '舟行江上，两岸山色随水而动。', category: '山水', title: '江上晚晴', upper: '一篙碧水摇山色', lower: '两岸青峰入晚晴', theme: 'jade' },
  { id: 'moon', author: '桂影诗社', description: '以明月与桂香寄托清秋的思念。', category: '节令', title: '清秋望月', upper: '一轮明月照千里', lower: '两岸清风送桂香', theme: 'indigo' },
  { id: 'house', author: '山窗闲客', description: '闲云借住，庭月入诗，写小院的寻常日子。', category: '日常', title: '小院闲居', upper: '小院闲云随客住', lower: '疏篱明月入诗来', theme: 'amber' },
  { id: 'flowers', author: '迎春小集', description: '一场春雨之后，海棠与杨柳各有颜色。', category: '节令', title: '海棠新雨', upper: '雨润海棠红满院', lower: '风摇杨柳绿沿溪', theme: 'rose' },
]

const draftKey = 'couplet-studio.local-draft'

export function readDraft(): CoupletDraft | null {
  try {
    const json = localStorage.getItem(draftKey)
    if (json === null) return null
    const draft: Partial<CoupletDraft> | null = JSON.parse(json)
    if (!draft || typeof draft.title !== 'string' || typeof draft.upper !== 'string' ||
        typeof draft.lower !== 'string' || !themes.some(({ id }) => id === draft.theme)) return null
    return { ...draft as Couplet, description: typeof draft.description === 'string' ? draft.description : '' }
  } catch {
    return null
  }
}

export function writeDraft(draft: CoupletDraft): void {
  localStorage.setItem(draftKey, JSON.stringify(draft))
}
