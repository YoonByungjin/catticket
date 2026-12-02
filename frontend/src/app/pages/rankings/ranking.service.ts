import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { GenreTrendResponse, RankingQuery, RankingResponse, RisingResponse } from './ranking.types';

/** 人気順位・トレンドの API（03 の 8.4） */
@Injectable({ providedIn: 'root' })
export class RankingService {
  private readonly http = inject(HttpClient);

  /** API-20 GET /api/rankings */
  getRanking(query: RankingQuery): Observable<RankingResponse> {
    return this.http.get<RankingResponse>('/api/rankings', { params: toParams(query) });
  }

  /** API-21 GET /api/rankings/rising（クエリは API-20 と同じ） */
  getRising(query: RankingQuery): Observable<RisingResponse> {
    return this.http.get<RisingResponse>('/api/rankings/rising', { params: toParams(query) });
  }

  /** API-22 GET /api/genre-trends（条件・lang を受け取らない） */
  getGenreTrends(): Observable<GenreTrendResponse> {
    return this.http.get<GenreTrendResponse>('/api/genre-trends');
  }
}

function toParams(query: RankingQuery): HttpParams {
  return new HttpParams()
    .set('period', query.period)
    .set('genre', query.genre)
    .set('lang', query.lang);
}
