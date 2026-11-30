import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { MapConfigResponse } from './map-config.types';

/**
 * API-07（地図のキー。ADR 0018）。SC-01 で地図を出すときだけ呼ぶ（呼ぶのは MapLoaderService）。
 * 受け取ったキーはログに出さない。
 */
@Injectable({ providedIn: 'root' })
export class MapConfigService {
  private readonly http = inject(HttpClient);

  get(): Observable<MapConfigResponse> {
    return this.http.get<MapConfigResponse>('/api/map-config');
  }
}
