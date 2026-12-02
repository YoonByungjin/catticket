import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Lang } from '../../core/i18n/messages';
import { NearbyResponse, VenueSurroundingsResponse } from './surrounding.types';

/** 周辺の API（03 の 8.2） */
@Injectable({ providedIn: 'root' })
export class SurroundingService {
  private readonly http = inject(HttpClient);

  /** API-04（会場から 500m 以内の駅・コインロッカー） */
  venueSurroundings(venueId: string, lang: Lang): Observable<VenueSurroundingsResponse> {
    const params = new HttpParams().set('lang', lang);
    return this.http.get<VenueSurroundingsResponse>(
      `/api/venues/${encodeURIComponent(venueId)}/surroundings`,
      { params },
    );
  }

  /**
   * API-05（現在地から 500m 以内の公開中の公演（会場ごと）・駅・コインロッカー）。
   * ソウルの外の座標でもエラーにならず、空の結果になる（03 の 4.5）。
   */
  nearby(lat: number, lng: number, lang: Lang): Observable<NearbyResponse> {
    const params = new HttpParams()
      .set('lat', String(lat))
      .set('lng', String(lng))
      .set('lang', lang);
    return this.http.get<NearbyResponse>('/api/surroundings', { params });
  }
}
