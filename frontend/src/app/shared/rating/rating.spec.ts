import { TestBed } from '@angular/core/testing';
import { Rating } from '../../core/api/api.types';
import { LanguageService, RELOAD_PAGE } from '../../core/i18n/language.service';
import { BROWSER_STORAGE } from '../../core/storage/safe-storage';
import { RatingView } from './rating';

describe('RatingView (F-30, 02 3.7, 07 3.)', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        { provide: BROWSER_STORAGE, useValue: null },
        { provide: RELOAD_PAGE, useValue: () => undefined },
      ],
    });
  });

  afterEach(() => (document.documentElement.lang = ''));

  async function render(rating: Rating): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(RatingView);
    fixture.componentRef.setInput('rating', rating);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('shows the filled star (hidden from screen readers) and "average(count)"', async () => {
    const el = await render({ average: 4.3, count: 12 });
    const star = el.querySelector('mat-icon');
    expect(star?.textContent?.trim()).toBe('star');
    expect(star?.classList.contains('ct-icon-filled')).toBe(true);
    expect(star?.getAttribute('aria-hidden')).toBe('true');
    expect(el.querySelector('.ct-rating__text')?.textContent?.trim()).toBe('4.3(12)');
  });

  it('always shows one decimal place (P-03)', async () => {
    const el = await render({ average: 4, count: 1 });
    expect(el.querySelector('.ct-rating__text')?.textContent?.trim()).toBe('4.0(1)');
  });

  it('shows "no reviews yet" for 0 reviews without a star', async () => {
    const el = await render({ average: null, count: 0 });
    expect(el.querySelector('mat-icon')).toBeNull();
    expect(el.textContent?.trim()).toBe('아직 리뷰가 없습니다');
  });

  it('uses full-width parentheses in Japanese', async () => {
    TestBed.inject(LanguageService).switchTo('ja');
    let el = await render({ average: 4.3, count: 12 });
    expect(el.querySelector('.ct-rating__text')?.textContent?.trim()).toBe('4.3（12）');
    el = await render({ average: null, count: 0 });
    expect(el.textContent?.trim()).toBe('まだレビューがありません');
  });
});
