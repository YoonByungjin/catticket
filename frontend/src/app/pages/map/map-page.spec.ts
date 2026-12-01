/* eslint-disable @angular-eslint/component-selector -- @angular/google-maps の部品と同じ名前の偽物 */
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, WritableSignal, input, output, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { GoogleMap, MapCircle, MapMarker } from '@angular/google-maps';
import { MatDialog } from '@angular/material/dialog';
import { LanguageService } from '../../core/i18n/language.service';
import { MapLoadState, MapLoaderService } from '../../core/maps/map-loader.service';
import { BROWSER_STORAGE } from '../../core/storage/safe-storage';
import { ThemeService } from '../../core/theme/theme.service';
import { ViewportService } from '../../core/viewport/viewport.service';
import { MapPage } from './map-page';
import { installFakeGoogleMaps, removeFakeGoogleMaps } from './testing/fake-google-maps';
import { MARKERS, SURROUNDINGS } from './testing/fixtures';

/** <google-map> の偽物（Google の API を使わない。ADR 0018 決定4） */
@Component({ selector: 'google-map', template: '<ng-content />' })
class StubGoogleMap {
  readonly options = input<google.maps.MapOptions>();
  readonly idle = output<void>();
}

@Component({ selector: 'map-marker', template: '' })
class StubMapMarker {
  readonly position = input<google.maps.LatLngLiteral>();
  readonly options = input<google.maps.MarkerOptions>();
  readonly mapClick = output<void>();
}

@Component({ selector: 'map-circle', template: '' })
class StubMapCircle {
  readonly center = input<google.maps.LatLngLiteral>();
  readonly radius = input<number>();
  readonly options = input<google.maps.CircleOptions>();
}

describe('MapPage SC-01 (stage 1)', () => {
  let http: HttpTestingController;
  let mapState: WritableSignal<MapLoadState>;
  let handset: WritableSignal<boolean>;
  let ensureLoaded: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    installFakeGoogleMaps();
    mapState = signal<MapLoadState>('loading');
    handset = signal(false);
    ensureLoaded = vi.fn(() => Promise.resolve());
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MapLoaderService, useValue: { state: mapState, ensureLoaded } },
        { provide: ViewportService, useValue: { handset } },
        // 記憶できないブラウザとして扱い、言語の切り替えをその場で反映させる
        { provide: BROWSER_STORAGE, useValue: null },
      ],
    });
    TestBed.overrideComponent(MapPage, {
      remove: { imports: [GoogleMap, MapMarker, MapCircle] },
      add: { imports: [StubGoogleMap, StubMapMarker, StubMapCircle] },
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    TestBed.inject(MatDialog).closeAll();
    http.verify();
    removeFakeGoogleMaps();
    document.documentElement.lang = '';
    document.documentElement.style.colorScheme = '';
  });

  async function render(): Promise<{ fixture: ComponentFixture<MapPage>; el: HTMLElement }> {
    const fixture = TestBed.createComponent(MapPage);
    await fixture.whenStable();
    return { fixture, el: fixture.nativeElement as HTMLElement };
  }

  /** 会場の印 */
  function markers(fixture: ComponentFixture<MapPage>): StubMapMarker[] {
    return fixture.debugElement
      .queryAll(By.directive(StubMapMarker))
      .filter((d) => !(d.nativeElement as Element).classList.contains('ct-station-marker'))
      .map((d) => d.componentInstance as StubMapMarker);
  }

  /** 駅の印 */
  function stationMarkers(fixture: ComponentFixture<MapPage>): StubMapMarker[] {
    return fixture.debugElement
      .queryAll(By.css('.ct-station-marker'))
      .map((d) => d.componentInstance as StubMapMarker);
  }

  async function readyWithMarkers(lang = 'ko') {
    mapState.set('ready');
    const view = await render();
    const req = http.expectOne((r) => r.url === '/api/performances/markers');
    expect(req.request.params.get('lang')).toBe(lang);
    req.flush(MARKERS);
    await view.fixture.whenStable();
    return view;
  }

  it('starts loading the map (API-07) and shows the grey frame meanwhile', async () => {
    const { el } = await render();
    expect(ensureLoaded).toHaveBeenCalled();
    expect(el.querySelector('.ct-map-loading')).not.toBeNull();
    expect(el.querySelector('google-map')).toBeNull();
    expect(el.querySelector('.ct-map-area')?.getAttribute('aria-busy')).toBe('true');
    // 地図を出せるまで印（API-02）は読まない
    http.expectNone((r) => r.url === '/api/performances/markers');
  });

  it('shows the 6.1 text when the map is unavailable (ko / ja) and does not load markers', async () => {
    mapState.set('unavailable');
    const { fixture, el } = await render();
    expect(el.querySelector('.ct-map-message')?.textContent?.trim()).toBe(
      '지금은 지도를 표시할 수 없습니다. 잠시 후 다시 시도해 주세요. 공연은 목록에서 찾을 수 있습니다',
    );
    http.expectNone((r) => r.url === '/api/performances/markers');

    TestBed.inject(LanguageService).switchTo('ja');
    await fixture.whenStable();
    expect(el.querySelector('.ct-map-message')?.textContent?.trim()).toBe(
      '現在、地図を表示できません。しばらくしてからもう一度お試しください。公演は一覧から探せます',
    );
  });

  it('switches to the 6.1 text when the map fails after being shown (gm_authFailure)', async () => {
    const { fixture, el } = await readyWithMarkers();
    mapState.set('unavailable');
    await fixture.whenStable();
    expect(el.querySelector('google-map')).toBeNull();
    expect(el.querySelector('.ct-map-message')).not.toBeNull();
  });

  it('starts at the center of Seoul and puts one marker per venue with the count (P-01)', async () => {
    const { fixture } = await readyWithMarkers();
    const map = fixture.debugElement.query(By.directive(StubGoogleMap))
      .componentInstance as StubGoogleMap;
    expect(map.options()?.center).toEqual({ lat: 37.5663, lng: 126.9779 });
    expect(map.options()?.colorScheme).toBe('LIGHT');

    const placed = markers(fixture);
    expect(placed).toHaveLength(2);
    expect(placed[0].position()).toEqual({ lat: 37.511044, lng: 127.099164 });
    expect(placed.map((m) => (m.options()?.label as google.maps.MarkerLabel).text)).toEqual([
      '2',
      '5',
    ]);
    expect(placed[0].options()?.title).toBe('샤롯데씨어터');
    // キーボードで選べる: title・click（mapClick）・optimized: false
    expect(placed.every((m) => m.options()?.optimized === false)).toBe(true);
  });

  it('shows the error with reload when API-02 fails', async () => {
    mapState.set('ready');
    const { fixture, el } = await render();
    http
      .expectOne((r) => r.url === '/api/performances/markers')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();
    expect(el.querySelector('.ct-map-error')?.textContent).toContain('불러오지 못했습니다');

    (el.querySelector('.ct-map-error button') as HTMLButtonElement).click();
    http.expectOne((r) => r.url === '/api/performances/markers').flush(MARKERS);
    await fixture.whenStable();
    expect(el.querySelector('.ct-map-error')).toBeNull();
    expect(markers(fixture)).toHaveLength(2);
  });

  it('selecting a marker loads API-04 and shows the venue info and the 500m circle (PC panel)', async () => {
    const { fixture, el } = await readyWithMarkers();
    markers(fixture)[0].mapClick.emit();
    await fixture.whenStable();

    const req = http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings');
    expect(req.request.params.get('lang')).toBe('ko');
    expect(el.querySelector('.ct-map-panel app-venue-info .ct-venue__skeleton')).not.toBeNull();
    req.flush(SURROUNDINGS);
    await fixture.whenStable();

    expect(el.querySelector('.ct-map-panel app-venue-info h2')?.textContent).toContain(
      'シャルロッテシアター',
    );
    const circle = fixture.debugElement.query(By.directive(StubMapCircle))
      .componentInstance as StubMapCircle;
    expect(circle.center()).toEqual({ lat: 37.511044, lng: 127.099164 });
    expect(circle.radius()).toBe(500);
    // 選んだ印は大きくする（07 の 4.5）
    expect(markers(fixture)[0].options()?.zIndex).toBe(2);
    expect(markers(fixture)[1].options()?.zIndex).toBe(1);

    // 周辺 500m の駅の印（02 の SC-01）。乗り換え駅（同じ座標の2行）は1つにまとめる
    const stations = stationMarkers(fixture);
    expect(stations.map((s) => s.position())).toEqual([
      { lat: 37.513261, lng: 127.100133 },
      { lat: 37.511687, lng: 127.086162 },
    ]);
    expect(stations.map((s) => s.options()?.title)).toEqual(['蚕室', '蚕室セネ']);
    expect(stations[0].options()?.clickable).toBe(false);
    expect((stations[0].options()?.label as google.maps.MarkerLabel).text).toBe('train');

    // 「뒤로」で選択をやめる
    (el.querySelector('.ct-venue__back') as HTMLButtonElement).click();
    await fixture.whenStable();
    expect(el.querySelector('app-venue-info')).toBeNull();
    expect(fixture.debugElement.query(By.directive(StubMapCircle))).toBeNull();
    expect(stationMarkers(fixture)).toHaveLength(0);
  });

  it('puts no station markers when the venue has no location (P-11)', async () => {
    const { fixture } = await readyWithMarkers();
    markers(fixture)[0].mapClick.emit();
    await fixture.whenStable();
    http
      .expectOne((r) => r.url === '/api/venues/FC001247/surroundings')
      .flush({ ...SURROUNDINGS, hasLocation: false, stations: [], lockers: [] });
    await fixture.whenStable();
    expect(stationMarkers(fixture)).toHaveLength(0);
    expect(fixture.debugElement.query(By.directive(StubMapCircle))).toBeNull();
  });

  it('shows the venue info in the bottom sheet on handset', async () => {
    handset.set(true);
    const { fixture, el } = await readyWithMarkers();
    expect(el.querySelector('.ct-map-panel')).toBeNull();
    expect(el.querySelector('.ct-map-sheet')).toBeNull();

    markers(fixture)[1].mapClick.emit();
    await fixture.whenStable();
    http.expectOne((r) => r.url === '/api/venues/FC000001/surroundings').flush(SURROUNDINGS);
    await fixture.whenStable();
    expect(el.querySelector('.ct-map-sheet app-venue-info h2')).not.toBeNull();
  });

  it('shows the API-04 error with reload in the venue info', async () => {
    const { fixture, el } = await readyWithMarkers();
    markers(fixture)[0].mapClick.emit();
    await fixture.whenStable();
    http
      .expectOne((r) => r.url === '/api/venues/FC001247/surroundings')
      .flush({ code: 'VENUE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();
    expect(el.querySelector('app-venue-info')?.textContent).toContain('불러오지 못했습니다');

    const reload = Array.from(el.querySelectorAll('app-venue-info button')).find((b) =>
      b.textContent?.includes('다시 불러오기'),
    ) as HTMLButtonElement;
    reload.click();
    http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings').flush(SURROUNDINGS);
  });

  it('recreates the map with the dark color scheme and keeps the selection (02 3.8)', async () => {
    const { fixture } = await readyWithMarkers();
    markers(fixture)[0].mapClick.emit();
    await fixture.whenStable();
    http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings').flush(SURROUNDINGS);
    await fixture.whenStable();
    const before = fixture.debugElement.query(By.directive(StubGoogleMap)).componentInstance;

    TestBed.inject(ThemeService).toggle();
    await fixture.whenStable();

    const after = fixture.debugElement.query(By.directive(StubGoogleMap))
      .componentInstance as StubGoogleMap;
    expect(after).not.toBe(before);
    expect(after.options()?.colorScheme).toBe('DARK');
    // 印・円は地図の表示（ダーク）の値、選んだ会場はそのまま
    expect(markers(fixture)[0].options()?.zIndex).toBe(2);
    expect((markers(fixture)[0].options()?.label as google.maps.MarkerLabel).color).toBe('#1F00A4');
    expect(fixture.debugElement.query(By.directive(StubMapCircle))).not.toBeNull();
    // 駅の印もダークの値（07 の 4.5: on-surface の円・surface のアイコン）
    const station = stationMarkers(fixture)[0].options();
    expect((station?.label as google.maps.MarkerLabel).color).toBe('#091421');
    expect(decodeURIComponent((station?.icon as google.maps.Icon).url)).toContain('#D9E3F6');
    // 作り直しで API を呼び直さない
    http.expectNone(() => true);
  });

  it('reloads markers and venue info in the new language when switched without reloading the page', async () => {
    const { fixture } = await readyWithMarkers();
    markers(fixture)[0].mapClick.emit();
    await fixture.whenStable();
    http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings').flush(SURROUNDINGS);

    TestBed.inject(LanguageService).switchTo('ja');
    await fixture.whenStable();
    expect(
      http.expectOne((r) => r.url === '/api/performances/markers').request.params.get('lang'),
    ).toBe('ja');
    expect(
      http
        .expectOne((r) => r.url === '/api/venues/FC001247/surroundings')
        .request.params.get('lang'),
    ).toBe('ja');
  });

  it('opens the attribution dialog from the map corner on handset (02 3.2)', async () => {
    handset.set(true);
    mapState.set('unavailable');
    const { fixture, el } = await render();
    const link = el.querySelector('.ct-map-attribution') as HTMLButtonElement;
    expect(link.textContent?.trim()).toBe('출처');

    link.click();
    await fixture.whenStable();
    const dialog = document.querySelector('app-map-attribution-dialog');
    expect(dialog?.querySelector('app-attribution')).not.toBeNull();
    // 中身の新しいタブの見えない文言（Issue #40 の U-4）
    const hidden = Array.from(dialog?.querySelectorAll('a .cdk-visually-hidden') ?? []).map(
      (s) => s.textContent,
    );
    expect(hidden).toEqual(['(새 탭에서 열림)', '(새 탭에서 열림)']);
  });

  it('does not show the attribution link on PC (the footer shows it)', async () => {
    const { el } = await render();
    expect(el.querySelector('.ct-map-attribution')).toBeNull();
  });
});
