# 0018. 地図の API キーはサーバーの環境変数に置き、API（API-07）で画面に渡す

- 日付: 2026-11-27
- 状態: 採用（2026-11-27、人間が決定。Issue #48 コメント 7212758962 の M-1）。「追記」を追加（2026-12-01、PR #53。決定は変えない）
- 関係する要件: F-01（地図の表示）。ADR 0006（Google Maps JavaScript API、キーの制限）、0010（本番の構成）、0014（Angular Material）の範囲
- 関係する Issue: #48（第1段階の受け入れ基準「フロントエンドに地図のキーを渡す方法を決め、設計書に書く」）

## 背景

- 地図は Google Maps JavaScript API を `@angular/google-maps` で使う（ADR 0006）。API は **キーがないと読み込めない**（公式: 「The Maps JavaScript API won't load unless a valid API key is specified.」）。
- キーはブラウザに出る（ADR 0006 決定6）。秘密ではないが、**リポジトリは公開**なので、キーの値をどのファイルにもコミットしない。悪用は HTTP リファラーと API の制限（ADR 0006 決定6）で防ぐ。
- キーは開発用と本番用で分ける（ADR 0006 決定6）。開発用は人間が作る（リファラー `http://localhost:4200/*`、Maps JavaScript API だけ）。本番用は工程7で扱う。
- 単体テスト（`*.spec.ts`、Vitest + jsdom）と CI（`npm run lint`・`npm test`・`npm run build`、`backend` の `./gradlew build`）は**キーなしで動く**必要がある。
- いまの `frontend/` には `src/environments/` がなく、`angular.json` の `fileReplacements`・`define` も使っていない。`proxy.conf.json` で `/api` を `http://127.0.0.1:8080` に転送している。本番は Nginx が Angular の静的ファイルを配り、`/api` をアプリに転送する（ADR 0010）。
- 秘密の値・環境ごとの値は `.env` → 環境変数で渡す（`CLAUDE.md`「セキュリティ」）。`.env` は `.gitignore` の対象で、`.worktreeinclude` により新しい worktree へ自動でコピーされる。
- `@angular/google-maps` は API を自分では読み込まず、アプリが Google の公式の読み込み用スクリプト（Dynamic Library Import の bootstrap loader）を用意し、その設定にキーを書く（公式の README の例は `index.html` に書く）。

## 決定

1. **キーの置き場所**: キーはサーバー（Spring Boot）の環境変数 **`GOOGLE_MAPS_API_KEY`** に置く。開発では各チェックアウトの `.env`、本番ではサーバーの `.env`（工程7）。`application.yml` は `catticket.google-maps.api-key: ${GOOGLE_MAPS_API_KEY:}`（既定は空）。リポジトリには値を書かない（`.env.example` は空の行だけ）。
2. **画面への渡し方**: 新しい API **API-07 `GET /api/map-config`**（認可: 全員）がキーを返す（`{ "apiKey": "..." }`。設定されていなければ `"apiKey": null`）。仕様は 03 の API-07、クラスは 06 の 4.1。
3. **画面での読み込み**（frontend-dev。工程5）:
   1. SC-01 で地図を出すときだけ API-07 を呼ぶ（アプリの起動時には呼ばない。ほかの画面は API-07 に依存しない）。結果はページを開いている間だけ覚え、SC-01 に戻ったときに呼び直さない。
   2. `apiKey` があれば、Google の公式の bootstrap loader（公式の「Load the Maps JavaScript API」の Dynamic Library Import のスクリプト。`@angular/google-maps` の README と同じもの）を**アプリのコードから1回だけ**実行する。設定は `key`（API-07 の値）、`v: "weekly"`（README の例と同じ）、`language`（表示言語 `ko` / `ja`。ADR 0006 決定3）。その後 `google.maps.importLibrary("maps")` が終わってから `<google-map>` を表示する。
   3. キーを `index.html`・`src/environments/`・`angular.json`・ソースコードに書かない。キーの値をログ（`console`）に出さない。
   4. API-07 の失敗、`apiKey` が `null`、`importLibrary` の失敗、Google の認証の失敗（グローバル関数 `gm_authFailure` が呼ばれる。キーの誤り・リファラーの不一致など）は、**02 の 6.1 の「地図を表示できない」と同じ表示**にする（地図以外の機能はそのまま使える。P-07）。
   5. 新しい npm のライブラリは入れない（`@googlemaps/js-api-loader` は使わない。読み込み用のスクリプトは公式のものをコードに移す）。`@angular/google-maps` は ADR 0006 で採用済み。
4. **テスト・CI**: キーはビルドの成果物に入らないので、`npm run build` にキーは要らない。フロントエンドの単体テストは API-07 を `HttpTestingController` で、Google の読み込みを差し替え用のサービス（テストでは偽物）で置き換え、Google へ通信しない。バックエンドの `@WebMvcTest` はキーを設定した場合と空の場合を確かめる。テストの設定ではキーを空にする（06 の 7.2）。
5. **本番（工程7）**: 同じビルドの成果物のまま、サーバーの `.env` の `GOOGLE_MAPS_API_KEY` に本番用のキー（リファラーは本番のドメイン。ADR 0006・0010）を入れる。ビルドのし直しは要らない。本番用のキーの作成・設定の手順は工程7で決め、`docs/ops/` に書く。

## 検討した選択肢

| 選択肢 | 内容 | 判断 |
|---|---|---|
| A. `src/environments/` のファイルを `fileReplacements` で入れ替え、キーのファイルをコミットしない | Angular の標準の仕組み | **採用しない。** 置き換え先のファイルがない環境（CI、`.worktreeinclude` に足さない限り新しい worktree）でビルド・テストが通らない。キーがビルドの成果物に入り、環境ごとにビルドし直す。Angular の公式も「Files in `src/environments/` are bundled into your client-side application ... Never store secrets such as API keys here.」としている（このキーは秘密ではないが、置き場所としては勧められていない） |
| B. ビルドのときの `define`（`ng build --define`）に環境変数から入れる | コンパイルのときに識別子を置き換える | **採用しない。** Angular CLI は環境変数を自分では読まない（公式の例はシェルで `--define API_RETRY=$API_RETRY` のように渡す）。PowerShell と bash で書き方が違い、`.env` から読むには新しい道具（`dotenv-cli` など。ADR が要る）が要る。公式の `define` の説明には `ng serve` での使い方の記載がない。キーが成果物に入り、CI のキーなしのビルドと本番に配る成果物が別になる |
| C. 実行のときに読む静的ファイル（`frontend/public/map-config.json`。コミットしない） | 画面が起動後に `fetch` する | **採用しない。** バックエンドの変更は要らないが、`.gitignore` と `.worktreeinclude` への追加が要り、キーの置き場所が `.env` とは別に増える。本番では Nginx の配る場所にファイルを別に置く手順が要る |
| D. `index.html` の bootstrap loader に直接書く（README の例） | いちばん簡単 | **採用しない。** 公開のリポジトリにキーが入る |
| **E. サーバーの環境変数に置き、API で渡す** | `.env` の `GOOGLE_MAPS_API_KEY` → API-07 → 画面が bootstrap loader を実行 | **採用を提案。** キーの置き場所が今の決まり（`.env` → 環境変数）と同じ1か所で、`.env` はすでに `.gitignore` の対象・worktree へのコピーの対象。ビルドの成果物にキーが入らないので、CI・単体テストはキーなしで動き、同じ成果物を開発・本番で使える。キーを替えてもビルドし直さない |

## 結果（良い点・注意点）

### 良い点

- キーをコミットするファイルがなく、`.gitignore`・`.worktreeinclude` の変更も要らない。
- ビルド・単体テスト・CI にキーが要らない。キーがないとき・誤っているときは 02 の 6.1 の表示になり、ほかの機能は使える。
- 本番でもそのまま使える（サーバーの `.env` を替えるだけ）。

### 注意点

- API が1つ増える（API-07）。地図の読み込みの前に1回の要求が増える（同じオリジン。SC-01 を開いたときに1回）。
- 地図を出すにはバックエンドが動いている必要がある（地図の印の API-02 も同じなので、開発の手順は変わらない）。`ng serve` だけで動かすと地図は 6.1 の表示になる。
- API-07 は誰でも呼べ、キーを返す。キーは地図の読み込みのときにどのみちブラウザに出るので、守りはリファラーと API の制限（ADR 0006 決定6）、使用量の上限（決定4）で行う。**API-07 で地図のキー以外の値を返さない。**
- 開発用キーのリファラーは `http://localhost:4200/*` なので、開発では **`http://localhost:4200` で開く**（`http://127.0.0.1:4200` ではリファラーが合わず、Google の認証の失敗になる）。
- reCAPTCHA のサイトキー（06 の U-08）も同じ方式で渡せるが、この ADR では決めない。

### 開発者の手順（開発用キー）

1. 人間が Google Cloud で開発用キーを作る（ADR 0006 決定6: リファラー `http://localhost:4200/*`、API は Maps JavaScript API だけ）。
2. メインのチェックアウト（`C:\workspace\catticket`）の `.env` に `GOOGLE_MAPS_API_KEY={開発用キー}` を書く。これ以降に作る worktree には `.worktreeinclude` で自動でコピーされる。**すでにある worktree** の `.env` には同じ行を手で足す。
3. バックエンドを起動し直す（`.env` は起動のときに読まれる）。フロントエンドは `ng serve` で起動し、`http://localhost:4200` で開く。

### 確認した公式ドキュメント（確認日: 2026-11-27）

- 読み込みの方法（Dynamic Library Import、`key` は必須、`v`・`language` などのパラメータ、bootstrap loader は1回だけ読み込む）: https://developers.google.com/maps/documentation/javascript/load-maps-js-api
- 認証の失敗の通知（グローバル関数 `gm_authFailure`）: https://developers.google.com/maps/documentation/javascript/events （「Listen for authentication errors」）
- `@angular/google-maps` の読み込みの方法（アプリが `index.html` に Dynamic Library Import のスクリプトを置き、キーをその設定に書く。部品は Dynamic Import API で必要な部分を読み込む）: https://github.com/angular/components/blob/main/src/google-maps/README.md
- Angular の環境ファイル（`fileReplacements`、`src/environments/` は画面のプログラムに入る・API キーを置かない）: https://angular.dev/tools/cli/environments
- Angular の `define`（`angular.json` とコマンドラインの `--define`、環境変数はシェルで渡す）: https://angular.dev/tools/cli/build-system-migration

## 追記（2026-12-01、PR #53）

決定（1〜5）は変えない。決定3 の 2. の補足: 実装（`frontend/src/app/core/maps/google-maps-api.ts`）は、`importLibrary("maps")` と一緒に `importLibrary("core")`（印の位置・大きさの `Point`・`Size` は core にある）も待ってから `<google-map>` を表示する。どちらの失敗も決定3 の 4. の「`importLibrary` の失敗」に含める。仕様は 03 の API-07 の「画面での使い方」（PR #53 の reviewer の提案、2026-12-01）。

---

## 한국어

### 0018. 지도 API 키는 서버의 환경 변수에 두고, API(API-07)로 화면에 넘긴다

- 날짜: 2026-11-27
- 상태: 채택(2026-11-27, 사람이 결정. Issue #48 코멘트 7212758962의 M-1). "추가 기록"을 추가(2026-12-01, PR #53. 결정은 바꾸지 않음)
- 관련 요건: F-01(지도 표시). ADR 0006(Google Maps JavaScript API, 키 제한), 0010(운영 구성), 0014(Angular Material)의 범위
- 관련 Issue: #48(1단계 완료 기준 "프론트엔드에 지도 키를 넘기는 방법을 정하고 설계서에 쓴다")

### 배경

- 지도는 Google Maps JavaScript API를 `@angular/google-maps`로 쓴다(ADR 0006). API는 **키가 없으면 불러올 수 없다**(공식: "The Maps JavaScript API won't load unless a valid API key is specified.").
- 키는 브라우저에 노출된다(ADR 0006 결정 6). 비밀은 아니지만 **저장소가 공개**되어 있으므로 키 값을 어떤 파일에도 커밋하지 않는다. 악용은 HTTP 리퍼러와 API 제한(ADR 0006 결정 6)으로 막는다.
- 키는 개발용과 운영용을 나눈다(ADR 0006 결정 6). 개발용은 사람이 만든다(리퍼러 `http://localhost:4200/*`, Maps JavaScript API만). 운영용은 공정 7에서 다룬다.
- 단위 테스트(`*.spec.ts`, Vitest + jsdom)와 CI(`npm run lint`·`npm test`·`npm run build`, `backend`의 `./gradlew build`)는 **키 없이 동작**해야 한다.
- 지금의 `frontend/`에는 `src/environments/`가 없고, `angular.json`의 `fileReplacements`·`define`도 쓰지 않는다. `proxy.conf.json`으로 `/api`를 `http://127.0.0.1:8080`에 넘긴다. 운영에서는 Nginx가 Angular 정적 파일을 제공하고 `/api`를 앱으로 넘긴다(ADR 0010).
- 비밀 값·환경별 값은 `.env` → 환경 변수로 넘긴다(`CLAUDE.md` "보안"). `.env`는 `.gitignore` 대상이고, `.worktreeinclude`에 의해 새 worktree로 자동 복사된다.
- `@angular/google-maps`는 API를 스스로 불러오지 않고, 앱이 Google 공식 불러오기 스크립트(Dynamic Library Import의 bootstrap loader)를 준비해 그 설정에 키를 쓴다(공식 README의 예는 `index.html`에 쓴다).

### 결정

1. **키를 두는 곳**: 키는 서버(Spring Boot)의 환경 변수 **`GOOGLE_MAPS_API_KEY`**에 둔다. 개발에서는 각 체크아웃의 `.env`, 운영에서는 서버의 `.env`(공정 7). `application.yml`은 `catticket.google-maps.api-key: ${GOOGLE_MAPS_API_KEY:}`(기본값은 빈 값). 저장소에는 값을 쓰지 않는다(`.env.example`은 빈 줄만).
2. **화면으로 넘기는 방법**: 새 API **API-07 `GET /api/map-config`**(인가: 전원)가 키를 돌려준다(`{ "apiKey": "..." }`. 설정되어 있지 않으면 `"apiKey": null`). 사양은 03의 API-07, 클래스는 06의 4.1.
3. **화면에서의 불러오기**(frontend-dev. 공정 5):
   1. SC-01에서 지도를 보여 줄 때만 API-07을 호출한다(앱 시작 때는 호출하지 않는다. 다른 화면은 API-07에 의존하지 않는다). 결과는 페이지를 열어 둔 동안만 기억하고, SC-01로 돌아왔을 때 다시 호출하지 않는다.
   2. `apiKey`가 있으면 Google 공식 bootstrap loader(공식 "Load the Maps JavaScript API"의 Dynamic Library Import 스크립트. `@angular/google-maps` README와 같은 것)를 **앱 코드에서 한 번만** 실행한다. 설정은 `key`(API-07의 값), `v: "weekly"`(README의 예와 같음), `language`(표시 언어 `ko` / `ja`. ADR 0006 결정 3). 그 뒤 `google.maps.importLibrary("maps")`가 끝난 다음 `<google-map>`을 표시한다.
   3. 키를 `index.html`·`src/environments/`·`angular.json`·소스 코드에 쓰지 않는다. 키 값을 로그(`console`)에 내지 않는다.
   4. API-07 실패, `apiKey`가 `null`, `importLibrary` 실패, Google 인증 실패(전역 함수 `gm_authFailure`가 호출됨. 키 오류·리퍼러 불일치 등)는 **02의 6.1 "지도를 표시할 수 없음"과 같은 표시**로 한다(지도 외의 기능은 그대로 쓸 수 있다. P-07).
   5. 새 npm 라이브러리는 넣지 않는다(`@googlemaps/js-api-loader`는 쓰지 않는다. 불러오기 스크립트는 공식 것을 코드로 옮긴다). `@angular/google-maps`는 ADR 0006에서 채택됨.
4. **테스트·CI**: 키가 빌드 산출물에 들어가지 않으므로 `npm run build`에 키가 필요 없다. 프론트엔드 단위 테스트는 API-07을 `HttpTestingController`로, Google 불러오기를 교체용 서비스(테스트에서는 가짜)로 바꾸고 Google에 통신하지 않는다. 백엔드 `@WebMvcTest`는 키를 설정한 경우와 빈 경우를 확인한다. 테스트 설정에서는 키를 비운다(06의 7.2).
5. **운영(공정 7)**: 같은 빌드 산출물 그대로, 서버 `.env`의 `GOOGLE_MAPS_API_KEY`에 운영용 키(리퍼러는 운영 도메인. ADR 0006·0010)를 넣는다. 다시 빌드할 필요가 없다. 운영용 키의 생성·설정 절차는 공정 7에서 정하고 `docs/ops/`에 쓴다.

### 검토한 선택지

| 선택지 | 내용 | 판단 |
|---|---|---|
| A. `src/environments/` 파일을 `fileReplacements`로 바꾸고 키 파일을 커밋하지 않음 | Angular 표준 방식 | **채택하지 않음.** 바꿀 파일이 없는 환경(CI, `.worktreeinclude`에 추가하지 않는 한 새 worktree)에서 빌드·테스트가 통과하지 않는다. 키가 빌드 산출물에 들어가 환경마다 다시 빌드한다. Angular 공식도 "Files in `src/environments/` are bundled into your client-side application ... Never store secrets such as API keys here."라고 한다(이 키는 비밀이 아니지만 두는 곳으로 권장되지 않는다) |
| B. 빌드 때의 `define`(`ng build --define`)에 환경 변수로 넣음 | 컴파일 때 식별자를 바꾼다 | **채택하지 않음.** Angular CLI는 환경 변수를 스스로 읽지 않는다(공식 예는 셸에서 `--define API_RETRY=$API_RETRY`처럼 넘긴다). PowerShell과 bash의 쓰는 법이 다르고, `.env`에서 읽으려면 새 도구(`dotenv-cli` 등. ADR 필요)가 필요하다. 공식 `define` 설명에 `ng serve`에서의 사용법이 없다. 키가 산출물에 들어가 CI의 키 없는 빌드와 운영에 배포하는 산출물이 달라진다 |
| C. 실행 때 읽는 정적 파일(`frontend/public/map-config.json`. 커밋하지 않음) | 화면이 시작 후 `fetch`한다 | **채택하지 않음.** 백엔드 변경은 필요 없지만 `.gitignore`와 `.worktreeinclude`에 추가가 필요하고, 키를 두는 곳이 `.env`와 별도로 늘어난다. 운영에서는 Nginx가 제공하는 위치에 파일을 따로 두는 절차가 필요하다 |
| D. `index.html`의 bootstrap loader에 직접 씀(README의 예) | 가장 간단 | **채택하지 않음.** 공개 저장소에 키가 들어간다 |
| **E. 서버 환경 변수에 두고 API로 넘김** | `.env`의 `GOOGLE_MAPS_API_KEY` → API-07 → 화면이 bootstrap loader 실행 | **채택 제안.** 키를 두는 곳이 지금의 규칙(`.env` → 환경 변수)과 같은 한 곳이고, `.env`는 이미 `.gitignore` 대상·worktree 복사 대상. 빌드 산출물에 키가 들어가지 않으므로 CI·단위 테스트는 키 없이 동작하고, 같은 산출물을 개발·운영에서 쓸 수 있다. 키를 바꿔도 다시 빌드하지 않는다 |

### 결과 (좋은 점·주의점)

#### 좋은 점

- 키를 커밋하는 파일이 없고, `.gitignore`·`.worktreeinclude` 변경도 필요 없다.
- 빌드·단위 테스트·CI에 키가 필요 없다. 키가 없거나 틀렸을 때는 02의 6.1 표시가 되고, 다른 기능은 쓸 수 있다.
- 운영에서도 그대로 쓸 수 있다(서버 `.env`만 바꾸면 된다).

#### 주의점

- API가 하나 늘어난다(API-07). 지도를 불러오기 전에 요청이 1번 늘어난다(같은 오리진. SC-01을 열었을 때 1번).
- 지도를 보여 주려면 백엔드가 돌고 있어야 한다(지도 표시의 API-02도 같으므로 개발 절차는 바뀌지 않는다). `ng serve`만으로 돌리면 지도는 6.1 표시가 된다.
- API-07은 누구나 호출할 수 있고 키를 돌려준다. 키는 지도를 불러올 때 어차피 브라우저에 노출되므로, 보호는 리퍼러와 API 제한(ADR 0006 결정 6), 사용량 상한(결정 4)으로 한다. **API-07로 지도 키 외의 값을 돌려주지 않는다.**
- 개발용 키의 리퍼러는 `http://localhost:4200/*`이므로 개발에서는 **`http://localhost:4200`으로 연다**(`http://127.0.0.1:4200`에서는 리퍼러가 맞지 않아 Google 인증 실패가 된다).
- reCAPTCHA 사이트 키(06의 U-08)도 같은 방식으로 넘길 수 있지만, 이 ADR에서는 정하지 않는다.

#### 개발자 절차(개발용 키)

1. 사람이 Google Cloud에서 개발용 키를 만든다(ADR 0006 결정 6: 리퍼러 `http://localhost:4200/*`, API는 Maps JavaScript API만).
2. 메인 체크아웃(`C:\workspace\catticket`)의 `.env`에 `GOOGLE_MAPS_API_KEY={개발용 키}`를 쓴다. 이후에 만드는 worktree에는 `.worktreeinclude`로 자동 복사된다. **이미 있는 worktree**의 `.env`에는 같은 줄을 손으로 추가한다.
3. 백엔드를 다시 시작한다(`.env`는 시작할 때 읽힌다). 프론트엔드는 `ng serve`로 시작하고 `http://localhost:4200`으로 연다.

#### 확인한 공식 문서 (확인일: 2026-11-27)

- 불러오는 방법(Dynamic Library Import, `key`는 필수, `v`·`language` 등의 파라미터, bootstrap loader는 한 번만 불러옴): https://developers.google.com/maps/documentation/javascript/load-maps-js-api
- 인증 실패 알림(전역 함수 `gm_authFailure`): https://developers.google.com/maps/documentation/javascript/events ("Listen for authentication errors")
- `@angular/google-maps` 불러오는 방법(앱이 `index.html`에 Dynamic Library Import 스크립트를 두고 키를 그 설정에 쓴다. 부품은 Dynamic Import API로 필요한 부분을 불러온다): https://github.com/angular/components/blob/main/src/google-maps/README.md
- Angular 환경 파일(`fileReplacements`, `src/environments/`는 화면 프로그램에 들어간다·API 키를 두지 않는다): https://angular.dev/tools/cli/environments
- Angular `define`(`angular.json`과 명령줄 `--define`, 환경 변수는 셸에서 넘긴다): https://angular.dev/tools/cli/build-system-migration

### 추가 기록 (2026-12-01, PR #53)

결정(1~5)은 바꾸지 않는다. 결정 3의 2.의 보충: 구현(`frontend/src/app/core/maps/google-maps-api.ts`)은 `importLibrary("maps")`와 함께 `importLibrary("core")`(마커 위치·크기의 `Point`·`Size`는 core에 있다)도 기다린 뒤 `<google-map>`을 표시한다. 어느 쪽의 실패든 결정 3의 4.의 "`importLibrary` 실패"에 포함한다. 사양은 03의 API-07의 "화면에서 쓰는 법"(PR #53 reviewer 제안, 2026-12-01).
