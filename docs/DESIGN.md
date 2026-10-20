# SignSwipe Korean 설계서 (Android, Kotlin)

| 항목 | 내용 |
|---|---|
| 문서 버전 | 0.3 (전체 재검토 반영, 2026-10-21) |
| 작성일 | 2026-10-21 |
| 기준 문서 | [PRD_SRS.md](PRD_SRS.md) v0.12, HTML 프로토타입 `design/prototype/index.html` (충돌 시 HTML 우선, 예외는 SRS 14.5) |
| 작성 | Claude (요청: 최재혁) |

이 문서는 "어떻게 만들 것인가"를 정합니다. 무엇을 만드는지는 SRS, 언제 만드는지는 [IMPLEMENTATION-PLAN.md](IMPLEMENTATION-PLAN.md)에 있습니다. 표시: **[사용자 결정]**은 사용자가 정한 것, 나머지는 SRS를 바탕으로 설계자가 정한 것입니다.

---

## 1. 설계 원칙

| 원칙 | 이 앱에서의 뜻 |
|---|---|
| 변경에 강한 구조 | 바뀔 가능성이 큰 것(스케줄 알고리즘, 콘텐츠 형식, 저장 방식, 화면)을 인터페이스 뒤에 둔다. 학습 규칙은 화면과 저장소를 몰라야 한다 |
| 경량 계층 분리 | `ui → domain ← data` 세 계층만 둔다. 계층마다 모듈을 나누지 않고 한 모듈 안의 패키지로 나눈다(작은 앱이라 빌드 설정 비용이 이득보다 큼) |
| 의존성 주입(DI) | 생성자 주입. 앱 전체의 객체 그래프는 `AppContainer` 하나가 만든다. Hilt·Koin 같은 프레임워크는 쓰지 않는다(애너테이션 처리·학습 비용 없이 테스트에서 가짜 객체로 바꿔 끼우기 쉬움) |
| TDD | domain 계층은 테스트를 먼저 쓰고 구현한다(빨강 → 초록 → 정리). data 계층은 실제 SQLite(Robolectric)로 시험한다 |
| 백엔드 없음 **[사용자 결정 D-21]** | 네트워크 권한을 선언하지 않는다. 콘텐츠는 빌드 때 `assets`에 넣고 동적으로 내려받지 않는다 |
| 다국어 **[사용자 결정 D-37]** | UI 문자열은 리소스, 콘텐츠 번역은 언어 코드별 필드. 언어 추가 시 코드 변경 없음. 직역 금지 |
| 과잉 설계 금지 | 지금 요구사항에 없는 일반화(플러그인 구조, 다중 사용자, 서버 동기화 추상화)는 만들지 않는다 |

## 2. 기술 스택

| 영역 | 선택 | 메모 |
|---|---|---|
| 언어·빌드 | Kotlin 2.x, Gradle Kotlin DSL, 버전 카탈로그(`gradle/libs.versions.toml`) | JDK는 Android Studio 내장 JBR |
| SDK | minSdk 26, targetSdk·compileSdk 36 | PC에 설치된 SDK(android-36, build-tools 36) 기준 |
| UI | Jetpack Compose(Material 3), Navigation Compose | 화면 6개 + 시트 3개 |
| 비동기 | Kotlin Coroutines, Flow | ViewModel은 `StateFlow`로 화면 상태 노출 |
| 저장 | Room(SQLite), DataStore(Preferences) | 판정 기록은 Room, 설정은 DataStore |
| 직렬화 | kotlinx.serialization | 콘텐츠 JSON 읽기 |
| 이미지 | `BitmapFactory`(크기 줄여 디코딩) + 작은 메모리 캐시 | 외부 이미지 라이브러리 없이 assets에서 직접 |
| 음성 | `MediaPlayer`(assets의 MP3), `TextToSpeech`(대체) | |
| 알림 | `AlarmManager`(하루 1회, 정확도 낮은 알람) + `BroadcastReceiver` | Android 13+는 알림 권한 요청 |
| 테스트 | JUnit4, kotlinx-coroutines-test, Robolectric(Room·DataStore), Compose UI Test(실기기) | |

## 3. 프로젝트 구조

```text
android/                        ← Android 프로젝트 루트(저장소 안 새 폴더)
  settings.gradle.kts, build.gradle.kts, gradle/libs.versions.toml, gradlew
  app/
    build.gradle.kts            ← 플레이버 2개: shared, coursework
    src/main/java/com/signswipe/korean/
      core/                     ← 시간(Clock, StudyDay), 공통 결과 타입
      domain/
        model/                  ← Card, Deck, Rating, CardState, Review, Settings …
        scheduler/              ← Scheduler 인터페이스, Fsrs45Scheduler
        session/                ← SessionPlanner, SessionEngine(상태 기계), SessionSummary
        progress/               ← StreakCalculator, ProgressCalculator, TripGoal
        geometry/               ← 사진 배치·하이라이트 사각형 계산(HTML의 photoLayout 이식)
        repository/             ← 저장소 인터페이스(ContentRepository, ReviewRepository, SettingsRepository …)
        usecase/                ← 화면이 쓰는 동작 묶음(StartSession, JudgeCard, Undo …)
      data/
        content/                ← assets JSON 읽기, ContentRepositoryImpl
        db/                     ← Room 엔티티·DAO·AppDatabase, ReviewRepositoryImpl
        settings/               ← DataStore, SettingsRepositoryImpl
        audio/                  ← AudioPlayer 구현(MediaPlayer + TTS 대체)
        system/                 ← 알림 예약, 메일 Intent, 무음 모드 확인
      di/AppContainer.kt
      ui/
        theme/                  ← 색·글꼴·간격 토큰(HTML CSS 변수에서 옮김)
        navigation/
        onboarding/ home/ study/ summary/ saved/ settings/ sheets/
      SignSwipeApp.kt, MainActivity.kt
    src/main/assets/content/    ← 공유 22장(라이선스 확인): cards.json, images/, audio/
    src/coursework/assets/content-private/   ← 수업용 모의 68장(깃 제외)
    src/main/res/values/strings.xml          ← 영어(기본)
    src/main/res/values-ja/                  ← 일본어(구조만, 9.2)
    src/test/ …                 ← JVM 단위 테스트(domain, data with Robolectric)
    src/androidTest/ …          ← Compose UI 테스트(실기기)
tools/export_content.mjs        ← 프로토타입 데이터 → assets JSON 변환(5.1)
```

**플레이버** 두 개를 둡니다.
- `shared`: 라이선스가 분명한 22장만. 깃에 들어가고, 공개해도 되는 빌드.
- `coursework`: 22장 + 수업용 모의 68장(90장). 모의 사진·데이터는 `.gitignore` 대상이라 이 PC에서만 빌드됩니다. 실기기 시연은 이 빌드로 합니다. 공개 전에 사진을 바꿔야 합니다(SRS 8장).

## 4. 계층과 의존 규칙

```text
ui (Compose 화면, ViewModel) ──▶ domain (규칙, 모델, 저장소 인터페이스) ◀── data (Room, DataStore, assets, Android API)
                                        ▲
                               di/AppContainer가 data 구현을 domain 인터페이스에 연결
```

- **domain**은 순수 Kotlin입니다. `android.*` 패키지를 import하지 않습니다. 그래서 JVM 테스트만으로 학습 규칙 전부를 시험할 수 있습니다.
- **data**는 domain의 저장소 인터페이스를 구현합니다. Room 엔티티는 data 밖으로 나가지 않고 domain 모델로 바꿔서 넘깁니다.
- **ui**는 ViewModel이 use case를 호출하고 화면 상태(`UiState`)를 `StateFlow`로 내보냅니다. 화면 함수(Composable)는 상태를 그리고 이벤트를 ViewModel에 넘기기만 합니다.
- 시간은 `Clock` 인터페이스로만 얻습니다(`System.currentTimeMillis()` 직접 호출 금지). 테스트에서 시간·시간대를 마음대로 바꾸기 위해서입니다.
- 이 규칙은 테스트로 지킵니다: `domain` 패키지 소스에 `import android`가 있으면 실패하는 단순 검사 테스트를 둡니다.

## 5. 콘텐츠

### 5.1 콘텐츠 만들기(빌드 전, 한 번)
HTML 프로토타입의 카드 데이터(`index.html`의 `CARDS`·`PHOTOS`·`SIGNS`, `private-deck*.js`)를 `tools/export_content.mjs`가 읽어 JSON으로 내보냅니다. 사진과 음성은 그대로 복사합니다(사진은 이미 긴 변 1080px, D-35).

```json
{
  "contentVersion": 1,
  "decks": [{ "id": "health", "order": 2, "title": { "en": "Health & emergency", "ja": null } }],
  "cards": [{
    "id": "c08", "deck": "health", "order": 1, "difficulty": 1,
    "priority": "general", "essentialGroup": null,
    "ko": "약국", "romanization": "yakguk",
    "meaning": { "en": "pharmacy", "ja": null },
    "tags": ["place", "Sino-Korean"],
    "exampleKo": "근처에 약국 있어요?", "example": { "en": "Is there a pharmacy nearby?", "ja": null },
    "tip": { "en": "…", "ja": null },
    "sign": { "ko": "더건강한 약국", "romanization": "…", "meaning": { "en": "…", "ja": null } },
    "image": { "path": "images/c08.jpg", "w": 1080, "h": 810,
               "quads": [[[0.24,0.35],[0.30,0.36],[0.30,0.41],[0.24,0.40]]] },
    "credit": { "author": "Rickinasia", "license": "CC BY-SA 4.0", "url": "https://…", "private": false },
    "audio": { "word": "audio/c08_word.mp3", "example": "audio/c08_ex.mp3" }
  }]
}
```

- 프로토타입의 `box + ang` 표기는 내보낼 때 네 꼭짓점(`quads`)으로 바꿉니다. 앱은 네 꼭짓점만 압니다(FR-CB-04).
- `priority`·`essentialGroup`은 지금 모두 `general`·`null`입니다. 필수 카드 30장은 Phase 8에서 사용자 확인을 받아 채웁니다.
- 번역이 없는 언어는 `null`로 둡니다. 앱은 `null`이면 영어로 대체합니다.

### 5.2 앱에서 읽기
`ContentRepositoryImpl`이 시작할 때 `content/cards.json`과(있으면) `content-private/cards.json`을 읽어 합칩니다. 카드 id가 겹치면 시작 시 오류로 처리합니다(테스트로 확인). 읽은 결과는 메모리에 한 번만 둡니다(500장이어도 텍스트는 수백 KB).

## 6. 데이터 저장

### 6.1 Room 스키마(SRS 16.2를 Android에 맞춤)

| 테이블 | 열 | 메모 |
|---|---|---|
| `reviews` | `id`(UUID 문자열), `cardId`, `rating`(1·2·3), `flippedBefore`, `mode`(scheduled/practice/weak/essential), `level`(1~3), `isSessionRepeat`, `voidsReviewId`(nullable), `sessionId`, `reviewedAt`(epoch ms), `studyDay`(yyyy-MM-dd) | **추가만 함**(지우거나 고치지 않음). 되돌리기는 취소 행을 추가 |
| `card_states` | `cardId`(PK), `stability`, `difficulty`, `dueDay`, `lastReviewDay`, `reps`, `lapses`, `firstJudgmentDay`, `lastFirstRating`, `schedulerVersion` | `reviews`를 다시 계산해 만들 수 있는 캐시 |
| `bookmarks` | `cardId`(PK), `createdAt` | |
| `weak_cards` | `cardId`(PK), `addedAt` | 약한 카드 목록(FR-BM-03) |
| `streak_days` | `studyDay`(PK), `completedBy`(session/practice) | |
| (없음) | | 필수 카드 이어 풀기 위치는 테이블 대신 설정(6.2)의 `essentialPosition`에 저장(구현 시 변경: 값 하나라 더 단순) |

- 판정 1건은 **한 트랜잭션**으로 저장합니다: `reviews` 추가 + `card_states` 갱신 + 필요하면 `weak_cards` 추가(NFR-06).
- 스키마 버전을 올릴 때는 Room 마이그레이션을 쓰고, `reviews`는 절대 지우지 않습니다(FR-OF-05).

### 6.2 설정(DataStore)
`onboarded`, `uiLanguage`(en), `contentLanguage`(en), `dailyNew`(5~30, 기본 10), `tripDate`, `retention`(0.80~0.95, 기본 0.90), `autoAudio`, `haptics`, `reminder`(on/off, 시각 20:00), `selectedDecks`, `difficulties`, `studyMode`·`tripRange`·`essentialPosition`·`level`·`declinedLevels`(Phase 8~9), `newDoneDay`·`newDoneCount`(오늘 쓴 신규 수).

## 7. domain 핵심 구성요소

### 7.1 학습일과 시간 (`core/StudyDay`)
- 학습일 = 기기 현지 시각에서 4시간을 뺀 날짜(FR-SR-05). `StudyDayCalculator(clock, zoneProvider)`.
- 판정 시각이 마지막 판정보다 이르면(시계를 되돌림) 마지막 판정 시각으로 보정합니다(SRS 15.12).

### 7.2 스케줄러 (`domain/scheduler`)
```kotlin
interface Scheduler {
    val version: String
    fun next(state: CardState?, rating: Rating, today: LocalDate, retention: Double): CardState
}
```
- 구현은 `Fsrs45Scheduler`: FSRS-4.5 공식과 공개 기본 파라미터 17개를 코드에 상수로 고정합니다(FR-SR-07). 버전 문자열 `"fsrs-4.5-default"`를 `card_states.schedulerVersion`에 저장합니다.
- 판정 대응: 모른다 → Again, 애매함(뜻 보고 안다) → Hard, 안다 → Good(FR-SR-02).
- **D-32**: 처음 판정이 Good이면 첫 간격을 최소 7일로 올립니다(FR-SR-10).
- 간격은 일 단위로 반올림하고 최소 1일입니다.
- 정해진 숫자 결과를 고정한 기준 테스트(골든 테스트)를 둡니다. 나중에 공식을 바꾸면 이 테스트가 바로 알려 줍니다.

### 7.3 기록 재생 (`ReplayEngine`)
`reviews`를 `reviewedAt`, 같으면 `id` 순으로 읽어 `card_states`를 다시 만듭니다(FR-OF-04a). 규칙:
1. 취소된 판정(`voidsReviewId`가 가리키는 행)과 취소 행 자신은 건너뜁니다.
2. 연습·약한 카드·다시 풀기(`isSessionRepeat`) 판정은 스케줄을 바꾸지 않습니다.
3. 같은 카드의 같은 학습일에서는 첫 정규 판정만 반영합니다(FR-SR-04).

평소에는 판정할 때 바로 `card_states`를 갱신하고, 재생은 복구·되돌리기 확인·테스트에 씁니다. "평소 갱신 결과 == 재생 결과"를 무작위 판정 기록으로 확인하는 테스트를 둡니다(NFR-13).

### 7.4 세션 계획 (`SessionPlanner`)
HTML의 `plan()`·`pickNew()`를 그대로 옮깁니다(HTML 우선).
- 정규 세션 = 복습 대기(복습일이 오래된 순, 최대 30) + 신규(오늘 남은 신규 한도 안, 최대 10).
- 신규는 난이도 1 → 2 → 3, 같은 난이도 안에서 선택한 덱을 번갈아 뽑습니다(FR-SW-01).
- 덱·난이도 필터는 신규에만 적용(FR-DK-02a).
- 할 카드가 없으면 선택한 덱에서 무작위 10장으로 자유 연습(스케줄 미반영, 무작위 시드를 주입해 테스트 가능하게).

### 7.5 세션 엔진 (`SessionEngine`, 상태 기계)
화면과 저장을 모르는 순수 상태 기계입니다. 입력(동작)을 받아 새 상태와 **저장 명령**(`Effect`)을 돌려줍니다. ViewModel이 명령을 저장소에 실행합니다.

| 상태 | 동작 | 결과 |
|---|---|---|
| 앞면 | 뜻 보기 | `peeked=true`, 뒷면 표시 |
| 앞면/뒷면 | 안다 | 판정(뜻 봤으면 Hard, 아니면 Good) 저장 → 다음 카드. Good이면 "뜻 보기" 칩 4.5초 표시(HTML) |
| 앞면 | 모른다 | Again 저장 → **대기 상태**(뒷면 자동 표시, FR-SW-05) |
| 뒷면(뜻 본 뒤) | 모른다 | Again 저장 → 바로 다음 카드(FR-SW-07) |
| 대기 | 다음/아무 방향 스와이프/✕/✓ | 새 판정 없이 다음 카드 |
| 앞면 | 위로 스와이프·🔖 | 북마크 토글(판정 아님) |
| 아무 때 | 되돌리기 | 직전 판정 취소 행 저장, 카드·약한 목록·신규 수 원복(FR-SW-09) |
| 묶음 끝 | – | 틀린 카드가 있으면 "다시 풀기 / 나중에" 질문(D-31), 없으면 요약 |
| 다시 풀기 | – | 틀린 카드를 처음 순서대로 한 번, `isSessionRepeat=true`, "복습" 표시 |

- "모른다"와 "뜻 보고 안다"는 약한 카드 목록에 넣습니다(FR-BM-03). 약한 카드 연습에서 뜻 보기 없이 "안다"면 목록에서 뺍니다.
- 되돌리기는 세션 안에서만, 쌓인 만큼 연속으로 가능합니다.

### 7.6 진행도·요약·스트릭
- **요약**: 판정 수, 정답률(세션에서 처음 본 판정 중 뜻 보기 없는 "안다" 비율), 새로 알게 된 수, 걸린 시간, 다시 볼 단어, 내일 복습 예정 수(FR-PG-01, HTML 요약 화면).
- **스트릭**: 정규 세션을 끝까지 완료하거나, 할 카드가 없을 때 자유 연습을 1회 완료하면 +1. 전날 기록이 없으면 1로. 시간대 변경으로 학습일이 건너뛰어지면 끊지 않음(FR-PG-02).
- **여행일 목표**(핵심 Phase, HTML 그대로): 여행일을 넣으면 `ceil(남은 신규 카드 / 남은 일수)`를 5~30으로 잘라 하루 신규 수로 제안. Phase 8에서 "여행 날짜 맞춤" 모드(범위 선택, 25장 초과 안내)로 확장.
- **덱 진행률**: 익힘 / 알게 됨 / 학습 중 / 새 카드(SRS 13.2).

### 7.7 사진 배치와 하이라이트 (`domain/geometry`)
HTML의 `quadOf`·`photoLayout`·`growQuad`·`cropSvg`를 순수 함수로 옮깁니다.
- 입력: 사진 크기, 네 꼭짓점(비율 좌표), 표시 틀의 너비·높이. 출력: 사진을 그릴 위치·배율, 흐린 배경 필요 여부, 화면 좌표의 사각형.
- 규칙: 단어가 잘리지 않게 필요하면 사진을 줄이고 흐린 배경을 깜(FR-CB-04). 앞면은 **실제 카드 비율**로 계산합니다(10월 수정에서 3:4 고정 때문에 12장이 잘렸던 문제).
- 선 두께는 표시 크기에 비례(파란 4, 흰 8 기준).
- 테스트: 90장 전체에 대해 "사각형이 표시 영역 안에 있음"을 카드 비율 3가지(3:4, 실제 폰 카드, 뒷면 2:1 크롭)로 확인합니다.

## 8. UI 설계

### 8.1 화면과 내비게이션
`Onboarding → Home ⇄ Study → Summary`, `Home → Saved`, `Home → Settings`. 시트: 검색, 뜻 보기(안다 뒤 칩), 신고.

| 화면 | 내용(HTML 기준) | ViewModel |
|---|---|---|
| 온보딩 | 소개 → 언어(영어, 일본어·중국어는 "준비 중") → 한글 읽기 자가 확인 → 여행일(선택, 하루 목표 제안). 복습 방식 단계는 만들지 않음(D-31). Phase 8에서 모드 선택 추가 | `OnboardingViewModel` |
| 홈 | 오늘 할 카드 수, 시작, 약한 카드 연습 행, 여행 D-day, 덱 격자(선택·진행률), 검색 아이콘 | `HomeViewModel` |
| 학습 | 진행 막대, 닫기, 카드 스택(뒤에 다음 카드), 뜻 보기 버튼, 하단 ↺ ✕ ✓ 🔖, 다시 풀기 안내 화면 | `StudyViewModel` |
| 요약 | 정답률 링, 판정·신규·시간, 스트릭, 다시 볼 단어, 다음 복습, 완료·한 번 더 | `SummaryViewModel` |
| 저장 | 북마크 / 약한 카드 탭, 연습 시작 | `SavedViewModel` |
| 설정 | 하루 신규 수, 여행일, 목표 기억률, 자동 발음, 햅틱, 알림, 난이도(Basic/Common/Extra), 기기 저장 안내, 뜻풀이 언어, 데이터 삭제, 음성 표기 | `SettingsViewModel` |

### 8.2 카드 스택과 제스처
- 카드 2장을 겹쳐 그리고(위 카드 + 뒤 카드 살짝 작게), 위 카드만 드래그합니다.
- 판정 임계값(FR-SW-03): 가로 이동 > 카드 너비 30%, 또는 속도 > 800dp/s이면서 이동 > 30dp. 위로: 이동 ≥ 140dp이고 가로의 1.3배 이상이면 북마크.
- 드래그 중 KNOW / DON'T KNOW / SAVED 오버레이를 이동 비율만큼 진하게(글자 + 아이콘, 색만으로 구분하지 않음).
- 날아가기는 약 420ms, 회전 ±22°(HTML 값). 뒤집기는 Y축 회전. 시스템 "애니메이션 제거" 설정이면 페이드로 대체(NFR-09).
- 접근성: 카드에 사용자 지정 동작(안다, 모른다, 뜻 보기, 저장)을 붙입니다. 판정 전에는 뜻이 화면과 스크린리더 어디에도 없습니다(FR-SW-13).

### 8.3 테마
HTML CSS 변수(파랑·하양 팔레트, 곡률, 그림자)를 `ui/theme`의 토큰으로 옮깁니다. 색 값은 HTML에서 그대로 가져옵니다(D-23, 구체 값은 HTML이 기준).

### 8.4 음성
`AudioPlayer` 인터페이스: `play(cardId, kind)`. 구현은 assets MP3를 `MediaPlayer`로 재생하고, 파일이 없으면 기기 한국어 TTS, 그것도 없으면 버튼 비활성화(FR-CB-02). 자동 발음은 설정이 켜져 있고 기기가 무음·진동이 아닐 때만(FR-CB-03).

## 9. 다국어 **[사용자 결정 D-37]**

### 9.1 구조
| 대상 | 저장 위치 | 언어 추가 방법 |
|---|---|---|
| UI 문자열(버튼, 안내) | `res/values/strings.xml`(영어 기본), `res/values-ja/strings.xml` | 폴더 하나 추가. 코드 변경 없음 |
| 콘텐츠 번역(뜻, 예문 번역, 팁, 간판 전체 뜻, 덱 이름) | `cards.json`의 `{ "en": …, "ja": … }` | 값 채우기. 코드 변경 없음 |
| 사용 가능한 언어 목록 | `SupportedLanguages`(언어 코드, 이름, `ready` 여부) | 번역 검수가 끝나면 `ready=true` |

- MVP: 영어 완성. 일본어는 `ready=false`라 언어 선택 화면에 "준비 중"으로 보입니다(HTML과 같음).
- 대체 규칙: 선택 언어 값이 없으면 영어. 영어도 없으면 카드를 건너뛰지 않고 한국어만 보여 줍니다(로그 기록).
- 문자열에 숫자·복수가 들어가면 `plurals`·자리표시자를 씁니다(문장을 코드에서 이어 붙이지 않음).
- 한국어 단어·로마자·음성은 언어와 무관하게 하나입니다.

### 9.2 번역 원칙: 직역 금지
1. 영어 뜻을 다시 일본어로 옮기지 않습니다. **한국어 원문에서 바로**, 그 언어 사용자가 실제로 쓰는 말로 씁니다.
2. 그 나라에 비슷한 것이 있으면 그 말을 쓰고 차이를 짚습니다. 예: "PC방" → 일본어는 「ネットカフェ」에 가깝지만 "게임 중심이고 숙박용이 아님"을 팁에 씁니다. "찜질방" → 「スーパー銭湯」에 가깝지만 찜질(한증)과 밤샘 휴식이 특징이라고 씁니다.
3. 예문은 그 언어로 자연스럽게 다시 씁니다(구조를 맞추려고 어색하게 만들지 않음).
4. 한자어는 일본어 사용자에게 도움이 될 때만 한자를 함께 보여 줍니다(예: 약국 = 薬局). 뜻이 다른 한자어(예: "공부")는 주의 문구를 붙입니다.
5. 번역 검수자는 그 언어 원어민입니다(SRS 8장의 2단계 검수에 언어별 검수 추가).

## 10. 오류·예외 처리(SRS 15.12)

| 상황 | 처리 |
|---|---|
| 세션 중 강제 종료 | 판정마다 트랜잭션 저장이라 유실 없음. 다시 열면 홈에서 새 세션 |
| 이미지·음성 파일 없음·손상 | 그 카드는 건너뛰고 로그. 음성만 없으면 TTS 대체 |
| 콘텐츠 JSON 오류·id 중복 | 시작 시 오류 화면(개발 중 바로 발견), 테스트로 사전 차단 |
| 시계 되돌림 | 판정 시각 보정(7.1) |
| 시간대 변경 | 학습일로 해석, 스트릭 보호 |
| 여행일이 지남 | D-day 대신 "In Korea" 표시, 하루 신규 수 유지 |

## 11. 테스트 전략

### 11.1 종류와 위치
| 종류 | 대상 | 도구 | 실행 |
|---|---|---|---|
| 단위(TDD) | domain 전부: 학습일, 스케줄러, 재생, 계획, 세션 엔진, 요약, 스트릭, 여행 목표, 기하 | JUnit4 | PC(`gradlew testSharedDebugUnitTest`) |
| 저장 | Room DAO·트랜잭션·마이그레이션, DataStore | Robolectric + 메모리 DB | PC |
| 콘텐츠 | 실제 `cards.json` 전체: 필수 필드, id 중복, 파일 존재, 사각형 범위 | JUnit4 | PC, 두 플레이버 모두 |
| ViewModel | 이벤트 → 상태 | coroutines-test, 가짜 저장소 | PC |
| UI | 스와이프·버튼·뜻 숨김·접근성 동작 | Compose UI Test | 실기기(USB 디버깅) |
| 수동 | 인수 기준(SRS 20장) 점검표 | – | 실기기 |

### 11.2 꼭 넣을 테스트 케이스
**학습일·시간**: 03:59와 04:00 경계 / 서울↔뉴욕 시간대 변경 / 시계를 되돌린 판정 / 자정 넘어 이어진 세션.
**스케줄러**: 새 카드 Good → 7일 이상 / 새 카드 Hard·Again 간격 / 목표 기억률 0.8·0.95에서 간격 비교 / 같은 입력 같은 출력 / 골든 값 고정 / 익힘(21일 이상) 판정과 해제.
**재생**: 취소 판정 건너뛰기 / 같은 날 두 번째 판정 무시 / 연습·다시 풀기 판정 무시 / 평소 갱신 == 재생(무작위 1,000건) / 순서가 같은 기록은 어느 기기에서도 같은 결과.
**세션 계획**: 복습 30장 상한·오래된 순 / 오늘 남은 신규 수 / 난이도 순서와 덱 번갈아 뽑기 / 덱을 꺼도 복습은 나옴 / 할 카드 없음 → 자유 연습 / 신규 소진.
**세션 엔진**: 뜻 보고 안다 = Hard / 뜻 보고 모른다 = Again이고 대기 없음 / 모른다 → 대기 → 다음은 새 판정 없음 / 북마크는 판정 아님·뒷면에서 안 됨 / 되돌리기 연속 3번 / 되돌리기 후 약한 목록·신규 수 원복 / 틀린 카드 없으면 다시 풀기 질문 없음 / 다시 풀기 순서·한 번만 / 다시 풀기는 스케줄 불변 / 약한 카드 연습에서 깨끗한 안다만 목록에서 뺌.
**요약·스트릭**: 정답률 계산(뜻 본 안다 제외) / 중간 종료는 스트릭 안 셈 / 할 카드 없을 때 연습 완료는 셈 / 같은 날 두 번 완료해도 +1.
**여행 목표**: 남은 일수 0·1·100 / 5~30 자르기 / 오늘이거나 지난 날짜.
**기하**: 90장 × 세 가지 비율에서 사각형이 틀 안 / 가장자리 단어는 흐린 배경 / 선 두께 비례.
**콘텐츠·다국어**: 일본어 값 없으면 영어 / 지원하지 않는 기기 언어 → 영어 / 모든 UI 문자열이 리소스에 있음(코드 안 하드코딩 검사).
**저장**: 판정 트랜잭션 원자성(중간 실패 시 아무것도 안 남음) / 데이터 삭제 후 첫 실행 상태 / 마이그레이션 시 reviews 보존.

## 12. 성능·용량
- 다음 카드 사진을 미리 디코딩합니다(NFR-02). 화면 크기에 맞춰 `inSampleSize`로 줄여 디코딩해 메모리를 아낍니다.
- 500장 기준 사진 약 46MB + 음성 약 75MB(장당 단어·예문 2개 × 75KB). 120MB 목표(NFR-04)를 넘을 수 있어 음성 재인코딩이 필요할 수 있습니다. 실제 크기는 Phase 7에서 재고, 넘으면 사용자에게 알립니다.

## 13. 보안·개인정보
- 네트워크 권한 없음. 학습 기록은 앱 내부 저장소에만 있음.
- Typecast 키는 저장소 루트 `.env`에만 있고 `.gitignore` 대상(2026-10-21 확인). 앱에는 들어가지 않습니다(음성은 미리 만든 파일).
- Android 자동 백업에 DB와 설정을 포함해 기기 변경 시 복원 가능성을 둡니다(FR-AC-04). 설정 화면 안내 문구는 SRS대로.

## 14. 작업 방식
- 기준 브랜치 `master` **[사용자 결정]**. 문서 커밋 후 `feature/android-app` 브랜치에서 개발합니다.
- Phase마다: 구현 → 커밋 → 코드 리뷰(명백한 버그나 버그를 일으킬 것이 명백한 것만) → 수정 커밋. 커밋 메시지는 한국어.
- 각 Phase 끝에 `docs/PROGRESS.md`에 기록하고, 실행한 검증만 "검증함"으로 적습니다.

## 15. 구현 결과와 설계 대비 차이 (2026-10-22)
| 항목 | 설계 | 구현 | 이유 |
|---|---|---|---|
| 필수 카드 이어 풀기 위치 | Room `essential_progress` 테이블 | DataStore `essentialPosition` | 값 하나라 테이블이 과함 |
| 라이브러리 버전 | 최신 | Compose BOM 2025.08.00 등 SDK 36에 맞는 버전 | 최신판이 PC에 없는 SDK 37을 요구 |
| 아이콘 | (미정) | 기호 문자(✕ ✓ ↺ ☆ 🔊) | 아이콘 라이브러리 추가 없이 |
| 학습 화면 ViewModel 테스트 | ViewModel 테스트(11.1) | 없음. 세션 엔진 단위 테스트와 기기 화면 테스트로 대신 | 시간 |
| 사진 파일 누락 시 카드 건너뛰기(10장) | 건너뛰기 | 미구현(사진 자리만 어둡게). 번들 콘텐츠 테스트가 빌드 전에 파일 존재를 보장 | 실제로 생기지 않음 |
| 시간대 변경으로 하루가 건너뛰어질 때 스트릭 보호 | 보호 | 연속일 계산만 | 시간 |
| 테스트(11.2) 중 아직 없는 것 | 11.2 목록 전부 | 없음: DataStore 저장 테스트, 자정을 넘긴 세션, 마이그레이션(DB가 아직 v1), ViewModel 테스트. 재생 테스트는 무작위 1,000건 대신 300건·200건 | 시간. 하드코딩 문구 검사는 2026-10-21에 추가(LayerRulesTest) |
| 터치 영역 48dp(NFR-14) | 모든 조작 요소 48dp 이상 | 일부 작음: 닫기 40dp, 상단 아이콘 44dp, 설정 −/+ 36dp, 글자 조각 빈칸 46dp, 예문 재생 34dp, 설정 칩 | 화면 확인 없이 고치면 배치가 깨질 수 있어 보류(실기기 확인 뒤 수정 권장) |
| 판정 id | UUID v7 | UUID v4(순서는 reviewedAt) | 순서를 id에 의존하지 않아 v7이 필요 없음 |
