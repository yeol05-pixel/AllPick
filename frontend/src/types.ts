export type NaverItem = {
  title: string
  price: number
  url: string
  mallName: string
  image?: string
}

export type Product = { ko: string; en: string }

export type Participant = {
  ko: string
  en: string
  image: string | null
  mentionCount: number
}

export type TournamentBuild = {
  category: string
  size: number
  participants: Participant[]
  sourceVideoCount: number
}

export type CheaperResponse = {
  source: { url: string; rawTitle: string | null; image: string | null }
  product: { ko: string; en: string } | null
  naver: { lowest?: NaverItem; items: NaverItem[] }
  aliexpress: { searchUrl: string }
  extractError: string | null
}

export type SearchResponse = {
  query: string
  extractedFromVideo?: {
    videoTitle: string
    videoThumbnail?: string
    channelTitle?: string
    products: Product[]
  }
  results: {
    naver: { lowest?: NaverItem; items: NaverItem[] }
    coupang: { searchUrl: string }
    aliexpress: { searchUrl: string }
    danggn: { searchUrl: string }
    bunjang: { searchUrl: string }
  }
}
