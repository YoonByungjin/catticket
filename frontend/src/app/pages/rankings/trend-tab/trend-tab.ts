import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { isGenreCode } from '../../../core/code/genre';
import { LanguageService } from '../../../core/i18n/language.service';
import { MessageKey } from '../../../core/i18n/messages';
import { TranslatePipe } from '../../../core/i18n/translate.pipe';
import { DateRange } from '../../../shared/date-range/date-range';
import { RankingService } from '../ranking.service';
import { GenreTrendBasis, GenreTrendItem, GenreTrendResponse } from '../ranking.types';

export type TrendViewState = 'loading' | 'error' | 'empty' | 'ready';

/** 1行（ジャンル1つ）の表示（07 の 4.7） */
interface TrendRow {
  genre: string;
  label: string;
  share: string;
  /** 棒の幅（%）。share が 0 以下のときは棒を描かないので null */
  barWidth: number | null;
}

/**
 * SC-03 の「ジャンル別トレンド」のタブの中身（F-34。02 の SC-03、03 の API-22、07 の 4.7）。
 * 期間・ジャンルの選択は出さない（API-22 は条件を受け取らない）。横棒は CSS で描く（グラフのライブラリを使わない）。
 */
@Component({
  selector: 'app-trend-tab',
  imports: [MatButtonModule, TranslatePipe, DateRange],
  templateUrl: './trend-tab.html',
  styleUrl: './trend-tab.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TrendTab {
  private readonly language = inject(LanguageService);
  private readonly rankingService = inject(RankingService);

  /** API-22。外部データの文を返さないので、言語が変わっても取り直さない */
  protected readonly trend = rxResource({
    stream: () => this.rankingService.getGenreTrends(),
  });

  private readonly response = computed<GenreTrendResponse | undefined>(() =>
    this.trend.hasValue() ? this.trend.value() : undefined,
  );

  protected readonly state = computed<TrendViewState>(() => {
    if (this.trend.isLoading()) {
      return 'loading';
    }
    if (this.trend.status() === 'error') {
      return 'error';
    }
    const response = this.response();
    return response?.period && response.items.length > 0 ? 'ready' : 'empty';
  });

  /** 基準の表示と集計期間。period が null のときは出さない（07 の 4.7 の「空」） */
  protected readonly meta = computed(() => {
    const state = this.state();
    const response = this.response();
    if ((state !== 'ready' && state !== 'empty') || !response?.period) {
      return null;
    }
    return { period: response.period, basis: response.basis };
  });

  protected readonly rows = computed<TrendRow[]>(() =>
    (this.response()?.items ?? []).map((item) => this.toRow(item)),
  );

  protected basisKey(basis: GenreTrendBasis): MessageKey {
    return `rankings.trend.basis.${basis}`;
  }

  protected reload(): void {
    this.trend.reload();
  }

  private toRow(item: GenreTrendItem): TrendRow {
    return {
      genre: item.genre,
      // 辞書にないコードはコードをそのまま出す（公演のカードと同じ）
      label: isGenreCode(item.genre) ? this.language.t(`genre.${item.genre}`) : item.genre,
      // API の値は丸め済み。小数第1位まで出すだけで丸め直さない（07 の 4.7）
      share: this.language.t('rankings.trend.share', { share: item.share.toFixed(1) }),
      barWidth: item.share > 0 ? Math.min(item.share, 100) : null,
    };
  }
}
