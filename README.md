<div align="center">

[![Typing SVG](https://readme-typing-svg.demolab.com/?font=Noto+Sans+KR&weight=800&size=30&pause=2000&color=4338CA&center=true&vCenter=true&width=800&height=80&lines=%F0%9F%90%B1+CatTicket+%3A+Seoul+Performance+Map;%F0%9F%90%B1+CatTicket+%3A+%EC%84%9C%EC%9A%B8+%EA%B3%B5%EC%97%B0+%EC%A0%95%EB%B3%B4+%EC%A7%80%EB%8F%84+%EC%84%9C%EB%B9%84%EC%8A%A4;%F0%9F%90%B1+CatTicket+%3A+%E3%82%BD%E3%82%A6%E3%83%AB%E3%81%AE%E5%85%AC%E6%BC%94%E6%83%85%E5%A0%B1%E3%82%92%E5%9C%B0%E5%9B%B3%E3%81%A7%E6%8E%A2%E3%81%99)](https://github.com/DenverCoder1/readme-typing-svg)

**ソウルの公演情報を地図で探せる Web サービス**<br>
**서울의 공연 정보를 지도로 찾는 웹 서비스**

![status](https://img.shields.io/badge/status-%E9%96%8B%E7%99%BA%E4%B8%AD%20%2F%20%EA%B0%9C%EB%B0%9C%20%EC%A4%91-F59E0B?style=flat-square)

![Java](https://img.shields.io/badge/Java-21-007396?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.2-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![MyBatis](https://img.shields.io/badge/MyBatis-Starter%204.1.0-DC382D?style=flat-square)
![Flyway](https://img.shields.io/badge/Flyway-%E2%9C%94-CC0200?style=flat-square&logo=flyway&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8.4-4479A1?style=flat-square&logo=mysql&logoColor=white)
![Angular](https://img.shields.io/badge/Angular-22-DD0031?style=flat-square&logo=angular&logoColor=white)
![TypeScript](https://img.shields.io/badge/TypeScript-6.0-3178C6?style=flat-square&logo=typescript&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=flat-square&logo=docker&logoColor=white)
![GitHub Actions](https://img.shields.io/badge/GitHub%20Actions-CI-2088FF?style=flat-square&logo=githubactions&logoColor=white)
![Google Maps API](https://img.shields.io/badge/Google%20Maps%20API-%E2%9C%94-4285F4?style=flat-square&logo=googlemaps&logoColor=white)
![KOPIS API](https://img.shields.io/badge/KOPIS%20API-%E2%9C%94-6E5494?style=flat-square)
![Azure Translator](https://img.shields.io/badge/Azure%20Translator-%E2%9C%94-0078D4?style=flat-square)

<br>

**[🇯🇵 日本語](#ja)** | **[🇰🇷 한국어](#ko)**

</div>

<a name="ja"></a>

# CatTicket

ソウルの公演情報を地図で探せる Web サービス。

> **ステータス: 開発中**
> 2025年に Django で作成した初期版（[`legacy`](../../tree/legacy) ブランチ）をもとに、企画・設計からやり直しています。
> サービスの内容は [`docs/design/`](docs/design/README.md) の設計書で決めています。
>
> - **できたもの**: 地図・検索と公演詳細（SC-01・SC-02）、人気順位・人気急上昇・ジャンル別トレンド（SC-03）、KOPIS の日次収集と翻訳（B-01）、駅・コインロッカーの取り込み（B-02）
> - **これから**: 認証、アカウント・お気に入り・レビュー、管理者の画面、テスト工程、公開

## 画面

| 地図・検索（SC-01） |
|---|
| ![地図・検索](docs/images/01-map.png) |
| 地図に会場の印を表示し、期間・区・ジャンル・公演の状態・キーワードで公演を探せます。印の数字はその会場の公演の件数です。 |

| 人気・トレンド（SC-03） |
|---|
| ![人気・トレンド](docs/images/02-rankings.png) |
| KOPIS の人気順位を日次・週次・月次とジャンルで切り替えて表示します。「急上昇」「トレンド」のタブもあります。 |

| 公演詳細（SC-02） |
|---|
| ![公演詳細](docs/images/03-detail.png) |
| 公演の期間・会場・出演者・価格などと予約サイトのリンク、会場から 500m 以内の駅・コインロッカーを表示します。日本語表示では翻訳の下に原文を併記します。 |

## 開発の進め方

実務と同じ工程（企画 → 要件定義 → 基本設計 → 詳細設計 → 実装 → テスト → リリース）で進め、各工程の最後にレビューの関門を置いています。
設計・実装・テスト・レビューは、役割ごとに定義した AI エージェント（[`.claude/agents/`](.claude/agents/)）が担当し、人間（開発者）が要件の決定・レビュー・マージを行います。

| 資料 | 内容 |
|---|---|
| [`CLAUDE.md`](CLAUDE.md) | 開発ルール（工程とゲート、エージェント体制、コーディング規約、Git の流れ） |
| [`docs/design/`](docs/design/README.md) | 設計書（企画書・要件定義書・画面・API・テーブル・バッチ・クラス・UI デザインガイド） |
| [`docs/adr/`](docs/adr/README.md) | 技術選定の記録（なぜその技術にしたか） |
| [Pull requests](../../pulls?q=is%3Apr) | 変更ごとの目的・内容・確認結果 |

### AI エージェント

定義は [`.claude/agents/`](.claude/agents/)。作る役と確認する役を分け、エージェントどうしは設計書・ADR で受け渡します。

| エージェント | 担当工程 | すること |
|---|---|---|
| `requirements-analyst` | 1〜2 企画・要件定義 | 人間から集めた情報をもとに、企画書（00）と要件定義書（01）を書く。技術・実装方法は決めない |
| `architect` | 3〜4 基本設計・詳細設計 | 要件定義書をもとに、アーキテクチャ、画面（02）・API（03）・バッチ（05）・クラス（06）の設計を書き、技術判断を ADR に残す |
| `db-designer` | 3〜4 基本設計・詳細設計 | ER 図とテーブル定義（04）を書き、Flyway のマイグレーション SQL を作って実際の MySQL で検証する |
| `ui-designer` | 3 基本設計 | 画面設計書（02）をもとに、UI デザインガイド（07）と画面ごとの試作（`mockups/`）を Google Stitch で作る。画面の項目・操作・遷移は決めない |
| `backend-dev` | 5 実装 | Issue と設計書に従い、Spring Boot 4.1 + MyBatis でコードと単体テストを書き、ビルド・テストを通す。設計書は変更しない |
| `frontend-dev` | 5 実装 | Issue と設計書（画面・API）に従い、Angular で画面とテストを書き、ビルド・テストを通す。設計書は変更しない |
| `qa-engineer` | 6 テスト | 受け入れ基準からテスト計画（`docs/test/`）を作り、結合・E2E テストを書いて実行し、要件ごとの合否を報告する。不具合は修正せず報告する |
| `reviewer` | 全ゲート | 設計書・PR・コードを `CLAUDE.md` と上流の設計書に照らして確認し、指摘と判定（承認 / 条件付き承認 / 差し戻し）を返す。ファイルは変更しない |

### 人間（開発者）が決めること

- 要件の決定（何を作るか・作らないか）
- 工程ごとのゲート（関門）の承認
- reviewer の指摘・判定を受けて、どう直すかの判断
- PR のマージ（AI はマージしない）

**決めたことの例**: 2026-11-26、B-01 の最初の実際の実行で KOPIS に遮断されたため、人間が 1 回の実行の KOPIS の呼び出しの上限を 1,500 回から 300 回に下げると決めました（最初の対応。[05 バッチ設計書](docs/design/05-batch.md) の 3.5）。その後の対応は下の「技術的なポイント」に書いています。

## 技術スタック

| 区分 | 技術 |
|---|---|
| バックエンド | Java 21, Spring Boot 4.1, MyBatis, Flyway, Gradle |
| フロントエンド | Angular 22（Angular Material）, TypeScript 6.0 |
| データベース | MySQL 8.4 |
| 外部サービス | Google Maps JavaScript API（地図）, KOPIS Open API（公演データ）, Azure AI Translator（翻訳）, ソウル交通公社の公共データ（駅・コインロッカー） |
| 開発環境 | Docker Compose, VS Code, GitHub Actions（CI） |

## システム構成

```mermaid
flowchart LR
  user(["ブラウザ"])
  subgraph app["CatTicket"]
    fe["Angular<br>画面（SPA）"]
    subgraph be["Spring Boot"]
      api["API<br>Controller → Service → Mapper"]
      batch["バッチ<br>B-01 毎日 06:00（Asia/Seoul）<br>B-02 運営者が手で実行"]
    end
    db[("MySQL 8.4")]
  end
  subgraph ext["外部サービス"]
    gmaps["Google Maps<br>JavaScript API"]
    kopis["KOPIS Open API"]
    azure["Azure AI Translator"]
    pub["ソウル交通公社の公共データ<br>（CSV。リポジトリに配置）"]
  end
  user --> fe
  fe -- "/api (REST)" --> api
  fe -- "地図の読み込み（キーは API-07 で受け取る）" --> gmaps
  api --> db
  batch -- "B-01 公演・人気順位・統計" --> kopis
  batch -- "B-01 S7 翻訳" --> azure
  pub -. "B-02 駅・コインロッカー" .-> batch
  batch --> db
```

- 地図はブラウザから Google へ直接読み込みます。キーはビルドに含めず、`GET /api/map-config`（API-07）で渡します（ADR 0006・0018）。
- 図には外部サービスとつながるバッチ（B-01・B-02）だけを載せています。B-03（管理者アカウントの登録）・B-04（期限の切れた認証前の申込の削除）は 05 を参照してください。
- B-01（KOPIS の日次収集と翻訳）はアプリの中のスケジューラーで動きます。流れは次のとおりです（S5 は欠番。詳細は [05 バッチ設計書](docs/design/05-batch.md)）。

```mermaid
flowchart LR
  L1["ロックを取る"] --> S1["S1 公演"] --> S2["S2 人気順位"] --> S3["S3 受賞作"] --> S4["S4 未収集の公演の補完"] --> S6["S6 ジャンル別トレンド"] --> S7["S7 翻訳"] --> R["実行の記録"]
```

## 技術的なポイント

### KOPIS API の遮断への対応（対応中）

- **問題**: 2026-11-26 の最初の実際の実行（本番の設定）で、呼び出しの間隔を 7 秒あけても、423 回目（始めてから約 51 分）で KOPIS に遮断されました（HTTP 400「Request Blocked」）。
- **最初の対応**: 1 回の実行の上限を 1,500 回から 300 回に下げ、ステップごとの割り当てを配り直しました（S2 70・S3 10・S4 30・S6 5、S1 は残りの 185）。遮断の印を受けたらその実行の KOPIS の呼び出しをすべて止め、止まった S1 は次の実行で続きから取る仕組み（2026-11-25 に決めたもの）は、11-26 も設計どおり動いたのでそのまま使います（[05](docs/design/05-batch.md) の 3.3・3.5）。
- **いま**: その後も遮断が続いたため、呼び出しの回数をさらに減らす設計を [Issue #51](../../issues/51) で試しています。

### 地図の API キーの渡し方

- **問題**: リポジトリは公開なので、地図（Google Maps JavaScript API）のキーをコードやビルドの成果物に入れられません。
- **決定**: キーは公開のリポジトリ・ビルドの成果物に入れず、サーバーの環境変数から `GET /api/map-config`（API-07）で画面に渡します（[ADR 0018](docs/adr/0018-map-api-key-via-backend.md)）。
- **注意**: このキーはブラウザに見える種類のキーです。悪用は HTTP リファラーの制限と使用量の上限（1 日 300 回の割り当て）で防ぎます（[ADR 0006](docs/adr/0006-map-google-maps-cost-control.md)）。

### 公共データの CSV の取り込み（B-02）

- **問題**: ソウル交通公社の 4 つのファイル（駅の座標・駅の住所・駅名の多言語表記・コインロッカーの位置）は、文字コードが CP949 で、`"` の中に改行のある行があり、駅名の書き方（括弧の副名など）もファイルごとに違います。
- **決定**: CP949 で読み、RFC 4180 のとおりに CSV を読みます。駅と住所は駅コードで結び（合わないときは正規化した駅名）、多言語表記・コインロッカーは正規化した駅名・保管庫の名前で結びつけます。失敗したときは DB を変えず、前の版のデータで表示を続けます（[05](docs/design/05-batch.md) の 4.2〜4.4）。

## ER 図

主なテーブルと主なカラムだけを載せています（全 18 テーブル）。全体は [04 テーブル設計書の 2. ER 図](docs/design/04-tables.md#2-er-図) を参照してください。

```mermaid
erDiagram
  venue ||--o{ performance : "会場の公演"
  performance ||--o{ booking_site : "予約サイト"
  performance ||--o{ favorite : "お気に入り"
  performance ||--o{ review : "レビュー"
  app_user ||--o{ favorite : "登録"
  app_user ||--o{ review : "投稿"
  station ||--o{ coin_locker : "駅のコインロッカー"
  ranking_collection ||--o{ ranking_entry : "その期間の順位"
  ranking_entry }o..o| performance : "KOPIS の公演 ID で結ぶ（外部キーなし）"

  venue {
    bigint id PK
    varchar kopis_venue_id UK
    varchar name
    varchar district
    decimal latitude
    decimal longitude
  }
  performance {
    bigint id PK
    varchar kopis_performance_id UK
    bigint venue_id FK
    varchar title
    date start_date
    date end_date
    varchar genre_code
  }
  booking_site {
    bigint id PK
    bigint performance_id FK
    varchar url
  }
  station {
    bigint id PK
    varchar external_station_code UK
    tinyint line
    varchar name_ko
    decimal latitude
    decimal longitude
  }
  coin_locker {
    bigint id PK
    bigint station_id FK
    varchar location_text
  }
  ranking_collection {
    bigint id PK
    enum period_type
    date period_start
    varchar genre_code
  }
  ranking_entry {
    bigint id PK
    bigint ranking_collection_id FK
    int provider_rank
    varchar kopis_performance_id
  }
  app_user {
    bigint id PK
    varchar email UK
    varchar nickname
    enum role
  }
  favorite {
    bigint id PK
    bigint user_id FK
    bigint performance_id FK
  }
  review {
    bigint id PK
    bigint user_id FK
    bigint performance_id FK
    tinyint rating
  }
```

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

<a name="ko"></a>

## 한국어

서울의 공연 정보를 지도로 찾는 웹 서비스.

> **상태: 개발 중**
> 2025년에 Django로 만든 첫 버전([`legacy`](../../tree/legacy) 브랜치)을 바탕으로 기획·설계부터 다시 하고 있습니다.
> 서비스 내용은 [`docs/design/`](docs/design/README.md)의 설계서에서 정하고 있습니다.
>
> - **완성된 것**: 지도·검색과 공연 상세(SC-01·SC-02), 인기 순위·인기 급상승·장르별 트렌드(SC-03), KOPIS 일간 수집과 번역(B-01), 역·물품보관함 가져오기(B-02)
> - **앞으로 할 것**: 인증, 계정·즐겨찾기·리뷰, 관리자 화면, 테스트 공정, 공개

### 화면

| 지도·검색 (SC-01) |
|---|
| ![지도·검색](docs/images/01-map.png) |
| 지도에 공연장 표시를 띄우고, 기간·구·장르·공연 상태·키워드로 공연을 찾을 수 있습니다. 표시의 숫자는 그 공연장의 공연 건수입니다. |

| 인기·트렌드 (SC-03) |
|---|
| ![인기·트렌드](docs/images/02-rankings.png) |
| KOPIS 인기 순위를 일간·주간·월간과 장르로 바꿔 가며 보여 줍니다. 「급상승」「트렌드」 탭도 있습니다. |

| 공연 상세 (SC-02) |
|---|
| ![공연 상세](docs/images/03-detail.png) |
| 공연 기간·공연장·출연진·가격 등과 예매 사이트 링크, 공연장에서 500m 안의 역·물품보관함을 보여 줍니다. 일본어 표시에서는 번역 아래에 원문을 함께 보여 줍니다. |

### 개발 진행 방식

실무와 같은 공정(기획 → 요건정의 → 기본설계 → 상세설계 → 구현 → 테스트 → 릴리스)으로 진행하고, 각 공정 끝에 리뷰 관문을 둡니다.
설계·구현·테스트·리뷰는 역할별로 정의한 AI 에이전트([`.claude/agents/`](.claude/agents/))가 맡고, 사람(개발자)이 요건 결정·리뷰·머지를 합니다.

| 자료 | 내용 |
|---|---|
| [`CLAUDE.md`](CLAUDE.md) | 개발 규칙 (공정과 관문, 에이전트 체제, 코딩 규약, Git 흐름) |
| [`docs/design/`](docs/design/README.md) | 설계서 (기획서·요건정의서·화면·API·테이블·배치·클래스·UI 디자인 가이드) |
| [`docs/adr/`](docs/adr/README.md) | 기술 선정 기록 (왜 그 기술을 골랐는지) |
| [Pull requests](../../pulls?q=is%3Apr) | 변경마다의 목적·내용·확인 결과 |

#### AI 에이전트

정의는 [`.claude/agents/`](.claude/agents/). 만드는 역할과 확인하는 역할을 나누고, 에이전트끼리는 설계서·ADR로 주고받습니다.

| 에이전트 | 담당 공정 | 하는 일 |
|---|---|---|
| `requirements-analyst` | 1~2 기획·요건정의 | 사람에게서 모은 정보로 기획서(00)와 요건정의서(01)를 쓴다. 기술·구현 방법은 정하지 않는다 |
| `architect` | 3~4 기본설계·상세설계 | 요건정의서를 바탕으로 아키텍처, 화면(02)·API(03)·배치(05)·클래스(06) 설계를 쓰고, 기술 판단을 ADR로 남긴다 |
| `db-designer` | 3~4 기본설계·상세설계 | ER 다이어그램과 테이블 정의(04)를 쓰고, Flyway 마이그레이션 SQL을 만들어 실제 MySQL에서 검증한다 |
| `ui-designer` | 3 기본설계 | 화면 설계서(02)를 바탕으로 UI 디자인 가이드(07)와 화면별 시안(`mockups/`)을 Google Stitch로 만든다. 화면의 항목·조작·전환은 정하지 않는다 |
| `backend-dev` | 5 구현 | Issue와 설계서에 따라 Spring Boot 4.1 + MyBatis로 코드와 단위 테스트를 쓰고, 빌드·테스트를 통과시킨다. 설계서는 바꾸지 않는다 |
| `frontend-dev` | 5 구현 | Issue와 설계서(화면·API)에 따라 Angular로 화면과 테스트를 쓰고, 빌드·테스트를 통과시킨다. 설계서는 바꾸지 않는다 |
| `qa-engineer` | 6 테스트 | 완료 기준으로 테스트 계획(`docs/test/`)을 만들고, 결합·E2E 테스트를 써서 실행하고, 요건별 합격 여부를 보고한다. 결함은 고치지 않고 보고한다 |
| `reviewer` | 모든 관문 | 설계서·PR·코드를 `CLAUDE.md`와 상류 설계서에 비추어 확인하고, 지적과 판정(승인 / 조건부 승인 / 반려)을 돌려준다. 파일은 바꾸지 않는다 |

#### 사람(개발자)이 정하는 것

- 요건 결정 (무엇을 만들고 무엇을 만들지 않을지)
- 공정별 관문 승인
- reviewer의 지적·판정을 보고 어떻게 고칠지 판단
- PR 머지 (AI는 머지하지 않는다)

**정한 것의 예**: 2026-11-26, B-01의 첫 실제 실행에서 KOPIS에 차단되어, 사람이 1회 실행의 KOPIS 호출 상한을 1,500회에서 300회로 낮추기로 정했습니다(첫 대응. [05 배치 설계서](docs/design/05-batch.md)의 3.5). 그 뒤의 대응은 아래 「기술적인 포인트」에 적었습니다.

### 기술 스택

| 구분 | 기술 |
|---|---|
| 백엔드 | Java 21, Spring Boot 4.1, MyBatis, Flyway, Gradle |
| 프론트엔드 | Angular 22 (Angular Material), TypeScript 6.0 |
| 데이터베이스 | MySQL 8.4 |
| 외부 서비스 | Google Maps JavaScript API(지도), KOPIS Open API(공연 데이터), Azure AI Translator(번역), 서울교통공사 공공 데이터(역·물품보관함) |
| 개발 환경 | Docker Compose, VS Code, GitHub Actions(CI) |

### 시스템 구성

```mermaid
flowchart LR
  user(["브라우저"])
  subgraph app["CatTicket"]
    fe["Angular<br>화면(SPA)"]
    subgraph be["Spring Boot"]
      api["API<br>Controller → Service → Mapper"]
      batch["배치<br>B-01 매일 06:00 (Asia/Seoul)<br>B-02 운영자가 수동 실행"]
    end
    db[("MySQL 8.4")]
  end
  subgraph ext["외부 서비스"]
    gmaps["Google Maps<br>JavaScript API"]
    kopis["KOPIS Open API"]
    azure["Azure AI Translator"]
    pub["서울교통공사 공공 데이터<br>(CSV. 저장소에 배치)"]
  end
  user --> fe
  fe -- "/api (REST)" --> api
  fe -- "지도 불러오기 (키는 API-07로 받음)" --> gmaps
  api --> db
  batch -- "B-01 공연·인기 순위·통계" --> kopis
  batch -- "B-01 S7 번역" --> azure
  pub -. "B-02 역·물품보관함" .-> batch
  batch --> db
```

- 지도는 브라우저에서 Google로 직접 불러옵니다. 키는 빌드에 넣지 않고 `GET /api/map-config`(API-07)로 넘깁니다(ADR 0006·0018).
- 그림에는 외부 서비스와 연결되는 배치(B-01·B-02)만 실었습니다. B-03(관리자 계정 등록)·B-04(만료된 인증 전 신청 삭제)는 05를 참조하세요.
- B-01(KOPIS 일간 수집과 번역)은 앱 안의 스케줄러로 돕니다. 흐름은 다음과 같습니다(S5는 결번. 자세한 내용은 [05 배치 설계서](docs/design/05-batch.md)).

```mermaid
flowchart LR
  L1["잠금 획득"] --> S1["S1 공연"] --> S2["S2 인기 순위"] --> S3["S3 수상작"] --> S4["S4 미수집 공연 보완"] --> S6["S6 장르별 트렌드"] --> S7["S7 번역"] --> R["실행 기록"]
```

### 기술적인 포인트

#### KOPIS API 차단 대응 (대응 중)

- **문제**: 2026-11-26 첫 실제 실행(운영 설정)에서 호출 간격을 7초 두었는데도 423번째 호출(시작 후 약 51분)에서 KOPIS에 차단됐습니다(HTTP 400 「Request Blocked」).
- **첫 대응**: 1회 실행 상한을 1,500회에서 300회로 낮추고, 스텝별 할당을 다시 나눴습니다(S2 70·S3 10·S4 30·S6 5, S1은 나머지 185). 차단 신호를 받으면 그 실행의 KOPIS 호출을 모두 멈추고, 멈춘 S1은 다음 실행에서 이어서 가져오는 구조(2026-11-25에 정한 것)는 11-26에도 설계대로 동작해서 그대로 씁니다([05](docs/design/05-batch.md)의 3.3·3.5).
- **지금**: 그 뒤에도 차단이 이어져서, 호출 수를 더 줄이는 설계를 [Issue #51](../../issues/51)에서 시험하고 있습니다.

#### 지도 API 키 전달 방식

- **문제**: 저장소가 공개라서 지도(Google Maps JavaScript API) 키를 코드나 빌드 결과물에 넣을 수 없습니다.
- **결정**: 키는 공개 저장소·빌드 결과물에 넣지 않고, 서버의 환경변수에서 `GET /api/map-config`(API-07)로 화면에 전달합니다([ADR 0018](docs/adr/0018-map-api-key-via-backend.md)).
- **주의**: 이 키는 브라우저에 보이는 종류의 키입니다. 악용은 HTTP 리퍼러 제한과 사용량 상한(하루 300회 할당량)으로 막습니다([ADR 0006](docs/adr/0006-map-google-maps-cost-control.md)).

#### 공공 데이터 CSV 가져오기 (B-02)

- **문제**: 서울교통공사의 파일 4개(역 좌표·역 주소·역명 다국어 표기·물품보관함 위치)는 문자 코드가 CP949이고, `"` 안에 줄바꿈이 있는 행이 있으며, 역 이름 표기(괄호 부역명 등)도 파일마다 다릅니다.
- **결정**: CP949로 읽고, RFC 4180대로 CSV를 읽습니다. 역과 주소는 역 코드로 연결하고(맞지 않으면 정규화한 역 이름), 다국어 표기·물품보관함은 정규화한 역 이름·보관함 이름으로 연결합니다. 실패하면 DB를 바꾸지 않고 이전 판의 데이터로 계속 표시합니다([05](docs/design/05-batch.md)의 4.2~4.4).

### ERD

주요 테이블과 주요 컬럼만 실었습니다(전체 18개 테이블). 전체는 [04 테이블 설계서의 2. ER 図](docs/design/04-tables.md#2-er-図)를 참조하세요.

```mermaid
erDiagram
  venue ||--o{ performance : "공연장의 공연"
  performance ||--o{ booking_site : "예매 사이트"
  performance ||--o{ favorite : "즐겨찾기"
  performance ||--o{ review : "리뷰"
  app_user ||--o{ favorite : "등록"
  app_user ||--o{ review : "작성"
  station ||--o{ coin_locker : "역의 물품보관함"
  ranking_collection ||--o{ ranking_entry : "그 기간의 순위"
  ranking_entry }o..o| performance : "KOPIS 공연 ID로 연결(외래 키 없음)"

  venue {
    bigint id PK
    varchar kopis_venue_id UK
    varchar name
    varchar district
    decimal latitude
    decimal longitude
  }
  performance {
    bigint id PK
    varchar kopis_performance_id UK
    bigint venue_id FK
    varchar title
    date start_date
    date end_date
    varchar genre_code
  }
  booking_site {
    bigint id PK
    bigint performance_id FK
    varchar url
  }
  station {
    bigint id PK
    varchar external_station_code UK
    tinyint line
    varchar name_ko
    decimal latitude
    decimal longitude
  }
  coin_locker {
    bigint id PK
    bigint station_id FK
    varchar location_text
  }
  ranking_collection {
    bigint id PK
    enum period_type
    date period_start
    varchar genre_code
  }
  ranking_entry {
    bigint id PK
    bigint ranking_collection_id FK
    int provider_rank
    varchar kopis_performance_id
  }
  app_user {
    bigint id PK
    varchar email UK
    varchar nickname
    enum role
  }
  favorite {
    bigint id PK
    bigint user_id FK
    bigint performance_id FK
  }
  review {
    bigint id PK
    bigint user_id FK
    bigint performance_id FK
    tinyint rating
  }
```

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
