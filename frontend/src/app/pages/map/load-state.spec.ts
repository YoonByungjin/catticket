import { SUMMARY, page } from './testing/fixtures';
import { LoadState, isPastLastPage, singlePage } from './load-state';
import { Page, PerformanceSummary } from '../../core/api/api.types';

describe('load-state helpers', () => {
  const ok = (data: Page<PerformanceSummary>): LoadState<Page<PerformanceSummary>> => ({
    status: 'ok',
    data,
  });

  it('detects a page after the last page (M-28)', () => {
    expect(isPastLastPage(ok(page([], 21, 2)))).toBe(true);
    // 1 ページ目・本当に 0 件・中身のあるページは違う
    expect(isPastLastPage(ok(page([], 21, 0)))).toBe(false);
    expect(isPastLastPage(ok(page([], 0, 1)))).toBe(false);
    expect(isPastLastPage(ok(page([SUMMARY], 21, 1)))).toBe(false);
    expect(isPastLastPage({ status: 'loading' })).toBe(false);
    expect(isPastLastPage({ status: 'error' })).toBe(false);
  });

  it('wraps a list without pages as one page with all items', () => {
    const items = [SUMMARY, { ...SUMMARY, performanceId: 'PF2' }];
    expect(singlePage(items)).toEqual({
      items,
      page: 0,
      size: 2,
      totalElements: 2,
      totalPages: 1,
    });
    expect(singlePage([]).totalPages).toBe(0);
  });
});
