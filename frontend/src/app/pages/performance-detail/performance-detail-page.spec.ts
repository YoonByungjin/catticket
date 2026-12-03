import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PerformanceDetail } from '../../api/performance/performance.types';
import { LanguageService } from '../../core/i18n/language.service';
import { BROWSER_STORAGE } from '../../core/storage/safe-storage';
import { ViewportService } from '../../core/viewport/viewport.service';
import { SURROUNDINGS, ko } from '../map/testing/fixtures';
import { PerformanceDetailPage } from './performance-detail-page';

/** API-03 の応答（03 の API-03） */
const DETAIL: PerformanceDetail = {
  performanceId: 'PF270001',
  title: ko('오페라의 유령'),
  status: 'ONGOING',
  startDate: '2026-09-01',
  endDate: '2027-02-28',
  genre: 'GGGA',
  venue: {
    venueId: 'FC001247',
    name: ko('샤롯데씨어터'),
    address: ko('서울특별시 송파구 올림픽로 240'),
    hasLocation: true,
  },
  cast: ko('조승우, 최재림'),
  ticketPrice: ko('VIP석 170,000원'),
  schedule: null,
  runtime: ko('2시간 40분'),
  ageLimit: null,
  posterUrl: 'https://example.invalid/poster.jpg',
  isOpenRun: false,
  hasAward: true,
  bookingSites: [
    { name: ko('인터파크'), url: 'https://example.invalid/a' },
    { name: null, url: 'https://example.invalid/b' },
  ],
  rating: { average: 4.25, count: 12 },
  reviewOpen: true,
  rankings: [
    { periodType: 'WEEKLY', genre: 'ALL', rank: 3, period: { start: '2026-11-23', end: '2026-11-29' } },
    { periodType: 'DAILY', genre: 'GGGA', rank: 1, period: { start: '2026-11-30', end: '2026-11-30' } },
  ],
  viewer: null,
};

describe('PerformanceDetailPage SC-02 (login-free parts)', () => {
  let http: HttpTestingController;
  const handset = signal(false);

  beforeEach(() => {
    handset.set(false);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ViewportService, useValue: { handset } },
        { provide: BROWSER_STORAGE, useValue: null },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    document.documentElement.lang = '';
  });

  function create(): ComponentFixture<PerformanceDetailPage> {
    const fixture = TestBed.createComponent(PerformanceDetailPage);
    fixture.componentRef.setInput('performanceId', 'PF270001');
    TestBed.tick();
    return fixture;
  }

  /** API-03 の応答が resource に届き、周辺（API-04）の要求が出るまで進める */
  async function advance(): Promise<void> {
    await new Promise((resolve) => setTimeout(resolve));
    TestBed.tick();
  }

  function expectDetail(lang = 'ko'): TestRequest {
    const req = http.expectOne((r) => r.url === '/api/performances/PF270001');
    expect(req.request.params.get('lang')).toBe(lang);
    return req;
  }

  async function settle(fixture: ComponentFixture<PerformanceDetailPage>): Promise<HTMLElement> {
    TestBed.tick();
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  /** 詳細と周辺（API-04）を返して描画する */
  async function ready(detail: PerformanceDetail = DETAIL) {
    const fixture = create();
    expectDetail().flush(detail);
    await advance();
    if (detail.venue.hasLocation) {
      http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings').flush(SURROUNDINGS);
    }
    const el = await settle(fixture);
    return { fixture, el };
  }

  function rows(el: HTMLElement): [string, string][] {
    return Array.from(el.querySelectorAll('.ct-detail__row')).map((row) => [
      row.querySelector('dt')?.textContent?.trim() ?? '',
      row.querySelector('dd')?.textContent?.replace(/\s+/g, ' ').trim() ?? '',
    ]);
  }

  it('shows the skeleton while loading', async () => {
    const fixture = create();
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('[aria-busy="true"] .ct-detail__skeleton')).not.toBeNull();
    expectDetail().flush(DETAIL);
    await advance();
    http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings').flush(SURROUNDINGS);
  });

  it('shows the basic information (F-03, F-11)', async () => {
    const { el } = await ready();
    const h1 = el.querySelector('h1');
    expect(h1?.textContent?.trim()).toBe('오페라의 유령');
    // 韓国語の画面では原文の併記・「원문」のラベルを出さない
    expect(el.querySelector('.ct-detail__original, .ct-label--original')).toBeNull();
    expect(el.querySelector('.ct-detail__head .ct-label--ONGOING')?.textContent?.trim()).toBe(
      '공연 중',
    );
    const poster = el.querySelector('img.ct-detail__poster') as HTMLImageElement;
    expect(poster.getAttribute('src')).toBe('https://example.invalid/poster.jpg');
    expect(poster.alt).toBe('오페라의 유령');

    // 値のない項目（schedule・ageLimit）は出さない
    expect(rows(el)).toEqual([
      ['공연 기간', '2026-09-01~2027-02-28'],
      // 住所は名前の下の行（display: block）
      ['공연장', '샤롯데씨어터서울특별시 송파구 올림픽로 240'],
      ['장르', '뮤지컬'],
      ['출연자', '조승우, 최재림'],
      ['티켓 가격', 'VIP석 170,000원'],
      ['상연 시간', '2시간 40분'],
    ]);
  });

  it('shows the rating, the award, the open run and the rankings (F-29〜F-32, 07 4.6)', async () => {
    const { el } = await ready({ ...DETAIL, isOpenRun: true });
    const stats = el.querySelector('.ct-detail__stats') as HTMLElement;
    expect(stats.querySelector('h2')?.textContent?.trim()).toBe('통계·평판');
    expect(stats.querySelector('app-rating')?.textContent).toContain('4.3(12)');
    expect(stats.querySelector('.ct-label--award')?.textContent?.trim()).toBe('수상작');
    expect(stats.querySelector('.ct-detail__openrun')?.textContent?.trim()).toBe('오픈런');
    const lines = Array.from(stats.querySelectorAll('.ct-detail__rankings li')).map((li) => [
      li.querySelector('.ct-detail__rank')?.textContent?.trim(),
      li.querySelector('.ct-detail__aggregation')?.textContent?.replace(/\s+/g, ' ').trim(),
    ]);
    expect(lines).toEqual([
      ['주간·전체 3위', '집계 기간 2026-11-23~2026-11-29'],
      ['일간·뮤지컬 1위', '집계 기간 2026-11-30'],
    ]);
  });

  it('hides the rankings and shows 「아직 리뷰가 없습니다」 when there are none', async () => {
    const { el } = await ready({
      ...DETAIL,
      rankings: [],
      hasAward: false,
      rating: { average: null, count: 0 },
    });
    expect(el.querySelector('.ct-detail__rankings')).toBeNull();
    expect(el.querySelector('.ct-label--award')).toBeNull();
    expect(el.querySelector('.ct-detail__stats app-rating')?.textContent?.trim()).toBe(
      '아직 리뷰가 없습니다',
    );
  });

  it('links to the booking sites in a new tab, with the fixed name when KOPIS has none (F-04)', async () => {
    const { el } = await ready();
    const links = Array.from(el.querySelectorAll('.ct-detail__link')) as HTMLAnchorElement[];
    expect(links.map((a) => a.getAttribute('href'))).toEqual([
      'https://example.invalid/a',
      'https://example.invalid/b',
    ]);
    expect(links.every((a) => a.target === '_blank' && a.rel === 'noopener noreferrer')).toBe(
      true,
    );
    expect(links.map((a) => a.querySelector('span')?.textContent)).toEqual(['인터파크', '예매처']);
    expect(links[0].querySelector('.cdk-visually-hidden')?.textContent).toBe('(새 탭에서 열림)');
  });

  it('shows the text when there is no booking site', async () => {
    const { el } = await ready({ ...DETAIL, bookingSites: [] });
    expect(el.querySelector('.ct-detail__booking .ct-detail__empty')?.textContent?.trim()).toBe(
      '예매처 정보가 없습니다',
    );
  });

  it('shows the stations and lockers around the venue (API-04, F-05・F-06)', async () => {
    const { el } = await ready();
    const side = el.querySelector('.ct-detail__side') as HTMLElement;
    expect(Array.from(side.querySelectorAll('h2')).map((h) => h.textContent?.trim())).toEqual([
      '주변 역',
      '물품보관함',
    ]);
    expect(side.querySelector('app-station-list li')).not.toBeNull();
    expect(side.querySelector('app-locker-list li')).not.toBeNull();
  });

  it('does not call API-04 and shows the P-11 text when the venue has no location', async () => {
    const { el } = await ready({ ...DETAIL, venue: { ...DETAIL.venue, hasLocation: false } });
    expect(el.querySelector('.ct-detail__side')?.textContent?.trim()).toBe(
      '공연장 위치 정보가 없어 주변 정보를 표시할 수 없습니다',
    );
  });

  it('shows the API-04 error with reload in the side column', async () => {
    const fixture = create();
    expectDetail().flush(DETAIL);
    await advance();
    http
      .expectOne((r) => r.url === '/api/venues/FC001247/surroundings')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Error' });
    const el = await settle(fixture);
    const button = el.querySelector('.ct-detail__side button') as HTMLButtonElement;
    expect(el.querySelector('.ct-detail__side')?.textContent).toContain('불러오지 못했습니다');
    button.click();
    await advance();
    http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings').flush(SURROUNDINGS);
    await settle(fixture);
    expect(el.querySelector('.ct-detail__side app-station-list')).not.toBeNull();
  });

  it('shows SC-99 「공연을 찾을 수 없습니다」 for 404 (F-03 ⑤)', async () => {
    const fixture = create();
    expectDetail().flush(
      { code: 'PERFORMANCE_NOT_FOUND' },
      { status: 404, statusText: 'Not Found' },
    );
    const el = await settle(fixture);
    expect(el.querySelector('app-error-page')).not.toBeNull();
    expect(el.textContent).toContain('공연을 찾을 수 없습니다');
  });

  it('shows the error with reload for other failures', async () => {
    const fixture = create();
    expectDetail().flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Error' });
    const el = await settle(fixture);
    expect(el.querySelector('app-error-page')).toBeNull();
    expect(el.textContent).toContain('불러오지 못했습니다');
    (el.querySelector('.ct-detail__message button') as HTMLButtonElement).click();
    TestBed.tick();
    expectDetail().flush(DETAIL);
    await advance();
    http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings').flush(SURROUNDINGS);
    await settle(fixture);
    expect(el.querySelector('h1')).not.toBeNull();
  });

  it('asks API-03 again in Japanese and marks untranslated text with lang="ko" (R-14)', async () => {
    const { fixture, el } = await ready();
    TestBed.inject(LanguageService).switchTo('ja');
    TestBed.tick();
    expectDetail('ja').flush({
      ...DETAIL,
      title: ko('오페라의 유령'),
      bookingSites: [
        { name: ko('인터파크'), url: 'https://example.invalid/a' },
        DETAIL.bookingSites[1],
      ],
    });
    await advance();
    http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings').flush(SURROUNDINGS);
    await settle(fixture);

    const title = el.querySelector('h1') as HTMLElement;
    expect(title.textContent?.trim()).toBe('오페라의 유령');
    expect(title.getAttribute('lang')).toBe('ko');
    // R-13: 「原文」のラベルは見出しの外（名前の右）。見出しの文字は公演名だけ
    expect(title.querySelector('.ct-label')).toBeNull();
    const label = el.querySelector('.ct-detail__name > .ct-label--original');
    expect(label?.textContent?.trim()).toBe('原文');
    expect(label?.previousElementSibling).toBe(title);
    expect(el.querySelector('.ct-detail__stats h2')?.textContent?.trim()).toBe('統計・評判');
    expect(el.querySelector('.ct-detail__original')).toBeNull();
    expect(el.querySelector('app-rating')?.textContent).toContain('4.3（12）');
    expect(el.querySelector('.ct-detail__rank')?.textContent?.trim()).toBe('週次・全体 3位');
    const names = Array.from(el.querySelectorAll('.ct-detail__link > span:first-child'));
    expect(names.map((s) => [s.textContent, s.getAttribute('lang')])).toEqual([
      ['인터파크', 'ko'],
      ['予約サイト', null],
    ]);
  });

  it('shows the translated title with the original in Japanese (F-11)', async () => {
    const { fixture, el } = await ready();
    TestBed.inject(LanguageService).switchTo('ja');
    await advance();
    expectDetail('ja').flush({
      ...DETAIL,
      title: { value: 'オペラ座の怪人', original: '오페라의 유령', translated: true },
    });
    await advance();
    http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings').flush(SURROUNDINGS);
    await settle(fixture);
    const title = el.querySelector('h1') as HTMLElement;
    expect(title.textContent?.trim()).toBe('オペラ座の怪人');
    expect(title.getAttribute('lang')).toBeNull();
    // R-13: 原文の行も見出しの外（見出しの下）
    expect(title.querySelector('.ct-detail__original')).toBeNull();
    const original = el.querySelector('.ct-detail__heading-text > .ct-detail__original');
    expect(original?.textContent).toBe('오페라의 유령');
    expect(original?.getAttribute('lang')).toBe('ko');
    expect((el.querySelector('img.ct-detail__poster') as HTMLImageElement).alt).toBe(
      'オペラ座の怪人',
    );
  });

  it('puts all sections in one column on handset', async () => {
    handset.set(true);
    const { el } = await ready();
    expect(el.querySelector('.ct-detail--handset')).not.toBeNull();
    // DOM の順（スマホ表示の並び: 基本情報 → 統計 → 予約 → 周辺）
    const order = Array.from(el.querySelector('.ct-detail')?.children ?? []).map((c) =>
      Array.from(c.classList).find((n) => /^ct-detail__(basic|stats|booking|side)$/.test(n)),
    );
    expect(order).toEqual([
      'ct-detail__basic',
      'ct-detail__stats',
      'ct-detail__booking',
      'ct-detail__side',
    ]);
  });
});
