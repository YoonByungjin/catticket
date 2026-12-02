import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { MatTabsModule } from '@angular/material/tabs';
import { ActivatedRoute, Router } from '@angular/router';
import { ALL_GENRES, isGenreCode } from '../../core/code/genre';
import { TranslatePipe } from '../../core/i18n/translate.pipe';
import { RankingFilters } from './ranking-filters/ranking-filters';
import { RankingTab } from './ranking-tab/ranking-tab';
import { RisingTab } from './rising-tab/rising-tab';
import { TrendTab } from './trend-tab/trend-tab';
import { RankingGenre, RankingPeriod, isRankingPeriod } from './ranking.types';

/** URL の tab の値（02 の SC-03）。並びはタブの並び */
export const RANKINGS_TABS = ['ranking', 'rising', 'trend'] as const;

export type RankingsTab = (typeof RANKINGS_TABS)[number];

/** URL に tab がない・知らない値のときのタブ（02 の SC-03） */
export const DEFAULT_RANKINGS_TAB: RankingsTab = 'ranking';

/** URL に期間がないときの期間（試作 SC-03 の選択の状態に合わせる） */
export const DEFAULT_RANKING_PERIOD: RankingPeriod = 'weekly';

export function isRankingsTab(value: unknown): value is RankingsTab {
  return (RANKINGS_TABS as readonly unknown[]).includes(value);
}

/**
 * SC-03 人気・トレンド（02 の SC-03、07 の 3.・4.6・4.7）。
 * 「人気順位」（F-29）・「人気急上昇」（F-33）・「ジャンル別トレンド」（F-34）のタブ。
 * タブ・期間・ジャンルは URL のクエリ（tab・period・genre）に持ち、ルートの入力として受け取る
 * （withComponentInputBinding）。知らない値は既定の値として扱う。
 * 各タブの中身は選ばれたときに作る（matTabContent）ので、API は表示しているタブの分だけ呼ぶ。
 */
@Component({
  selector: 'app-rankings-page',
  imports: [MatTabsModule, TranslatePipe, RankingFilters, RankingTab, RisingTab, TrendTab],
  templateUrl: './rankings-page.html',
  styleUrl: './rankings-page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RankingsPage {
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  /** URL のクエリ tab・period・genre の生の値（ルートの入力。知らない値は selected* で既定にする） */
  readonly tab = input<string>();
  readonly period = input<string>();
  readonly genre = input<string>();

  protected readonly selectedTab = computed<RankingsTab>(() => {
    const value = this.tab();
    return isRankingsTab(value) ? value : DEFAULT_RANKINGS_TAB;
  });
  protected readonly selectedTabIndex = computed(() => RANKINGS_TABS.indexOf(this.selectedTab()));

  protected readonly selectedPeriod = computed<RankingPeriod>(() => {
    const value = this.period();
    return isRankingPeriod(value) ? value : DEFAULT_RANKING_PERIOD;
  });
  protected readonly selectedGenre = computed<RankingGenre>(() => {
    const value = this.genre();
    return isGenreCode(value) ? value : ALL_GENRES;
  });

  /**
   * タブを選んだとき。mat-tab-group は URL から選択を変えたときにも通知するので、
   * いまのタブと同じなら移動しない（戻るボタンなどで履歴が増えないように）
   */
  protected selectTabIndex(index: number): void {
    const tab = RANKINGS_TABS[index];
    if (tab && tab !== this.selectedTab()) {
      this.updateQuery(tab, this.selectedPeriod(), this.selectedGenre());
    }
  }

  protected selectPeriod(period: RankingPeriod): void {
    this.updateQuery(this.selectedTab(), period, this.selectedGenre());
  }

  protected selectGenre(genre: RankingGenre): void {
    this.updateQuery(this.selectedTab(), this.selectedPeriod(), genre);
  }

  /** URL のクエリはいつも tab・period・genre の3つ。トレンドのタブでも period・genre を残す（02 の SC-03） */
  private updateQuery(tab: RankingsTab, period: RankingPeriod, genre: RankingGenre): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { tab, period, genre },
    });
  }
}
