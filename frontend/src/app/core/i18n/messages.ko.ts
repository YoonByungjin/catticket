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

  // 状態の表示（02 の 3.6、07 の 4.3）
  'state.loadError': '불러오지 못했습니다',
  'state.reload': '다시 불러오기',

  // 翻訳がない項目の印（02 の 3.4 の P-06、07 の 5.）
  'text.original': '원문',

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
