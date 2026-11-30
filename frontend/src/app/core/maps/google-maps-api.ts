/// <reference types="google.maps" />
import { DOCUMENT, Injectable, inject } from '@angular/core';
import { Lang } from '../i18n/messages';
import { BootstrapWindow, installGoogleMapsBootstrap } from './bootstrap-loader';

interface AuthFailureWindow {
  gm_authFailure?: () => void;
}

/**
 * Google の地図の API の読み込み。単体テストでは偽物に差し替え、Google へ通信しない（ADR 0018 決定4）。
 */
@Injectable({ providedIn: 'root', useFactory: () => new BrowserGoogleMapsApi() })
export abstract class GoogleMapsApi {
  /** bootstrap loader を1回だけ実行し、importLibrary("maps") が終わるまで待つ */
  abstract load(apiKey: string, language: Lang): Promise<void>;
  /** Google の認証の失敗（グローバル関数 gm_authFailure）を受け取る */
  abstract onAuthFailure(callback: () => void): void;
}

/** ブラウザで本物の Google の API を読み込む */
@Injectable()
export class BrowserGoogleMapsApi extends GoogleMapsApi {
  private readonly doc = inject(DOCUMENT);
  private loading?: Promise<void>;

  load(apiKey: string, language: Lang): Promise<void> {
    return (this.loading ??= this.doLoad(apiKey, language));
  }

  private async doLoad(apiKey: string, language: Lang): Promise<void> {
    const win = this.doc.defaultView as (Window & BootstrapWindow) | null;
    if (!win) {
      throw new Error('No window');
    }
    // v は @angular/google-maps の README の例と同じ weekly。language は表示言語（ADR 0006 決定3）
    installGoogleMapsBootstrap(win, this.doc, { key: apiKey, v: 'weekly', language });
    // 印の位置・大きさ（Point・Size）は core にあるので一緒に待つ
    await Promise.all([google.maps.importLibrary('maps'), google.maps.importLibrary('core')]);
  }

  onAuthFailure(callback: () => void): void {
    const win = this.doc.defaultView as (Window & AuthFailureWindow) | null;
    if (!win) {
      return;
    }
    const previous = win.gm_authFailure;
    win.gm_authFailure = () => {
      previous?.();
      callback();
    };
  }
}
