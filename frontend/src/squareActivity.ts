export type SquareActivity = {
  likes: string[]
  collections: string[]
  follows: string[]
  comments: Record<string, { id: string; text: string }[]>
  reports: Record<string, string>
}

const key = 'couplet-studio.square-activity'

export function readSquareActivity(): SquareActivity {
  const empty: SquareActivity = { likes: [], collections: [], follows: [], comments: {}, reports: {} }
  try {
    const stored = localStorage.getItem(key)
    return stored ? { ...empty, ...JSON.parse(stored) } : empty
  } catch {
    return empty
  }
}

export function writeSquareActivity(activity: SquareActivity): boolean {
  try {
    localStorage.setItem(key, JSON.stringify(activity))
    return true
  } catch {
    return false
  }
}
