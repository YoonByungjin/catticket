import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  inject,
  input,
  output,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatTabsModule } from '@angular/material/tabs';
import { NearbyResponse } from '../../../api/surrounding/surrounding.types';
import { TranslatePipe } from '../../../core/i18n/translate.pipe';
import { LocalizedTextView } from '../../../shared/localized-text/localized-text';
import { PerformanceCard } from '../../../shared/performance-card/performance-card';
import { LockerList, StationList } from '../../../shared/surroundings/surrounding-lists';

/**
 * 「近くを見る」の状態（02 の SC-01、F-07）。
 * - locating: 端末の位置を取っている / loading: API-05 を読んでいる
 * - denied: 位置情報が許可されない・取れない（F-07 ⑥⑦）
 */
export type NearbyState =
  | { readonly status: 'locating' }
  | { readonly status: 'loading' }
  | { readonly status: 'denied' }
  | { readonly status: 'error' }
  | { readonly status: 'ok'; readonly data: NearbyResponse };

/**
 * SC-01 の「近くを見る」の一覧（02 の SC-01、F-07）: 「公演 / 駅 / コインロッカー」のタブ（07 の 3.）と
 * 「検索に戻る」。公演は会場ごと（API-05 の venues。距離の近い順）に、会場名・距離とその会場の公演のカード。
 */
@Component({
  selector: 'app-nearby-list',
  imports: [
    MatButtonModule,
    MatTabsModule,
    TranslatePipe,
    LocalizedTextView,
    PerformanceCard,
    StationList,
    LockerList,
  ],
  template: `
    <section
      class="ct-nearby"
      [attr.aria-busy]="state().status === 'locating' || state().status === 'loading'"
    >
      <button mat-button type="button" class="ct-nearby__back" (click)="back.emit()">
        {{ 'nearby.back' | translate }}
      </button>

      @switch (state().status) {
        @case ('denied') {
          <p class="ct-nearby__message" role="alert">{{ 'nearby.denied' | translate }}</p>
        }
        @case ('error') {
          <div class="ct-nearby__message">
            <p>{{ 'state.loadFailed' | translate }}</p>
            <button mat-stroked-button type="button" (click)="retry.emit()">
              {{ 'state.reload' | translate }}
            </button>
          </div>
        }
        @case ('ok') {
          @let d = data()!;
          <mat-tab-group mat-stretch-tabs="true" class="ct-nearby__tabs">
            <mat-tab [label]="'nearby.tab.performances' | translate">
              @if (d.venues.length === 0) {
                <p class="ct-nearby__message">{{ 'nearby.noPerformances' | translate }}</p>
              } @else {
                @for (venue of d.venues; track venue.venueId) {
                  <section class="ct-nearby__venue">
                    <h3 class="ct-nearby__venue-name">
                      <app-localized-text [text]="venue.name" [withOriginal]="true" />
                      <span class="ct-nearby__distance">{{
                        'distance.meters' | translate: { meters: venue.distanceMeters }
                      }}</span>
                    </h3>
                    <ul class="ct-nearby__cards">
                      @for (item of venue.performances; track item.performanceId) {
                        <li><app-performance-card [performance]="item" [showRating]="true" /></li>
                      }
                    </ul>
                  </section>
                }
              }
            </mat-tab>
            <mat-tab [label]="'nearby.tab.stations' | translate">
              <app-station-list class="ct-nearby__panel" [stations]="d.stations" />
            </mat-tab>
            <mat-tab [label]="'nearby.tab.lockers' | translate">
              <app-locker-list class="ct-nearby__panel" [lockers]="d.lockers" />
            </mat-tab>
          </mat-tab-group>
        }
        @default {
          <!-- 07 の 4.3: 灰色の枠（動きは付けない） -->
          @for (n of skeletons; track n) {
            <div class="ct-nearby__skeleton"></div>
          }
        }
      }
    </section>
  `,
  styles: `
    :host {
      display: block;
    }

    .ct-nearby__back {
      margin-bottom: 8px;
    }

    .ct-nearby__message {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 16px;
      margin: 0;
      padding: 32px 0;
      color: var(--mat-sys-on-surface-variant);
      font: var(--mat-sys-body-medium);
      text-align: center;

      p {
        margin: 0;
      }
    }

    .ct-nearby__venue {
      padding-top: 16px;
    }

    .ct-nearby__venue-name {
      display: flex;
      gap: 8px;
      justify-content: space-between;
      margin: 0 0 8px;
      font: var(--mat-sys-title-small);
    }

    .ct-nearby__distance {
      flex: none;
      color: var(--mat-sys-on-surface-variant);
      font: var(--mat-sys-body-medium);
      font-variant-numeric: tabular-nums;
    }

    .ct-nearby__cards {
      display: flex;
      flex-direction: column;
      gap: 12px;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .ct-nearby__panel {
      padding-top: 8px;
    }

    .ct-nearby__skeleton {
      height: 122px;
      margin-bottom: 12px;
      border-radius: var(--mat-sys-corner-medium);
      background: var(--ct-placeholder);
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NearbyList {
  readonly state = input.required<NearbyState>();
  /** 「検索に戻る」 */
  readonly back = output<void>();
  /** API-05 のエラーのときの「もう一度読み込む」 */
  readonly retry = output<void>();

  protected readonly skeletons = [1, 2, 3];
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly data = computed(() => {
    const state = this.state();
    return state.status === 'ok' ? state.data : null;
  });

  /**
   * タブの最初のタブ「공연 / 公演」にフォーカスを移す（02 の SC-01、M-33: 会場の情報が閉じて一覧に戻ったとき）。
   * MatTabGroup.focusTab は今のフォーカスの位置と同じだと何もしないので、タブの要素を直接フォーカスする
   */
  focusFirstTab(): void {
    this.host.nativeElement.querySelector<HTMLElement>('[role="tab"]')?.focus();
  }
}
