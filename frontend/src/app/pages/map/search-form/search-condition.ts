import {
  MapBounds,
  PerformanceFilter,
  StatusFilter,
} from '../../../api/performance/performance.types';
import { LocalizedText } from '../../../core/api/api.types';

/** 場所の方法（02 の SC-01。3つから1つ。P-04） */
export type PlaceMode = 'district' | 'bounds' | 'venue';

export const PLACE_MODES: readonly PlaceMode[] = ['district', 'bounds', 'venue'];

/** 選んだ会場（API-06 の候補から） */
export interface SelectedVenue {
  venueId: string;
  name: LocalizedText;
}

/**
 * 画面の検索の条件（02 の SC-01）。「検索」を押したときの値。
 * 地図の範囲の値は条件ではなく、検索のときに表示している範囲を取る（02 の SC-01）。
 */
export interface SearchCondition {
  /** YYYY-MM-DD */
  from: string | null;
  /** YYYY-MM-DD */
  to: string | null;
  placeMode: PlaceMode;
  districts: readonly string[];
  venue: SelectedVenue | null;
  genres: readonly string[];
  statuses: readonly StatusFilter[];
  keyword: string;
}

/** 最初・「条件をクリア」の後の条件（条件なし: すべての公開中の公演。場所の方法は試作の選択の状態に合わせて区） */
export const EMPTY_CONDITION: SearchCondition = {
  from: null,
  to: null,
  placeMode: 'district',
  districts: [],
  venue: null,
  genres: [],
  statuses: [],
  keyword: '',
};

/**
 * API-01・02 の条件にする（03 の 4.1）。場所は選んだ方法の値だけを送る（P-04 の 400 を避ける）。
 * bounds は検索のときに表示していた地図の範囲（地図の範囲の方法のときだけ使う）。
 */
export function toFilter(condition: SearchCondition, bounds: MapBounds | null): PerformanceFilter {
  return {
    from: condition.from,
    to: condition.to,
    districts: condition.placeMode === 'district' ? condition.districts : [],
    bounds: condition.placeMode === 'bounds' ? bounds : null,
    venueId: condition.placeMode === 'venue' ? (condition.venue?.venueId ?? null) : null,
    genres: condition.genres,
    statuses: condition.statuses,
    keyword: condition.keyword,
  };
}

/**
 * 会場の印を選んだときの「その会場の公演（いまの検索条件に合うもの）」の条件（03 の API-01 の注）:
 * いまの条件から場所の条件（区・地図の範囲）を外し、venueId を足す。
 */
export function venueFilter(filter: PerformanceFilter, venueId: string): PerformanceFilter {
  return { ...filter, districts: [], bounds: null, venueId };
}

/** 座標は小数第6位まで（03 の 7.2） */
function round6(value: number): number {
  return Math.round(value * 1e6) / 1e6;
}

/** 地図の LatLngBounds を条件の形にする */
export function toMapBounds(bounds: google.maps.LatLngBounds): MapBounds {
  const sw = bounds.getSouthWest();
  const ne = bounds.getNorthEast();
  return {
    swLat: round6(sw.lat()),
    swLng: round6(sw.lng()),
    neLat: round6(ne.lat()),
    neLng: round6(ne.lng()),
  };
}
