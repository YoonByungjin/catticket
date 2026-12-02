import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PerformanceSummary } from '../../../core/api/api.types';
import { LanguageService, RELOAD_PAGE } from '../../../core/i18n/language.service';
import { BROWSER_STORAGE } from '../../../core/storage/safe-storage';
import { RisingResponse } from '../ranking.types';
import { RisingTab, formatPeriod } from './rising-tab';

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

const PERIODS = {
  currentPeriod: { start: '2026-10-26', end: '2026-11-01' },
  previousPeriod: { start: '2026-10-19', end: '2026-10-25' },
};

const AVAILABLE: RisingResponse = {
  periodType: 'WEEKLY',
  genre: 'ALL',
  availability: 'AVAILABLE',
  ...PERIODS,
  items: [
    { rank: 3, movement: 'NEW', rise: null, performance: performance('PF000003', '레미제라블') },
    { rank: 1, movement: 'UP', rise: 4, performance: performance('PF000001', '오페라의 유령') },
  ],
};

const NO_RISE: RisingResponse = {
  periodType: 'WEEKLY',
  genre: 'GGGA',
  availability: 'NO_RISE',
  ...PERIODS,
  items: [
    {
      rank: 1,
      movement: 'NONE',
      rise: null,
      performance: performance('PF000001', '오페라의 유령'),
    },
    { rank: 2, movement: 'NONE', rise: null, performance: performance('PF000002', '위키드') },
  ],
};

describe('RisingTab (SC-03 rising tab, F-33)', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<RisingTab>;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: BROWSER_STORAGE, useValue: null },
        { provide: RELOAD_PAGE, useValue: () => undefined },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function create(period = 'weekly', genre = 'ALL'): HTMLElement {
    fixture = TestBed.createComponent(RisingTab);
    fixture.componentRef.setInput('period', period);
    fixture.componentRef.setInput('genre', genre);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  function expectRising(period = 'weekly', genre = 'ALL', lang = 'ko'): TestRequest {
    return http.expectOne(
      (r) =>
        r.url === '/api/rankings/rising' &&
        r.params.get('period') === period &&
        r.params.get('genre') === genre &&
        r.params.get('lang') === lang,
    );
  }

  async function settle(): Promise<HTMLElement> {
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const texts = (el: HTMLElement, selector: string) =>
    Array.from(el.querySelectorAll(selector)).map((n) =>
      n.textContent?.replace(/\s+/g, ' ').trim(),
    );

  it('shows skeletons while loading and no periods', () => {
    const el = create();
    expect(el.querySelectorAll('.ct-skeleton').length).toBe(3);
    expect(el.querySelector('[aria-busy="true"]')).not.toBeNull();
    expect(el.querySelector('.ct-aggregation')).toBeNull();
    expectRising().flush(AVAILABLE);
  });

  it('requests API-21 with the period, genre and language', async () => {
    create('monthly', 'AAAA');
    expectRising('monthly', 'AAAA').flush(AVAILABLE);
    await settle();
  });

  it('shows the current and the compared aggregation periods on two lines (F-33 ②, 07 4.6)', async () => {
    const el = create();
    expectRising().flush(AVAILABLE);
    await settle();
    expect(texts(el, '.ct-aggregation')).toEqual([
      '집계 기간 2026-10-26~2026-11-01',
      '비교할 기간 2026-10-19~2026-10-25',
    ]);
  });

  it('shows NEW and ▲rise, the current rank and the card in the API order (F-33 ③⑨)', async () => {
    const el = create();
    expectRising().flush(AVAILABLE);
    await settle();

    expect(texts(el, '.ct-movement')).toEqual(['NEW', '▲4']);
    expect(el.querySelector('.ct-movement--new')?.textContent?.trim()).toBe('NEW');
    expect(el.querySelector('.ct-movement--up')?.textContent?.trim()).toBe('▲4');
    // NEW・▲ は文字で読まれるので名前を付けない
    expect(el.querySelector('.ct-movement[aria-label]')).toBeNull();
    expect(texts(el, '.ct-row__rank')).toEqual(['3', '1']);
    expect(
      Array.from(el.querySelectorAll('.ct-row__rank')).every(
        (n) => n.getAttribute('aria-hidden') === 'true',
      ),
    ).toBe(true);
    expect(texts(el, '.ct-row .cdk-visually-hidden')).toEqual(['3위', '1위']);
    expect(texts(el, 'ol.ct-list .ct-card__title')).toEqual(['레미제라블', '오페라의 유령']);
  });

  it('NO_RISE: shows "-" with the aria-label instead of the rise (02 SC-03, F-33 ⑪)', async () => {
    const el = create('weekly', 'GGGA');
    expectRising('weekly', 'GGGA').flush(NO_RISE);
    await settle();

    const marks = Array.from(el.querySelectorAll('.ct-movement'));
    expect(marks.map((m) => m.textContent?.trim())).toEqual(['-', '-']);
    expect(marks.every((m) => m.classList.contains('ct-movement--none'))).toBe(true);
    expect(marks.map((m) => m.getAttribute('aria-label'))).toEqual([
      '순위 상승 없음',
      '순위 상승 없음',
    ]);
    expect(marks[0].getAttribute('role')).toBe('img');
    expect(texts(el, '.ct-row__rank')).toEqual(['1', '2']);
    expect(el.querySelector('.ct-message')).toBeNull();
  });

  it('NO_PREVIOUS_RANKING: shows the current period and the P-17 message without a list', async () => {
    const el = create();
    expectRising().flush({ ...AVAILABLE, availability: 'NO_PREVIOUS_RANKING', items: [] });
    await settle();

    expect(texts(el, '.ct-aggregation')).toEqual(['집계 기간 2026-10-26~2026-11-01']);
    expect(texts(el, '.ct-message__text')).toEqual([
      '비교할 기간(2026-10-19~2026-10-25)의 순위 데이터가 없어 인기 급상승을 표시할 수 없습니다',
    ]);
    expect(el.querySelector('.ct-message button')).toBeNull();
    expect(el.querySelector('ol.ct-list')).toBeNull();
  });

  it('NO_PREVIOUS_RANKING (daily): shows a single date in the P-17 message', async () => {
    const el = create('daily');
    expectRising('daily').flush({
      periodType: 'DAILY',
      genre: 'ALL',
      availability: 'NO_PREVIOUS_RANKING',
      currentPeriod: { start: '2026-11-04', end: '2026-11-04' },
      previousPeriod: { start: '2026-11-03', end: '2026-11-03' },
      items: [],
    });
    await settle();
    expect(texts(el, '.ct-aggregation')).toEqual(['집계 기간 2026-11-04']);
    expect(texts(el, '.ct-message__text')).toEqual([
      '비교할 기간(2026-11-03)의 순위 데이터가 없어 인기 급상승을 표시할 수 없습니다',
    ]);
  });

  it('NO_RANKING: shows the empty message without periods', async () => {
    const el = create();
    expectRising().flush({
      ...AVAILABLE,
      availability: 'NO_RANKING',
      currentPeriod: null,
      previousPeriod: null,
      items: [],
    });
    await settle();
    expect(texts(el, '.ct-message__text')).toEqual(['이 기간의 순위 데이터가 없습니다']);
    expect(el.querySelector('.ct-aggregation')).toBeNull();
  });

  it('AVAILABLE with no items: shows the empty message with the periods (03 9.3)', async () => {
    const el = create();
    expectRising().flush({ ...AVAILABLE, items: [] });
    await settle();
    expect(texts(el, '.ct-message__text')).toEqual(['이 기간의 순위 데이터가 없습니다']);
    expect(texts(el, '.ct-aggregation').length).toBe(2);
  });

  it('shows the error state and reloads (02 3.6)', async () => {
    const el = create();
    expectRising().flush(
      { code: 'INTERNAL_ERROR', message: 'error', errors: [] },
      { status: 500, statusText: 'Internal Server Error' },
    );
    await settle();
    expect(texts(el, '.ct-message__text')).toEqual(['불러오지 못했습니다']);
    expect(el.querySelector('.ct-aggregation')).toBeNull();

    (el.querySelector('.ct-message button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(el.querySelectorAll('.ct-skeleton').length).toBe(3);
    expectRising().flush(AVAILABLE);
    await settle();
    expect(texts(el, '.ct-movement')).toEqual(['NEW', '▲4']);
  });

  it('shows Japanese text (N-01)', async () => {
    TestBed.inject(LanguageService).switchTo('ja');
    const el = create();
    expectRising('weekly', 'ALL', 'ja').flush(NO_RISE);
    await settle();
    expect(texts(el, '.ct-aggregation')).toEqual([
      '集計期間 2026-10-26~2026-11-01',
      '比べる期間 2026-10-19~2026-10-25',
    ]);
    expect(el.querySelector('.ct-movement')?.getAttribute('aria-label')).toBe('順位の上昇なし');
    expect(texts(el, '.ct-row .cdk-visually-hidden')).toEqual(['1位', '2位']);
  });

  it('shows the Japanese P-17 message', async () => {
    TestBed.inject(LanguageService).switchTo('ja');
    const el = create();
    expectRising('weekly', 'ALL', 'ja').flush({
      ...AVAILABLE,
      availability: 'NO_PREVIOUS_RANKING',
      items: [],
    });
    await settle();
    expect(texts(el, '.ct-message__text')).toEqual([
      '比べる期間（2026-10-19~2026-10-25）の順位データがないため、人気急上昇を表示できません',
    ]);
  });

  it('formats periods as P-18', () => {
    expect(formatPeriod({ start: '2026-11-04', end: '2026-11-04' })).toBe('2026-11-04');
    expect(formatPeriod({ start: '2026-10-01', end: '2026-10-31' })).toBe('2026-10-01~2026-10-31');
  });
});
