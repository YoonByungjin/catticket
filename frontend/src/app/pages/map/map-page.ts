import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  Injector,
  afterNextRender,
  computed,
  effect,
  inject,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { rxResource } from '@angular/core/rxjs-interop';
import { GoogleMap, MapCircle, MapMarker } from '@angular/google-maps';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { Subscription } from 'rxjs';
import { PerformanceService } from '../../api/performance/performance.service';
import {
  MapBounds,
  MarkerItem,
  PerformanceFilter,
} from '../../api/performance/performance.types';
import { SurroundingService } from '../../api/surrounding/surrounding.service';
import { StationItem, VenueSurroundingsResponse } from '../../api/surrounding/surrounding.types';
import { Page, PerformanceSummary } from '../../core/api/api.types';
import { CurrentPosition, GeolocationService } from '../../core/geolocation/geolocation.service';
import { LanguageService } from '../../core/i18n/language.service';
import { Lang } from '../../core/i18n/messages';
import { TranslatePipe } from '../../core/i18n/translate.pipe';
import { MapLoaderService } from '../../core/maps/map-loader.service';
import { ThemeService } from '../../core/theme/theme.service';
import { ViewportService } from '../../core/viewport/viewport.service';
import { MapAttributionDialog } from './attribution-dialog';
import { LoadState, isPastLastPage, resourceState, singlePage } from './load-state';
import {
  INITIAL_ZOOM,
  SEOUL_CITY_HALL,
  SURROUNDING_RADIUS_METERS,
  VENUE_ZOOM,
  currentLocationMarkerOptions,
  mapOptions,
  mapSchemeFor,
  stationMarkerOptions,
  surroundingCircleOptions,
  venueMarkerOptions,
} from './map-styles';
import { NearbyList, NearbyState } from './nearby-list/nearby-list';
import { ResultList } from './result-list/result-list';
import { MapSearchDialog, SearchDialogData } from './search-dialog';
import {
  EMPTY_CONDITION,
  SearchCondition,
  toFilter,
  toMapBounds,
  venueFilter,
} from './search-form/search-condition';
import { SearchForm } from './search-form/search-form';
import { VenueInfo } from './venue-info/venue-info';

/** 地図に置く会場の印1つ */
export interface VenueMarkerView {
  readonly venueId: string;
  readonly position: google.maps.LatLngLiteral;
  readonly options: google.maps.MarkerOptions;
}

/** 地図に置く駅の印1つ */
export interface StationMarkerView {
  readonly key: string;
  readonly position: google.maps.LatLngLiteral;
  readonly options: google.maps.MarkerOptions;
}

/** 印にする会場（API-02 の印と API-05 の会場の共通の形） */
interface VenuePoint {
  readonly venueId: string;
  readonly name: string;
  readonly latitude: number;
  readonly longitude: number;
  readonly count: number;
}

/** 公演の一覧の 1 ページの状態 */
type PerformancePageState = LoadState<Page<PerformanceSummary>>;

/** スマホ表示の下のシートの「지도 / 목록」（02 の SC-01） */
export type SheetMode = 'map' | 'list';

/**
 * SC-01 地図・検索（トップ。02 の SC-01）。
 * 地図・会場の印（API-02）・会場の情報（API-04 とその会場の公演 API-01）、検索の条件と検索結果の一覧（API-01）、
 * 「この範囲で検索」、「近くを見る」（API-05）。地図を表示できないときも一覧・「近くを見る」は使える（02 の 6.1）。
 */
@Component({
  selector: 'app-map-page',
  imports: [
    NgTemplateOutlet,
    GoogleMap,
    MapMarker,
    MapCircle,
    MatButtonModule,
    MatButtonToggleModule,
    MatIconModule,
    TranslatePipe,
    VenueInfo,
    SearchForm,
    ResultList,
    NearbyList,
  ],
  templateUrl: './map-page.html',
  styleUrl: './map-page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MapPage {
  private readonly loader = inject(MapLoaderService);
  private readonly performances = inject(PerformanceService);
  private readonly surroundings = inject(SurroundingService);
  private readonly geolocation = inject(GeolocationService);
  private readonly language = inject(LanguageService);
  private readonly theme = inject(ThemeService);
  private readonly dialog = inject(MatDialog);

  protected readonly handset = inject(ViewportService).handset;
  protected readonly mapState = this.loader.state;
  protected readonly radius = SURROUNDING_RADIUS_METERS;
  /** 「地図の範囲」は地図を出せるときだけ選べる（02 の 6.1） */
  protected readonly boundsAvailable = computed(() => this.mapState() === 'ready');

  /** 地図を作ったときの表示（印・円の色もこれに合わせる。02 の 3.8、07 の 4.5） */
  protected readonly mapScheme = computed(() => mapSchemeFor(this.theme.scheme()));
  /** 地図を作る単位。colorScheme は作るときにだけ効くので、表示が変わったら @for で作り直す（02 の 3.8） */
  protected readonly mapInstances = computed(() => [this.mapScheme()]);
  /** 作り直しで引き継ぐ中心・ズーム。signal にしない（動かすたびに地図の設定を作り直さないため） */
  private view = { center: SEOUL_CITY_HALL, zoom: INITIAL_ZOOM };
  protected readonly mapOptions = computed(() => mapOptions(this.mapScheme(), this.view));

  // ---- 検索（API-01・API-02）----

  /** いまの検索の条件（「検索」を押したときの値） */
  protected readonly condition = signal<SearchCondition>(EMPTY_CONDITION);
  /** 「地図の範囲」のときの、検索のときに表示していた範囲 */
  private readonly bounds = signal<MapBounds | null>(null);
  private readonly filter = computed<PerformanceFilter>(() =>
    toFilter(this.condition(), this.bounds()),
  );
  /** 検索結果の一覧のページ（0 から） */
  protected readonly page = signal(0);

  private readonly results = rxResource({
    params: () => ({ filter: this.filter(), page: this.page(), lang: this.language.lang() }),
    stream: ({ params }) => this.performances.search(params.filter, params.page, params.lang),
  });
  private readonly rawResultsState = computed(() => resourceState(this.results));
  /** 最後のページより後を読んだときは、1 ページ目を読み直す間の読み込み中にする（M-28） */
  protected readonly resultsState = computed<PerformancePageState>(() => {
    const state = this.rawResultsState();
    return isPastLastPage(state) ? { status: 'loading' } : state;
  });

  protected readonly markers = signal<LoadState<readonly MarkerItem[]>>({ status: 'loading' });

  // ---- 会場の情報（API-04 とその会場の公演）----

  protected readonly selectedVenueId = signal<string | null>(null);
  protected readonly venueState = signal<LoadState<VenueSurroundingsResponse> | null>(null);
  private readonly venuePage = signal(0);

  /** その会場の公演（API-01）。「近くを見る」の間は呼ばない（API-05 の公演を使う。M-24） */
  private readonly venuePerformances = rxResource({
    params: () => {
      const venueId = this.selectedVenueId();
      return venueId === null || this.nearby() !== null
        ? undefined
        : {
            filter: venueFilter(this.filter(), venueId),
            page: this.venuePage(),
            lang: this.language.lang(),
          };
    },
    stream: ({ params }) => this.performances.search(params.filter, params.page, params.lang),
  });
  private readonly rawVenuePerformancesState = computed(() =>
    resourceState(this.venuePerformances),
  );
  protected readonly venuePerformancesState = computed<PerformancePageState | null>(() => {
    const venueId = this.selectedVenueId();
    if (venueId === null) {
      return null;
    }
    const nearby = this.nearby();
    if (nearby !== null) {
      return this.nearbyVenuePerformances(nearby, venueId);
    }
    const state = this.rawVenuePerformancesState();
    return isPastLastPage(state) ? { status: 'loading' } : state;
  });

  // ---- 近くを見る（API-05）----

  protected readonly nearby = signal<NearbyState | null>(null);
  private readonly currentPosition = signal<CurrentPosition | null>(null);

  /** スマホ表示の下のシート（最初は一覧を開いた状態。試作 SC-01 mobile） */
  protected readonly sheetMode = signal<SheetMode>('list');

  /** 「この範囲で検索」は場所の方法が地図の範囲のときに出す（地図を動かしても自動では検索しない） */
  protected readonly showSearchThisArea = computed(
    () =>
      this.mapState() === 'ready' &&
      this.condition().placeMode === 'bounds' &&
      this.nearby() === null &&
      this.selectedVenueId() === null,
  );

  // ---- 地図の上の印・円 ----

  /** 会場の印にする会場: 「近くを見る」の間は 500m 以内の会場（API-05）、それ以外は検索の条件の印（API-02） */
  private readonly venuePoints = computed<readonly VenuePoint[]>(() => {
    const nearby = this.nearby();
    if (nearby !== null) {
      return nearby.status === 'ok'
        ? nearby.data.venues.map((v) => ({
            venueId: v.venueId,
            name: v.name.value,
            latitude: v.latitude,
            longitude: v.longitude,
            count: v.performances.length,
          }))
        : [];
    }
    const markers = this.markers();
    return markers.status === 'ok'
      ? markers.data.map((m) => ({
          venueId: m.venueId,
          name: m.name.value,
          latitude: m.latitude,
          longitude: m.longitude,
          count: m.performanceCount,
        }))
      : [];
  });

  protected readonly markerViews = computed<readonly VenueMarkerView[]>(() => {
    const scheme = this.mapScheme();
    const selected = this.selectedVenueId();
    return this.venuePoints().map((m) => ({
      venueId: m.venueId,
      position: { lat: m.latitude, lng: m.longitude },
      options: venueMarkerOptions(scheme, m.count, m.name, m.venueId === selected),
    }));
  });

  /** 現在地の印（「近くを見る」で位置が取れたとき） */
  protected readonly currentLocationMarker = computed(() => {
    const position = this.currentPosition();
    if (position === null || this.nearby() === null) {
      return null;
    }
    return {
      position: { lat: position.lat, lng: position.lng },
      options: currentLocationMarkerOptions(
        this.mapScheme(),
        this.language.t('nearby.currentLocation'),
      ),
    };
  });

  /** 半径 500m の円: 選んだ会場（座標があるとき）、会場を選んでいなければ「近くを見る」の現在地 */
  protected readonly circle = computed(() => {
    const options = surroundingCircleOptions(this.mapScheme());
    const state = this.venueState();
    if (state !== null) {
      if (state.status !== 'ok' || !state.data.hasLocation) {
        return null;
      }
      const { latitude, longitude } = state.data.venue;
      return latitude == null || longitude == null
        ? null
        : { center: { lat: latitude, lng: longitude }, options };
    }
    const current = this.currentLocationMarker();
    return current ? { center: current.position, options } : null;
  });

  /**
   * 周辺 500m の駅の印（02 の SC-01）: 選んだ会場の駅、会場を選んでいなければ「近くを見る」の駅。
   * 乗り換え駅は路線ごとに1行で同じ座標が来る（03 の 4.5）ため、同じ座標は1つの印にまとめる。
   */
  protected readonly stationMarkers = computed<readonly StationMarkerView[]>(() => {
    const venue = this.venueState();
    const nearby = this.nearby();
    let stations: readonly StationItem[] = [];
    if (venue !== null) {
      stations = venue.status === 'ok' && venue.data.hasLocation ? venue.data.stations : [];
    } else if (nearby?.status === 'ok') {
      stations = nearby.data.stations;
    }
    const scheme = this.mapScheme();
    const views = new Map<string, StationMarkerView>();
    for (const station of stations) {
      const key = `${station.latitude},${station.longitude}`;
      if (!views.has(key)) {
        views.set(key, {
          key,
          position: { lat: station.latitude, lng: station.longitude },
          options: stationMarkerOptions(scheme, station.name.value),
        });
      }
    }
    return [...views.values()];
  });

  private readonly googleMap = viewChild(GoogleMap);
  private readonly nearbyList = viewChild(NearbyList);
  private readonly injector = inject(Injector);
  private markersRequest?: Subscription;
  private venueRequest?: Subscription;
  private nearbyRequest?: Subscription;

  constructor() {
    void this.loader.ensureLoaded();

    // 印は地図を出せるときだけ読む（地図が止まると印も止まる。02 の 6.1）。条件が変わると、その条件の会場だけにする。
    // 読み込み直さずに言語を切り替えた例外（02 の 3.1）でも、会場名をその言語で取り直す
    effect(() => {
      if (this.mapState() === 'ready') {
        const lang = this.language.lang();
        const filter = this.filter();
        untracked(() => this.loadMarkers(lang, filter));
      }
    });

    effect(() => {
      const venueId = this.selectedVenueId();
      const lang = this.language.lang();
      untracked(() => this.loadVenue(venueId, lang));
    });

    // 「近くを見る」の結果も、読み込み直さずに言語を切り替えたら取り直す
    effect(() => {
      const lang = this.language.lang();
      untracked(() => {
        const position = this.currentPosition();
        if (position !== null && this.nearby() !== null) {
          this.loadNearby(position, lang);
        }
      });
    });

    // 最後のページより後を読んだら（全件数はあるのにページが空）、1 ページ目を読み直す（M-28）
    effect(() => {
      if (isPastLastPage(this.rawResultsState())) {
        untracked(() => this.page.set(0));
      }
    });
    effect(() => {
      if (isPastLastPage(this.rawVenuePerformancesState())) {
        untracked(() => this.venuePage.set(0));
      }
    });

    // 地図を表示できないときは、スマホ表示の一覧のシートを開く（02 の 6.1）
    effect(() => {
      if (this.mapState() === 'unavailable') {
        untracked(() => this.sheetMode.set('list'));
      }
    });

    inject(DestroyRef).onDestroy(() => {
      this.markersRequest?.unsubscribe();
      this.venueRequest?.unsubscribe();
      this.nearbyRequest?.unsubscribe();
    });
  }

  // ---- 検索 ----

  /** 「検索」: 地図の範囲の方法なら、いま表示している範囲を条件にする（02 の SC-01） */
  protected search(condition: SearchCondition): void {
    this.bounds.set(condition.placeMode === 'bounds' ? this.visibleBounds() : null);
    this.condition.set(condition);
    this.page.set(0);
    this.selectedVenueId.set(null);
    this.closeNearby();
    this.sheetMode.set('list');
  }

  /** 「この範囲で検索」: ほかの条件はそのままで、いま表示している範囲で検索し直す */
  protected searchThisArea(): void {
    this.bounds.set(this.visibleBounds());
    this.page.set(0);
    this.sheetMode.set('list');
  }

  /** スマホ表示の上のキーワードの入力欄（ほかの条件はそのまま） */
  protected searchKeyword(event: Event, keyword: string): void {
    event.preventDefault();
    this.search({ ...this.condition(), keyword: keyword.trim() });
  }

  /** スマホ表示の「条件」: 全画面のダイアログで条件を入れる（07 の 3.） */
  protected openConditions(): void {
    const data: SearchDialogData = {
      condition: this.condition(),
      boundsAvailable: this.boundsAvailable(),
    };
    this.dialog
      .open<MapSearchDialog, SearchDialogData, SearchCondition>(MapSearchDialog, {
        data,
        width: '100vw',
        height: '100dvh',
        maxWidth: '100vw',
        maxHeight: '100dvh',
      })
      .afterClosed()
      .subscribe((condition) => {
        if (condition) {
          this.search(condition);
        }
      });
  }

  protected changePage(page: number): void {
    this.page.set(page);
  }

  protected reloadResults(): void {
    this.results.reload();
  }

  protected reloadMarkers(): void {
    this.loadMarkers(this.language.lang(), this.filter());
  }

  // ---- 会場の情報 ----

  protected reloadVenue(): void {
    this.loadVenue(this.selectedVenueId(), this.language.lang());
  }

  protected changeVenuePage(page: number): void {
    this.venuePage.set(page);
  }

  protected reloadVenuePerformances(): void {
    if (this.nearby() !== null) {
      this.reloadNearby();
      return;
    }
    this.venuePerformances.reload();
  }

  /** 印を選ぶ: 会場の情報を出し、半径 500m の円が見えるところまで寄せる */
  protected selectVenue(marker: VenueMarkerView): void {
    this.selectedVenueId.set(marker.venueId);
    this.venuePage.set(0);
    this.sheetMode.set('list');
    this.moveTo(marker.position);
  }

  /** 「戻る」: 会場の選択をやめる（一覧・「近くを見る」の表示に戻る） */
  protected clearSelection(): void {
    this.selectedVenueId.set(null);
  }

  // ---- 近くを見る ----

  /** 「近くを見る」: 端末の位置を取り、API-05 で 500m 以内を出す（F-07） */
  protected async showNearby(): Promise<void> {
    this.selectedVenueId.set(null);
    this.nearbyRequest?.unsubscribe();
    this.currentPosition.set(null);
    this.nearby.set({ status: 'locating' });
    this.sheetMode.set('list');
    let position: CurrentPosition;
    try {
      position = await this.geolocation.current();
    } catch {
      // 許可されない・取れない: 地図はそのまま（ソウルの中心）、ほかの機能は使える（F-07 ⑥⑦）
      if (this.nearby()?.status === 'locating') {
        this.nearby.set({ status: 'denied' });
      }
      return;
    }
    // 待っている間に「検索に戻る」・検索などで閉じたときは何もしない
    if (this.nearby()?.status !== 'locating') {
      return;
    }
    this.currentPosition.set(position);
    this.moveTo({ lat: position.lat, lng: position.lng });
    this.loadNearby(position, this.language.lang());
  }

  protected reloadNearby(): void {
    const position = this.currentPosition();
    if (position !== null) {
      this.loadNearby(position, this.language.lang());
    }
  }

  /** 「検索に戻る」 */
  protected closeNearby(): void {
    this.nearbyRequest?.unsubscribe();
    this.nearby.set(null);
    this.currentPosition.set(null);
  }

  // ---- 地図 ----

  /** 地図が止まったときの中心・ズームを覚える（表示の切り替えで作り直すときに引き継ぐ） */
  protected rememberView(): void {
    const map = this.googleMap()?.googleMap;
    const center = map?.getCenter();
    if (map && center) {
      this.view = { center: center.toJSON(), zoom: map.getZoom() ?? this.view.zoom };
    }
  }

  protected openAttribution(): void {
    this.dialog.open(MapAttributionDialog);
  }

  /** いま表示している地図の範囲。地図がないときは null（範囲の条件なし） */
  private visibleBounds(): MapBounds | null {
    const bounds = this.googleMap()?.googleMap?.getBounds();
    return bounds ? toMapBounds(bounds) : null;
  }

  /** 半径 500m の円が見えるところまで寄せる */
  private moveTo(position: google.maps.LatLngLiteral): void {
    const map = this.googleMap()?.googleMap;
    if (!map) {
      return;
    }
    map.panTo(position);
    if ((map.getZoom() ?? 0) < VENUE_ZOOM) {
      map.setZoom(VENUE_ZOOM);
    }
  }

  /**
   * 「近くを見る」の間に選んだ会場の公演（02 の SC-01、M-24 の案 b）: API-05 の応答のその会場の
   * performances をそのまま（並び・件数を変えない。ページはないので全件）。API-01 は呼ばず、検索の条件も使わない。
   * 言語を切り替えて API-05 を読み直している間は読み込み中、失敗したときはエラー（もう一度読み込むは API-05）。
   */
  private nearbyVenuePerformances(
    nearby: NearbyState,
    venueId: string,
  ): PerformancePageState | null {
    switch (nearby.status) {
      case 'ok': {
        const venue = nearby.data.venues.find((v) => v.venueId === venueId);
        // 会場がない結果は、受け取ったときに会場の情報を閉じる（M-33。loadNearby）ので、ここには来ない
        return venue ? { status: 'ok', data: singlePage(venue.performances) } : null;
      }
      case 'error':
        return { status: 'error' };
      case 'locating':
      case 'loading':
        return { status: 'loading' };
      default:
        return null;
    }
  }

  /**
   * 言語の切り替えで読み直した API-05 に選んでいた会場がないとき（02 の SC-01、M-33）: 会場の情報の「戻る」と
   * 同じにする（カメラ・スマホ表示のシートは変えない。一覧は作り直されるので最初のタブ「公演」で開く）。
   * フォーカスは一覧の最初のタブへ移し、一覧に戻ったことが分かるようにする
   */
  private returnToNearbyList(): void {
    this.clearSelection();
    afterNextRender(() => this.nearbyList()?.focusFirstTab(), { injector: this.injector });
  }

  private loadMarkers(lang: Lang, filter: PerformanceFilter): void {
    this.markersRequest?.unsubscribe();
    this.markers.set({ status: 'loading' });
    this.markersRequest = this.performances.markers(lang, filter).subscribe({
      next: (res) => this.markers.set({ status: 'ok', data: res.markers }),
      error: () => this.markers.set({ status: 'error' }),
    });
  }

  private loadVenue(venueId: string | null, lang: Lang): void {
    this.venueRequest?.unsubscribe();
    if (venueId === null) {
      this.venueState.set(null);
      return;
    }
    this.venueState.set({ status: 'loading' });
    this.venueRequest = this.surroundings.venueSurroundings(venueId, lang).subscribe({
      next: (res) => this.venueState.set({ status: 'ok', data: res }),
      // 404 VENUE_NOT_FOUND を含め、会場の情報の場所に 3.6 のエラーを出す（画面は SC-01 のまま）
      error: () => this.venueState.set({ status: 'error' }),
    });
  }

  private loadNearby(position: CurrentPosition, lang: Lang): void {
    this.nearbyRequest?.unsubscribe();
    this.nearby.set({ status: 'loading' });
    this.nearbyRequest = this.surroundings.nearby(position.lat, position.lng, lang).subscribe({
      next: (data) => {
        // 会場を選んでいる間の API-05 の読み直しは、成功するたびに会場の有無を確かめる（M-33）。言語の切り替え後に
        // 失敗し、会場の情報の「もう一度読み込む」（reloadVenuePerformances → reloadNearby）で成功したときも同じ
        const venueId = this.selectedVenueId();
        this.nearby.set({ status: 'ok', data });
        if (venueId !== null && !data.venues.some((v) => v.venueId === venueId)) {
          this.returnToNearbyList();
        }
      },
      error: () => this.nearby.set({ status: 'error' }),
    });
  }
}
