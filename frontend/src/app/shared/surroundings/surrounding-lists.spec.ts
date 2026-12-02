import { TestBed } from '@angular/core/testing';
import { LanguageService } from '../../core/i18n/language.service';
import { BROWSER_STORAGE } from '../../core/storage/safe-storage';
import { SURROUNDINGS } from '../../pages/map/testing/fixtures';
import { LockerList, StationList } from './surrounding-lists';

describe('StationList / LockerList (F-05, F-06)', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [{ provide: BROWSER_STORAGE, useValue: null }] });
  });

  afterEach(() => (document.documentElement.lang = ''));

  it('lists stations with name (and original in Japanese), line and distance', async () => {
    TestBed.inject(LanguageService).switchTo('ja');
    const fixture = TestBed.createComponent(StationList);
    fixture.componentRef.setInput('stations', SURROUNDINGS.stations);
    await fixture.whenStable();
    const items = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('li'));
    expect(items).toHaveLength(3);
    expect(items[0].textContent).toContain('蚕室');
    expect(items[0].textContent).toContain('잠실');
    expect(items[0].textContent).toContain('2号線');
    expect(items[0].textContent).toContain('312m');
    expect(items[0].querySelector('mat-icon')?.getAttribute('aria-hidden')).toBe('true');
  });

  it('lists lockers with the translated location only (F-11 3)', async () => {
    TestBed.inject(LanguageService).switchTo('ja');
    const fixture = TestBed.createComponent(LockerList);
    fixture.componentRef.setInput('lockers', SURROUNDINGS.lockers);
    await fixture.whenStable();
    const item = (fixture.nativeElement as HTMLElement).querySelector('li');
    expect(item?.textContent).toContain('8号線');
    expect(item?.textContent).toContain('1番出口付近');
    expect(item?.textContent).not.toContain('1번 출입구 주변');
    expect(item?.textContent).toContain('330m');
  });

  it('shows the empty texts', async () => {
    const stations = TestBed.createComponent(StationList);
    stations.componentRef.setInput('stations', []);
    const lockers = TestBed.createComponent(LockerList);
    lockers.componentRef.setInput('lockers', []);
    await stations.whenStable();
    await lockers.whenStable();
    expect((stations.nativeElement as HTMLElement).textContent?.trim()).toBe(
      '500m 안에 역이 없습니다',
    );
    expect((lockers.nativeElement as HTMLElement).textContent?.trim()).toBe(
      '500m 안에 물품보관함이 없습니다',
    );
  });
});
