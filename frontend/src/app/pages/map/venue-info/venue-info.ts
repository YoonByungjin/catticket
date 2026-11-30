import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { VenueSurroundingsResponse } from '../../../api/surrounding/surrounding.types';
import { TranslatePipe } from '../../../core/i18n/translate.pipe';
import { LocalizedTextView } from '../../../shared/localized-text/localized-text';
import { LoadState } from '../load-state';

/**
 * SC-01 の会場の情報（印を選んだとき。02 の SC-01、F-01 ③・F-05・F-06）。
 * PC 表示は左のパネルに、スマホ表示は下のシートに出す。
 * その会場の公演のカード（API-01）は第2段階で足す。
 */
@Component({
  selector: 'app-venue-info',
  imports: [MatButtonModule, MatIconModule, TranslatePipe, LocalizedTextView],
  templateUrl: './venue-info.html',
  styleUrl: './venue-info.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class VenueInfo {
  readonly state = input.required<LoadState<VenueSurroundingsResponse>>();
  /** 「戻る」（PC 表示は一覧に、スマホ表示はシートを閉じて地図に戻る） */
  readonly back = output<void>();
  /** エラーのときの「もう一度読み込む」 */
  readonly retry = output<void>();

  /** 読み込めたときの中身 */
  protected readonly data = computed(() => {
    const state = this.state();
    return state.status === 'ok' ? state.data : null;
  });
}
