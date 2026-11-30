import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Lang } from '../../core/i18n/messages';
import { MarkersResponse } from './performance.types';

/** 公演・会場の API（03 の 8.1） */
@Injectable({ providedIn: 'root' })
export class PerformanceService {
  private readonly http = inject(HttpClient);

  /**
   * API-02（地図の印）。検索の条件（03 の 4.1）は第2段階の検索で足す。
   * 条件がないときは公開中のすべての公演の会場（02 の SC-01）。
   */
  markers(lang: Lang): Observable<MarkersResponse> {
    const params = new HttpParams().set('lang', lang);
    return this.http.get<MarkersResponse>('/api/performances/markers', { params });
  }
}
