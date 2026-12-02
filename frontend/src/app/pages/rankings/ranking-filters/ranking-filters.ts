import { ChangeDetectionStrategy, Component, inject, input, output } from '@angular/core';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatChipSelectionChange, MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { ALL_GENRES, GENRE_CODES } from '../../../core/code/genre';
import { LanguageService } from '../../../core/i18n/language.service';
import { MessageKey } from '../../../core/i18n/messages';
import { TranslatePipe } from '../../../core/i18n/translate.pipe';
import { ViewportService } from '../../../core/viewport/viewport.service';
import { RANKING_PERIODS, RankingGenre, RankingPeriod } from '../ranking.types';

/**
 * SC-03 の期間・ジャンルの選択（02 の SC-03、07 の 3.）。人気順位・人気急上昇のタブで同じものを使う。
 * 値は親（URL のクエリ）が持ち、選ばれたら通知するだけ。
 */
@Component({
  selector: 'app-ranking-filters',
  imports: [
    MatButtonToggleModule,
    MatChipsModule,
    MatFormFieldModule,
    MatSelectModule,
    TranslatePipe,
  ],
  templateUrl: './ranking-filters.html',
  styleUrl: './ranking-filters.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RankingFilters {
  private readonly language = inject(LanguageService);

  protected readonly handset = inject(ViewportService).handset;

  readonly period = input.required<RankingPeriod>();
  readonly genre = input.required<RankingGenre>();

  readonly periodChange = output<RankingPeriod>();
  readonly genreChange = output<RankingGenre>();

  protected readonly periods = RANKING_PERIODS;
  protected readonly genres: readonly RankingGenre[] = [ALL_GENRES, ...GENRE_CODES];

  protected periodKey(period: RankingPeriod): MessageKey {
    return `rankings.period.${period}`;
  }

  protected genreLabel(genre: RankingGenre): string {
    return this.language.t(`genre.${genre}`);
  }

  /** PC 表示のチップ。利用者が選んだときだけ反応する（ほかのチップの選択が外れた通知は無視する） */
  protected onChipSelection(event: MatChipSelectionChange): void {
    if (event.selected && event.isUserInput) {
      this.genreChange.emit(event.source.value as RankingGenre);
    }
  }
}
