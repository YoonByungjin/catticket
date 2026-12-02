import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { Rating } from '../../core/api/api.types';
import { TranslatePipe } from '../../core/i18n/translate.pipe';

/**
 * 評価の表示（F-30。02 の 3.7・SC-02、07 の 3.）: 「★4.3（12）」。0件は「まだレビューがありません」。
 * 星は mat-icon の star（FILL 1、色 tertiary）。星は飾りなので読み上げから外す。
 */
@Component({
  selector: 'app-rating',
  imports: [MatIconModule, TranslatePipe],
  template: `
    @if (average(); as avg) {
      <span class="ct-rating">
        <mat-icon class="ct-icon-filled ct-rating__star" aria-hidden="true">star</mat-icon>
        <span class="ct-rating__text">{{
          'rating.value' | translate: { average: avg, count: rating().count }
        }}</span>
      </span>
    } @else {
      <span class="ct-rating__none">{{ 'rating.none' | translate }}</span>
    }
  `,
  styles: `
    .ct-rating {
      display: inline-flex;
      align-items: center;
      gap: 2px;
      color: var(--mat-sys-tertiary);
      font: var(--mat-sys-body-medium);
      font-variant-numeric: tabular-nums;
    }

    .ct-rating__none {
      color: var(--mat-sys-on-surface-variant);
      font: var(--mat-sys-body-small);
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RatingView {
  readonly rating = input.required<Rating>();

  /** 平均は小数第1位まで（サーバーが丸めた値。P-03）。4 も「4.0」と出す。0件は null */
  protected readonly average = computed(() => {
    const { average, count } = this.rating();
    return count > 0 && average !== null ? average.toFixed(1) : null;
  });
}
