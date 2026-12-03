import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatPaginatorIntl, MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { Page, PerformanceSummary } from '../../../core/api/api.types';
import { MessageKey } from '../../../core/i18n/messages';
import { TranslatePipe } from '../../../core/i18n/translate.pipe';
import { PerformanceCard } from '../../../shared/performance-card/performance-card';
import { SEARCH_PAGE_SIZE } from '../../../api/performance/performance.service';
import { LoadState } from '../load-state';
import { LocalizedPaginatorIntl } from '../localized-intl';

/**
 * SC-01 の検索結果の一覧（02 の SC-01、F-02・F-30・F-31）: 件数、公演のカード（評価つき）、ページ送り（20件ずつ）。
 * 状態は 02 の 3.6（読み込み中はスケルトン、空は SC-01 の文言、エラーは「もう一度読み込む」）。
 * 会場の情報の「その会場の公演」でも使う。
 */
@Component({
  selector: 'app-result-list',
  imports: [MatButtonModule, MatPaginatorModule, TranslatePipe, PerformanceCard],
  providers: [{ provide: MatPaginatorIntl, useClass: LocalizedPaginatorIntl }],
  template: `
    @switch (state().status) {
      @case ('loading') {
        <div class="ct-results__list" aria-busy="true">
          @for (n of skeletons; track n) {
            <div class="ct-results__skeleton"></div>
          }
        </div>
      }
      @case ('error') {
        <div class="ct-results__message">
          <p>{{ 'state.loadFailed' | translate }}</p>
          <button mat-stroked-button type="button" (click)="retry.emit()">
            {{ 'state.reload' | translate }}
          </button>
        </div>
      }
      @case ('ok') {
        @let data = page()!;
        <p class="ct-results__count" role="status">
          {{ countKey() | translate: { count: data.totalElements } }}
        </p>
        @if (data.items.length === 0) {
          <div class="ct-results__message">
            <p>{{ 'search.empty' | translate }}</p>
          </div>
        } @else {
          <ul class="ct-results__list">
            @for (item of data.items; track item.performanceId) {
              <li><app-performance-card [performance]="item" [showRating]="true" /></li>
            }
          </ul>
        }
        @if (paged() && data.totalElements > pageSize) {
          <mat-paginator
            class="ct-results__paginator"
            [length]="data.totalElements"
            [pageIndex]="data.page"
            [pageSize]="pageSize"
            [hidePageSize]="true"
            (page)="onPage($event)"
          />
        }
      }
    }
  `,
  styles: `
    :host {
      display: block;
    }

    .ct-results__count {
      margin: 0 0 12px;
      font: var(--mat-sys-title-small);
    }

    .ct-results__list {
      display: flex;
      flex-direction: column;
      gap: 12px;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    // 07 の 4.3: カードと同じ形の灰色の枠を3つ。動きは付けない
    .ct-results__skeleton {
      height: 122px;
      border-radius: var(--mat-sys-corner-medium);
      background: var(--ct-placeholder);
    }

    // 07 の 4.3: 一覧の場所の中央に
    .ct-results__message {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 16px;
      padding: 32px 0;
      color: var(--mat-sys-on-surface-variant);
      font: var(--mat-sys-body-medium);
      text-align: center;

      p {
        margin: 0;
      }
    }

    .ct-results__paginator {
      margin-top: 8px;
      background: transparent;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ResultList {
  readonly state = input.required<LoadState<Page<PerformanceSummary>>>();
  /** ページ送りを出すか。ページのない一覧（「近くを見る」の間の会場の公演。API-05）は false で全件を出す */
  readonly paged = input(true);
  /**
   * 件数の行の文言。ふだんは「検索結果 N件」、「近くを見る」の間の会場の公演（API-05）は
   * 検索ではないので「公演 N件」（02 の SC-01、M-32）
   */
  readonly countKey = input<Extract<MessageKey, 'search.resultCount' | 'venue.performanceCount'>>(
    'search.resultCount',
  );
  /** ページ送り（0 から） */
  readonly pageChange = output<number>();
  /** エラーのときの「もう一度読み込む」 */
  readonly retry = output<void>();

  protected readonly pageSize = SEARCH_PAGE_SIZE;
  protected readonly skeletons = [1, 2, 3];

  protected readonly page = computed(() => {
    const state = this.state();
    return state.status === 'ok' ? state.data : null;
  });

  protected onPage(event: PageEvent): void {
    this.pageChange.emit(event.pageIndex);
  }
}
