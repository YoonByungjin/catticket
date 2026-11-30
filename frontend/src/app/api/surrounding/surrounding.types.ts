import { LocalizedText } from '../../core/api/api.types';

/** 駅（03 の 8.2 の StationItem） */
export interface StationItem {
  name: LocalizedText;
  /** 路線（1〜8）。表示の文言は画面の辞書（ADR 0007 決定3） */
  line: number;
  distanceMeters: number;
  /** 駅の緯度・経度（地図の駅の印。Issue #48 の M-8） */
  latitude: number;
  longitude: number;
}

/** コインロッカー（03 の 8.2 の LockerItem） */
export interface LockerItem {
  stationName: LocalizedText;
  line: number;
  /** 位置の文章（例: 1번 출입구 주변） */
  location: LocalizedText;
  distanceMeters: number;
}

/** API-04 の会場（03 の API-04） */
export interface SurroundingVenue {
  venueId: string;
  name: LocalizedText;
  address: LocalizedText | null;
  latitude: number | null;
  longitude: number | null;
}

/** API-04 GET /api/venues/{venueId}/surroundings のレスポンス */
export interface VenueSurroundingsResponse {
  venue: SurroundingVenue;
  /** false なら stations・lockers は []（P-11） */
  hasLocation: boolean;
  stations: StationItem[];
  lockers: LockerItem[];
}
