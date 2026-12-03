import { DOCUMENT, Injectable, InjectionToken, inject } from '@angular/core';

/** 端末の位置の取得の口。テストで差し替えるためトークンにする（使えないブラウザは null） */
export const BROWSER_GEOLOCATION = new InjectionToken<Geolocation | null>('BROWSER_GEOLOCATION', {
  providedIn: 'root',
  factory: () => inject(DOCUMENT).defaultView?.navigator.geolocation ?? null,
});

/** 現在地 */
export interface CurrentPosition {
  lat: number;
  lng: number;
}

/**
 * 端末の位置（02 の SC-01「近くを見る」、F-07）。
 * 許可されない・取れない・使えないブラウザは、どれも失敗（reject）にする（画面の表示は同じ。F-07 ⑥⑦）。
 */
@Injectable({ providedIn: 'root' })
export class GeolocationService {
  private readonly geolocation = inject(BROWSER_GEOLOCATION);

  current(): Promise<CurrentPosition> {
    const geolocation = this.geolocation;
    if (!geolocation) {
      return Promise.reject(new Error('Geolocation is not available'));
    }
    return new Promise((resolve, reject) => {
      geolocation.getCurrentPosition(
        (position) =>
          resolve({ lat: position.coords.latitude, lng: position.coords.longitude }),
        (error) => reject(error),
        // 取れないまま待たせない。少し前の位置でも 500m の周辺には足りる
        { timeout: 10000, maximumAge: 60000 },
      );
    });
  }
}
