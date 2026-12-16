# GANPAN (간판)

한국 간판 사진으로 한국어를 배우는 앱. 한글을 읽을 줄 아는 외국인(한국 방문 예정자·체류자)을 위해, 간판 카드를 Tinder처럼 오른쪽(안다)·왼쪽(모른다)으로 넘기며 학습합니다.

## 프로젝트 이름에 대하여

- **GANPAN(간판)**: 앱이 다루는 핵심 콘텐츠인 한국의 간판(signboard)을 그대로 이름으로 썼습니다. 로고도 간판 모양에 "간판"을 적은 형태입니다.
- 영문 표기 `GANPAN`은 앱 UI가 영어이고 스토어에서도 검색되도록 로마자로 적은 것입니다.
- 이전 이름은 SignSwipe Korean이었습니다. 코드의 패키지 이름(`com.signswipe.korean`)과 작업 기록에는 이전 이름이 남아 있습니다.

## 문서

- [docs/PRD_SRS.md](docs/PRD_SRS.md): 제품 요구사항(PRD)과 소프트웨어 요구사항 명세(SRS) 통합본
- [docs/APP-DEVELOPMENT-PROMPTS.md](docs/APP-DEVELOPMENT-PROMPTS.md): 강의 순서에 따른 00~12단계 실행 프롬프트
- [docs/PROGRESS.md](docs/PROGRESS.md): 단계별 진행 상태와 작업 기록
- [AGENTS.md](AGENTS.md): 에이전트 작업 규칙
- [design/prototype/index.html](design/prototype/index.html): 요구사항 기반 인터랙티브 HTML 프로토타입 (`index.html#gallery`로 간판 일러스트 모아보기)
- [design/DESIGN_RATIONALE.md](design/DESIGN_RATIONALE.md): 프로토타입 디자인 판단과 근거
- [design/PHOTO_CREDITS.md](design/PHOTO_CREDITS.md): 실제 사진의 출처·작성자·라이선스
- [design/CLAUDE_DESIGN_BRIEF.md](design/CLAUDE_DESIGN_BRIEF.md): 간판 이미지 28장 제작 요청서
- [tools/generate_audio.py](tools/generate_audio.py): Typecast "부끄" 음성으로 단어·예문 발음을 미리 생성하는 스크립트

## 음성 파일에 대하여

발음 음성(MP3)은 Typecast "부끄" 목소리로 생성한 파일이라 이용 조건 문제로 공개 저장소에서는 제외했습니다(저장소 전체 이력에서 제거). 음성 파일이 없으면 앱은 기기의 한국어 TTS로 대신 읽어 줍니다. 원래 음성을 쓰려면 아래 방법으로 직접 다시 만드세요.

## 음성 다시 만들기

`.env.example`을 `.env`로 복사해 `TYPECAST_API_KEY`를 넣은 뒤 실행합니다. `.env`는 커밋되지 않습니다.

```bash
python tools/generate_audio.py
```
