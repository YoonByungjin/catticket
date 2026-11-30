import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { GoogleMap, MapCircle, MapMarker } from '@angular/google-maps';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { Subscription } from 'rxjs';
import { PerformanceService } from '../../api/performance/performance.service';
import { MarkerItem } from '../../api/performance/performance.types';
import { SurroundingService } from '../../api/surrounding/surrounding.service';
import { VenueSurroundingsResponse } from '../../api/surrounding/surrounding.types';
import { LanguageService } from '../../core/i18n/language.service';
import { Lang } from '../../core/i18n/messages';
import { TranslatePipe } from '../../core/i18n/translate.pipe';
import { MapLoaderService } from '../../core/maps/map-loader.service';
import { ThemeService } from '../../core/theme/theme.service';
import { ViewportService } from '../../core/viewport/viewport.service';
import { MapAttributionDialog } from './attribution-dialog';
import { LoadState } from './load-state';
import {
  INITIAL_ZOOM,
  SEOUL_CITY_HALL,
  SURROUNDING_RADIUS_METERS,
  VENUE_ZOOM,
  mapOptions,
  mapSchemeFor,
  stationMarkerOptions,
  surroundingCircleOptions,
  venueMarkerOptions,
} from './map-styles';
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

/**
 * SC-01 地図・検索（トップ。02 の SC-01）。第1段階: 地図・会場の印（API-02）・会場の情報（API-04）。
 * 検索の条件・検索結果の一覧・「この範囲で検索」・「近くを見る」（API-01・05・06）は第2段階で足す。
 */
@Component({
  selector: 'app-map-page',
  imports: [GoogleMap, MapMarker, MapCircle, MatButtonModule, TranslatePipe, VenueInfo],
  templateUrl: './map-page.html',
  styleUrl: './map-page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MapPage {
  private readonly loader = inject(MapLoaderService);
  private readonly performances = inject(PerformanceService);
  private readonly surroundings = inject(SurroundingService);
  private readonly language = inject(LanguageService);
  private readonly theme = inject(ThemeService);
  private readonly dialog = inject(MatDialog);

  protected readonly handset = inject(ViewportService).handset;
  protected readonly mapState = this.loader.state;
  protected readonly radius = SURROUNDING_RADIUS_METERS;

  /** 地図を作ったときの表示（印・円の色もこれに合わせる。02 の 3.8、07 の 4.5） */
  protected readonly mapScheme = computed(() => mapSchemeFor(this.theme.scheme()));
  /** 地図を作る単位。colorScheme は作るときにだけ効くので、表示が変わったら @for で作り直す（02 の 3.8） */
  protected readonly mapInstances = computed(() => [this.mapScheme()]);
  /** 作り直しで引き継ぐ中心・ズーム。signal にしない（動かすたびに地図の設定を作り直さないため） */
  private view = { center: SEOUL_CITY_HALL, zoom: INITIAL_ZOOM };
  protected readonly mapOptions = computed(() => mapOptions(this.mapScheme(), this.view));

  protected readonly markers = signal<LoadState<readonly MarkerItem[]>>({ status: 'loading' });
  protected readonly selectedVenueId = signal<string | null>(null);
  protected readonly venueState = signal<LoadState<VenueSurroundingsResponse> | null>(null);

  protected readonly markerViews = computed<readonly VenueMarkerView[]>(() => {
    const markers = this.markers();
    if (markers.status !== 'ok') {
      return [];
    }
    const scheme = this.mapScheme();
    const selected = this.selectedVenueId();
    return markers.data.map((m) => ({
      venueId: m.venueId,
      position: { lat: m.latitude, lng: m.longitude },
      options: venueMarkerOptions(scheme, m.performanceCount, m.name.value, m.venueId === selected),
    }));
  });

  /** 選んだ会場の半径 500m の円（座標があるときだけ） */
  protected readonly circle = computed(() => {
    const state = this.venueState();
    if (state?.status !== 'ok' || !state.data.hasLocation) {
      return null;
    }
    const { latitude, longitude } = state.data.venue;
    if (latitude == null || longitude == null) {
      return null;
    }
    return {
      center: { lat: latitude, lng: longitude },
      options: surroundingCircleOptions(this.mapScheme()),
    };
  });

  /**
   * 選んだ会場の周辺 500m の駅の印（02 の SC-01）。乗り換え駅は路線ごとに1行で同じ座標が来る（03 の 4.5）ため、
   * 同じ座標は1つの印にまとめる（重なって見分けられないため）。
   */
  protected readonly stationMarkers = computed<readonly StationMarkerView[]>(() => {
    const state = this.venueState();
    if (state?.status !== 'ok' || !state.data.hasLocation) {
      return [];
    }
    const scheme = this.mapScheme();
    const views = new Map<string, StationMarkerView>();
    for (const station of state.data.stations) {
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
  private markersRequest?: Subscription;
  private venueRequest?: Subscription;

  constructor() {
    void this.loader.ensureLoaded();

    // 印は地図を出せるときだけ読む（地図が止まると印も止まる。02 の 6.1）。
    // 読み込み直さずに言語を切り替えた例外（02 の 3.1）でも、会場名をその言語で取り直す
    effect(() => {
      if (this.mapState() === 'ready') {
        const lang = this.language.lang();
        untracked(() => this.loadMarkers(lang));
      }
    });

    effect(() => {
      const venueId = this.selectedVenueId();
      const lang = this.language.lang();
      untracked(() => this.loadVenue(venueId, lang));
    });

    inject(DestroyRef).onDestroy(() => {
      this.markersRequest?.unsubscribe();
      this.venueRequest?.unsubscribe();
    });
  }

  protected reloadMarkers(): void {
    this.loadMarkers(this.language.lang());
  }

  protected reloadVenue(): void {
    this.loadVenue(this.selectedVenueId(), this.language.lang());
  }

  /** 印を選ぶ: 会場の情報を出し、半径 500m の円が見えるところまで寄せる */
  protected selectVenue(marker: VenueMarkerView): void {
    this.selectedVenueId.set(marker.venueId);
    const map = this.googleMap()?.googleMap;
    if (!map) {
      return;
    }
    map.panTo(marker.position);
    if ((map.getZoom() ?? 0) < VENUE_ZOOM) {
      map.setZoom(VENUE_ZOOM);
    }
  }

  /** 「戻る」: 会場の選択をやめる（PC 表示はパネルを戻し、スマホ表示はシートを閉じる） */
  protected clearSelection(): void {
    this.selectedVenueId.set(null);
  }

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

  private loadMarkers(lang: Lang): void {
    this.markersRequest?.unsubscribe();
    this.markers.set({ status: 'loading' });
    this.markersRequest = this.performances.markers(lang).subscribe({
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
}
