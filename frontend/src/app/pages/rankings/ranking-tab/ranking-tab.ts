import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { LanguageService } from '../../../core/i18n/language.service';
import { TranslatePipe } from '../../../core/i18n/translate.pipe';
import { DateRange } from '../../../shared/date-range/date-range';
import { PerformanceCard } from '../../../shared/performance-card/performance-card';
import { RankingService } from '../ranking.service';
import { RankingGenre, RankingPeriod, RankingResponse } from '../ranking.types';

/** 一覧の状態（02 の 3.6・SC-03） */
export type RankingViewState = 'loading' | 'error' | 'empty' | 'ready';

/**
 * SC-03 の「人気順位」のタブの中身（F-29。02 の SC-03、07 の 4.6）。
 * 期間・ジャンルの選択は親が持ち、この部品は集計期間と一覧を出す。
 */
@Component({
  selector: 'app-ranking-tab',
  imports: [MatButtonModule, TranslatePipe, DateRange, PerformanceCard],
  templateUrl: './ranking-tab.html',
  styleUrl: './ranking-tab.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RankingTab {
  private readonly language = inject(LanguageService);
  private readonly rankingService = inject(RankingService);

  readonly period = input.required<RankingPeriod>();
  readonly genre = input.required<RankingGenre>();

  /** API-20。期間・ジャンル・言語が変わるたびに取り直す（集計期間もそれに合わせて変わる。02 の SC-03） */
  protected readonly ranking = rxResource({
    params: () => ({ period: this.period(), genre: this.genre(), lang: this.language.lang() }),
    stream: ({ params }) => this.rankingService.getRanking(params),
  });

  private readonly response = computed<RankingResponse | undefined>(() =>
    this.ranking.hasValue() ? this.ranking.value() : undefined,
  );

  protected readonly state = computed<RankingViewState>(() => {
    if (this.ranking.isLoading()) {
      return 'loading';
    }
    if (this.ranking.status() === 'error') {
      return 'error';
    }
    return (this.response()?.items.length ?? 0) > 0 ? 'ready' : 'empty';
  });

  protected readonly items = computed(() => this.response()?.items ?? []);

  /** 表示している順位の集計期間（F-29 ④）。表示できる期間がない・読み込み中・エラーのときは null */
  protected readonly aggregationPeriod = computed(() => {
    const state = this.state();
    return state === 'ready' || state === 'empty' ? (this.response()?.period ?? null) : null;
  });

  protected reload(): void {
    this.ranking.reload();
  }
}
