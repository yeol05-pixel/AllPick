import type { CheaperResponse, SearchResponse, TournamentBuild } from './types'

const BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'

export async function search(input: string): Promise<SearchResponse> {
  const isYoutube = /youtu\.?be/i.test(input)
  const body = isYoutube ? { youtubeUrl: input } : { query: input }

  const res = await fetch(`${BASE_URL}/api/search`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  if (!res.ok) throw new Error(`Search failed: ${res.status}`)
  return res.json()
}

export async function findCheaper(input: { url?: string; productName?: string }): Promise<CheaperResponse> {
  const res = await fetch(`${BASE_URL}/api/cheaper`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(input),
  })
  if (!res.ok) {
    const text = await res.text().catch(() => '')
    throw new Error(text || `Cheaper failed: ${res.status}`)
  }
  return res.json()
}

export async function buildTournament(category: string, size: number): Promise<TournamentBuild> {
  const res = await fetch(`${BASE_URL}/api/tournament/build`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ category, size }),
  })
  if (!res.ok) {
    const text = await res.text().catch(() => '')
    throw new Error(text || `Tournament build failed: ${res.status}`)
  }
  return res.json()
}
