import { Resource } from '@angular/core';
import { Page } from '../../core/api/api.types';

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

/**
 * 最後のページより後のページを読んだか（全件数は 1 件以上なのに、そのページが空）。
 * ページを見ている間に公演が減ったときなどに起きる。「条件に合う公演がありません」は件数と矛盾するので出さず、
 * 1 ページ目を読み直す（Issue #48 の M-28）。
 */
export function isPastLastPage<T>(state: LoadState<Page<T>>): boolean {
  return (
    state.status === 'ok' &&
    state.data.items.length === 0 &&
    state.data.totalElements > 0 &&
    state.data.page > 0
  );
}

/** ページのない一覧（API-05 の会場の公演など）を、一覧の部品が受け取る 1 ページの形にする */
export function singlePage<T>(items: T[]): Page<T> {
  return { items, page: 0, size: items.length, totalElements: items.length, totalPages: items.length === 0 ? 0 : 1 };
}
