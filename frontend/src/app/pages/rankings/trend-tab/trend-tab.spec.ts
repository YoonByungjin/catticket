import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { LanguageService, RELOAD_PAGE } from '../../../core/i18n/language.service';
import { BROWSER_STORAGE } from '../../../core/storage/safe-storage';
import { GenreTrendResponse } from '../ranking.types';
import { TrendTab } from './trend-tab';

const NATIONAL: GenreTrendResponse = {
  period: { start: '2026-10-06', end: '2026-11-04' },
  basis: 'NATIONAL',
  items: [
    { genre: 'GGGA', bookingCount: 52031, share: 41.2 },
    { genre: 'CCCA', bookingCount: 30000, share: 40 },
    { genre: 'EEEB', bookingCount: 10, share: 0.1 },
    { genre: 'XXXX', bookingCount: 0, share: 0 },
  ],
};

describe('TrendTab (SC-03 genre trend tab, F-34)', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<TrendTab>;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: BROWSER_STORAGE, useValue: null },
        { provide: RELOAD_PAGE, useValue: () => undefined },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function create(): HTMLElement {
    fixture = TestBed.createComponent(TrendTab);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const expectTrend = (): TestRequest => http.expectOne('/api/genre-trends');

  async function settle(): Promise<HTMLElement> {
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const texts = (el: HTMLElement, selector: string) =>
    Array.from(el.querySelectorAll(selector)).map((n) =>
      n.textContent?.replace(/\s+/g, ' ').trim(),
    );

  it('shows three row-shaped skeletons and no basis or period while loading (07 4.7)', () => {
    const el = create();
    expect(el.querySelector('[aria-busy="true"]')).not.toBeNull();
    expect(el.querySelectorAll('.ct-trend__row--skeleton').length).toBe(3);
    expect(el.querySelectorAll('.ct-trend__skeleton-name').length).toBe(3);
    expect(el.querySelectorAll('.ct-trend__track--skeleton').length).toBe(3);
    expect(el.querySelector('.ct-basis')).toBeNull();
    expect(el.querySelector('.ct-aggregation')).toBeNull();
    expectTrend().flush(NATIONAL);
  });

  it('does not show the period and genre selection', async () => {
    const el = create();
    expectTrend().flush(NATIONAL);
    await settle();
    expect(el.querySelector('mat-button-toggle-group')).toBeNull();
    expect(el.querySelector('mat-chip-listbox, mat-select')).toBeNull();
  });

  it('NATIONAL: shows the label, the note and then the aggregation period (02 SC-03, F-34 ①)', async () => {
    const el = create();
    expectTrend().flush(NATIONAL);
    await settle();

    expect(texts(el, '.ct-basis__label')).toEqual(['전국 기준']);
    expect(texts(el, '.ct-basis__note')).toEqual([
      '서울만의 집계를 얻을 수 없어 전국 예매로 계산했습니다',
    ]);
    expect(texts(el, '.ct-aggregation')).toEqual(['집계 기간 2026-10-06~2026-11-04']);
    // 基準の表示 → 集計期間 → 行の並び（07 の 4.7）
    const order = Array.from(el.querySelectorAll('.ct-basis, .ct-aggregation, ul.ct-trend')).map(
      (n) => n.className.split(' ')[0],
    );
    expect(order).toEqual(['ct-basis', 'ct-aggregation', 'ct-trend']);
  });

  it('SEOUL: shows only the label', async () => {
    const el = create();
    expectTrend().flush({ ...NATIONAL, basis: 'SEOUL' });
    await settle();
    expect(texts(el, '.ct-basis__label')).toEqual(['서울 기준']);
    expect(el.querySelector('.ct-basis__note')).toBeNull();
  });

  it('shows the genre names and shares in the API order as a list (07 4.7)', async () => {
    const el = create();
    expectTrend().flush(NATIONAL);
    await settle();

    expect(el.querySelectorAll('ul.ct-trend > li.ct-trend__row').length).toBe(4);
    expect(texts(el, '.ct-trend__name')).toEqual([
      '뮤지컬',
      '서양음악(클래식)',
      '서커스/마술',
      'XXXX',
    ]);
    expect(texts(el, '.ct-trend__share')).toEqual(['41.2%', '40.0%', '0.1%', '0.0%']);
  });

  it('draws CSS bars as a share of the full track and hides them from screen readers', async () => {
    const el = create();
    expectTrend().flush({
      ...NATIONAL,
      items: [...NATIONAL.items, { genre: 'AAAA', bookingCount: 1, share: 120 }],
    });
    await settle();

    const tracks = Array.from(el.querySelectorAll<HTMLElement>('.ct-trend__track'));
    expect(tracks.every((t) => t.getAttribute('aria-hidden') === 'true')).toBe(true);
    const widths = tracks.map(
      (t) => t.querySelector<HTMLElement>('.ct-trend__bar')?.style.width ?? null,
    );
    // 0% は棒を描かない。100% を超える値は端で止める
    expect(widths).toEqual(['41.2%', '40%', '0.1%', null, '100%']);
    expect(el.querySelector('[role="progressbar"], meter, progress')).toBeNull();
  });

  it('keeps a 2px minimum width and a 640px row width in the styles (07 4.7)', async () => {
    const el = create();
    expectTrend().flush(NATIONAL);
    await settle();
    const list = el.querySelector('ul.ct-trend') as HTMLElement;
    expect(getComputedStyle(list).maxWidth).toBe('640px');
    const bar = el.querySelector('.ct-trend__bar') as HTMLElement;
    expect(getComputedStyle(bar).minWidth).toBe('2px');
    expect(getComputedStyle(bar).height).toBe('100%');
  });

  it('empty (period null): shows the message without basis and period', async () => {
    const el = create();
    expectTrend().flush({ period: null, basis: null, items: [] });
    await settle();
    expect(texts(el, '.ct-message__text')).toEqual(['이 기간의 통계 데이터가 없습니다']);
    expect(el.querySelector('.ct-basis')).toBeNull();
    expect(el.querySelector('.ct-aggregation')).toBeNull();
  });

  it('empty (period with no items): shows the basis and period with the message', async () => {
    const el = create();
    expectTrend().flush({ ...NATIONAL, basis: 'SEOUL', items: [] });
    await settle();
    expect(texts(el, '.ct-message__text')).toEqual(['이 기간의 통계 데이터가 없습니다']);
    expect(texts(el, '.ct-basis__label')).toEqual(['서울 기준']);
    expect(texts(el, '.ct-aggregation')).toEqual(['집계 기간 2026-10-06~2026-11-04']);
  });

  it('shows the error state and reloads (02 3.6)', async () => {
    const el = create();
    expectTrend().error(new ProgressEvent('error'));
    await settle();
    expect(texts(el, '.ct-message__text')).toEqual(['불러오지 못했습니다']);
    expect(el.querySelector('.ct-basis')).toBeNull();

    (el.querySelector('.ct-message button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(el.querySelectorAll('.ct-trend__row--skeleton').length).toBe(3);
    expectTrend().flush(NATIONAL);
    await settle();
    expect(texts(el, '.ct-trend__share')[0]).toBe('41.2%');
  });

  it('shows Japanese text (N-01)', async () => {
    TestBed.inject(LanguageService).switchTo('ja');
    const el = create();
    expectTrend().flush(NATIONAL);
    await settle();
    expect(texts(el, '.ct-basis__label')).toEqual(['全国基準']);
    expect(texts(el, '.ct-basis__note')).toEqual([
      'ソウルだけの集計を取得できないため、全国の予約で計算しています',
    ]);
    expect(texts(el, '.ct-aggregation')).toEqual(['集計期間 2026-10-06~2026-11-04']);
    expect(texts(el, '.ct-trend__name').slice(0, 2)).toEqual([
      'ミュージカル',
      '西洋音楽（クラシック）',
    ]);
  });

  it('shows the Japanese SEOUL label and empty message', async () => {
    TestBed.inject(LanguageService).switchTo('ja');
    const el = create();
    expectTrend().flush({ ...NATIONAL, basis: 'SEOUL', items: [] });
    await settle();
    expect(texts(el, '.ct-basis__label')).toEqual(['ソウル基準']);
    expect(texts(el, '.ct-message__text')).toEqual(['この期間の統計データがありません']);
  });
});
