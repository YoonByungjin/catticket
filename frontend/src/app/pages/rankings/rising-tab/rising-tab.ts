import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { Period } from '../../../core/api/api.types';
import { LanguageService } from '../../../core/i18n/language.service';
import { TranslatePipe } from '../../../core/i18n/translate.pipe';
import { DateRange } from '../../../shared/date-range/date-range';
import { PerformanceCard } from '../../../shared/performance-card/performance-card';
import { RankingService } from '../ranking.service';
import { RankingGenre, RankingPeriod, RisingItem, RisingResponse } from '../ranking.types';

/**
 * 人気急上昇のタブの状態（02 の SC-03 の「状態」）。
 * noPrevious は直前の期間の順位がないとき（P-17）。上がった公演が0件（NO_RISE）は ready の一覧で出す
 */
export type RisingViewState = 'loading' | 'error' | 'empty' | 'noPrevious' | 'ready';

/** 1行の「NEW」・「▲上昇幅」・「-」（07 の 5. の SC-03 の人気急上昇） */
interface MovementView {
  kind: 'new' | 'up' | 'none';
  text: string;
  /** 「-」だけ読み上げの名前を付ける（02 の SC-03） */
  label: string | null;
}

/**
 * SC-03 の「人気急上昇」のタブの中身（F-33。02 の SC-03・P-17、03 の API-21・9.3、07 の 4.6・5.）。
 * 期間・ジャンルの選択は親が持つ（人気順位のタブと同じ値）。
 * 表示は availability と movement だけで決める（集計期間の有無や items から推測しない。03 の 9.3）。
 */
@Component({
  selector: 'app-rising-tab',
  imports: [MatButtonModule, TranslatePipe, DateRange, PerformanceCard],
  templateUrl: './rising-tab.html',
  styleUrl: './rising-tab.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RisingTab {
  private readonly language = inject(LanguageService);
  private readonly rankingService = inject(RankingService);

  readonly period = input.required<RankingPeriod>();
  readonly genre = input.required<RankingGenre>();

  /** API-21。期間・ジャンル・言語が変わるたびに取り直す */
  protected readonly rising = rxResource({
    params: () => ({ period: this.period(), genre: this.genre(), lang: this.language.lang() }),
    stream: ({ params }) => this.rankingService.getRising(params),
  });

  private readonly response = computed<RisingResponse | undefined>(() =>
    this.rising.hasValue() ? this.rising.value() : undefined,
  );

  protected readonly state = computed<RisingViewState>(() => {
    if (this.rising.isLoading()) {
      return 'loading';
    }
    if (this.rising.status() === 'error') {
      return 'error';
    }
    const response = this.response();
    switch (response?.availability) {
      case 'NO_PREVIOUS_RANKING':
        return 'noPrevious';
      case 'AVAILABLE':
      case 'NO_RISE':
        // AVAILABLE で現在の期間の表示できる公演が0件のときだけ items が空（03 の 9.3）
        return response.items.length > 0 ? 'ready' : 'empty';
      default:
        return 'empty';
    }
  });

  protected readonly items = computed(() => this.response()?.items ?? []);

  /** 現在の期間の集計期間（F-33 ②）。P-17 のときも通常の位置に出す（07 の 4.6） */
  protected readonly currentPeriod = computed<Period | null>(() => {
    const state = this.state();
    return state === 'ready' || state === 'empty' || state === 'noPrevious'
      ? (this.response()?.currentPeriod ?? null)
      : null;
  });

  /** 比べる期間の集計期間（2行目）。P-17 のときは文言の中に出すので、行としては出さない */
  protected readonly previousPeriod = computed<Period | null>(() => {
    const state = this.state();
    return state === 'ready' || state === 'empty'
      ? (this.response()?.previousPeriod ?? null)
      : null;
  });

  /** P-17 の文言 */
  protected readonly noPreviousMessage = computed(() => {
    const previous = this.response()?.previousPeriod;
    return previous
      ? this.language.t('rankings.rising.noPrevious', { period: formatPeriod(previous) })
      : '';
  });

  protected movement(item: RisingItem): MovementView {
    switch (item.movement) {
      case 'NEW':
        return { kind: 'new', text: this.language.t('rankings.rising.new'), label: null };
      case 'UP':
        return {
          kind: 'up',
          text: this.language.t('rankings.rising.up', { rise: item.rise ?? '' }),
          label: null,
        };
      default:
        return {
          kind: 'none',
          text: this.language.t('rankings.rising.none'),
          label: this.language.t('rankings.rising.noneLabel'),
        };
    }
  }

  protected reload(): void {
    this.rising.reload();
  }
}

/** 集計期間の文字（P-18。日次は1日、ほかは初日~末日。区切りは半角の `~` で前後に空白なし） */
export function formatPeriod(period: Period): string {
  return period.start === period.end ? period.start : `${period.start}~${period.end}`;
}
