/**
 * Google の公式の bootstrap loader（Dynamic Library Import）をコードに移したもの（ADR 0018 決定3）。
 * 元: https://developers.google.com/maps/documentation/javascript/load-maps-js-api
 * 公式の1行のスクリプトと同じ動き。ただし2回目の呼び出しで設定（キーを含む）を console に出す部分は除いた
 * （キーの値をログに出さない。ADR 0018 決定3 の 3.）。
 */

/** bootstrap loader の設定。名前は公式のとおり（`key`・`v`・`language`） */
export interface GoogleMapsBootstrapConfig {
  readonly key: string;
  readonly v: string;
  readonly language: string;
}

type ImportLibrary = (name: string, ...rest: unknown[]) => Promise<unknown>;

/** bootstrap loader が window.google.maps に置くもの */
interface BootstrapMapsNamespace {
  importLibrary?: ImportLibrary;
  __ib__?: () => void;
}

export interface BootstrapWindow {
  google?: { maps?: BootstrapMapsNamespace };
}

const API_NAME = 'The Google Maps JavaScript API';

/**
 * window.google.maps.importLibrary を用意する。最初の importLibrary の呼び出しで Google のスクリプトを読み込む。
 * すでに用意されていれば何もせず false を返す（公式: bootstrap loader は1回だけ）。
 */
export function installGoogleMapsBootstrap(
  win: BootstrapWindow,
  doc: Document,
  config: GoogleMapsBootstrapConfig,
): boolean {
  const google = win.google ?? (win.google = {});
  const maps = google.maps ?? (google.maps = {});
  if (maps.importLibrary) {
    return false;
  }

  const libraries = new Set<string>();
  const params = new URLSearchParams();
  let loading: Promise<void> | undefined;

  const load = (): Promise<void> =>
    (loading ??= new Promise<void>((resolve, reject) => {
      const script = doc.createElement('script');
      params.set('libraries', [...libraries].join(','));
      for (const [name, value] of Object.entries(config)) {
        // 公式と同じく camelCase の名前を snake_case にする
        params.set(
          name.replace(/[A-Z]/g, (c) => '_' + c.toLowerCase()),
          String(value),
        );
      }
      params.set('callback', 'google.maps.__ib__');
      script.src = 'https://maps.googleapis.com/maps/api/js?' + params.toString();
      maps.__ib__ = resolve;
      script.onerror = () => {
        // 公式と同じく、失敗したら次の呼び出しで読み込み直せるようにする
        loading = undefined;
        reject(new Error(API_NAME + ' could not load.'));
      };
      script.nonce = doc.querySelector<HTMLScriptElement>('script[nonce]')?.nonce || '';
      doc.head.append(script);
    }));

  // 読み込みが終わると Google のスクリプトが maps.importLibrary を本物に置き換えるので、then の中で読み直す
  maps.importLibrary = (name, ...rest) => {
    libraries.add(name);
    return load().then(() => (maps.importLibrary as ImportLibrary)(name, ...rest));
  };
  return true;
}
