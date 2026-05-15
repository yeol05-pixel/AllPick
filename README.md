# AllPick

> 유튜브 영상 한 줄로 최저가를 찾아주는 가격 비교 서비스. 영상 메타데이터를 LLM으로 분석해 정확한 상품을 추출하고, **네이버 쇼핑·쿠팡·알리·당근·번개** 5개 플랫폼에서 한 번에 비교합니다. **제품 이상형 월드컵**, **해외직구 가격 비교** 부가 기능 포함.

## 시연 영상

### Demo 1

https://github.com/yeol05-pixel/AllPick/raw/main/docs/demo/demo-1.mp4

### Demo 2

https://github.com/yeol05-pixel/AllPick/raw/main/docs/demo/demo-2.mp4

---

## 주요 기능

### 1. 가격 비교 검색
- **텍스트 검색** 또는 **YouTube URL** 입력
- 영상 메타데이터(제목·설명) → Claude API로 핵심 상품명 추출 (한글·영문 동시)
- 영상에서 여러 상품 추출 시 칩 클릭으로 **즉시 전환**
- 5개 플랫폼 결과 통합 표시:
  - **네이버 쇼핑**: 실제 API로 최저가 조회 (대여·렌탈·구독·할부·미끼가격 자동 필터)
  - **쿠팡**: 검색 URL (로켓배송 안내)
  - **알리익스프레스**: 검색 URL (평균 배송 7~15일 안내)
  - **당근마켓 / 번개장터**: 중고 검색 URL

### 2. 제품 이상형 월드컵 🏆
- 카테고리 입력만으로 자동 토너먼트 생성 (**8강 / 16강** 선택)
- YouTube 추천 영상 다수를 병렬 분석해 후보 상품 추출
- 언급 빈도순 정렬 + 본품 이미지 우선 선정 (액세서리/소모품 자동 제외)
- 1:1 대결 UI: 라운드 진행 표시기(`16강 → 8강 → 4강 → 결승`) + 매치 카운터
- 우승 제품 결정 → 가격 비교 페이지로 자동 연결

### 3. 더 이상 비싸게 사지 마세요 💰
- 한국 쇼핑몰 상품 URL 입력 → OG 태그 자동 추출 → Claude로 상품명 정제
- 한국 시세 vs 알리 직구 검색 결과 **나란히 비교**
- 영문 키워드까지 함께 추출해 알리 검색 매칭률 향상
- 봇 차단으로 추출 실패 시 **수동 입력 폼 fallback**
- 가격 비교 15건 펼침 리스트 포함

### 4. UX
- **다크 모드**: 시스템 설정 자동 감지 + 사용자 선택 영구 저장 (localStorage)
- **반응형**: 모바일/태블릿/데스크탑 대응 (480·600·720px 브레이크포인트)
- **세부 정렬**: VS 카드 균일 높이, 라운드 진행 표시기, 중앙 정렬 레이아웃
- **에러 격리**: 외부 API 일부 실패해도 다른 결과는 정상 표시
- **일관된 네비게이션**: 뒤로가기·홈 버튼·테마 토글이 모든 페이지 상단 바에 균일 배치

---

## 아키텍처

```
┌──────────────────────────┐         ┌──────────────────────────────────────┐
│  Frontend (Vite + React) │  HTTP   │  Backend (Spring Boot 4 + Java 21)    │
│  http://localhost:5173   │ ──────▶ │  http://localhost:8080                │
│                          │         │                                       │
│  ┌─ Pages ─────────────┐ │         │  POST /api/search                     │
│  │ SearchPage          │ │         │    ├── YouTubeClient ─── YouTube API  │
│  │ ResultsPage         │ │         │    ├── ClaudeClient ──── Anthropic    │
│  │ CheaperPage         │ │         │    ├── NaverShopping ──── Naver API   │
│  │ TournamentEntry     │ │         │    └── SearchLinkBuilder              │
│  │ TournamentPlay      │ │         │                                       │
│  │ TournamentResult    │ │         │  POST /api/tournament/build           │
│  └─────────────────────┘ │         │    └── TournamentService              │
│                          │         │        (병렬 추출 + 이미지 조회)        │
│  ThemeToggle 전역 사용     │         │                                       │
│                          │         │  POST /api/cheaper                    │
│                          │         │    ├── UrlExtractorService (OG 파싱)  │
│                          │         │    ├── ClaudeClient.cleanProductName  │
│                          │         │    └── NaverShoppingClient            │
└──────────────────────────┘         └──────────────────────────────────────┘
```

### 데이터 흐름 — 가격 비교 검색 (`POST /api/search`)

```
1. 사용자 입력 → 텍스트 query 또는 youtubeUrl
2. (YouTube URL인 경우) Data API → 영상 제목·설명·채널 조회
3. Claude Haiku 4.5 → 영상 메타데이터에서 ko/en 상품명 JSON 추출
4. 네이버 쇼핑 API → 다중 필터링된 가격 조회
   - 가격 < 500원 (미끼가)
   - 제목에 "대여/렌탈/중고/구독/약정/N개월" (할부)
   - 중앙값의 10% 미만 (구독료 잔재)
   - 상위 15건 노출
5. 쿠팡·알리·당근·번개 검색 URL 생성 (스크래핑 없이 ToS 안전)
6. 응답: { naver: {lowest, items}, coupang, aliexpress, danggn, bunjang }
```

### 데이터 흐름 — 토너먼트 빌드 (`POST /api/tournament/build`)

```
1. 카테고리 + 크기(8/16) → 요청
2. YouTube Data API → "{카테고리} 추천" 영상 N개 (size 비례, 최대 50)
3. Claude로 각 영상에서 상품 추출 (병렬 8 스레드, ko/en JSON)
4. 중복 제거 + 언급 횟수로 점수
5. 네이버 이미지 병렬 조회 (rate-limit throttle 120ms)
   - productType=1 (가격비교 매칭, 인기 대표상품) 우선
   - 액세서리/교체품 제외 (호환·케이스·필름·이어패드 등)
6. 응답: { participants[{ko, en, image, mentionCount}] }
7. Frontend: 셔플 → 1:1 대결 → 라운드별 승자 → 우승 제품
```

### 데이터 흐름 — 해외직구 비교 (`POST /api/cheaper`)

```
1. 사용자 입력 → 쇼핑몰 URL 또는 직접 상품명
2. (URL 경로) HTML fetch + og:title / og:image / <title> 정규식 파싱
   ↳ 봇 차단(403/418) 시 extractError 반환 → 프론트에서 수동 입력 폼 노출
3. Claude → 광고문구·옵션 표기 제거하고 ko/en 짝으로 정제
4. 네이버 쇼핑 API로 한국 시세 조회 (15건)
5. 알리 검색 URL 생성 (영문 키워드 우선 사용 → 매칭률 ↑)
6. 응답: { source, product, naver, aliexpress, extractError }
```

---

## 기술 스택

### Frontend
- **React 19** (자동 JSX, strict mode)
- **TypeScript 6**
- **Vite 8** (HMR, fast refresh)
- **React Router v7** (브라우저 라우팅, 페이지 간 state 전달)
- **Lucide React** (Sparkles · Trophy · Wallet · Carrot · Zap · Rocket 등 의미 기반 아이콘)
- CSS 변수 기반 테마 시스템 (`[data-theme="dark"]` 단일 셀렉터로 전체 색 전환)

### Backend
- **Spring Boot 4** + **Java 21** (record, virtual thread 가능)
- **RestClient** (Spring 6.1+, 동기 HTTP 클라이언트)
- **Jackson 3** (`tools.jackson.databind` 새 패키지)
- **CompletableFuture** (Claude 병렬 호출, ExecutorService 동시성 제어)
- **Gradle Wrapper**

### 외부 API
- **YouTube Data API v3** — search.list + videos.list (배치 조회로 quota 절약)
- **Anthropic API** — Claude Haiku 4.5 (영상→상품명 / URL→상품명 JSON 추출)
- **Naver Shopping Search API** — 가격·이미지·상점 정보 + Rate Limit 글로벌 throttle

---

## 빠른 시작

### 사전 준비

다음 3개의 API 키 발급 필요:
- [네이버 개발자센터](https://developers.naver.com/) — 검색 API (Client ID/Secret)
- [Google Cloud Console](https://console.cloud.google.com/) — YouTube Data API v3
- [Anthropic Console](https://console.anthropic.com/) — Claude API Key

### 설치

```bash
# 1. 클론
git clone <repo-url>
cd AllPick

# 2. 백엔드 키 설정
cd backend
cp .env.example .env
# .env 파일을 열어 발급받은 키 4개 입력

# 3. 프론트엔드 의존성 설치
cd ../frontend
npm install
```

### 실행

```bash
# 터미널 1 — 백엔드 (포트 8080)
cd backend
./run.sh

# 터미널 2 — 프론트엔드 (포트 5173)
cd frontend
npm run dev
```

브라우저에서 http://localhost:5173 접속.

### 필수 환경변수 (`backend/.env`)

```env
NAVER_CLIENT_ID=
NAVER_CLIENT_SECRET=
YOUTUBE_API_KEY=
ANTHROPIC_API_KEY=
```

`.env`는 `.gitignore`에 포함되어 있어 커밋되지 않습니다.

---

## 디렉토리 구조

```
AllPick/
├── frontend/                        # Vite + React (TS)
│   ├── src/
│   │   ├── pages/
│   │   │   ├── SearchPage.tsx            # 홈 (검색 입력 + CTA 2개)
│   │   │   ├── ResultsPage.tsx           # 가격 비교 결과 (영상 카드 + 5 플랫폼)
│   │   │   ├── CheaperPage.tsx           # 해외직구 (한국 vs 알리)
│   │   │   ├── TournamentEntryPage.tsx   # 토너먼트 카테고리·크기 입력
│   │   │   ├── TournamentPlayPage.tsx    # 1:1 대결 (라운드 진행)
│   │   │   └── TournamentResultPage.tsx  # 우승 제품
│   │   ├── components/
│   │   │   └── ThemeToggle.tsx           # 다크/라이트 토글
│   │   ├── api.ts                        # 백엔드 호출 (search, buildTournament, findCheaper)
│   │   ├── types.ts                      # 공유 타입 (Product, Participant, ...)
│   │   ├── theme.ts                      # 다크모드 훅
│   │   ├── App.tsx                       # 라우터 설정
│   │   └── App.css                       # 전체 스타일 + CSS 변수
│   └── public/
│       ├── favicon.svg                   # 인디고 스파클 아이콘
│       └── icons.svg                     # SVG 스프라이트
│
├── backend/                         # Spring Boot
│   ├── src/main/java/com/allpick/
│   │   ├── controller/
│   │   │   ├── SearchController.java        # POST /api/search
│   │   │   ├── TournamentController.java    # POST /api/tournament/build
│   │   │   └── CheaperController.java       # POST /api/cheaper
│   │   ├── service/
│   │   │   ├── SearchService.java           # 검색 오케스트레이션
│   │   │   ├── TournamentService.java       # 토너먼트 빌드 (병렬 처리)
│   │   │   ├── CheaperService.java          # URL/상품명 → 한·알리 비교
│   │   │   ├── UrlExtractorService.java     # HTML fetch + OG 태그 파싱
│   │   │   ├── SearchLinkBuilder.java       # 쿠팡·Ali·당근·번개 검색 URL
│   │   │   ├── youtube/YouTubeClient.java   # YouTube Data API
│   │   │   ├── llm/ClaudeClient.java        # Anthropic API
│   │   │   └── naver/NaverShoppingClient.java  # 네이버 쇼핑 + Rate Limit + 액세서리 필터
│   │   ├── dto/                             # SearchResponse, TournamentBuild, CheaperResponse 등
│   │   ├── config/CorsConfig.java
│   │   └── BackendApplication.java
│   ├── src/main/resources/application.properties
│   ├── .env.example
│   └── run.sh
│
├── .gitignore
└── README.md
```

---

## 설계 결정 메모

### LLM에게 한·영 동시 추출 요구
영상 제목에 "갤럭시 S26+"만 있어도 Claude가 `Galaxy S26+`도 함께 반환하도록 프롬프트 설계. 네이버는 한글로, 알리는 영문으로 검색하는 게 매칭률이 높음. UI에서도 모델 식별이 쉬워짐.

### 중고 플랫폼은 스크래핑 대신 검색 URL만 생성
당근·번개장터는 공식 API가 없고 ToS상 스크래핑 금지. 쿠팡·알리도 동일. 검색 URL을 만들어 사용자가 직접 그 사이트에서 보도록 위임. 법적·기술적 리스크 회피.

### 네이버 가격 필터 다단계 구성
실제 사용에서 만난 노이즈 패턴들을 단계적으로 차단:
1. 가격 < 500원 (미끼가)
2. 제목에 "대여/렌탈/구독/약정/N개월" (할부·구독료)
3. 중앙값의 10% 미만 (필터 우회한 구독료 잔재)

### 토너먼트 이미지 신중 선정
- `productType=1` (가격비교 매칭) 우선 → 네이버 쇼핑 인기순 상단과 유사한 결과
- 액세서리/교체품/소모품 키워드 제외 (헤드폰의 이어패드, 휴대폰 케이스, 호환 폼 쿠션 등)
- 본품 없으면 null 반환 → 토너먼트 빌더가 후순위로 밀어냄

### Naver API rate limit 처리
- 토너먼트 빌드 시 8~16개 제품을 병렬 조회 → 429 폭증
- 글로벌 동기화 throttle (120ms 최소 간격) 추가로 약 8.3 req/s로 제한
- 단발 검색에는 영향 없음

### 해외직구 페이지의 봇 차단 대처
한국 쇼핑몰들은 Akamai/CloudFlare 봇 차단이 강해서 백엔드 fetch가 자주 403/418 받음.
스크래핑 자체를 우회하기보다 **추출 실패를 1급 시나리오로 인정**:
- 실패 메시지를 친절한 한글로 변환
- 노란색 안내 카드와 함께 "상품명 직접 입력" 폼 자동 노출
- 결과 동작은 자동 추출 성공과 100% 동일

### Spring Boot 4 / Jackson 3 마이그레이션 대응
패키지가 `com.fasterxml.jackson.databind` → `tools.jackson.databind`로 변경됨. `asText()` → `asString()` 등 deprecated API도 정리. 새 `RestClient`로 동기 HTTP 호출 (RestTemplate 대체).

### 다크 모드 — CSS 변수 단일 토글
모든 색을 `:root` 의 CSS 변수에 두고, `[data-theme="dark"]`로 일괄 오버라이드. JS는 `documentElement.dataset.theme`를 설정/저장하는 훅 한 개. 모든 컴포넌트는 변수만 참조하므로 다크모드 대응 코드가 없음.

### 토너먼트 매치 카운터 공식
한 라운드 동안 분모가 변하는 버그(`floor(currentSize / 2)` 사용)를 발견. 정정:
```
totalMatches = (남은 인원 / 2) + (이미 결정된 승자)
```
이 식은 라운드 내내 고정 (16강이면 항상 8, 4강이면 항상 2).

---

## 라이선스

MIT
