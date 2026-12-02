import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { PerformanceSummary } from '../../core/api/api.types';
import { LanguageService, RELOAD_PAGE } from '../../core/i18n/language.service';
import { BROWSER_STORAGE } from '../../core/storage/safe-storage';
import { HANDSET_MEDIA_QUERY, ViewportService } from '../../core/viewport/viewport.service';
import { RankingsPage } from './rankings-page';
import { GenreTrendResponse, RankingResponse, RisingResponse } from './ranking.types';

function performance(id: string, title: string): PerformanceSummary {
  return {
    performanceId: id,
    title: { value: title, original: title, translated: false },
    venue: {
      venueId: 'FC001247',
      name: { value: '샤롯데씨어터', original: '샤롯데씨어터', translated: false },
    },
    startDate: '2026-09-01',
    endDate: '2027-02-28',
    genre: 'GGGA',
    status: 'ONGOING',
    posterUrl: null,
    hasAward: false,
    rating: null,
  };
}

const WEEKLY: RankingResponse = {
  periodType: 'WEEKLY',
  genre: 'ALL',
  period: { start: '2026-10-26', end: '2026-11-01' },
  items: [
    { rank: 1, performance: performance('PF000001', '오페라의 유령') },
    { rank: 2, performance: performance('PF000002', '레미제라블') },
  ],
};

const RISING: RisingResponse = {
  periodType: 'WEEKLY',
  genre: 'ALL',
  availability: 'AVAILABLE',
  currentPeriod: { start: '2026-10-26', end: '2026-11-01' },
  previousPeriod: { start: '2026-10-19', end: '2026-10-25' },
  items: [{ rank: 2, movement: 'UP', rise: 3, performance: performance('PF000002', '레미제라블') }],
};

const TREND: GenreTrendResponse = {
  period: { start: '2026-10-06', end: '2026-11-04' },
  basis: 'SEOUL',
  items: [{ genre: 'GGGA', bookingCount: 100, share: 41.2 }],
};

describe('RankingsPage (SC-03)', () => {
  const handset = signal(false);
  let http: HttpTestingController;

  beforeEach(() => {
    handset.set(false);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'rankings', component: RankingsPage }], withComponentInputBinding()),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ViewportService, useValue: { handset } },
        // 記憶できない状態にして、読み込み直しなしで日本語に切り替えられるようにする
        { provide: BROWSER_STORAGE, useValue: null },
        { provide: RELOAD_PAGE, useValue: () => undefined },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function open(url = '/rankings'): Promise<RouterTestingHarness> {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(url);
    return harness;
  }

  function expectRising(period: string, genre: string, lang = 'ko'): TestRequest {
    return http.expectOne(
      (r) =>
        r.url === '/api/rankings/rising' &&
        r.params.get('period') === period &&
        r.params.get('genre') === genre &&
        r.params.get('lang') === lang,
    );
  }

  function clickTab(el: HTMLElement, label: string): void {
    const tab = Array.from(el.querySelectorAll<HTMLElement>('[role="tab"]')).find(
      (t) => t.textContent?.trim() === label,
    );
    tab?.click();
  }

  function expectRanking(period: string, genre: string, lang = 'ko'): TestRequest {
    return http.expectOne(
      (r) =>
        r.url === '/api/rankings' &&
        r.params.get('period') === period &&
        r.params.get('genre') === genre &&
        r.params.get('lang') === lang,
    );
  }

  /** 画面の移動は非同期なので、リクエストが出るまで待つ */
  function nextRequest(period: string, genre: string, lang = 'ko'): Promise<TestRequest> {
    return vi.waitFor(() => expectRanking(period, genre, lang));
  }

  /** 読み込み中を見るとき。HTTP が終わるまで安定しないので whenStable を待たずに描画する */
  function renderNow(harness: RouterTestingHarness): HTMLElement {
    harness.fixture.detectChanges();
    return harness.routeNativeElement as HTMLElement;
  }

  async function settle(harness: RouterTestingHarness): Promise<HTMLElement> {
    await harness.fixture.whenStable();
    return harness.routeNativeElement as HTMLElement;
  }

  const texts = (el: HTMLElement, selector: string) =>
    Array.from(el.querySelectorAll(selector)).map((n) =>
      n.textContent?.replace(/\s+/g, ' ').trim(),
    );

  /** タブの読み上げの名前（aria-label） */
  const tabLabels = (el: HTMLElement) =>
    Array.from(el.querySelectorAll('[role="tab"]')).map((t) => t.getAttribute('aria-label'));

  it('shows the three tabs and selects the popularity ranking tab by default', async () => {
    const harness = await open();
    expectRanking('weekly', 'ALL').flush(WEEKLY);
    const el = await settle(harness);
    expect(el.querySelector('h1')?.textContent?.trim()).toBe('인기·트렌드');
    expect(texts(el, '[role="tab"]')).toEqual(['순위', '급상승', '트렌드']);
    expect(texts(el, '[role="tab"][aria-selected="true"]')).toEqual(['순위']);
  });

  // 02 の SC-03 のタブの名前（Issue #52 の決定 R2-3）: タブには短い名前、読み上げには長い名前
  it('reads the long tab names for the tabs and the tab panel (02 SC-03, R2-3)', async () => {
    const harness = await open('/rankings?tab=rising');
    expectRising('weekly', 'ALL').flush(RISING);
    const el = await settle(harness);

    expect(tabLabels(el)).toEqual(['인기 순위', '인기 급상승', '장르별 트렌드']);
    // 長い名前は見えている短い名前を含む（見えている名前で音声操作できる）
    const tabs = Array.from(el.querySelectorAll<HTMLElement>('[role="tab"]'));
    for (const tab of tabs) {
      expect(tab.getAttribute('aria-label')).toContain(tab.textContent?.trim());
    }
    // タブの中身はタブの名前（長い名前）で読まれる
    const panel = el.querySelector('[role="tabpanel"]:not([aria-hidden="true"])') as HTMLElement;
    const selected = el.querySelector('[role="tab"][aria-selected="true"]') as HTMLElement;
    expect(panel.getAttribute('aria-labelledby')).toBe(selected.id);
    expect(selected.getAttribute('aria-label')).toBe('인기 급상승');
    // 画面の見出しは変えない
    expect(el.querySelector('h1')?.textContent?.trim()).toBe('인기·트렌드');
  });

  it('shows skeletons while loading (02 3.6, 07 4.3)', async () => {
    const harness = await open();
    const el = renderNow(harness);
    expect(el.querySelectorAll('.ct-skeleton').length).toBe(3);
    expect(el.querySelector('[aria-busy="true"]')).not.toBeNull();
    expect(el.querySelector('.ct-aggregation')).toBeNull();
    expectRanking('weekly', 'ALL').flush(WEEKLY);
  });

  it('loads weekly / all genres by default and shows ranks, cards and the aggregation period (P-18)', async () => {
    const harness = await open();
    expectRanking('weekly', 'ALL').flush(WEEKLY);
    const el = await settle(harness);

    expect(el.querySelectorAll('.ct-skeleton').length).toBe(0);
    expect(texts(el, '.ct-aggregation')).toEqual(['집계 기간 2026-10-26~2026-11-01']);
    expect(texts(el, '.ct-row__rank')).toEqual(['1', '2']);
    expect(texts(el, '.ct-row .cdk-visually-hidden')).toEqual(['1위', '2위']);
    expect(texts(el, '.ct-card__title')).toEqual(['오페라의 유령', '레미제라블']);
    expect(el.querySelector('ol.ct-list app-performance-card a')?.getAttribute('href')).toBe(
      '/performances/PF000001',
    );
  });

  it('shows a single date as the aggregation period of a daily ranking', async () => {
    const harness = await open('/rankings?period=daily');
    expectRanking('daily', 'ALL').flush({
      ...WEEKLY,
      periodType: 'DAILY',
      period: { start: '2026-11-04', end: '2026-11-04' },
    });
    const el = await settle(harness);
    expect(texts(el, '.ct-aggregation')).toEqual(['집계 기간 2026-11-04']);
  });

  it('reads tab, period and genre from the URL query', async () => {
    const harness = await open('/rankings?tab=ranking&period=monthly&genre=GGGA');
    expectRanking('monthly', 'GGGA').flush(WEEKLY);
    const el = await settle(harness);

    const checked = el.querySelector('mat-button-toggle.mat-button-toggle-checked');
    expect(checked?.textContent?.trim()).toBe('월간');
    expect(texts(el, 'mat-chip-option.mat-mdc-chip-selected')).toEqual(['뮤지컬']);
  });

  it('treats unknown query values as the defaults', async () => {
    const harness = await open('/rankings?tab=popular&period=yearly&genre=XXXX');
    expectRanking('weekly', 'ALL').flush(WEEKLY);
    const el = await settle(harness);
    expect(texts(el, '[role="tab"][aria-selected="true"]')).toEqual(['순위']);
  });

  it('treats an empty tab value as the ranking tab', async () => {
    const harness = await open('/rankings?tab=');
    expectRanking('weekly', 'ALL').flush(WEEKLY);
    const el = await settle(harness);
    expect(texts(el, '[role="tab"][aria-selected="true"]')).toEqual(['순위']);
  });

  it('changes the period from the toggle and keeps it in the URL', async () => {
    const harness = await open('/rankings?genre=AAAA');
    expectRanking('weekly', 'AAAA').flush(WEEKLY);
    const el = await settle(harness);

    const toggles = el.querySelectorAll<HTMLButtonElement>('mat-button-toggle button');
    expect(texts(el, 'mat-button-toggle')).toEqual(['일간', '주간', '월간']);
    toggles[0].click();

    // 画面を移った後に取り直す
    (await nextRequest('daily', 'AAAA')).flush(WEEKLY);
    expect(TestBed.inject(Router).url).toBe('/rankings?tab=ranking&period=daily&genre=AAAA');
  });

  it('PC: picks the genre with chips (02 2.)', async () => {
    const harness = await open();
    expectRanking('weekly', 'ALL').flush(WEEKLY);
    const el = await settle(harness);

    expect(el.querySelector('mat-select')).toBeNull();
    expect(el.querySelector('mat-chip-listbox')?.getAttribute('aria-label')).toBe('장르');
    const chips = texts(el, 'mat-chip-option');
    expect(chips[0]).toBe('전체');
    expect(chips).toContain('뮤지컬');
    expect(chips.length).toBe(10);

    const musical = Array.from(el.querySelectorAll('mat-chip-option')).find(
      (c) => c.textContent?.trim() === '뮤지컬',
    );
    (musical?.querySelector('button, [role="option"]') as HTMLElement).click();

    (await nextRequest('weekly', 'GGGA')).flush(WEEKLY);
    expect(TestBed.inject(Router).url).toBe('/rankings?tab=ranking&period=weekly&genre=GGGA');
  });

  it('PC: pressing the selected chip keeps it selected and does not navigate', async () => {
    const harness = await open('/rankings?genre=GGGA');
    expectRanking('weekly', 'GGGA').flush(WEEKLY);
    const el = await settle(harness);

    const musical = Array.from(el.querySelectorAll('mat-chip-option')).find(
      (c) => c.textContent?.trim() === '뮤지컬',
    );
    (musical?.querySelector('button, [role="option"]') as HTMLElement).click();
    await settle(harness);

    expect(TestBed.inject(Router).url).toBe('/rankings?genre=GGGA');
    expect(musical?.classList.contains('mat-mdc-chip-selected')).toBe(true);
  });

  it('handset: picks the genre with a dropdown (02 2.)', async () => {
    handset.set(true);
    const harness = await open();
    expectRanking('weekly', 'ALL').flush(WEEKLY);
    const el = await settle(harness);

    expect(el.querySelector('mat-chip-listbox')).toBeNull();
    expect(el.querySelector('mat-form-field mat-label')?.textContent?.trim()).toBe('장르');
    (el.querySelector('.mat-mdc-select-trigger') as HTMLElement).click();
    await settle(harness);

    const options = Array.from(document.querySelectorAll<HTMLElement>('mat-option'));
    expect(options.map((o) => o.textContent?.trim())[0]).toBe('전체');
    options.find((o) => o.textContent?.trim() === '연극')?.click();

    (await nextRequest('weekly', 'AAAA')).flush(WEEKLY);
    expect(TestBed.inject(Router).url).toBe('/rankings?tab=ranking&period=weekly&genre=AAAA');
  });

  it('shows the empty message when there is no period to show (03 4.9)', async () => {
    const harness = await open();
    expectRanking('weekly', 'ALL').flush({ ...WEEKLY, period: null, items: [] });
    const el = await settle(harness);
    expect(texts(el, '.ct-message__text')).toEqual(['이 기간의 순위 데이터가 없습니다']);
    expect(el.querySelector('.ct-aggregation')).toBeNull();
    expect(el.querySelector('ol.ct-list')).toBeNull();
  });

  it('shows the empty message with the aggregation period when the period has no items', async () => {
    const harness = await open();
    expectRanking('weekly', 'ALL').flush({ ...WEEKLY, items: [] });
    const el = await settle(harness);
    expect(texts(el, '.ct-message__text')).toEqual(['이 기간의 순위 데이터가 없습니다']);
    expect(texts(el, '.ct-aggregation')).toEqual(['집계 기간 2026-10-26~2026-11-01']);
  });

  it('shows the error state and reloads (02 3.6)', async () => {
    const harness = await open();
    expectRanking('weekly', 'ALL').flush(
      { code: 'INTERNAL_ERROR', message: 'error', errors: [] },
      { status: 500, statusText: 'Internal Server Error' },
    );
    let el = await settle(harness);
    expect(texts(el, '.ct-message__text')).toEqual(['불러오지 못했습니다']);
    const button = el.querySelector('.ct-message button') as HTMLButtonElement;
    expect(button.textContent?.trim()).toBe('다시 불러오기');
    expect(el.querySelector('.ct-aggregation')).toBeNull();

    button.click();
    el = renderNow(harness);
    expect(el.querySelectorAll('.ct-skeleton').length).toBe(3);
    expectRanking('weekly', 'ALL').flush(WEEKLY);
    el = await settle(harness);
    expect(texts(el, '.ct-row__rank')).toEqual(['1', '2']);
  });

  it('shows Japanese text and requests lang=ja (N-01)', async () => {
    TestBed.inject(LanguageService).switchTo('ja');
    const harness = await open();
    expectRanking('weekly', 'ALL', 'ja').flush(WEEKLY);
    const el = await settle(harness);

    expect(el.querySelector('h1')?.textContent?.trim()).toBe('人気・トレンド');
    expect(texts(el, '[role="tab"]')).toEqual(['順位', '急上昇', 'トレンド']);
    expect(tabLabels(el)).toEqual(['人気順位', '人気急上昇', 'ジャンル別トレンド']);
    expect(texts(el, 'mat-button-toggle')).toEqual(['日次', '週次', '月次']);
    expect(el.querySelector('mat-button-toggle-group')?.getAttribute('aria-label')).toBe('期間');
    expect(texts(el, 'mat-chip-option')[0]).toBe('全体');
    expect(texts(el, '.ct-aggregation')).toEqual(['集計期間 2026-10-26~2026-11-01']);
    expect(texts(el, '.ct-row .cdk-visually-hidden')).toEqual(['1位', '2位']);
  });

  it('shows the Japanese empty and error messages', async () => {
    TestBed.inject(LanguageService).switchTo('ja');
    const harness = await open();
    expectRanking('weekly', 'ALL', 'ja').flush({ ...WEEKLY, period: null, items: [] });
    let el = await settle(harness);
    expect(texts(el, '.ct-message__text')).toEqual(['この期間の順位データがありません']);

    await harness.navigateByUrl('/rankings?period=daily');
    // 通信の失敗
    expectRanking('daily', 'ALL', 'ja').error(new ProgressEvent('error'));
    el = await settle(harness);
    expect(texts(el, '.ct-message__text')).toEqual(['読み込めませんでした']);
    expect(texts(el, '.ct-message button')).toEqual(['もう一度読み込む']);
  });

  // jsdom はメディアクエリを評価しないため、境目の @media の中の規則を読む
  it('limits the handset content width to 640px, centered (07 2.4)', async () => {
    const harness = await open();
    expectRanking('weekly', 'ALL').flush(WEEKLY);
    await settle(harness);

    const page = (harness.routeNativeElement as HTMLElement).querySelector(
      '.ct-page',
    ) as HTMLElement;
    const style = getComputedStyle(page);
    expect(style.maxWidth).toBe('1200px');
    expect(style.marginLeft).toBe('auto');
    expect(style.marginRight).toBe('auto');

    const rules = Array.from(document.styleSheets)
      .flatMap((sheet) => Array.from(sheet.cssRules))
      .filter((rule): rule is CSSMediaRule => rule instanceof CSSMediaRule)
      .filter((rule) => rule.media.mediaText === HANDSET_MEDIA_QUERY)
      .flatMap((rule) => Array.from(rule.cssRules))
      .filter(
        (rule): rule is CSSStyleRule =>
          rule instanceof CSSStyleRule && /^\.ct-page(\[|$)/.test(rule.selectorText),
      );
    expect(rules.length).toBe(1);
    expect(rules[0].style.maxWidth).toBe('640px');
  });

  describe('rising and trend tabs (Issue #52)', () => {
    it('opens the rising tab from tab=rising and calls only API-21', async () => {
      const harness = await open('/rankings?tab=rising&period=monthly&genre=GGGA');
      expectRising('monthly', 'GGGA').flush(RISING);
      const el = await settle(harness);

      http.expectNone((r) => r.url === '/api/rankings' || r.url === '/api/genre-trends');
      expect(texts(el, '[role="tab"][aria-selected="true"]')).toEqual(['급상승']);
      // 人気順位と同じ期間・ジャンルの選び方と値
      expect(
        el.querySelector('mat-button-toggle.mat-button-toggle-checked')?.textContent?.trim(),
      ).toBe('월간');
      expect(texts(el, 'mat-chip-option.mat-mdc-chip-selected')).toEqual(['뮤지컬']);
      expect(texts(el, '.ct-movement')).toEqual(['▲3']);
    });

    it('opens the trend tab from tab=trend without the period and genre selection', async () => {
      const harness = await open('/rankings?tab=trend&period=daily&genre=AAAA');
      http.expectOne('/api/genre-trends').flush(TREND);
      const el = await settle(harness);

      expect(texts(el, '[role="tab"][aria-selected="true"]')).toEqual(['트렌드']);
      expect(el.querySelector('mat-button-toggle-group')).toBeNull();
      expect(el.querySelector('mat-chip-listbox, mat-select')).toBeNull();
      expect(texts(el, '.ct-basis__label')).toEqual(['서울 기준']);
      expect(texts(el, '.ct-trend__share')).toEqual(['41.2%']);
    });

    it('keeps period and genre in the URL when switching tabs (02 SC-03)', async () => {
      const harness = await open('/rankings?period=daily&genre=AAAA');
      expectRanking('daily', 'AAAA').flush(WEEKLY);
      let el = await settle(harness);
      const router = TestBed.inject(Router);

      clickTab(el, '급상승');
      (await vi.waitFor(() => expectRising('daily', 'AAAA'))).flush(RISING);
      expect(router.url).toBe('/rankings?tab=rising&period=daily&genre=AAAA');
      el = await settle(harness);
      expect(texts(el, '[role="tab"][aria-selected="true"]')).toEqual(['급상승']);

      clickTab(el, '트렌드');
      (await vi.waitFor(() => http.expectOne('/api/genre-trends'))).flush(TREND);
      expect(router.url).toBe('/rankings?tab=trend&period=daily&genre=AAAA');
      el = await settle(harness);

      // トレンドから戻っても同じ選択で表示する
      clickTab(el, '순위');
      (await nextRequest('daily', 'AAAA')).flush(WEEKLY);
      expect(router.url).toBe('/rankings?tab=ranking&period=daily&genre=AAAA');
      el = await settle(harness);
      expect(
        el.querySelector('mat-button-toggle.mat-button-toggle-checked')?.textContent?.trim(),
      ).toBe('일간');
    });

    // 07 の 4.6 の順位の欄（Issue #52 の決定 R2-2）: タブを替えてもカードの左の端が動かない
    it('uses the same 48px rank column on the ranking and rising tabs (07 4.6, R2-2)', async () => {
      const harness = await open('/rankings?period=daily&genre=AAAA');
      expectRanking('daily', 'AAAA').flush(WEEKLY);
      let el = await settle(harness);
      const rankColumn = getComputedStyle(el.querySelector('.ct-row__rank') as HTMLElement);
      expect(rankColumn.flexBasis).toBe('48px');
      expect(rankColumn.flexShrink).toBe('0');

      clickTab(el, '급상승');
      (await vi.waitFor(() => expectRising('daily', 'AAAA'))).flush(RISING);
      el = await settle(harness);
      const marker = getComputedStyle(el.querySelector('.ct-row__marker') as HTMLElement);
      expect(marker.flexBasis).toBe('48px');
      expect(marker.flexShrink).toBe('0');
    });

    it('writes the defaults for unknown period and genre when switching tabs', async () => {
      const harness = await open('/rankings?period=yearly&genre=XXXX');
      expectRanking('weekly', 'ALL').flush(WEEKLY);
      const el = await settle(harness);

      clickTab(el, '트렌드');
      (await vi.waitFor(() => http.expectOne('/api/genre-trends'))).flush(TREND);
      expect(TestBed.inject(Router).url).toBe('/rankings?tab=trend&period=weekly&genre=ALL');
    });

    it('keeps tab=rising when the period changes on the rising tab', async () => {
      const harness = await open('/rankings?tab=rising');
      expectRising('weekly', 'ALL').flush(RISING);
      const el = await settle(harness);

      el.querySelectorAll<HTMLButtonElement>('mat-button-toggle button')[2].click();
      (await vi.waitFor(() => expectRising('monthly', 'ALL'))).flush(RISING);
      expect(TestBed.inject(Router).url).toBe('/rankings?tab=rising&period=monthly&genre=ALL');
    });

    it('follows the URL when it changes the tab (back button) without navigating again', async () => {
      const harness = await open('/rankings?tab=rising&period=weekly&genre=ALL');
      expectRising('weekly', 'ALL').flush(RISING);
      await settle(harness);

      await harness.navigateByUrl('/rankings?tab=ranking&period=weekly&genre=ALL');
      // タブの中身は選択が変わった後に作られるので、リクエストが出るまで待つ
      harness.fixture.detectChanges();
      (await nextRequest('weekly', 'ALL')).flush(WEEKLY);
      const el = await settle(harness);
      expect(texts(el, '[role="tab"][aria-selected="true"]')).toEqual(['순위']);
      expect(TestBed.inject(Router).url).toBe('/rankings?tab=ranking&period=weekly&genre=ALL');
    });
  });
});
