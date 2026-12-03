import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Page, PerformanceSummary } from '../../core/api/api.types';
import { Lang } from '../../core/i18n/messages';
import {
  MarkersResponse,
  PerformanceDetail,
  PerformanceFilter,
  VenueCandidatesResponse,
} from './performance.types';

/** 1ページの件数（02 の SC-01: 20件ずつ） */
export const SEARCH_PAGE_SIZE = 20;

/**
 * 検索の条件をクエリにする（03 の 4.1・7.1）。値のない条件は送らない。
 * 複数の値は同じ名前を繰り返す（district=..&district=..）。
 */
export function filterParams(filter: PerformanceFilter, lang: Lang): HttpParams {
  let params = new HttpParams().set('lang', lang);
  if (filter.from) {
    params = params.set('from', filter.from);
  }
  if (filter.to) {
    params = params.set('to', filter.to);
  }
  for (const district of filter.districts ?? []) {
    params = params.append('district', district);
  }
  if (filter.bounds) {
    const b = filter.bounds;
    params = params
      .set('swLat', String(b.swLat))
      .set('swLng', String(b.swLng))
      .set('neLat', String(b.neLat))
      .set('neLng', String(b.neLng));
  }
  if (filter.venueId) {
    params = params.set('venueId', filter.venueId);
  }
  for (const genre of filter.genres ?? []) {
    params = params.append('genre', genre);
  }
  for (const status of filter.statuses ?? []) {
    params = params.append('status', status);
  }
  // 空白だけのキーワードは送らない（0 文字は指定なし。03 の API-01）
  const keyword = filter.keyword?.trim();
  if (keyword) {
    params = params.set('keyword', keyword);
  }
  return params;
}

/** 公演・会場の API（03 の 8.1） */
@Injectable({ providedIn: 'root' })
export class PerformanceService {
  private readonly http = inject(HttpClient);

  /** API-01（公演の検索）。並び順は公演開始日の早い順（P-15） */
  search(
    filter: PerformanceFilter,
    page: number,
    lang: Lang,
  ): Observable<Page<PerformanceSummary>> {
    const params = filterParams(filter, lang)
      .set('page', String(page))
      .set('size', String(SEARCH_PAGE_SIZE));
    return this.http.get<Page<PerformanceSummary>>('/api/performances', { params });
  }

  /**
   * API-02（地図の印）。API-01 と同じ条件（ページなし）。
   * 条件がないときは公開中のすべての公演の会場（02 の SC-01）。
   */
  markers(lang: Lang, filter: PerformanceFilter = {}): Observable<MarkersResponse> {
    return this.http.get<MarkersResponse>('/api/performances/markers', {
      params: filterParams(filter, lang),
    });
  }

  /** API-03（公演詳細）。ない・非表示は 404 PERFORMANCE_NOT_FOUND（画面は SC-99） */
  detail(performanceId: string, lang: Lang): Observable<PerformanceDetail> {
    const params = new HttpParams().set('lang', lang);
    return this.http.get<PerformanceDetail>(
      `/api/performances/${encodeURIComponent(performanceId)}`,
      { params },
    );
  }

  /** API-06（会場の候補。最大 20 件）。keyword は前後の空白を除いて 1〜50 文字 */
  venues(keyword: string, lang: Lang): Observable<VenueCandidatesResponse> {
    const params = new HttpParams().set('keyword', keyword.trim()).set('lang', lang);
    return this.http.get<VenueCandidatesResponse>('/api/venues', { params });
  }
}
