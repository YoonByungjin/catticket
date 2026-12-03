import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { VenueSurroundingsResponse } from '../../../api/surrounding/surrounding.types';
import { Page, PerformanceSummary } from '../../../core/api/api.types';
import { TranslatePipe } from '../../../core/i18n/translate.pipe';
import { LocalizedTextView } from '../../../shared/localized-text/localized-text';
import { LockerList, StationList } from '../../../shared/surroundings/surrounding-lists';
import { LoadState } from '../load-state';
import { ResultList } from '../result-list/result-list';

/**
 * SC-01 の会場の情報（印を選んだとき。02 の SC-01、F-01 ③・F-05・F-06）。
 * PC 表示は左のパネルに重ねて、スマホ表示は下のシートに出す。
 * 並び: 会場名・住所 → その会場の公演（API-01。「近くを見る」の間は API-05）→ 周辺の駅 → コインロッカー。
 */
@Component({
  selector: 'app-venue-info',
  imports: [
    MatButtonModule,
    TranslatePipe,
    LocalizedTextView,
    StationList,
    LockerList,
    ResultList,
  ],
  templateUrl: './venue-info.html',
  styleUrl: './venue-info.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class VenueInfo {
  readonly state = input.required<LoadState<VenueSurroundingsResponse>>();
  /**
   * その会場の公演。null なら出さない。ふだんはいまの検索条件に合うもの（API-01）、
   * 「近くを見る」の間は API-05 のその会場の performances（02 の SC-01、M-24）
   */
  readonly performances = input<LoadState<Page<PerformanceSummary>> | null>(null);
  /** その会場の公演のページ送りを出すか（API-05 の公演はページがないので false） */
  readonly performancesPaged = input(true);
  /** その会場の公演の件数の行の文言（「近くを見る」の間は「公演 N件」。02 の SC-01、M-32） */
  readonly performancesCountKey = input<'search.resultCount' | 'venue.performanceCount'>(
    'search.resultCount',
  );
  /** その会場の公演のページ送り */
  readonly performancesPage = output<number>();
  /** その会場の公演のエラーのときの「もう一度読み込む」 */
  readonly retryPerformances = output<void>();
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
