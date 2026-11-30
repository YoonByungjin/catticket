import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { MapConfigService } from '../../api/map-config/map-config.service';
import { LanguageService } from '../i18n/language.service';
import { GoogleMapsApi } from './google-maps-api';

/**
 * 地図の読み込みの状態。
 * - idle: まだ読み込んでいない
 * - loading: API-07・Google の読み込み中（地図の領域は灰色の枠。02 の SC-01）
 * - ready: `<google-map>` を表示できる
 * - unavailable: 地図を表示できない（02 の 6.1。原因は分けない。Issue #48 の M-3）
 */
export type MapLoadState = 'idle' | 'loading' | 'ready' | 'unavailable';

/**
 * SC-01 の地図の読み込み（ADR 0018 決定3）。
 * root のサービスなので、結果はページを開いている間だけ覚え、SC-01 に戻ったときに API-07 を呼び直さない。
 */
@Injectable({ providedIn: 'root' })
export class MapLoaderService {
  private readonly mapConfig = inject(MapConfigService);
  private readonly googleMaps = inject(GoogleMapsApi);
  private readonly language = inject(LanguageService);

  private readonly current = signal<MapLoadState>('idle');
  readonly state = this.current.asReadonly();

  /** SC-01 で地図を出すときに呼ぶ。2回目以降は何もしない */
  async ensureLoaded(): Promise<void> {
    if (this.current() !== 'idle') {
      return;
    }
    this.current.set('loading');
    try {
      const { apiKey } = await firstValueFrom(this.mapConfig.get());
      if (!apiKey) {
        this.current.set('unavailable');
        return;
      }
      // キーの誤り・リファラーの不一致は、読み込みの後（地図を出した後も）に gm_authFailure で届く
      this.googleMaps.onAuthFailure(() => this.current.set('unavailable'));
      // 地図の言語は読み込みのときにだけ決まる（ADR 0006 決定3）
      await this.googleMaps.load(apiKey, this.language.lang());
      if (this.current() === 'loading') {
        this.current.set('ready');
      }
    } catch {
      // API-07 の失敗（ネットワーク・5xx）、importLibrary の失敗。どれも 02 の 6.1 の表示
      this.current.set('unavailable');
    }
  }
}
