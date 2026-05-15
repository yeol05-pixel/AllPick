import { useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import {
  ArrowLeft, Carrot, ChevronDown, ExternalLink, Home, Loader2, Package,
  PlayCircle, RefreshCw, Rocket, Search, ShoppingBag, Truck, Zap,
} from 'lucide-react'
import { search } from '../api'
import type { NaverItem, Product, SearchResponse } from '../types'
import ThemeToggle from '../components/ThemeToggle'

const KRW = new Intl.NumberFormat('ko-KR')

type Platform = {
  key: 'coupang' | 'aliexpress' | 'danggn' | 'bunjang'
  name: string
  color: string
  bg: string
  isUsed: boolean
  Icon: React.ComponentType<{ size?: number }>
  note?: string
}

const PLATFORMS: Platform[] = [
  { key: 'coupang',    name: '쿠팡',         color: '#e51c25', bg: '#fde8ea', isUsed: false, Icon: Rocket,  note: '로켓배송' },
  { key: 'aliexpress', name: '알리익스프레스', color: '#e62e04', bg: '#fdeae5', isUsed: false, Icon: Package, note: '평균 배송 7~15일' },
  { key: 'danggn',     name: '당근마켓',     color: '#ff6f0f', bg: '#fff0e3', isUsed: true,  Icon: Carrot },
  { key: 'bunjang',    name: '번개장터',     color: '#fa6019', bg: '#ffece1', isUsed: true,  Icon: Zap },
]

export default function ResultsPage() {
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const q = params.get('q') ?? ''
  const [data, setData] = useState<SearchResponse | null>(null)
  const [activeProduct, setActiveProduct] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const [switching, setSwitching] = useState(false)
  const [retryCount, setRetryCount] = useState(0)

  useEffect(() => {
    if (!q) return
    setLoading(true)
    setError(null)
    setData(null)
    setActiveProduct(null)
    search(q)
      .then((d) => {
        setData(d)
        setActiveProduct(d.query)
      })
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false))
  }, [q, retryCount])

  async function onSelectProduct(product: Product) {
    const ko = product.ko
    if (ko === activeProduct || switching) return
    setActiveProduct(ko)
    setSwitching(true)
    try {
      const fresh = await search(ko)
      setData((prev) =>
        prev ? { ...prev, query: ko, results: fresh.results } : fresh
      )
    } catch (e) {
      setError(e instanceof Error ? e.message : '검색 실패')
    } finally {
      setSwitching(false)
    }
  }

  return (
    <>
      <header className="top-bar">
        <div className="top-bar-inner">
          <div className="top-bar-actions">
            <button
              type="button"
              className="icon-btn"
              onClick={() => navigate(-1)}
              title="뒤로가기"
              aria-label="뒤로가기"
            >
              <ArrowLeft size={18} />
            </button>
            <Link to="/" className="icon-btn" title="홈으로" aria-label="홈으로">
              <Home size={18} />
            </Link>
          </div>
          <div className="top-search">
            <Search size={16} />
            <span>{activeProduct ?? q}</span>
          </div>
          <ThemeToggle />
        </div>
      </header>

      <main className="results-page">
        {loading && <LoadingState />}

        {error && (
          <ErrorState message={error} onRetry={() => setRetryCount((c) => c + 1)} />
        )}

        {data && (
          <>
            {data.extractedFromVideo && (
              <VideoCard
                video={data.extractedFromVideo}
                query={data.query}
                activeProduct={activeProduct}
                onSelect={onSelectProduct}
                switching={switching}
              />
            )}

            <NaverSection naver={data.results.naver} switching={switching} />

            <div className="platforms-grid">
              {PLATFORMS.map((p) => (
                <PlatformCard key={p.key} platform={p} data={data} />
              ))}
            </div>
          </>
        )}
      </main>
    </>
  )
}

function NaverSection({
  naver, switching,
}: {
  naver: SearchResponse['results']['naver']
  switching: boolean
}) {
  if (!naver.lowest) {
    return (
      <section className="card">
        <div className="platform-header">
          <div className="platform-icon" style={{ background: '#e6f9ee', color: '#03c75a' }}>
            <ShoppingBag size={22} />
          </div>
          <div className="platform-meta">
            <h3>네이버 쇼핑</h3>
            <span className="tag tag-new">새제품</span>
          </div>
        </div>
        <p className="muted">검색 결과 없음</p>
      </section>
    )
  }
  const lo = naver.lowest
  return (
    <section className={`hero-card-wrap ${switching ? 'is-switching' : ''}`}>
      <a href={lo.url} target="_blank" rel="noreferrer" className="hero-card">
        {lo.image ? (
          <img src={lo.image} alt="" className="hero-thumb" />
        ) : (
          <div className="hero-thumb hero-thumb-placeholder">
            <ShoppingBag size={32} />
          </div>
        )}
        <div className="hero-info">
          <div className="hero-badge">
            <ShoppingBag size={12} /> 네이버 최저가
          </div>
          <p className="hero-title-line">{lo.title}</p>
          <p className="hero-mall">{lo.mallName}</p>
          <p className="hero-price">
            <strong>{KRW.format(lo.price)}</strong>
            <span>원</span>
          </p>
        </div>
        <ExternalLink size={18} className="hero-arrow" />
      </a>
      {naver.items.length > 1 && (
        <details className="more-items hero-details">
          <summary>
            <span>가격 비교 {naver.items.length}건 보기</span>
            <ChevronDown size={16} />
          </summary>
          <ul className="item-list">
            {naver.items.slice(0, 15).map((it) => (
              <ItemRow key={it.url} item={it} />
            ))}
          </ul>
        </details>
      )}
    </section>
  )
}

function PlatformCard({ platform, data }: { platform: Platform; data: SearchResponse }) {
  const { Icon, name, color, bg, isUsed, note } = platform
  const link = data.results[platform.key]
  return (
    <a href={link.searchUrl} target="_blank" rel="noreferrer" className="card platform-card platform-link">
      <PlatformHeader Icon={Icon} name={name} color={color} bg={bg} isUsed={isUsed} />
      {note && (
        <p className="platform-note">
          <Truck size={14} /> {note}
        </p>
      )}
      <span className="platform-cta" style={{ color }}>
        {name}에서 검색 <ExternalLink size={14} />
      </span>
    </a>
  )
}

function PlatformHeader({
  Icon, name, color, bg, isUsed,
}: {
  Icon: Platform['Icon']
  name: string
  color: string
  bg: string
  isUsed: boolean
}) {
  return (
    <div className="platform-header">
      <div className="platform-icon" style={{ background: bg, color }}>
        <Icon size={22} />
      </div>
      <div className="platform-meta">
        <h3>{name}</h3>
        <span className={isUsed ? 'tag tag-used' : 'tag tag-new'}>
          {isUsed ? '중고' : '새제품'}
        </span>
      </div>
    </div>
  )
}

function VideoCard({
  video, query, activeProduct, onSelect, switching,
}: {
  video: NonNullable<SearchResponse['extractedFromVideo']>
  query: string
  activeProduct: string | null
  onSelect: (product: Product) => void
  switching: boolean
}) {
  const hasError = video.videoTitle.startsWith('[')
  if (hasError) {
    return (
      <section className="card">
        <p className="error"><PlayCircle size={16} /> {video.videoTitle}</p>
      </section>
    )
  }
  const multiple = video.products.length > 1
  return (
    <section className="card video-card">
      {video.videoThumbnail && (
        <img src={video.videoThumbnail} alt="" className="video-thumb" />
      )}
      <div className="video-info">
        <div className="video-badge">
          <PlayCircle size={12} /> 영상 분석
        </div>
        <p className="video-title">{video.videoTitle}</p>
        {video.channelTitle && <p className="video-channel">{video.channelTitle}</p>}
        {video.products.length > 0 ? (
          <>
            {multiple && (
              <p className="muted small product-hint">
                상품을 클릭해 가격 비교를 전환하세요
              </p>
            )}
            <ul className="product-tags">
              {video.products.map((p) => {
                const isActive = p.ko === activeProduct
                const showEn = p.en && p.en !== p.ko
                return (
                  <li key={p.ko}>
                    <button
                      type="button"
                      className={`product-tag ${isActive ? 'active' : ''}`}
                      onClick={() => onSelect(p)}
                      disabled={switching && !isActive}
                    >
                      {isActive && switching && <Loader2 size={12} className="spinner-icon-sm" />}
                      <span className="product-tag-text">
                        <span className="product-tag-ko">{p.ko}</span>
                        {showEn && <span className="product-tag-en">{p.en}</span>}
                      </span>
                    </button>
                  </li>
                )
              })}
            </ul>
          </>
        ) : (
          <p className="muted small">상품 추출 실패 — 영상 제목으로 검색 ({query})</p>
        )}
      </div>
    </section>
  )
}

function ItemRow({ item }: { item: NaverItem }) {
  return (
    <li>
      {item.image ? (
        <img src={item.image} alt="" className="item-thumb" />
      ) : (
        <div className="item-thumb item-thumb-placeholder">
          <ShoppingBag size={18} />
        </div>
      )}
      <div className="item-text">
        <a href={item.url} target="_blank" rel="noreferrer" className="item-title">
          {item.title}
        </a>
        <span className="muted small">{item.mallName}</span>
      </div>
      <span className="item-price">{KRW.format(item.price)}원</span>
    </li>
  )
}

function LoadingState() {
  return (
    <div className="loading">
      <Loader2 className="spinner-icon" size={36} />
      <p className="loading-title">최저가 찾는 중</p>
      <p className="muted small">유튜브 영상 분석은 5~10초 정도 걸려요</p>
    </div>
  )
}

function ErrorState({ message, onRetry }: { message: string; onRetry: () => void }) {
  const friendly = message.includes('Failed to fetch')
    ? '백엔드 서버에 연결할 수 없습니다. 서버가 켜져 있는지 확인해주세요.'
    : message
  return (
    <div className="card error-card">
      <h3>검색 실패</h3>
      <p className="error">{friendly}</p>
      <button onClick={onRetry} className="retry-btn">
        <RefreshCw size={14} /> 다시 시도
      </button>
    </div>
  )
}
