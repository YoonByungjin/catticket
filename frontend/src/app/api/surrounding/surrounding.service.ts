import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Lang } from '../../core/i18n/messages';
import { VenueSurroundingsResponse } from './surrounding.types';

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
}
