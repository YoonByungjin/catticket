import { Period, PerformanceSummary } from '../../core/api/api.types';
import { ALL_GENRES, GenreCode } from '../../core/code/genre';
import { Lang } from '../../core/i18n/messages';

/** 期間の種類のクエリの値（03 の API-20 の period） */
export type RankingPeriod = 'daily' | 'weekly' | 'monthly';

export const RANKING_PERIODS: readonly RankingPeriod[] = ['daily', 'weekly', 'monthly'];

export function isRankingPeriod(value: unknown): value is RankingPeriod {
  return value === 'daily' || value === 'weekly' || value === 'monthly';
}

/** ジャンルのクエリの値（`ALL` またはジャンルのコード） */
export type RankingGenre = typeof ALL_GENRES | GenreCode;

/** API-20 GET /api/rankings のクエリ */
export interface RankingQuery {
  period: RankingPeriod;
  genre: RankingGenre;
  lang: Lang;
}

/** API-20 のレスポンス（03 の 8.4） */
export interface RankingResponse {
  periodType: 'DAILY' | 'WEEKLY' | 'MONTHLY';
  genre: string;
  /** 表示する期間の集計期間。表示できる期間がないとき null（03 の 4.9） */
  period: Period | null;
  /** 最大 10。rank の順 */
  items: RankingItem[];
}

export interface RankingItem {
  /** 表示できない公演を除いて振り直した順位（1〜10。03 の 9.1） */
  rank: number;
  performance: PerformanceSummary;
}

/** API-21 の availability（03 の 9.3 D-06）。画面はこの値だけで表示を決める */
export type RisingAvailability = 'AVAILABLE' | 'NO_RISE' | 'NO_PREVIOUS_RANKING' | 'NO_RANKING';

/** API-21 の items[].movement（03 の 8.4） */
export type RisingMovement = 'NEW' | 'UP' | 'NONE';

/** API-21 GET /api/rankings/rising のレスポンス（03 の 8.4・9.3） */
export interface RisingResponse {
  periodType: 'DAILY' | 'WEEKLY' | 'MONTHLY';
  genre: string;
  availability: RisingAvailability;
  /** 現在の期間の集計期間。NO_RANKING のとき null */
  currentPeriod: Period | null;
  /** 比べる直前の期間の集計期間。NO_RANKING のとき null（NO_PREVIOUS_RANKING でも値がある。P-17） */
  previousPeriod: Period | null;
  /** AVAILABLE・NO_RISE のときだけ要素がありうる（最大 10。並び順は API が決める） */
  items: RisingItem[];
}

export interface RisingItem {
  /** 現在の期間の振り直した順位（1〜10） */
  rank: number;
  movement: RisingMovement;
  /** 上昇幅（1 以上）。NEW・NONE のとき null */
  rise: number | null;
  performance: PerformanceSummary;
}

/** API-22 の basis（R-50。02 の SC-03 の「ソウル基準」「全国基準」） */
export type GenreTrendBasis = 'SEOUL' | 'NATIONAL';

/** API-22 GET /api/genre-trends のレスポンス（03 の 8.4） */
export interface GenreTrendResponse {
  /** 集計期間（直近 30 日）。データがなければ null */
  period: Period | null;
  /** period が null なら null */
  basis: GenreTrendBasis | null;
  /** 割合の大きい順 → ジャンルのコードの順（画面で並べ替えない。07 の 4.7） */
  items: GenreTrendItem[];
}

export interface GenreTrendItem {
  /** ジャンルのコード */
  genre: string;
  bookingCount: number;
  /** 割合（%、小数第1位に丸めた値） */
  share: number;
}
