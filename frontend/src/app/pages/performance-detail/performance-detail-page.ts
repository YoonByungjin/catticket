import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { PerformanceService } from '../../api/performance/performance.service';
import {
  BookingSite,
  PerformanceDetail,
  PerformanceRanking,
} from '../../api/performance/performance.types';
import { SurroundingService } from '../../api/surrounding/surrounding.service';
import { LocalizedText, Period } from '../../core/api/api.types';
import { ALL_GENRES, isGenreCode } from '../../core/code/genre';
import { LanguageService } from '../../core/i18n/language.service';
import { MessageKey } from '../../core/i18n/messages';
import { TranslatePipe } from '../../core/i18n/translate.pipe';
import { ViewportService } from '../../core/viewport/viewport.service';
import { DateRange } from '../../shared/date-range/date-range';
import {
  LocalizedTextView,
  localizedDisplay,
} from '../../shared/localized-text/localized-text';
import { RatingView } from '../../shared/rating/rating';
import { LockerList, StationList } from '../../shared/surroundings/surrounding-lists';
import { ErrorPage } from '../error/error-page';
import { resourceState } from '../map/load-state';

/** 画面の状態（02 の SC-02 の状態） */
export type DetailViewState = 'loading' | 'not-found' | 'error' | 'ready';

/** 基本情報の1行（値がない項目は出さない） */
interface InfoRow {
  readonly labelKey: MessageKey;
  readonly text: LocalizedText;
}

/** 人気順位の1行（07 の 4.6: 「주간·전체 3위」の後に集計期間） */
interface RankingLine {
  readonly text: string;
  readonly period: Period;
}

const PERIOD_KEYS: Record<PerformanceRanking['periodType'], MessageKey> = {
  DAILY: 'rankings.period.daily',
  WEEKLY: 'rankings.period.weekly',
  MONTHLY: 'rankings.period.monthly',
};

/**
 * SC-02 公演詳細のうちログインのいらない部分（02 の SC-02、07 の 2.4.1。Issue #48 の第2段階）:
 * 基本情報、統計・評判（評価・受賞作・オープンラン・人気順位）、予約、周辺の駅・コインロッカー。
 * お気に入り・自分のレビュー・レビューの一覧（W2-4）と管理者だけの部分（W2-5）は対象外。
 * 公演がない・非表示（API-03 の 404）は、URL のまま SC-99「公演が見つかりません」を出す。
 */
@Component({
  selector: 'app-performance-detail-page',
  imports: [
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    TranslatePipe,
    DateRange,
    LocalizedTextView,
    RatingView,
    StationList,
    LockerList,
    ErrorPage,
  ],
  templateUrl: './performance-detail-page.html',
  styleUrl: './performance-detail-page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PerformanceDetailPage {
  private readonly performances = inject(PerformanceService);
  private readonly surroundings = inject(SurroundingService);
  private readonly language = inject(LanguageService);

  protected readonly handset = inject(ViewportService).handset;

  /** URL の :performanceId（ルートの入力。withComponentInputBinding） */
  readonly performanceId = input.required<string>();

  /** API-03 */
  private readonly detail = rxResource({
    params: () => ({ id: this.performanceId(), lang: this.language.lang() }),
    stream: ({ params }) => this.performances.detail(params.id, params.lang),
  });

  protected readonly state = computed<DetailViewState>(() => {
    if (this.detail.isLoading()) {
      return 'loading';
    }
    if (this.detail.status() === 'error') {
      const error = this.detail.error();
      // 404 PERFORMANCE_NOT_FOUND（ない・非表示。F-03 ⑤）は SC-99
      return error instanceof HttpErrorResponse && error.status === 404 ? 'not-found' : 'error';
    }
    return this.detail.hasValue() ? 'ready' : 'loading';
  });

  protected readonly data = computed<PerformanceDetail | null>(() =>
    this.state() === 'ready' && this.detail.hasValue() ? (this.detail.value() ?? null) : null,
  );

  /** API-04（会場の座標があるときだけ。ないときは P-11 の文言で、呼ばない） */
  private readonly surroundingsResource = rxResource({
    params: () => {
      const data = this.data();
      return data?.venue.hasLocation
        ? { venueId: data.venue.venueId, lang: this.language.lang() }
        : undefined;
    },
    stream: ({ params }) => this.surroundings.venueSurroundings(params.venueId, params.lang),
  });
  protected readonly surroundingsState = computed(() => resourceState(this.surroundingsResource));

  protected readonly title = computed(() => {
    const data = this.data();
    return data ? localizedDisplay(data.title, this.language.lang(), true) : null;
  });

  protected readonly genreLabel = computed(() => {
    const code = this.data()?.genre ?? '';
    return isGenreCode(code) ? this.language.t(`genre.${code}`) : code;
  });

  protected readonly statusKey = computed<MessageKey>(
    () => `performance.status.${this.data()?.status ?? 'ONGOING'}`,
  );

  /** 出演者・チケット価格・公演時間の案内・上演時間・観覧年齢（翻訳だけ。F-11 ③）。値のない項目は出さない */
  protected readonly infoRows = computed<readonly InfoRow[]>(() => {
    const data = this.data();
    if (!data) {
      return [];
    }
    const rows: [MessageKey, LocalizedText | null][] = [
      ['detail.cast', data.cast],
      ['detail.ticketPrice', data.ticketPrice],
      ['detail.schedule', data.schedule],
      ['detail.runtime', data.runtime],
      ['detail.ageLimit', data.ageLimit],
    ];
    return rows
      .filter((row): row is [MessageKey, LocalizedText] => row[1] !== null)
      .map(([labelKey, text]) => ({ labelKey, text }));
  });

  /** 人気順位（P-02・P-12）。並びは API の順（日次 → 週次 → 月次、全体 → ジャンル） */
  protected readonly rankingLines = computed<readonly RankingLine[]>(() =>
    (this.data()?.rankings ?? []).map((r) => ({
      text: this.language.t('detail.rankingLine', {
        period: this.language.t(PERIOD_KEYS[r.periodType]),
        genre: this.rankingGenreLabel(r.genre),
        rank: r.rank,
      }),
      period: r.period,
    })),
  );

  /** 予約サイトの名前。名前がないときは画面の辞書の固定の文言（翻訳しない。02 の SC-02） */
  protected bookingName(site: BookingSite): string {
    return site.name ? site.name.value : this.language.t('detail.bookingDefaultName');
  }

  /** 名前の訳がなく原文（韓国語）を出すときは lang="ko"（07 の 4.4。R-14） */
  protected bookingLang(site: BookingSite): string | null {
    return site.name && this.language.lang() === 'ja' && !site.name.translated ? 'ko' : null;
  }

  protected reload(): void {
    this.detail.reload();
  }

  protected reloadSurroundings(): void {
    this.surroundingsResource.reload();
  }

  private rankingGenreLabel(genre: string): string {
    if (genre === ALL_GENRES) {
      return this.language.t('genre.ALL');
    }
    return isGenreCode(genre) ? this.language.t(`genre.${genre}`) : genre;
  }
}
