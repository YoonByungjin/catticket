import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PerformanceSummary } from '../../core/api/api.types';
import { LanguageService, RELOAD_PAGE } from '../../core/i18n/language.service';
import { BROWSER_STORAGE } from '../../core/storage/safe-storage';
import { PerformanceCard } from './performance-card';

function summary(overrides: Partial<PerformanceSummary> = {}): PerformanceSummary {
  return {
    performanceId: 'PF270001',
    title: { value: '오페라의 유령', original: '오페라의 유령', translated: false },
    venue: {
      venueId: 'FC001247',
      name: { value: '샤롯데씨어터', original: '샤롯데씨어터', translated: false },
    },
    startDate: '2026-09-01',
    endDate: '2027-02-28',
    genre: 'GGGA',
    status: 'ONGOING',
    posterUrl: null,
    hasAward: true,
    rating: null,
    ...overrides,
  };
}

describe('PerformanceCard (02 3.7, 07 4.4)', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        // 記憶できない状態にして、読み込み直しなしで日本語に切り替えられるようにする
        { provide: BROWSER_STORAGE, useValue: null },
        { provide: RELOAD_PAGE, useValue: () => undefined },
      ],
    });
  });

  async function render(p: PerformanceSummary, showRating?: boolean): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(PerformanceCard);
    fixture.componentRef.setInput('performance', p);
    if (showRating !== undefined) {
      fixture.componentRef.setInput('showRating', showRating);
    }
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  const text = (el: HTMLElement, selector: string) =>
    el.querySelector(selector)?.textContent?.replace(/\s+/g, ' ').trim();
  const labels = (el: HTMLElement) =>
    Array.from(el.querySelectorAll('.ct-card__labels .ct-label')).map((n) => n.textContent?.trim());

  it('links the whole card to SC-02', async () => {
    const el = await render(summary());
    const link = el.querySelector('a.ct-card-link');
    expect(link?.getAttribute('href')).toBe('/performances/PF270001');
    expect(link?.querySelector('mat-card')).not.toBeNull();
  });

  it('shows title, venue, period, genre, status and award in Korean', async () => {
    const el = await render(summary());
    expect(text(el, '.ct-card__title')).toBe('오페라의 유령');
    expect(text(el, '.ct-card__sub')).toBe('샤롯데씨어터');
    expect(el.querySelector('app-date-range')?.textContent).toBe('2026-09-01~2027-02-28');
    expect(labels(el)).toEqual(['뮤지컬', '공연 중', '수상작']);
    // 韓国語表示では原文の併記も「원문」の印も出さない
    expect(el.querySelector('.ct-card__original')).toBeNull();
    expect(el.querySelector('.ct-label--original')).toBeNull();
  });

  it('does not show a rating (SC-03 cards exclude the rating)', async () => {
    const el = await render(summary({ rating: { average: 4.3, count: 12 } }));
    expect(el.textContent).not.toContain('4.3');
    expect(el.querySelector('mat-icon')).toBeNull();
  });

  // M-15: SC-01 の一覧では評価を出す（SC-03 は出さない既定のまま）
  it('shows the rating last when showRating is true (F-30, 07 4.4)', async () => {
    const el = await render(summary({ rating: { average: 4.3, count: 12 } }), true);
    const rating = el.querySelector('.ct-card__text > app-rating');
    expect(rating?.textContent?.replace(/\s+/g, '')).toBe('star4.3(12)');
    // 文字の順: … → ラベル → 評価（07 の 4.4）
    expect(el.querySelector('.ct-card__labels')?.nextElementSibling).toBe(rating);
    expect(rating?.querySelector('mat-icon')?.getAttribute('aria-hidden')).toBe('true');
  });

  it('shows "no reviews yet" for 0 reviews when showRating is true', async () => {
    const el = await render(summary({ rating: { average: null, count: 0 } }), true);
    expect(text(el, 'app-rating')).toBe('아직 리뷰가 없습니다');
  });

  it('shows nothing for a null rating even when showRating is true', async () => {
    const el = await render(summary({ rating: null }), true);
    expect(el.querySelector('app-rating')).toBeNull();
  });

  it('does not show the rating when showRating is false', async () => {
    const el = await render(summary({ rating: { average: 4.3, count: 12 } }), false);
    expect(el.querySelector('app-rating')).toBeNull();
  });

  it('shows the award badge only with an award (F-31)', async () => {
    const el = await render(summary({ hasAward: false }));
    expect(labels(el)).toEqual(['뮤지컬', '공연 중']);
  });

  it.each([
    ['UPCOMING', '공연 예정'],
    ['ENDED', '종료'],
  ] as const)('shows the status %s as text (F-09 ③)', async (status, label) => {
    const el = await render(summary({ status, hasAward: false }));
    expect(labels(el)[1]).toBe(label);
    expect(el.querySelector(`.ct-label--${status}`)).not.toBeNull();
  });

  it('shows an unknown genre code as is', async () => {
    const el = await render(summary({ genre: 'ZZZZ' }));
    expect(labels(el)[0]).toBe('ZZZZ');
  });

  it('shows the poster with the title as alt text, or a placeholder box', async () => {
    let el = await render(summary({ posterUrl: 'https://example.com/p.jpg' }));
    const img = el.querySelector('img');
    expect(img?.getAttribute('src')).toBe('https://example.com/p.jpg');
    expect(img?.getAttribute('alt')).toBe('오페라의 유령');

    el = await render(summary());
    expect(el.querySelector('img')).toBeNull();
    expect(el.querySelector('.ct-card__poster--none')).not.toBeNull();
  });

  // R-10・R-12: 長い英字は幅で折り返し、韓国語の表示だけ単語の単位で折り返す
  const wrap = (el: HTMLElement, selector: string) => {
    const style = getComputedStyle(el.querySelector(selector) as Element);
    return [style.getPropertyValue('overflow-wrap'), style.getPropertyValue('word-break')];
  };

  it('wraps long words and keeps Korean words whole in Korean (R-10, R-12)', async () => {
    const el = await render(summary());
    expect(document.documentElement.lang).toBe('ko');
    expect(wrap(el, '.ct-card__title')).toEqual(['anywhere', 'keep-all']);
    expect(wrap(el, '.ct-card__sub')).toEqual(['anywhere', 'keep-all']);
    // 韓国語の画面では <html lang="ko"> を継承するので、名前に lang を付けない（R-14）
    expect(el.querySelector('.ct-card__title')?.hasAttribute('lang')).toBe(false);
    expect(el.querySelector('.ct-card__sub')?.hasAttribute('lang')).toBe(false);
  });

  describe('Japanese', () => {
    beforeEach(() => TestBed.inject(LanguageService).switchTo('ja'));

    it('shows the translation with the original below (F-11 ②)', async () => {
      const el = await render(
        summary({
          title: { value: 'オペラ座の怪人', original: '오페라의 유령', translated: true },
        }),
      );
      expect(text(el, '.ct-card__title')).toBe('オペラ座の怪人');
      expect(text(el, '.ct-card__original')).toBe('오페라의 유령');
      expect(labels(el)).toEqual(['ミュージカル', '公演中', '受賞作']);
    });

    it('marks untranslated text with "原文" and shows it once (P-06)', async () => {
      const el = await render(summary());
      expect(text(el, '.ct-card__title')).toBe('오페라의 유령');
      expect(text(el, '.ct-card__sub')).toBe('샤롯데씨어터');
      expect(el.querySelectorAll('.ct-card__original').length).toBe(0);
      expect(el.querySelectorAll('.ct-label--original').length).toBe(2);
    });

    it('puts the "原文" label beside the name, outside the clamped block (R-13)', async () => {
      const el = await render(summary());
      for (const selector of ['.ct-card__title', '.ct-card__sub']) {
        const name = el.querySelector(selector) as Element;
        // 2行で切る公演名の中に入れると、長い名前でラベルが一緒に隠れる
        expect(name.querySelector('.ct-label--original')).toBeNull();
        const label = name.nextElementSibling;
        expect(label?.classList.contains('ct-label--original')).toBe(true);
        expect(label?.textContent?.trim()).toBe('原文');
        expect(getComputedStyle(label as Element).flexShrink).toBe('0');
      }
    });

    it('marks untranslated Korean names with lang="ko" and keeps their words whole (R-14)', async () => {
      const el = await render(summary());
      expect(el.querySelector('.ct-card__title')?.getAttribute('lang')).toBe('ko');
      expect(el.querySelector('.ct-card__sub')?.getAttribute('lang')).toBe('ko');
      expect(wrap(el, '.ct-card__title')).toEqual(['anywhere', 'keep-all']);
      expect(wrap(el, '.ct-card__sub')).toEqual(['anywhere', 'keep-all']);
      // 「原文」のラベルは日本語の文言なので lang="ko" の外
      expect(el.querySelector('.ct-label--original')?.closest('[lang="ko"]')).toBeNull();
    });

    it('does not add lang to translated names (R-14)', async () => {
      const el = await render(
        summary({
          title: { value: 'オペラ座の怪人', original: '오페라의 유령', translated: true },
          venue: {
            venueId: 'FC001247',
            name: { value: 'シャルロッテシアター', original: '샤롯데씨어터', translated: true },
          },
        }),
      );
      expect(el.querySelector('.ct-card__title')?.hasAttribute('lang')).toBe(false);
      expect(el.querySelector('.ct-card__sub')?.hasAttribute('lang')).toBe(false);
      expect(el.querySelector('.ct-label--original')).toBeNull();
      // 併記する原文の行だけが lang="ko"
      const originals = Array.from(el.querySelectorAll('.ct-card__original'));
      expect(originals.map((n) => n.getAttribute('lang'))).toEqual(['ko', 'ko']);
    });

    it('does not keep words whole in Japanese, and keeps the original on one line (R-12)', async () => {
      const el = await render(
        summary({
          title: { value: 'オペラ座の怪人', original: '오페라의 유령', translated: true },
          venue: {
            venueId: 'FC001247',
            name: { value: 'シャルロッテシアター', original: '샤롯데씨어터', translated: true },
          },
        }),
      );
      expect(wrap(el, '.ct-card__title')[0]).toBe('anywhere');
      expect(wrap(el, '.ct-card__title')[1]).not.toBe('keep-all');
      expect(wrap(el, '.ct-card__sub')[1]).not.toBe('keep-all');
      expect(getComputedStyle(el.querySelector('.ct-card__original') as Element).whiteSpace).toBe(
        'nowrap',
      );
    });
  });
});
