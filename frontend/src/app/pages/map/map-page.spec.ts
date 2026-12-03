/* eslint-disable @angular-eslint/component-selector -- @angular/google-maps の部品と同じ名前の偽物 */
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { Component, WritableSignal, input, output, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';
import { GoogleMap, MapCircle, MapMarker } from '@angular/google-maps';
import { MatDialog } from '@angular/material/dialog';
import { NearbyResponse } from '../../api/surrounding/surrounding.types';
import { GeolocationService } from '../../core/geolocation/geolocation.service';
import { LanguageService } from '../../core/i18n/language.service';
import { MapLoadState, MapLoaderService } from '../../core/maps/map-loader.service';
import { BROWSER_STORAGE } from '../../core/storage/safe-storage';
import { ThemeService } from '../../core/theme/theme.service';
import { ViewportService } from '../../core/viewport/viewport.service';
import { MapPage } from './map-page';
import { ResultList } from './result-list/result-list';
import { EMPTY_CONDITION, SearchCondition } from './search-form/search-condition';
import { SearchForm } from './search-form/search-form';
import { VenueInfo } from './venue-info/venue-info';
import { installFakeGoogleMaps, removeFakeGoogleMaps } from './testing/fake-google-maps';
import { MARKERS, SUMMARY, SURROUNDINGS, ko, page } from './testing/fixtures';

/** 地図の偽物の中の google.maps.Map（範囲・移動だけ） */
class FakeMap {
  bounds = { sw: { lat: 37.5, lng: 126.9 }, ne: { lat: 37.6, lng: 127.1 } };
  panTo = vi.fn();
  setZoom = vi.fn();
  getZoom = () => 12;
  getCenter = () => undefined;
  getBounds() {
    const { sw, ne } = this.bounds;
    return {
      getSouthWest: () => ({ lat: () => sw.lat, lng: () => sw.lng }),
      getNorthEast: () => ({ lat: () => ne.lat, lng: () => ne.lng }),
    };
  }
}

/** <google-map> の偽物（Google の API を使わない。ADR 0018 決定4）。viewChild(GoogleMap) で見つかるようにする */
@Component({
  selector: 'google-map',
  template: '<ng-content />',
  providers: [{ provide: GoogleMap, useExisting: StubGoogleMap }],
})
class StubGoogleMap {
  readonly options = input<google.maps.MapOptions>();
  readonly idle = output<void>();
  readonly googleMap = new FakeMap();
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

const NEARBY: NearbyResponse = {
  venues: [
    {
      venueId: 'FC000009',
      name: ko('근처 극장'),
      latitude: 37.567,
      longitude: 126.978,
      distanceMeters: 120,
      performances: [SUMMARY, { ...SUMMARY, performanceId: 'PF270002' }],
    },
  ],
  stations: [SURROUNDINGS.stations[2]],
  lockers: [],
};

interface RequestLike {
  url: string;
  params: { get(name: string): string | null };
}

describe('MapPage SC-01', () => {
  let http: HttpTestingController;
  let mapState: WritableSignal<MapLoadState>;
  let handset: WritableSignal<boolean>;
  let ensureLoaded: ReturnType<typeof vi.fn>;
  let current: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    installFakeGoogleMaps();
    mapState = signal<MapLoadState>('loading');
    handset = signal(false);
    ensureLoaded = vi.fn(() => Promise.resolve());
    current = vi.fn(() => Promise.resolve({ lat: 37.5663, lng: 126.9779 }));
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: MapLoaderService, useValue: { state: mapState, ensureLoaded } },
        { provide: ViewportService, useValue: { handset } },
        { provide: GeolocationService, useValue: { current } },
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

  /** 一覧（API-01）の要求。venueId を付けたものは会場の公演 */
  const isSearch =
    (venueId: string | null = null) =>
    (r: RequestLike) =>
      r.url === '/api/performances' && r.params.get('venueId') === venueId;

  // 一覧は rxResource なので、応答を返すまで画面が安定しない。先に効果を流して要求を出させる
  function expectSearch(venueId: string | null = null): TestRequest {
    TestBed.tick();
    return http.expectOne(isSearch(venueId));
  }

  async function settle(fixture: ComponentFixture<MapPage>): Promise<void> {
    TestBed.tick();
    await fixture.whenStable();
  }

  async function render(
    results = page([SUMMARY]),
  ): Promise<{ fixture: ComponentFixture<MapPage>; el: HTMLElement }> {
    const fixture = TestBed.createComponent(MapPage);
    expectSearch().flush(results);
    await settle(fixture);
    return { fixture, el: fixture.nativeElement as HTMLElement };
  }

  /** 会場の印 */
  function markers(fixture: ComponentFixture<MapPage>): StubMapMarker[] {
    return fixture.debugElement
      .queryAll(By.directive(StubMapMarker))
      .filter((d) => {
        const classes = (d.nativeElement as Element).classList;
        return !classes.contains('ct-station-marker') && !classes.contains('ct-current-marker');
      })
      .map((d) => d.componentInstance as StubMapMarker);
  }

  /** 駅の印 */
  function stationMarkers(fixture: ComponentFixture<MapPage>): StubMapMarker[] {
    return fixture.debugElement
      .queryAll(By.css('.ct-station-marker'))
      .map((d) => d.componentInstance as StubMapMarker);
  }

  function stubMap(fixture: ComponentFixture<MapPage>): StubGoogleMap {
    return fixture.debugElement.query(By.directive(StubGoogleMap)).componentInstance;
  }

  function resultList(fixture: ComponentFixture<MapPage>): ResultList {
    return fixture.debugElement.query(By.directive(ResultList)).componentInstance;
  }

  function searchForm(fixture: ComponentFixture<MapPage>): SearchForm {
    return fixture.debugElement.query(By.directive(SearchForm)).componentInstance;
  }

  async function readyWithMarkers(lang = 'ko') {
    mapState.set('ready');
    const view = await render();
    const req = http.expectOne((r) => r.url === '/api/performances/markers');
    expect(req.request.params.get('lang')).toBe(lang);
    req.flush(MARKERS);
    await settle(view.fixture);
    return view;
  }

  /** 印を選び、API-04 とその会場の公演（API-01）に答える */
  async function selectMarker(
    fixture: ComponentFixture<MapPage>,
    index: number,
    venueId: string,
    surroundings: object = SURROUNDINGS,
  ): Promise<void> {
    markers(fixture)[index].mapClick.emit();
    expectSearch(venueId).flush(page([SUMMARY]));
    http.expectOne((r) => r.url === `/api/venues/${venueId}/surroundings`).flush(surroundings);
    await settle(fixture);
  }

  // ---- 第1段階（地図・印・会場の情報）----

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
    expectSearch().flush(page([SUMMARY]));
    await settle(fixture);
    expect(el.querySelector('.ct-map-message')?.textContent?.trim()).toBe(
      '現在、地図を表示できません。しばらくしてからもう一度お試しください。公演は一覧から探せます',
    );
  });

  it('switches to the 6.1 text when the map fails after being shown (gm_authFailure)', async () => {
    const { fixture, el } = await readyWithMarkers();
    mapState.set('unavailable');
    await settle(fixture);
    expect(el.querySelector('google-map')).toBeNull();
    expect(el.querySelector('.ct-map-message')).not.toBeNull();
  });

  it('starts at the center of Seoul and puts one marker per venue with the count (P-01)', async () => {
    const { fixture } = await readyWithMarkers();
    const map = stubMap(fixture);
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
    await settle(fixture);
    expect(el.querySelector('.ct-map-error')?.textContent).toContain('불러오지 못했습니다');

    (el.querySelector('.ct-map-error button') as HTMLButtonElement).click();
    http.expectOne((r) => r.url === '/api/performances/markers').flush(MARKERS);
    await settle(fixture);
    expect(el.querySelector('.ct-map-error')).toBeNull();
    expect(markers(fixture)).toHaveLength(2);
  });

  it('selecting a marker shows the venue info, its performances and the 500m circle (PC panel)', async () => {
    const { fixture, el } = await readyWithMarkers();
    markers(fixture)[0].mapClick.emit();
    const venueSearch = expectSearch('FC001247');
    const req = http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings');
    expect(req.request.params.get('lang')).toBe('ko');
    fixture.detectChanges();
    expect(el.querySelector('.ct-map-panel app-venue-info .ct-venue__skeleton')).not.toBeNull();
    req.flush(SURROUNDINGS);
    venueSearch.flush(page([SUMMARY]));
    await settle(fixture);

    expect(el.querySelector('.ct-map-panel app-venue-info h2')?.textContent).toContain(
      'シャルロッテシアター',
    );
    // その会場の公演（評価つきのカード）。パネルの条件・一覧は下に残す（重ねて出す）
    expect(el.querySelector('app-venue-info app-result-list app-rating')).not.toBeNull();
    expect(el.querySelector('.ct-map-panel__main--covered app-search-form')).not.toBeNull();
    // 寄せる（07 の 4.5: 500m の円が見える大きさ）
    expect(stubMap(fixture).googleMap.panTo).toHaveBeenCalledWith({
      lat: 37.511044,
      lng: 127.099164,
    });

    const circle = fixture.debugElement.query(By.directive(StubMapCircle))
      .componentInstance as StubMapCircle;
    expect(circle.center()).toEqual({ lat: 37.511044, lng: 127.099164 });
    expect(circle.radius()).toBe(500);
    expect(markers(fixture)[0].options()?.zIndex).toBe(2);
    expect(markers(fixture)[1].options()?.zIndex).toBe(1);

    // 周辺 500m の駅の印。乗り換え駅（同じ座標の2行）は1つにまとめる
    const stations = stationMarkers(fixture);
    expect(stations.map((s) => s.position())).toEqual([
      { lat: 37.513261, lng: 127.100133 },
      { lat: 37.511687, lng: 127.086162 },
    ]);
    expect(stations.map((s) => s.options()?.title)).toEqual(['蚕室', '蚕室セネ']);
    expect(stations[0].options()?.clickable).toBe(false);

    // 「뒤로」で選択をやめる
    (el.querySelector('.ct-venue__back') as HTMLButtonElement).click();
    await settle(fixture);
    expect(el.querySelector('app-venue-info')).toBeNull();
    expect(el.querySelector('.ct-map-panel__main--covered')).toBeNull();
    expect(fixture.debugElement.query(By.directive(StubMapCircle))).toBeNull();
    expect(stationMarkers(fixture)).toHaveLength(0);
  });

  it('puts no station markers when the venue has no location (P-11)', async () => {
    const { fixture } = await readyWithMarkers();
    await selectMarker(fixture, 0, 'FC001247', {
      ...SURROUNDINGS,
      hasLocation: false,
      stations: [],
      lockers: [],
    });
    expect(stationMarkers(fixture)).toHaveLength(0);
    expect(fixture.debugElement.query(By.directive(StubMapCircle))).toBeNull();
  });

  it('shows the API-04 error with reload in the venue info', async () => {
    const { fixture, el } = await readyWithMarkers();
    markers(fixture)[0].mapClick.emit();
    expectSearch('FC001247').flush(page([]));
    http
      .expectOne((r) => r.url === '/api/venues/FC001247/surroundings')
      .flush({ code: 'VENUE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    await settle(fixture);
    expect(el.querySelector('app-venue-info')?.textContent).toContain('불러오지 못했습니다');

    const reload = Array.from(el.querySelectorAll('app-venue-info button')).find((b) =>
      b.textContent?.includes('다시 불러오기'),
    ) as HTMLButtonElement;
    reload.click();
    http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings').flush(SURROUNDINGS);
    await settle(fixture);
  });

  it('recreates the map with the dark color scheme and keeps the selection (02 3.8)', async () => {
    const { fixture } = await readyWithMarkers();
    await selectMarker(fixture, 0, 'FC001247');
    const before = stubMap(fixture);

    TestBed.inject(ThemeService).toggle();
    await settle(fixture);

    const after = stubMap(fixture);
    expect(after).not.toBe(before);
    expect(after.options()?.colorScheme).toBe('DARK');
    expect(markers(fixture)[0].options()?.zIndex).toBe(2);
    expect((markers(fixture)[0].options()?.label as google.maps.MarkerLabel).color).toBe(
      '#1F00A4',
    );
    expect(fixture.debugElement.query(By.directive(StubMapCircle))).not.toBeNull();
    const station = stationMarkers(fixture)[0].options();
    expect((station?.label as google.maps.MarkerLabel).color).toBe('#091421');
    // 作り直しで API を呼び直さない
    http.expectNone(() => true);
  });

  it('reloads the list, markers and venue info in the new language when switched without reloading', async () => {
    const { fixture } = await readyWithMarkers();
    await selectMarker(fixture, 0, 'FC001247');

    TestBed.inject(LanguageService).switchTo('ja');
    TestBed.tick();
    const list = http.expectOne(isSearch());
    expect(list.request.params.get('lang')).toBe('ja');
    const venueList = http.expectOne(isSearch('FC001247'));
    expect(venueList.request.params.get('lang')).toBe('ja');
    const markersReq = http.expectOne((r) => r.url === '/api/performances/markers');
    expect(markersReq.request.params.get('lang')).toBe('ja');
    const venueReq = http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings');
    expect(venueReq.request.params.get('lang')).toBe('ja');
    list.flush(page([]));
    venueList.flush(page([]));
    markersReq.flush(MARKERS);
    venueReq.flush(SURROUNDINGS);
    await settle(fixture);
  });

  it('does not show the attribution link on PC (the footer shows it)', async () => {
    const { el } = await render();
    expect(el.querySelector('.ct-map-attribution')).toBeNull();
  });

  // ---- 第2段階（検索・一覧・この範囲で検索・近くを見る）----

  it('loads the first page of all performances (API-01) into the PC panel list with ratings', async () => {
    const fixture = TestBed.createComponent(MapPage);
    const req = expectSearch();
    expect(req.request.params.get('lang')).toBe('ko');
    expect(req.request.params.get('page')).toBe('0');
    expect(req.request.params.get('size')).toBe('20');
    // 条件なし（すべての公開中の公演）
    expect(req.request.params.keys().sort()).toEqual(['lang', 'page', 'size']);
    // 読み込み中は安定しないので、待たずに描画する
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelectorAll('.ct-map-panel .ct-results__skeleton')).toHaveLength(3);
    req.flush(page([SUMMARY], 128));
    await settle(fixture);
    expect(el.querySelector('.ct-map-panel__title')?.textContent?.trim()).toBe('검색 조건');
    expect(el.querySelector('.ct-results__count')?.textContent?.trim()).toBe('검색 결과 128건');
    expect(
      el.querySelector('.ct-map-panel app-performance-card app-rating')?.textContent,
    ).toContain('4.3(12)');
  });

  it('shows the empty text and the error with reload for the list (02 3.6)', async () => {
    const { fixture, el } = await render(page([]));
    expect(el.querySelector('.ct-results__message')?.textContent?.trim()).toBe(
      '조건에 맞는 공연이 없습니다. 조건을 바꿔 보세요',
    );

    resultList(fixture).pageChange.emit(1);
    expectSearch().flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Error' });
    await settle(fixture);
    expect(el.querySelector('.ct-results__message')?.textContent).toContain('불러오지 못했습니다');
    (el.querySelector('.ct-results__message button') as HTMLButtonElement).click();
    expectSearch().flush(page([SUMMARY], 21, 1));
    await settle(fixture);
    expect(el.querySelector('app-performance-card')).not.toBeNull();
  });

  it('searches with the conditions on API-01 and API-02 and goes back to page 0', async () => {
    const { fixture } = await readyWithMarkers();
    resultList(fixture).pageChange.emit(2);
    const second = expectSearch();
    expect(second.request.params.get('page')).toBe('2');
    second.flush(page([SUMMARY], 60, 2));
    await settle(fixture);

    const condition: SearchCondition = {
      ...EMPTY_CONDITION,
      from: '2026-11-06',
      to: '2026-11-30',
      districts: ['종로구', '마포구'],
      genres: ['GGGA'],
      statuses: ['ongoing'],
      keyword: '유령',
    };
    searchForm(fixture).submitted.emit(condition);
    const req = expectSearch();
    const p = req.request.params;
    expect(p.get('page')).toBe('0');
    expect(p.getAll('district')).toEqual(['종로구', '마포구']);
    expect(p.getAll('genre')).toEqual(['GGGA']);
    expect(p.getAll('status')).toEqual(['ongoing']);
    expect([p.get('from'), p.get('to'), p.get('keyword')]).toEqual([
      '2026-11-06',
      '2026-11-30',
      '유령',
    ]);
    req.flush(page([]));
    // 印も同じ条件の会場だけにする（02 の SC-01）
    const markersReq = http.expectOne((r) => r.url === '/api/performances/markers');
    expect(markersReq.request.params.getAll('district')).toEqual(['종로구', '마포구']);
    expect(markersReq.request.params.has('page')).toBe(false);
    markersReq.flush({ markers: [] });
    await settle(fixture);
    expect(markers(fixture)).toHaveLength(0);
  });

  it('asks the venue performances without the place condition and with venueId (03 API-01)', async () => {
    const { fixture } = await readyWithMarkers();
    searchForm(fixture).submitted.emit({
      ...EMPTY_CONDITION,
      districts: ['송파구'],
      genres: ['GGGA'],
    });
    expectSearch().flush(page([SUMMARY]));
    http.expectOne((r) => r.url === '/api/performances/markers').flush(MARKERS);
    await settle(fixture);

    markers(fixture)[0].mapClick.emit();
    const req = expectSearch('FC001247');
    expect(req.request.params.has('district')).toBe(false);
    expect(req.request.params.getAll('genre')).toEqual(['GGGA']);
    req.flush(page([SUMMARY]));
    http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings').flush(SURROUNDINGS);
    await settle(fixture);
  });

  it('uses the visible map bounds for the map range and shows 「이 범위로 검색」', async () => {
    const { fixture, el } = await readyWithMarkers();
    expect(el.querySelector('.ct-map-this-area')).toBeNull();

    searchForm(fixture).submitted.emit({ ...EMPTY_CONDITION, placeMode: 'bounds' });
    const first = expectSearch();
    const p = first.request.params;
    expect([p.get('swLat'), p.get('swLng'), p.get('neLat'), p.get('neLng')]).toEqual([
      '37.5',
      '126.9',
      '37.6',
      '127.1',
    ]);
    first.flush(page([SUMMARY]));
    http.expectOne((r) => r.url === '/api/performances/markers').flush(MARKERS);
    await settle(fixture);

    // 地図を動かしても自動では検索しない。ボタンで今の範囲で検索し直す
    const button = el.querySelector('.ct-map-this-area') as HTMLButtonElement;
    expect(button.textContent?.trim()).toBe('이 범위로 검색');
    stubMap(fixture).googleMap.bounds = {
      sw: { lat: 37.55, lng: 126.95 },
      ne: { lat: 37.58, lng: 127.0 },
    };
    TestBed.tick();
    http.expectNone(isSearch());
    button.click();
    const again = expectSearch();
    expect([again.request.params.get('swLat'), again.request.params.get('neLng')]).toEqual([
      '37.55',
      '127',
    ]);
    again.flush(page([]));
    http.expectOne((r) => r.url === '/api/performances/markers').flush({ markers: [] });
    await settle(fixture);
  });

  it('cannot choose the map range while the map is unavailable (02 6.1)', async () => {
    mapState.set('unavailable');
    const { el } = await render();
    const toggles = Array.from(
      el.querySelectorAll('.ct-search__place-option button'),
    ) as HTMLButtonElement[];
    expect(toggles.map((b) => b.disabled)).toEqual([false, true, false]);
    expect(el.querySelector('.ct-map-this-area')).toBeNull();
    // 「近くを見る」は地図を表示できなくても使える
    expect(el.querySelector('.ct-map-nearby')).not.toBeNull();
  });

  it('「근처 보기」 shows the current location, 500m circle, nearby venues and tabs (F-07)', async () => {
    const { fixture, el } = await readyWithMarkers();
    (el.querySelector('.ct-map-nearby') as HTMLButtonElement).click();
    await settle(fixture);
    expect(current).toHaveBeenCalled();
    const req = http.expectOne((r) => r.url === '/api/surroundings');
    expect(req.request.params.get('lat')).toBe('37.5663');
    expect(req.request.params.get('lng')).toBe('126.9779');
    expect(req.request.params.get('lang')).toBe('ko');
    req.flush(NEARBY);
    await settle(fixture);

    // 地図: 現在地の印・円・500m 以内の会場（公演の数）・駅
    const currentMarker = fixture.debugElement.query(By.css('.ct-current-marker'))
      .componentInstance as StubMapMarker;
    expect(currentMarker.position()).toEqual({ lat: 37.5663, lng: 126.9779 });
    expect(currentMarker.options()?.title).toBe('현재 위치');
    const circle = fixture.debugElement.query(By.directive(StubMapCircle))
      .componentInstance as StubMapCircle;
    expect(circle.center()).toEqual({ lat: 37.5663, lng: 126.9779 });
    expect(
      markers(fixture).map((m) => (m.options()?.label as google.maps.MarkerLabel).text),
    ).toEqual(['2']);
    expect(stationMarkers(fixture)).toHaveLength(1);
    expect(stubMap(fixture).googleMap.panTo).toHaveBeenCalledWith({
      lat: 37.5663,
      lng: 126.9779,
    });

    // 一覧: タブ「공연 / 역 / 물품보관함」
    const tabs = Array.from(el.querySelectorAll('.ct-map-panel [role="tab"]')).map((t) =>
      t.textContent?.trim(),
    );
    expect(tabs).toEqual(['공연', '역', '물품보관함']);
    expect(el.querySelector('.ct-nearby__venue-name')?.textContent).toContain('120m');
    expect(el.querySelectorAll('.ct-nearby__venue app-performance-card')).toHaveLength(2);

    // 「검색으로 돌아가기」で通常の表示に戻る
    (el.querySelector('.ct-nearby__back') as HTMLButtonElement).click();
    await settle(fixture);
    expect(el.querySelector('app-nearby-list')).toBeNull();
    expect(fixture.debugElement.query(By.css('.ct-current-marker'))).toBeNull();
    expect(markers(fixture)).toHaveLength(2);
  });

  it('shows the location-denied text and keeps the map where it is (F-07)', async () => {
    current.mockImplementation(() => Promise.reject(new Error('denied')));
    const { fixture, el } = await readyWithMarkers();
    (el.querySelector('.ct-map-nearby') as HTMLButtonElement).click();
    // 位置を取れなかった続き（Promise の catch）が状態を変えてから描画する
    await new Promise((resolve) => setTimeout(resolve));
    await settle(fixture);
    expect(el.querySelector('app-nearby-list [role="alert"]')?.textContent?.trim()).toBe(
      '위치 정보 사용이 허용되지 않아 현재 위치 주변을 표시할 수 없습니다',
    );
    expect(stubMap(fixture).googleMap.panTo).not.toHaveBeenCalled();
    http.expectNone((r) => r.url === '/api/surroundings');
  });

  it('shows the API-05 error with reload and the empty text', async () => {
    const { fixture, el } = await readyWithMarkers();
    (el.querySelector('.ct-map-nearby') as HTMLButtonElement).click();
    await settle(fixture);
    http
      .expectOne((r) => r.url === '/api/surroundings')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Error' });
    await settle(fixture);
    const retry = Array.from(el.querySelectorAll('app-nearby-list button')).find((b) =>
      b.textContent?.includes('다시 불러오기'),
    ) as HTMLButtonElement;
    retry.click();
    http
      .expectOne((r) => r.url === '/api/surroundings')
      .flush({ venues: [], stations: [], lockers: [] });
    await settle(fixture);
    expect(el.querySelector('.ct-nearby__message')?.textContent?.trim()).toBe(
      '500m 안에 공연이 없습니다',
    );
  });

  it('goes back to page 0 instead of the empty text when a page is past the end (M-28)', async () => {
    const { fixture, el } = await render(page([SUMMARY], 21));
    resultList(fixture).pageChange.emit(1);
    expectSearch().flush(page([], 21, 1));
    // 応答を状態に入れてから、効果が 1 ページ目にして読み直す
    await new Promise((resolve) => setTimeout(resolve));
    TestBed.tick();
    const first = http.expectOne(isSearch());
    expect(first.request.params.get('page')).toBe('0');
    fixture.detectChanges();
    // 件数と矛盾する「조건에 맞는 공연이 없습니다」は出さず、読み直す間は読み込み中
    expect(el.querySelector('.ct-results__message')).toBeNull();
    expect(el.querySelectorAll('.ct-map-panel .ct-results__skeleton')).toHaveLength(3);
    first.flush(page([SUMMARY], 21));
    await settle(fixture);
    expect(el.querySelector('app-performance-card')).not.toBeNull();
    expect(el.querySelector('.ct-results__count')?.textContent?.trim()).toBe('검색 결과 21건');
  });

  it('goes back to page 0 of the venue performances when a page is past the end (M-28)', async () => {
    const { fixture, el } = await readyWithMarkers();
    markers(fixture)[0].mapClick.emit();
    expectSearch('FC001247').flush(page([SUMMARY], 21));
    http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings').flush(SURROUNDINGS);
    await settle(fixture);

    const venueInfo = fixture.debugElement.query(By.directive(VenueInfo))
      .componentInstance as VenueInfo;
    venueInfo.performancesPage.emit(1);
    expectSearch('FC001247').flush(page([], 21, 1));
    await new Promise((resolve) => setTimeout(resolve));
    TestBed.tick();
    const first = http.expectOne(isSearch('FC001247'));
    expect(first.request.params.get('page')).toBe('0');
    first.flush(page([SUMMARY], 21));
    await settle(fixture);
    expect(el.querySelector('app-venue-info .ct-results__message')).toBeNull();
    expect(el.querySelector('app-venue-info app-performance-card')).not.toBeNull();
  });

  it('shows the API-05 performances of the venue as-is while 「근처 보기」 is shown (M-24)', async () => {
    // 25 件（ページ送りの 20 件より多い）。並びは API-05 の応答のまま
    const performances = Array.from({ length: 25 }, (_, i) => ({
      ...SUMMARY,
      performanceId: `PF27${String(i).padStart(4, '0')}`,
      title: ko(`공연 ${i}`),
    }));
    const { fixture, el } = await readyWithMarkers();
    // 検索の条件があっても使わない
    searchForm(fixture).submitted.emit({ ...EMPTY_CONDITION, genres: ['AAAA'], keyword: '유령' });
    expectSearch().flush(page([SUMMARY]));
    http.expectOne((r) => r.url === '/api/performances/markers').flush(MARKERS);
    await settle(fixture);

    (el.querySelector('.ct-map-nearby') as HTMLButtonElement).click();
    await settle(fixture);
    http
      .expectOne((r) => r.url === '/api/surroundings')
      .flush({ ...NEARBY, venues: [{ ...NEARBY.venues[0], performances }] });
    await settle(fixture);
    expect(
      markers(fixture).map((m) => (m.options()?.label as google.maps.MarkerLabel).text),
    ).toEqual(['25']);

    markers(fixture)[0].mapClick.emit();
    TestBed.tick();
    // API-01 を呼ばない。会場名・住所・駅・コインロッカーは API-04
    http.expectNone((r) => r.url === '/api/performances');
    const venueReq = http.expectOne((r) => r.url === '/api/venues/FC000009/surroundings');
    venueReq.flush({
      ...SURROUNDINGS,
      venue: { ...SURROUNDINGS.venue, venueId: 'FC000009', name: ko('근처 극장') },
    });
    await settle(fixture);

    const info = el.querySelector('.ct-map-panel app-venue-info') as HTMLElement;
    expect(info.querySelector('h2')?.textContent).toContain('근처 극장');
    // 件数の行は「검색 결과」ではなく「공연 N건」（M-32）
    expect(info.querySelector('.ct-results__count')?.textContent?.trim()).toBe('공연 25건');
    const titles = Array.from(info.querySelectorAll('app-performance-card .ct-card__title')).map(
      (t) => t.textContent?.trim(),
    );
    expect(titles).toEqual(performances.map((p) => p.title.value));
    // ページがないので全件を出し、ページ送りは出さない
    expect(info.querySelector('mat-paginator')).toBeNull();
    expect(info.querySelectorAll('app-station-list li').length).toBeGreaterThan(0);

    // 「뒤로」で「근처 보기」の一覧に戻る（API-01 は呼ばない）
    (info.querySelector('.ct-venue__back') as HTMLButtonElement).click();
    await settle(fixture);
    expect(el.querySelector('app-venue-info')).toBeNull();
    expect(el.querySelector('app-nearby-list')).not.toBeNull();
    http.expectNone((r) => r.url === '/api/performances');
  });

  /** 「近くを見る」を開き（API-05 に NEARBY を返す）、その会場（FC000009）の印を選ぶ */
  async function nearbyWithVenue(): Promise<{ fixture: ComponentFixture<MapPage>; el: HTMLElement }> {
    const view = await readyWithMarkers();
    (view.el.querySelector('.ct-map-nearby') as HTMLButtonElement).click();
    await settle(view.fixture);
    http.expectOne((r) => r.url === '/api/surroundings').flush(NEARBY);
    await settle(view.fixture);
    markers(view.fixture)[0].mapClick.emit();
    TestBed.tick();
    http.expectOne((r) => r.url === '/api/venues/FC000009/surroundings').flush({
      ...SURROUNDINGS,
      venue: { ...SURROUNDINGS.venue, venueId: 'FC000009', name: ko('근처 극장') },
    });
    await settle(view.fixture);
    return view;
  }

  /** 言語を ja に切り替え、API-05 に nearby を返す（ほかの読み直しにも答える） */
  async function switchToJaWithNearby(
    fixture: ComponentFixture<MapPage>,
    nearby: NearbyResponse,
  ): Promise<void> {
    TestBed.inject(LanguageService).switchTo('ja');
    TestBed.tick();
    http.expectOne(isSearch()).flush(page([SUMMARY]));
    http.expectOne((r) => r.url === '/api/performances/markers').flush(MARKERS);
    http.expectOne((r) => r.url === '/api/venues/FC000009/surroundings').flush(SURROUNDINGS);
    const nearbyReq = http.expectOne((r) => r.url === '/api/surroundings');
    expect(nearbyReq.request.params.get('lang')).toBe('ja');
    nearbyReq.flush(nearby);
    await settle(fixture);
  }

  it('shows 「공연 N건」 / 「公演 N件」 above the venue performances while 「근처 보기」 is shown (M-32)', async () => {
    const { fixture, el } = await nearbyWithVenue();
    const count = () =>
      el.querySelector('.ct-map-panel app-venue-info .ct-results__count')?.textContent?.trim();
    expect(count()).toBe('공연 2건');

    await switchToJaWithNearby(fixture, NEARBY);
    expect(count()).toBe('公演 2件');
    // 通常の検索の一覧は「検索結果 N件」のまま
    expect(el.querySelector('.ct-map-panel__main .ct-results__count')?.textContent?.trim()).toBe(
      '検索結果 1件',
    );
  });

  it('keeps 「검색 결과 N건」 for the venue performances outside 「근처 보기」 (API-01)', async () => {
    const { fixture, el } = await readyWithMarkers();
    await selectMarker(fixture, 0, 'FC001247');
    expect(
      el.querySelector('.ct-map-panel app-venue-info .ct-results__count')?.textContent?.trim(),
    ).toBe('검색 결과 1건');
  });

  it('closes the venue info and returns to the 「근처 보기」 list when the venue is gone after a language switch (M-33)', async () => {
    const { fixture, el } = await nearbyWithVenue();
    const map = stubMap(fixture).googleMap;
    map.panTo.mockClear();
    map.setZoom.mockClear();

    // 消えた会場がない API-05 の結果（その間に公演が終わったなど）
    await switchToJaWithNearby(fixture, {
      ...NEARBY,
      venues: [{ ...NEARBY.venues[0], venueId: 'FC000010', name: ko('다른 극장') }],
    });

    expect(el.querySelector('app-venue-info')).toBeNull();
    const list = el.querySelector('.ct-map-panel app-nearby-list') as HTMLElement;
    expect(list).not.toBeNull();
    const tabs = Array.from(list.querySelectorAll<HTMLElement>('[role="tab"]'));
    expect(tabs.map((t) => t.textContent?.trim())).toEqual(['公演', '駅', 'コインロッカー']);
    expect(tabs[0].getAttribute('aria-selected')).toBe('true');
    expect(document.activeElement).toBe(tabs[0]);
    expect(list.querySelector('.ct-nearby__venue-name')?.textContent).toContain('다른 극장');
    // カメラは変えない。消えた会場の印は消える
    expect(map.panTo).not.toHaveBeenCalled();
    expect(map.setZoom).not.toHaveBeenCalled();
    expect(markers(fixture)).toHaveLength(1);
    expect(markers(fixture)[0].options()?.title).toContain('다른 극장');
    http.expectNone((r) => r.url.startsWith('/api/venues/'));
  });

  it('keeps the venue info when the venue is still in the reloaded 「근처 보기」 (M-33)', async () => {
    const { fixture, el } = await nearbyWithVenue();
    const before = document.activeElement;
    await switchToJaWithNearby(fixture, NEARBY);
    const info = el.querySelector('.ct-map-panel app-venue-info') as HTMLElement;
    expect(info).not.toBeNull();
    expect(info.querySelectorAll('app-performance-card')).toHaveLength(2);
    expect(el.querySelector('app-nearby-list')).toBeNull();
    expect(document.activeElement).toBe(before);
  });

  it('returns to the 「근처 보기」 list when 「もう一度読み込む」 succeeds without the venue after a failed reload (M-33)', async () => {
    const { fixture, el } = await nearbyWithVenue();
    TestBed.inject(LanguageService).switchTo('ja');
    TestBed.tick();
    http.expectOne(isSearch()).flush(page([SUMMARY]));
    http.expectOne((r) => r.url === '/api/performances/markers').flush(MARKERS);
    http.expectOne((r) => r.url === '/api/venues/FC000009/surroundings').flush(SURROUNDINGS);
    http
      .expectOne((r) => r.url === '/api/surroundings')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Error' });
    await settle(fixture);

    // 会場の情報はそのまま、公演の場所にエラーと「もう一度読み込む」
    const info = el.querySelector('.ct-map-panel app-venue-info') as HTMLElement;
    expect(info).not.toBeNull();
    const retry = Array.from(info.querySelectorAll('button')).find((b) =>
      b.textContent?.includes('もう一度読み込む'),
    ) as HTMLButtonElement;
    expect(retry).toBeTruthy();
    retry.click();
    const reload = http.expectOne((r) => r.url === '/api/surroundings');
    expect(reload.request.params.get('lang')).toBe('ja');
    reload.flush({
      ...NEARBY,
      venues: [{ ...NEARBY.venues[0], venueId: 'FC000010', name: ko('다른 극장') }],
    });
    await settle(fixture);

    expect(el.querySelector('app-venue-info')).toBeNull();
    const list = el.querySelector('.ct-map-panel app-nearby-list') as HTMLElement;
    expect(list).not.toBeNull();
    const tabs = Array.from(list.querySelectorAll<HTMLElement>('[role="tab"]'));
    expect(tabs[0].textContent?.trim()).toBe('公演');
    expect(tabs[0].getAttribute('aria-selected')).toBe('true');
    expect(document.activeElement).toBe(tabs[0]);
    http.expectNone((r) => r.url.startsWith('/api/venues/'));
  });

  describe('handset', () => {
    beforeEach(() => handset.set(true));

    it('shows the list in the bottom sheet and switches 지도 / 목록', async () => {
      const { fixture, el } = await render();
      expect(el.querySelector('.ct-map-panel')).toBeNull();
      expect(el.querySelector('.ct-map-sheet--open app-result-list')).not.toBeNull();
      const toMap = el.querySelector('.ct-map-sheet__toggle button') as HTMLButtonElement;
      expect(toMap.textContent?.trim()).toBe('지도');
      toMap.click();
      await settle(fixture);
      expect(el.querySelector('.ct-map-sheet--open')).toBeNull();
    });

    it('shows the venue info in the bottom sheet', async () => {
      const { fixture, el } = await readyWithMarkers();
      await selectMarker(fixture, 1, 'FC000001');
      expect(el.querySelector('.ct-map-sheet app-venue-info h2')).not.toBeNull();
    });

    it('keeps the sheet as it is when the venue is gone after a language switch (M-33)', async () => {
      const { fixture, el } = await nearbyWithVenue();
      expect(el.querySelector('.ct-map-sheet--open app-venue-info')).not.toBeNull();
      await switchToJaWithNearby(fixture, { ...NEARBY, venues: [] });
      expect(el.querySelector('app-venue-info')).toBeNull();
      expect(el.querySelector('.ct-map-sheet--open app-nearby-list')).not.toBeNull();
      const firstTab = el.querySelector<HTMLElement>('.ct-map-sheet app-nearby-list [role="tab"]');
      expect(document.activeElement).toBe(firstTab);
    });

    it('keeps the sheet on 「地図」 without moving focus when the venue is gone, then shows the list on 「一覧」 (M-33)', async () => {
      const { fixture, el } = await nearbyWithVenue();
      const toggles = () =>
        Array.from(el.querySelectorAll<HTMLButtonElement>('.ct-map-sheet__toggle button'));
      toggles()[0].click();
      await settle(fixture);
      expect(el.querySelector('.ct-map-sheet--open')).toBeNull();
      const before = document.activeElement;

      await switchToJaWithNearby(fixture, { ...NEARBY, venues: [] });
      // 選択は外れるが、シートは「地図」のまま。一覧がないのでフォーカスは動かさない
      expect(el.querySelector('app-venue-info')).toBeNull();
      expect(el.querySelector('.ct-map-sheet--open')).toBeNull();
      expect(el.querySelector('app-nearby-list')).toBeNull();
      expect(document.activeElement).toBe(before);

      const toList = toggles()[1];
      expect(toList.textContent?.trim()).toBe('一覧');
      toList.click();
      await settle(fixture);
      const list = el.querySelector('.ct-map-sheet--open app-nearby-list') as HTMLElement;
      expect(list).not.toBeNull();
      expect(el.querySelector('app-venue-info')).toBeNull();
      const tabs = Array.from(list.querySelectorAll<HTMLElement>('[role="tab"]'));
      expect(tabs[0].textContent?.trim()).toBe('公演');
      expect(tabs[0].getAttribute('aria-selected')).toBe('true');
    });

    it('searches by the keyword field on the map', async () => {
      const { fixture, el } = await render();
      const input = el.querySelector('.ct-map-keyword__input') as HTMLInputElement;
      expect(input.getAttribute('aria-label')).toBe('키워드(공연명)');
      input.value = ' 고양이 ';
      el.querySelector('.ct-map-keyword')?.dispatchEvent(
        new Event('submit', { cancelable: true }),
      );
      const req = expectSearch();
      expect(req.request.params.get('keyword')).toBe('고양이');
      req.flush(page([]));
      await settle(fixture);
    });

    it('opens the conditions in a full-screen dialog (07 3.)', async () => {
      const { fixture, el } = await render();
      (el.querySelector('.ct-map-conditions') as HTMLButtonElement).click();
      await settle(fixture);
      const dialog = document.querySelector('app-map-search-dialog');
      expect(dialog?.querySelector('app-search-form')).not.toBeNull();
      expect(dialog?.querySelector('h2')?.textContent?.trim()).toBe('검색 조건');
    });

    it('opens the attribution dialog from the map corner (02 3.2)', async () => {
      mapState.set('unavailable');
      const { fixture, el } = await render();
      const link = el.querySelector('.ct-map-attribution') as HTMLButtonElement;
      expect(link.textContent?.trim()).toBe('출처');

      link.click();
      await settle(fixture);
      const dialog = document.querySelector('app-map-attribution-dialog');
      expect(dialog?.querySelector('app-attribution')).not.toBeNull();
      const hidden = Array.from(dialog?.querySelectorAll('a .cdk-visually-hidden') ?? []).map(
        (s) => s.textContent,
      );
      expect(hidden).toEqual(['(새 탭에서 열림)', '(새 탭에서 열림)']);
    });
  });
});
