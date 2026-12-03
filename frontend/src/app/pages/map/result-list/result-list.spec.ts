import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Page, PerformanceSummary } from '../../../core/api/api.types';
import { BROWSER_STORAGE } from '../../../core/storage/safe-storage';
import { LoadState, singlePage } from '../load-state';
import { SUMMARY, page } from '../testing/fixtures';
import { ResultList } from './result-list';

describe('ResultList (02 SC-01 result list)', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: BROWSER_STORAGE, useValue: null }],
    });
  });

  async function render(
    state: LoadState<Page<PerformanceSummary>>,
  ): Promise<{ fixture: ComponentFixture<ResultList>; el: HTMLElement }> {
    const fixture = TestBed.createComponent(ResultList);
    fixture.componentRef.setInput('state', state);
    await fixture.whenStable();
    return { fixture, el: fixture.nativeElement as HTMLElement };
  }

  it('shows 3 skeletons while loading (07 4.3)', async () => {
    const { el } = await render({ status: 'loading' });
    expect(el.querySelectorAll('.ct-results__skeleton')).toHaveLength(3);
    expect(el.querySelector('[aria-busy="true"]')).not.toBeNull();
  });

  it('shows the error with reload (02 3.6)', async () => {
    const { fixture, el } = await render({ status: 'error' });
    const retry = vi.fn();
    fixture.componentInstance.retry.subscribe(retry);
    expect(el.textContent).toContain('불러오지 못했습니다');
    (el.querySelector('button') as HTMLButtonElement).click();
    expect(retry).toHaveBeenCalled();
  });

  it('shows the count and the empty text', async () => {
    const { el } = await render({ status: 'ok', data: page([]) });
    const count = el.querySelector('.ct-results__count');
    expect(count?.textContent?.trim()).toBe('검색 결과 0건');
    expect(count?.getAttribute('role')).toBe('status');
    expect(el.querySelector('.ct-results__message')?.textContent?.trim()).toBe(
      '조건에 맞는 공연이 없습니다. 조건을 바꿔 보세요',
    );
  });

  it('uses the given count key 「공연 N건」 for the API-05 venue performances (M-32)', async () => {
    const fixture = TestBed.createComponent(ResultList);
    fixture.componentRef.setInput('state', { status: 'ok', data: singlePage([SUMMARY, SUMMARY]) });
    fixture.componentRef.setInput('countKey', 'venue.performanceCount');
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('.ct-results__count')?.textContent?.trim()).toBe('공연 2건');
  });

  it('shows the cards with ratings and no paginator for one page', async () => {
    const { el } = await render({ status: 'ok', data: page([SUMMARY, SUMMARY]) });
    expect(el.querySelectorAll('li app-performance-card')).toHaveLength(2);
    expect(el.querySelector('app-performance-card app-rating')).not.toBeNull();
    expect(el.querySelector('mat-paginator')).toBeNull();
  });

  it('pages by 20 with the paginator (「21 – 40 / 128」)', async () => {
    const { fixture, el } = await render({ status: 'ok', data: page([SUMMARY], 128, 1) });
    const pages: number[] = [];
    fixture.componentInstance.pageChange.subscribe((p) => pages.push(p));
    expect(el.querySelector('.mat-mdc-paginator-range-label')?.textContent?.trim()).toBe(
      '21 – 40 / 128',
    );
    // 件数の選択は出さない
    expect(el.querySelector('.mat-mdc-paginator-page-size')).toBeNull();
    (el.querySelector('button[aria-label="다음 페이지"]') as HTMLButtonElement).click();
    expect(pages).toEqual([2]);
  });

  it('shows all items without the paginator when not paged (API-05 venue performances, M-24)', async () => {
    const items = Array.from({ length: 25 }, (_, i) => ({ ...SUMMARY, performanceId: `PF${i}` }));
    const fixture = TestBed.createComponent(ResultList);
    fixture.componentRef.setInput('state', { status: 'ok', data: singlePage(items) });
    fixture.componentRef.setInput('paged', false);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelectorAll('li app-performance-card')).toHaveLength(25);
    expect(el.querySelector('mat-paginator')).toBeNull();
  });
});
