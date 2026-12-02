import { Resource } from '@angular/core';

/** API の結果の状態（02 の 3.6: 読み込み中・エラー。空は中身で判断する） */
export type LoadState<T> =
  | { readonly status: 'loading' }
  | { readonly status: 'error' }
  | { readonly status: 'ok'; readonly data: T };

/** rxResource の状態を LoadState にする（読み直しの間も読み込み中として出す） */
export function resourceState<T>(resource: Resource<T | undefined>): LoadState<T> {
  if (resource.isLoading()) {
    return { status: 'loading' };
  }
  if (resource.status() === 'error') {
    return { status: 'error' };
  }
  const value = resource.hasValue() ? resource.value() : undefined;
  return value === undefined ? { status: 'loading' } : { status: 'ok', data: value };
}
