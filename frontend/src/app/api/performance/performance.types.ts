import { LocalizedText, Period, PerformanceStatus, Rating } from '../../core/api/api.types';

/** API-02 の印1つ（03 の API-02）。会場ごとに1つ（P-01） */
export interface MarkerItem {
  venueId: string;
  name: LocalizedText;
  latitude: number;
  longitude: number;
  /** 条件に合う公開中の公演の数（1 以上） */
  performanceCount: number;
}

/** API-02 GET /api/performances/markers のレスポンス */
export interface MarkersResponse {
  markers: MarkerItem[];
}

/** 公演の状態の条件（03 の 4.1 の status。公演中・公演予定） */
export type StatusFilter = 'ongoing' | 'upcoming';

export const STATUS_FILTERS: readonly StatusFilter[] = ['ongoing', 'upcoming'];

/** 地図の範囲（03 の 4.1 の swLat・swLng・neLat・neLng） */
export interface MapBounds {
  swLat: number;
  swLng: number;
  neLat: number;
  neLng: number;
}

/**
 * 公演の検索の条件（03 の 4.1。API-01・API-02 で同じ）。
 * 区・地図の範囲・会場は同時に指定しない（P-04。指定すると 400）。
 */
export interface PerformanceFilter {
  /** YYYY-MM-DD */
  from?: string | null;
  /** YYYY-MM-DD */
  to?: string | null;
  /** 区の名前（原文。例: 종로구） */
  districts?: readonly string[];
  bounds?: MapBounds | null;
  venueId?: string | null;
  /** ジャンルのコード */
  genres?: readonly string[];
  statuses?: readonly StatusFilter[];
  keyword?: string | null;
}

/** API-06 の会場の候補（03 の API-06） */
export interface VenueCandidate {
  venueId: string;
  name: LocalizedText;
  /** 区の名前（原文）。決められなかった会場は null */
  district: string | null;
}

/** API-06 GET /api/venues のレスポンス */
export interface VenueCandidatesResponse {
  items: VenueCandidate[];
}

/** API-03 の会場（03 の API-03 の venue） */
export interface PerformanceDetailVenue {
  venueId: string;
  name: LocalizedText;
  address: LocalizedText | null;
  /** false なら API-04 を呼ばず P-11 の文言 */
  hasLocation: boolean;
}

/** 予約サイト（03 の API-03 の bookingSites） */
export interface BookingSite {
  /** KOPIS に名前がないときは null（画面は「예매처」/「予約サイト」） */
  name: LocalizedText | null;
  url: string;
}

/** 期間の種類（03 の 7.2） */
export type PeriodType = 'DAILY' | 'WEEKLY' | 'MONTHLY';

/** 公演詳細の人気順位の1組（03 の 4.3、P-02） */
export interface PerformanceRanking {
  periodType: PeriodType;
  /** ALL（全体）またはジャンルのコード */
  genre: string;
  /** 振り直した順位（1〜10） */
  rank: number;
  period: Period;
}

/**
 * API-03 GET /api/performances/{performanceId} のレスポンス（03 の API-03）。
 * viewer（お気に入り・自分のレビュー）はログインの部分（W2-4）で使う。
 */
export interface PerformanceDetail {
  performanceId: string;
  title: LocalizedText;
  status: PerformanceStatus;
  /** YYYY-MM-DD */
  startDate: string;
  /** YYYY-MM-DD */
  endDate: string;
  genre: string;
  venue: PerformanceDetailVenue;
  cast: LocalizedText | null;
  ticketPrice: LocalizedText | null;
  schedule: LocalizedText | null;
  runtime: LocalizedText | null;
  ageLimit: LocalizedText | null;
  posterUrl: string | null;
  isOpenRun: boolean;
  hasAward: boolean;
  bookingSites: BookingSite[];
  rating: Rating;
  reviewOpen: boolean;
  rankings: PerformanceRanking[];
  /** 一般ユーザーでログインしているときだけ。未ログイン・管理者は null（W2-4 で型を足す） */
  viewer: unknown;
}
