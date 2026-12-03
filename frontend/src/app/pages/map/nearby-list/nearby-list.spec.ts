import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { BROWSER_STORAGE } from '../../../core/storage/safe-storage';
import { SUMMARY, SURROUNDINGS, ko } from '../testing/fixtures';
import { NearbyList, NearbyState } from './nearby-list';

describe('NearbyList (02 SC-01 「近くを見る」, F-07)', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: BROWSER_STORAGE, useValue: null }],
    });
  });

  async function render(
    state: NearbyState,
  ): Promise<{ fixture: ComponentFixture<NearbyList>; el: HTMLElement }> {
    const fixture = TestBed.createComponent(NearbyList);
    fixture.componentRef.setInput('state', state);
    await fixture.whenStable();
    return { fixture, el: fixture.nativeElement as HTMLElement };
  }

  it('shows the skeleton while locating, and 「검색으로 돌아가기」', async () => {
    const { fixture, el } = await render({ status: 'locating' });
    expect(el.querySelector('.ct-nearby__skeleton')).not.toBeNull();
    const back = vi.fn();
    fixture.componentInstance.back.subscribe(back);
    const button = el.querySelector('.ct-nearby__back') as HTMLButtonElement;
    expect(button.textContent?.trim()).toBe('검색으로 돌아가기');
    button.click();
    expect(back).toHaveBeenCalled();
  });

  it('shows the denied text as an alert (F-07)', async () => {
    const { el } = await render({ status: 'denied' });
    expect(el.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
      '위치 정보 사용이 허용되지 않아 현재 위치 주변을 표시할 수 없습니다',
    );
  });

  it('shows the error with reload', async () => {
    const { fixture, el } = await render({ status: 'error' });
    const retry = vi.fn();
    fixture.componentInstance.retry.subscribe(retry);
    const button = Array.from(el.querySelectorAll('button')).find((b) =>
      b.textContent?.includes('다시 불러오기'),
    ) as HTMLButtonElement;
    button.click();
    expect(retry).toHaveBeenCalled();
  });

  it('groups the performances by venue with the distance, in tabs', async () => {
    const { el } = await render({
      status: 'ok',
      data: {
        venues: [
          {
            venueId: 'FC001247',
            name: ko('샤롯데씨어터'),
            latitude: 37.511044,
            longitude: 127.099164,
            distanceMeters: 230,
            performances: [SUMMARY],
          },
        ],
        stations: SURROUNDINGS.stations,
        lockers: SURROUNDINGS.lockers,
      },
    });
    const tabs = Array.from(el.querySelectorAll('[role="tab"]')).map((t) => t.textContent?.trim());
    expect(tabs).toEqual(['공연', '역', '물품보관함']);
    const venue = el.querySelector('.ct-nearby__venue') as HTMLElement;
    expect(venue.querySelector('h3')?.textContent).toContain('샤롯데씨어터');
    expect(venue.querySelector('.ct-nearby__distance')?.textContent?.trim()).toBe('230m');
    expect(venue.querySelector('app-performance-card app-rating')).not.toBeNull();
  });

  it('shows the empty text when no performance is within 500m', async () => {
    const { el } = await render({ status: 'ok', data: { venues: [], stations: [], lockers: [] } });
    expect(el.querySelector('.ct-nearby__message')?.textContent?.trim()).toBe(
      '500m 안에 공연이 없습니다',
    );
  });
});
