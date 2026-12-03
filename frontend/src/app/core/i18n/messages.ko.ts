/**
 * 画面の文言の辞書（韓国語）。キーの正はこのファイルで、日本語（messages.ja.ts）は同じキーを型で強制する。
 * 文言の出典は 02（画面設計書）・07（UI デザインガイド）。
 * `{name}` は LanguageService.t の引数で置き換える。
 */
export const ko = {
  // CM-01 ヘッダー（02 の 3.1、07 の 3.・4.1）
  'header.nav.map': '지도',
  'header.nav.rankings': '인기·트렌드',
  'header.nav.favorites': '즐겨찾기',
  // {name} はニックネーム（02 の 3.1、07 の 4.1。Issue #24 の決定4: 半角スペースと半角の括弧）
  'header.nav.account': '계정 ({name})',
  'header.nav.admin': '관리',
  'header.login': '로그인',
  'header.signup': '회원가입',
  'header.logout': '로그아웃',
  'header.language': '표시 언어',
  'header.menu': '메뉴',
  'header.theme.toDark': '다크 표시로 전환',
  'header.theme.toLight': '라이트 표시로 전환',

  // CM-02 フッターの出典のリンクの中の見えない文言（02 の 3.2・3.4、07 の 4.2.1）。出典の原文ではないので翻訳する
  'attribution.newTab': '(새 탭에서 열림)',

  // CM-03 通知（02 の 3.1・3.5）
  'notify.loggedOut': '로그아웃했습니다',
  'notify.sessionExpired': '일정 시간 조작이 없어 로그아웃되었습니다',

  // SC-99 エラー（02 の SC-99）
  'error.pageNotFound': '페이지를 찾을 수 없습니다',
  'error.performanceNotFound': '공연을 찾을 수 없습니다',
  'error.forbidden': '이 화면을 볼 권한이 없습니다',
  'error.goToMap': '지도로 이동',

  // 画面の状態の共通の表示（02 の 3.6、07 の 4.3）
  'state.loadFailed': '불러오지 못했습니다',
  'state.loadError': '불러오지 못했습니다',
  'state.reload': '다시 불러오기',
  // 翻訳がないとき（02 の 3.4 の P-06、07 の 5.）
  'text.original': '원문',
  'common.back': '뒤로',
  'common.close': '닫기',

  // SC-01 地図・検索（02 の SC-01・6.1）
  'map.unavailable':
    '지금은 지도를 표시할 수 없습니다. 잠시 후 다시 시도해 주세요. 공연은 목록에서 찾을 수 있습니다',
  // スマホ表示の地図の隅の出典のリンクの名前（画面の文言。02 の 3.2 の決定 C）
  'map.attribution': '출처',
  'venue.stations': '주변 역',
  'venue.lockers': '물품보관함',
  'venue.noStations': '500m 안에 역이 없습니다',
  'venue.noLockers': '500m 안에 물품보관함이 없습니다',
  'venue.noLocation': '공연장 위치 정보가 없어 주변 정보를 표시할 수 없습니다',
  // 「近くを見る」の間の会場の公演の件数（API-05。検索ではないので「검색 결과」と書かない。02 の SC-01、M-32）
  'venue.performanceCount': '공연 {count}건',
  // 路線の表示（ADR 0007 決定3: 画面の辞書）。{line} は 1〜8
  'subway.line': '{line}호선',
  // 距離（m の整数。02 の SC-01）
  'distance.meters': '{meters}m',

  // 公演のカード（02 の 3.7、07 の 4.4）。状態は F-09 ③
  'performance.status.ONGOING': '공연 중',
  'performance.status.UPCOMING': '공연 예정',
  'performance.status.ENDED': '종료',
  'performance.award': '수상작',

  // ジャンル（03 の 1.2: コードを画面の辞書で訳す）。韓国語は KOPIS のジャンルの名前（genrenm）
  'genre.ALL': '전체',
  'genre.AAAA': '연극',
  'genre.GGGA': '뮤지컬',
  'genre.CCCA': '서양음악(클래식)',
  'genre.CCCC': '한국음악(국악)',
  'genre.CCCD': '대중음악',
  'genre.BBBC': '무용(서양/한국무용)',
  'genre.BBBE': '대중무용',
  'genre.EEEA': '복합',
  'genre.EEEB': '서커스/마술',

  // 区（02 の 3.4、M-21）。キーは API の値（韓国語の名前）。韓国語表示は API の値のまま
  'district.종로구': '종로구',
  'district.중구': '중구',
  'district.용산구': '용산구',
  'district.성동구': '성동구',
  'district.광진구': '광진구',
  'district.동대문구': '동대문구',
  'district.중랑구': '중랑구',
  'district.성북구': '성북구',
  'district.강북구': '강북구',
  'district.도봉구': '도봉구',
  'district.노원구': '노원구',
  'district.은평구': '은평구',
  'district.서대문구': '서대문구',
  'district.마포구': '마포구',
  'district.양천구': '양천구',
  'district.강서구': '강서구',
  'district.구로구': '구로구',
  'district.금천구': '금천구',
  'district.영등포구': '영등포구',
  'district.동작구': '동작구',
  'district.관악구': '관악구',
  'district.서초구': '서초구',
  'district.강남구': '강남구',
  'district.송파구': '송파구',
  'district.강동구': '강동구',

  // SC-03 人気・トレンド（02 の SC-03、07 の 4.6）
  'rankings.title': '인기·트렌드',
  // タブの名前。tab.* は長い名前（見出し・読み上げ）、tabShort.* はタブに出す短い名前
  // （幅 360px で3つのタブを1行に入れるため。02 の SC-03、Issue #52 の決定 R2-3）
  'rankings.tab.ranking': '인기 순위',
  'rankings.tabShort.ranking': '순위',
  'rankings.period': '기간',
  'rankings.period.daily': '일간',
  'rankings.period.weekly': '주간',
  'rankings.period.monthly': '월간',
  'rankings.genre': '장르',
  'rankings.aggregationPeriod': '집계 기간',
  // 順位の数字の読み上げ（見えない文言）
  'rankings.rank': '{rank}위',
  'rankings.empty': '이 기간의 순위 데이터가 없습니다',
  // SC-01 の検索の条件・一覧（02 の SC-01、07 の 3.・4.5・6.）
  'search.title': '검색 조건',
  'search.period': '기간',
  'search.periodStart': '시작일',
  'search.periodEnd': '종료일',
  'search.place': '장소',
  'search.place.district': '구',
  'search.place.bounds': '지도 범위',
  'search.place.venue': '공연장',
  'search.district': '구',
  'search.venue': '공연장 이름',
  'search.genre': '장르',
  'search.status': '공연 상태',
  'search.keyword': '키워드(공연명)',
  'search.submit': '검색',
  'search.clear': '조건 지우기',
  'search.conditions': '조건',
  'search.resultCount': '검색 결과 {count}건',
  'search.empty': '조건에 맞는 공연이 없습니다. 조건을 바꿔 보세요',
  'search.searchThisArea': '이 범위로 검색',
  // 検索の条件の入力の誤り（02 の SC-01、M-23。欄の下の mat-error）
  'search.error.dateFormat': '날짜 형식이 올바르지 않습니다',
  'search.error.dateOrder': '시작일은 종료일과 같은 날이거나 그보다 앞이어야 합니다',
  'search.error.venueNotSelected': '목록에서 공연장을 골라 주세요',
  // スマホ表示の下のシートの「지도 / 목록」（02 の SC-01、07 の 3.）
  'sheet.label': '표시 전환',
  'sheet.map': '지도',
  'sheet.list': '목록',
  // ページ送り（mat-paginator。07 の 3.）
  'paginator.range': '{start} – {end} / {total}',
  'paginator.previous': '이전 페이지',
  'paginator.next': '다음 페이지',
  // 期間の選択（mat-date-range-picker）の読み上げの文言
  'datepicker.open': '달력 열기',
  'datepicker.close': '달력 닫기',
  'datepicker.calendar': '달력',
  'datepicker.prevMonth': '이전 달',
  'datepicker.nextMonth': '다음 달',
  'datepicker.prevYear': '이전 해',
  'datepicker.nextYear': '다음 해',
  'datepicker.prevMultiYear': '이전 24년',
  'datepicker.nextMultiYear': '다음 24년',
  'datepicker.switchToMonth': '월 보기로 전환',
  'datepicker.switchToMultiYear': '연도 선택으로 전환',

  // SC-01 の「近くを見る」（02 の SC-01、F-07）
  'nearby.button': '근처 보기',
  'nearby.back': '검색으로 돌아가기',
  'nearby.tab.performances': '공연',
  'nearby.tab.stations': '역',
  'nearby.tab.lockers': '물품보관함',
  'nearby.noPerformances': '500m 안에 공연이 없습니다',
  'nearby.denied': '위치 정보 사용이 허용되지 않아 현재 위치 주변을 표시할 수 없습니다',
  'nearby.currentLocation': '현재 위치',

  // 評価（02 の 3.7・SC-02、07 の 3.）。F-30
  'rating.value': '{average}({count})',
  'rating.none': '아직 리뷰가 없습니다',

  // SC-02 公演詳細（02 の SC-02、07 の 2.4.1・4.6）
  'detail.period': '공연 기간',
  'detail.venue': '공연장',
  'detail.genre': '장르',
  'detail.cast': '출연자',
  'detail.ticketPrice': '티켓 가격',
  'detail.schedule': '공연 시간',
  'detail.runtime': '상연 시간',
  'detail.ageLimit': '관람 연령',
  'detail.booking': '예매',
  'detail.bookingDefaultName': '예매처',
  'detail.noBooking': '예매처 정보가 없습니다',
  'detail.stats': '통계·평판',
  'detail.openRun': '오픈런',
  'detail.rankings': '인기 순위',
  // {period} は 일간/주간/월간、{genre} は 전체 またはジャンル（02 の P-02・P-12）
  'detail.rankingLine': '{period}·{genre} {rank}위',

  // 人気急上昇のタブ（02 の SC-03・P-17、07 の 4.6・5.）
  'rankings.tab.rising': '인기 급상승',
  'rankings.tabShort.rising': '급상승',
  // 2行目の集計期間のラベル。02 の P-17 の文言の「비교할 기간」に合わせる
  'rankings.rising.previousPeriod': '비교할 기간',
  'rankings.rising.new': 'NEW',
  'rankings.rising.up': '▲{rise}',
  // 上がった公演が0件のときの「-」と、その読み上げ（02 の SC-03、01 の F-33 ⑪）
  'rankings.rising.none': '-',
  'rankings.rising.noneLabel': '순위 상승 없음',
  // {period} は直前の期間の集計期間（P-18 の形）
  'rankings.rising.noPrevious':
    '비교할 기간({period})의 순위 데이터가 없어 인기 급상승을 표시할 수 없습니다',

  // ジャンル別トレンドのタブ（02 の SC-03、07 の 4.7・5.）
  'rankings.tab.trend': '장르별 트렌드',
  'rankings.tabShort.trend': '트렌드',
  'rankings.trend.basis.SEOUL': '서울 기준',
  'rankings.trend.basis.NATIONAL': '전국 기준',
  'rankings.trend.nationalNote': '서울만의 집계를 얻을 수 없어 전국 예매로 계산했습니다',
  // 割合。小数第1位と半角の %（07 の 4.7）
  'rankings.trend.share': '{share}%',
  'rankings.trend.empty': '이 기간의 통계 데이터가 없습니다',
} as const satisfies Record<string, string>;
