import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  AlertTriangle, ArrowLeft, ChevronDown, ExternalLink, Home, Loader2, Package,
  Search, ShoppingBag, Wallet,
} from 'lucide-react'
import ThemeToggle from '../components/ThemeToggle'
import { findCheaper } from '../api'
import type { CheaperResponse, NaverItem } from '../types'

const KRW = new Intl.NumberFormat('ko-KR')

export default function CheaperPage() {
  const navigate = useNavigate()
  const [url, setUrl] = useState('')
  const [productName, setProductName] = useState('')
  const [data, setData] = useState<CheaperResponse | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function submitUrl(e: FormEvent) {
    e.preventDefault()
    const u = url.trim()
    if (!u || loading) return
    setLoading(true)
    setError(null)
    setData(null)
    try {
      const result = await findCheaper({ url: u })
      setData(result)
      if (result.extractError && !result.product) {
        setProductName('') // 수동 입력 폼 초기화
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : '실패')
    } finally {
      setLoading(false)
    }
  }

  async function submitManual(e: FormEvent) {
    e.preventDefault()
    const name = productName.trim()
    if (!name || loading) return
    setLoading(true)
    setError(null)
    try {
      const result = await findCheaper({ productName: name, url: url.trim() || undefined })
      setData(result)
    } catch (e) {
      setError(e instanceof Error ? e.message : '실패')
    } finally {
      setLoading(false)
    }
  }

  const needsManual = data && data.extractError && !data.product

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
          <div className="top-bar-title">
            <Wallet size={16} />
            <span>더 이상 비싸게 사지 마세요</span>
          </div>
          <ThemeToggle />
        </div>
      </header>

      <main className="cheaper-page">
        <h1 className="cheaper-title">더 이상 비싸게 사지 마세요</h1>
        <p className="cheaper-sub">
          한국 쇼핑몰 상품 URL을 붙여넣으면 알리익스프레스 직구 가격과 비교해드려요
        </p>

        <form onSubmit={submitUrl} className="cheaper-form">
          <input
            type="url"
            value={url}
            onChange={(e) => setUrl(e.target.value)}
            placeholder="네이버 · 쿠팡 · 11번가 · G마켓 상품 URL"
            disabled={loading}
            autoFocus
          />
          <button type="submit" disabled={loading || !url.trim()}>
            {loading ? <Loader2 size={18} className="spinner-icon-sm" /> : <Search size={18} />}
            확인
          </button>
        </form>

        {error && <p className="error small">{error}</p>}

        {needsManual && (
          <ManualForm
            extractError={data!.extractError!}
            productName={productName}
            setProductName={setProductName}
            onSubmit={submitManual}
            loading={loading}
          />
        )}

        {data && data.product && <Result data={data} />}
      </main>
    </>
  )
}

function ManualForm({
  extractError, productName, setProductName, onSubmit, loading,
}: {
  extractError: string
  productName: string
  setProductName: (s: string) => void
  onSubmit: (e: FormEvent) => void
  loading: boolean
}) {
  return (
    <div className="card manual-fallback">
      <div className="manual-warning">
        <AlertTriangle size={20} />
        <div>
          <p className="manual-warning-title">URL에서 정보를 가져오지 못했어요</p>
          <p className="muted small">{extractError}</p>
        </div>
      </div>
      <form onSubmit={onSubmit} className="cheaper-form manual-input">
        <input
          type="text"
          value={productName}
          onChange={(e) => setProductName(e.target.value)}
          placeholder="대신 상품명을 직접 입력해주세요 (예: 소니 WH-1000XM5)"
          disabled={loading}
          autoFocus
        />
        <button type="submit" disabled={loading || !productName.trim()}>
          {loading ? <Loader2 size={18} className="spinner-icon-sm" /> : <Search size={18} />}
          검색
        </button>
      </form>
    </div>
  )
}

function Result({ data }: { data: CheaperResponse }) {
  const product = data.product!
  const naverPrice = data.naver.lowest?.price
  return (
    <>
      {data.source.rawTitle && (
        <section className="card source-card">
          {data.source.image && (
            <img src={data.source.image} alt="" className="source-thumb" />
          )}
          <div className="source-info">
            <p className="muted small">URL에서 추출한 정보</p>
            <p className="source-title">{data.source.rawTitle}</p>
          </div>
        </section>
      )}

      <section className="card product-card">
        <p className="muted small">분석된 상품</p>
        <h2 className="product-ko">{product.ko}</h2>
        {product.en && product.en !== product.ko && (
          <p className="product-en muted">{product.en}</p>
        )}
      </section>

      <div className="compare-grid">
        <a
          href={data.naver.lowest?.url ?? `https://search.shopping.naver.com/search/all?query=${encodeURIComponent(product.ko)}`}
          target="_blank"
          rel="noreferrer"
          className="compare-card kr"
        >
          <div className="compare-header">
            <div className="compare-flag">🇰🇷</div>
            <div>
              <p className="compare-platform">네이버 쇼핑</p>
              <p className="muted small">한국 시세</p>
            </div>
          </div>
          {naverPrice ? (
            <>
              <p className="compare-price">
                <strong>{KRW.format(naverPrice)}</strong>
                <span>원</span>
              </p>
              <p className="muted small">{data.naver.lowest?.mallName}</p>
              <p className="compare-cta">최저가 보기 <ExternalLink size={12} /></p>
            </>
          ) : (
            <>
              <p className="muted">가격 정보 없음</p>
              <p className="compare-cta">네이버에서 검색 <ExternalLink size={12} /></p>
            </>
          )}
        </a>

        <a
          href={data.aliexpress.searchUrl}
          target="_blank"
          rel="noreferrer"
          className="compare-card ali"
        >
          <div className="compare-header">
            <div className="compare-flag">🌏</div>
            <div>
              <p className="compare-platform">알리익스프레스</p>
              <p className="muted small">평균 배송 7~15일</p>
            </div>
          </div>
          <div className="compare-cta-block">
            <Package size={28} />
            <p>알리에서 같은 제품 찾기</p>
          </div>
          <p className="compare-cta">검색 결과 보기 <ExternalLink size={12} /></p>
        </a>
      </div>

      {data.naver.items.length > 0 && (
        <section className="card naver-items-card">
          <details className="more-items">
            <summary>
              <span>가격 비교 {Math.min(data.naver.items.length, 15)}건 보기</span>
              <ChevronDown size={16} />
            </summary>
            <ul className="item-list">
              {data.naver.items.slice(0, 15).map((it) => (
                <ItemRow key={it.url} item={it} />
              ))}
            </ul>
          </details>
        </section>
      )}

      {naverPrice && (
        <p className="cheaper-tip muted small">
          <ShoppingBag size={12} /> 알리에서 동일/유사 제품을 찾으면 직구로 더 저렴하게 살 수 있어요. 배송기간(7~15일) 감안하세요.
        </p>
      )}
    </>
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
