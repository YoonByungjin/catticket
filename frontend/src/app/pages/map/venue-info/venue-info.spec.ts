import { TestBed } from '@angular/core/testing';
import { VenueSurroundingsResponse } from '../../../api/surrounding/surrounding.types';
import { LanguageService } from '../../../core/i18n/language.service';
import { BROWSER_STORAGE } from '../../../core/storage/safe-storage';
import { LoadState } from '../load-state';
import { SURROUNDINGS } from '../testing/fixtures';
import { VenueInfo } from './venue-info';

describe('VenueInfo (02 SC-01, F-01 3, F-05, F-06)', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [{ provide: BROWSER_STORAGE, useValue: null }] });
  });

  afterEach(() => (document.documentElement.lang = ''));

  async function render(state: LoadState<VenueSurroundingsResponse>, lang: 'ko' | 'ja' = 'ko') {
    TestBed.inject(LanguageService).switchTo(lang);
    const fixture = TestBed.createComponent(VenueInfo);
    fixture.componentRef.setInput('state', state);
    await fixture.whenStable();
    return { fixture, el: fixture.nativeElement as HTMLElement };
  }

  function texts(el: HTMLElement, selector: string): string[] {
    return Array.from(el.querySelectorAll(selector)).map((e) => e.textContent?.trim() ?? '');
  }

  it('shows skeletons while loading', async () => {
    const { el } = await render({ status: 'loading' });
    expect(el.querySelectorAll('.ct-venue__skeleton').length).toBeGreaterThan(0);
    expect(el.querySelector('section')?.getAttribute('aria-busy')).toBe('true');
  });

  it('shows the error with a reload button (02 3.6)', async () => {
    const { fixture, el } = await render({ status: 'error' });
    const retry = vi.fn();
    fixture.componentInstance.retry.subscribe(retry);
    expect(el.textContent).toContain('불러오지 못했습니다');
    const button = Array.from(el.querySelectorAll('button')).find((b) =>
      b.textContent?.includes('다시 불러오기'),
    );
    button?.click();
    expect(retry).toHaveBeenCalled();
  });

  it('shows the venue, stations and lockers in Japanese (names with original)', async () => {
    const { el } = await render({ status: 'ok', data: SURROUNDINGS }, 'ja');
    expect(el.querySelector('h2')?.textContent).toContain('シャルロッテシアター');
    expect(el.querySelector('h2')?.textContent).toContain('샤롯데씨어터');
    // 住所は翻訳がないので原文と「原文」（P-06）
    expect(el.querySelector('.ct-venue__address')?.textContent).toContain('原文');
    expect(texts(el, 'h3')).toEqual(['周辺の駅', 'コインロッカー']);

    const items = Array.from(el.querySelectorAll('li'));
    expect(items).toHaveLength(4);
    const [station, , , locker] = items;
    expect(station.textContent).toContain('蚕室');
    expect(station.textContent).toContain('잠실');
    expect(station.textContent).toContain('2号線');
    expect(station.textContent).toContain('312m');
    expect(locker.textContent).toContain('8号線');
    expect(locker.textContent).toContain('1番出口付近');
    // 位置の文章は翻訳だけ（F-11 3）
    expect(locker.textContent).not.toContain('1번 출입구 주변');
    expect(locker.textContent).toContain('330m');
  });

  it('shows the empty texts when there are no stations or lockers', async () => {
    const { el } = await render({
      status: 'ok',
      data: { ...SURROUNDINGS, stations: [], lockers: [] },
    });
    expect(texts(el, '.ct-venue__empty')).toEqual([
      '500m 안에 역이 없습니다',
      '500m 안에 물품보관함이 없습니다',
    ]);
  });

  it('shows the P-11 text when the venue has no location', async () => {
    const { el } = await render({
      status: 'ok',
      data: { ...SURROUNDINGS, hasLocation: false, stations: [], lockers: [] },
    });
    expect(texts(el, '.ct-venue__empty')).toEqual([
      '공연장 위치 정보가 없어 주변 정보를 표시할 수 없습니다',
    ]);
    expect(el.querySelector('h3')).toBeNull();
  });

  it('emits back from the 뒤로 button', async () => {
    const { fixture, el } = await render({ status: 'ok', data: SURROUNDINGS });
    const back = vi.fn();
    fixture.componentInstance.back.subscribe(back);
    (el.querySelector('.ct-venue__back') as HTMLButtonElement).click();
    expect(back).toHaveBeenCalled();
    expect(el.querySelector('.ct-venue__back')?.textContent?.trim()).toBe('뒤로');
  });
});
