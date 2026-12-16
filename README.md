# CatTicket

ソウルの公演情報を地図で探せる Web サービス（仮）。

> **ステータス: 開発中**
> 2025年に Django で作成した初期版（[`legacy`](../../tree/legacy) ブランチ）をもとに、企画・設計からやり直しています。
> サービスの内容は [`docs/design/`](docs/design/README.md) の設計書で決めています。
>
> - **できたもの**: 地図・検索と公演詳細（SC-01・SC-02）、人気順位・人気急上昇・ジャンル別トレンド（SC-03）、KOPIS の日次収集と翻訳（B-01）、駅・コインロッカーの取り込み（B-02）
> - **これから**: 認証、アカウント・お気に入り・レビュー、管理者の画面、テスト工程、公開

## 開発の進め方

実務と同じ工程（企画 → 要件定義 → 基本設計 → 詳細設計 → 実装 → テスト → リリース）で進め、各工程の最後にレビューの関門を置いています。
設計・実装・テスト・レビューは、役割ごとに定義した AI エージェント（[`.claude/agents/`](.claude/agents/)）が担当し、人間（開発者）が要件の決定・レビュー・マージを行います。

| 資料 | 内容 |
|---|---|
| [`CLAUDE.md`](CLAUDE.md) | 開発ルール（工程とゲート、エージェント体制、コーディング規約、Git の流れ） |
| [`docs/design/`](docs/design/README.md) | 設計書（企画書・要件定義書・画面・API・テーブル・バッチ・クラス・UI デザインガイド） |
| [`docs/adr/`](docs/adr/README.md) | 技術選定の記録（なぜその技術にしたか） |
| [Pull requests](../../pulls?q=is%3Apr) | 変更ごとの目的・内容・確認結果 |

## 技術スタック

| 区分 | 技術 |
|---|---|
| バックエンド | Java 21, Spring Boot 4.1, MyBatis, Flyway, Gradle |
| フロントエンド | Angular 22（Angular Material）, TypeScript 6.0 |
| データベース | MySQL 8.4 |
| 外部サービス | Google Maps JavaScript API（地図）, KOPIS Open API（公演データ）, Azure AI Translator（翻訳）, ソウル交通公社の公共データ（駅・コインロッカー） |
| 開発環境 | Docker Compose, VS Code, GitHub Actions（CI） |

## ディレクトリ構成

```
catticket/
├── backend/            Spring Boot（API サーバー・バッチ）
├── frontend/           Angular
├── docs/
│   ├── design/         設計書
│   ├── adr/            技術選定の記録
│   └── learning/       学習記録
├── scripts/            開発用のスクリプト（DB の確認など）
├── .claude/agents/     AI エージェントの定義
├── .github/            CI（GitHub Actions）、Issue・PR のテンプレート
├── docker/mysql/       MySQL 初回起動時のスクリプト
└── compose.yaml        ローカル開発用（MySQL）
```

## ローカルでの起動方法

必要なもの: Docker Desktop、JDK 21（例: Eclipse Temurin）、Node.js（メジャーバージョンは `frontend/.nvmrc`）

1. 環境変数ファイルを作成し、`DB_PASSWORD`・`DB_ROOT_PASSWORD` を任意のランダムな文字列に変更します。

   ```bash
   cp .env.example .env
   ```

   外部サービスのキーは、各サービスで自分で取得して `.env` に設定します（値はリポジトリに書きません）。
   - 公演データ・翻訳（B-01）: `KOPIS_API_KEY`, `AZURE_TRANSLATOR_KEY`, `AZURE_TRANSLATOR_REGION`
   - 地図: `GOOGLE_MAPS_API_KEY`
   - まだ実装していない機能・管理者の登録（B-03）用: `RECAPTCHA_*`, `MAIL_*`, `CATTICKET_ADMIN_*`

   各項目の説明は `.env.example` のコメントにあります。

2. MySQL を起動します。

   ```bash
   docker compose up -d
   ```

3. Spring Boot を起動します（Windows の PowerShell では `.\gradlew.bat bootRun`）。テーブルは Flyway が起動時に作成します。

   ```bash
   cd backend
   ./gradlew bootRun
   ```

4. 別のターミナルで Angular を起動し、`http://localhost:4200` を開きます（`/api` は `http://127.0.0.1:8080` に転送されます）。地図のキーの利用制限のため、`127.0.0.1:4200` ではなく `localhost:4200` を使います。

   ```bash
   cd frontend
   npm ci
   npm start
   ```

## テスト

| 対象 | コマンド | 内容 |
|---|---|---|
| バックエンド | `cd backend && ./gradlew test` | テスト専用 DB を使います（MySQL の起動が必要）。メインのチェックアウトは `test_catticket`、git worktree ではフォルダごとに自動で別の DB になります |
| フロントエンド | `cd frontend && npm test -- --watch=false` | Vitest + jsdom で単体テストを1回実行します。Lint は `npm run lint` |

CI（GitHub Actions、[`.github/workflows/ci.yml`](.github/workflows/ci.yml)）は PR と `main` への push で次の2つのジョブを実行します。

- **Backend build & test**: MySQL 8.4 のサービスを立てて `./gradlew build`
- **Frontend test & build**: `npm ci` → `npm run lint`（警告も失敗）→ 単体テスト → `npm run build`

---

## 한국어

서울의 공연 정보를 지도로 찾는 웹 서비스(가칭).

> **상태: 개발 중**
> 2025년에 Django로 만든 첫 버전([`legacy`](../../tree/legacy) 브랜치)을 바탕으로 기획·설계부터 다시 하고 있습니다.
> 서비스 내용은 [`docs/design/`](docs/design/README.md)의 설계서에서 정하고 있습니다.
>
> - **완성된 것**: 지도·검색과 공연 상세(SC-01·SC-02), 인기 순위·인기 급상승·장르별 트렌드(SC-03), KOPIS 일간 수집과 번역(B-01), 역·물품보관함 가져오기(B-02)
> - **앞으로 할 것**: 인증, 계정·즐겨찾기·리뷰, 관리자 화면, 테스트 공정, 공개

### 개발 진행 방식

실무와 같은 공정(기획 → 요건정의 → 기본설계 → 상세설계 → 구현 → 테스트 → 릴리스)으로 진행하고, 각 공정 끝에 리뷰 관문을 둡니다.
설계·구현·테스트·리뷰는 역할별로 정의한 AI 에이전트([`.claude/agents/`](.claude/agents/))가 맡고, 사람(개발자)이 요건 결정·리뷰·머지를 합니다.

| 자료 | 내용 |
|---|---|
| [`CLAUDE.md`](CLAUDE.md) | 개발 규칙 (공정과 관문, 에이전트 체제, 코딩 규약, Git 흐름) |
| [`docs/design/`](docs/design/README.md) | 설계서 (기획서·요건정의서·화면·API·테이블·배치·클래스·UI 디자인 가이드) |
| [`docs/adr/`](docs/adr/README.md) | 기술 선정 기록 (왜 그 기술을 골랐는지) |
| [Pull requests](../../pulls?q=is%3Apr) | 변경마다의 목적·내용·확인 결과 |

### 기술 스택

| 구분 | 기술 |
|---|---|
| 백엔드 | Java 21, Spring Boot 4.1, MyBatis, Flyway, Gradle |
| 프론트엔드 | Angular 22 (Angular Material), TypeScript 6.0 |
| 데이터베이스 | MySQL 8.4 |
| 외부 서비스 | Google Maps JavaScript API(지도), KOPIS Open API(공연 데이터), Azure AI Translator(번역), 서울교통공사 공공 데이터(역·물품보관함) |
| 개발 환경 | Docker Compose, VS Code, GitHub Actions(CI) |

### 디렉터리 구성

```
catticket/
├── backend/            Spring Boot (API 서버·배치)
├── frontend/           Angular
├── docs/
│   ├── design/         설계서
│   ├── adr/            기술 선정 기록
│   └── learning/       학습 기록
├── scripts/            개발용 스크립트 (DB 확인 등)
├── .claude/agents/     AI 에이전트 정의
├── .github/            CI(GitHub Actions), Issue·PR 템플릿
├── docker/mysql/       MySQL 첫 실행 때의 스크립트
└── compose.yaml        로컬 개발용 (MySQL)
```

### 로컬 실행 방법

필요한 것: Docker Desktop, JDK 21 (예: Eclipse Temurin), Node.js (메이저 버전은 `frontend/.nvmrc`)

1. `cp .env.example .env`로 환경변수 파일을 만들고 `DB_PASSWORD`, `DB_ROOT_PASSWORD`를 임의의 무작위 문자열로 바꿉니다.
   외부 서비스의 키는 각 서비스에서 직접 발급받아 `.env`에 넣습니다(값은 저장소에 쓰지 않습니다).
   - 공연 데이터·번역(B-01): `KOPIS_API_KEY`, `AZURE_TRANSLATOR_KEY`, `AZURE_TRANSLATOR_REGION`
   - 지도: `GOOGLE_MAPS_API_KEY`
   - 아직 구현하지 않은 기능·관리자 등록(B-03)용: `RECAPTCHA_*`, `MAIL_*`, `CATTICKET_ADMIN_*`

   각 항목의 설명은 `.env.example`의 주석에 있습니다.
2. `docker compose up -d`로 MySQL을 실행합니다.
3. `cd backend` 후 `./gradlew bootRun`으로 Spring Boot를 실행합니다(Windows PowerShell은 `.\gradlew.bat bootRun`). 테이블은 Flyway가 시작할 때 만듭니다.
4. 다른 터미널에서 `cd frontend` 후 `npm ci`, `npm start`로 Angular를 실행하고 `http://localhost:4200`을 엽니다(`/api`는 `http://127.0.0.1:8080`으로 전달됩니다). 지도 키의 사용 제한 때문에 `127.0.0.1:4200`이 아니라 `localhost:4200`을 씁니다.

### 테스트

| 대상 | 명령 | 내용 |
|---|---|---|
| 백엔드 | `cd backend && ./gradlew test` | 테스트 전용 DB 사용(MySQL 실행 필요). 메인 체크아웃은 `test_catticket`, git worktree에서는 폴더마다 자동으로 다른 DB가 됩니다 |
| 프론트엔드 | `cd frontend && npm test -- --watch=false` | Vitest + jsdom으로 단위 테스트를 한 번 실행합니다. Lint는 `npm run lint` |

CI(GitHub Actions, [`.github/workflows/ci.yml`](.github/workflows/ci.yml))는 PR과 `main`으로의 push 때 다음 두 잡을 실행합니다.

- **Backend build & test**: MySQL 8.4 서비스를 띄우고 `./gradlew build`
- **Frontend test & build**: `npm ci` → `npm run lint`(경고도 실패) → 단위 테스트 → `npm run build`
