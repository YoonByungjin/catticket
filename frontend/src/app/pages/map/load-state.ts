/** API の結果の状態（02 の 3.6: 読み込み中・エラー。空は中身で判断する） */
export type LoadState<T> =
  | { readonly status: 'loading' }
  | { readonly status: 'error' }
  | { readonly status: 'ok'; readonly data: T };
