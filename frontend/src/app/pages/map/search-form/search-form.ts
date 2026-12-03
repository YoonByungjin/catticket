import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  effect,
  inject,
  input,
  output,
  signal,
  untracked,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, ValidatorFn } from '@angular/forms';
import { MatAutocompleteModule, MatAutocompleteSelectedEvent } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { debounceTime, distinctUntilChanged, map, of, switchMap, catchError } from 'rxjs';
import { PerformanceService } from '../../../api/performance/performance.service';
import {
  STATUS_FILTERS,
  StatusFilter,
  VenueCandidate,
} from '../../../api/performance/performance.types';
import { SEOUL_DISTRICTS, SeoulDistrict } from '../../../core/code/district';
import { GENRE_CODES, GenreCode } from '../../../core/code/genre';
import { LanguageService } from '../../../core/i18n/language.service';
import { MessageKey } from '../../../core/i18n/messages';
import { TranslatePipe } from '../../../core/i18n/translate.pipe';
import { LocalizedTextView } from '../../../shared/localized-text/localized-text';
import { DATE_PROVIDERS, fromIsoDate, toIsoDate } from '../localized-intl';
import {
  EMPTY_CONDITION,
  PLACE_MODES,
  PlaceMode,
  SearchCondition,
  SelectedVenue,
} from './search-condition';

/** キーワードの上限（03 の API-01: 前後の空白を除いて 0〜100 文字） */
export const KEYWORD_MAX_LENGTH = 100;
/** 会場の候補の名前の上限（03 の API-06: 1〜50 文字） */
const VENUE_KEYWORD_MAX_LENGTH = 50;
/** 会場の名前の入力から候補（API-06）を引くまでの待ち */
const VENUE_DEBOUNCE_MS = 300;

/**
 * 会場の欄に文字があるのに候補（API-06）から選んでいない誤り（02 の SC-01、M-23）。
 * 候補を選ぶと値は会場になり、欄の文字を書き換えると文字に戻る（選んでいない状態）。
 * 空の欄は誤りではない（会場の条件なしで検索する）。
 */
export const venueSelectedValidator: ValidatorFn = (control) =>
  typeof control.value === 'string' && control.value.trim() !== ''
    ? { venueNotSelected: true }
    : null;

/**
 * SC-01 の検索の条件（02 の SC-01、F-02。部品は 07 の 3.）。
 * PC 表示は左のパネルの上に、スマホ表示は全画面のダイアログの中に置く。
 * 「検索」を押したときだけ条件を渡す（地図を動かしても自動では検索しない）。
 */
@Component({
  selector: 'app-search-form',
  imports: [
    ReactiveFormsModule,
    MatAutocompleteModule,
    MatButtonModule,
    MatButtonToggleModule,
    MatCheckboxModule,
    MatDatepickerModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
    TranslatePipe,
    LocalizedTextView,
  ],
  providers: DATE_PROVIDERS,
  templateUrl: './search-form.html',
  styleUrl: './search-form.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SearchForm {
  private readonly performances = inject(PerformanceService);
  private readonly language = inject(LanguageService);

  /** いま使っている条件（最初の値と、外から変わったとき（スマホ表示のキーワードなど）に入れ直す） */
  readonly condition = input<SearchCondition>(EMPTY_CONDITION);
  /** 地図の範囲を選べるか（地図を表示できないときは選べない。02 の 6.1） */
  readonly boundsAvailable = input(true);
  /** 「検索」 */
  readonly submitted = output<SearchCondition>();

  protected readonly placeModes = PLACE_MODES;
  protected readonly districts = SEOUL_DISTRICTS;
  protected readonly genres = GENRE_CODES;
  protected readonly statuses = STATUS_FILTERS;
  protected readonly keywordMaxLength = KEYWORD_MAX_LENGTH;
  protected readonly venueMaxLength = VENUE_KEYWORD_MAX_LENGTH;

  protected readonly form = new FormGroup({
    range: new FormGroup({
      start: new FormControl<Date | null>(null),
      end: new FormControl<Date | null>(null),
    }),
    placeMode: new FormControl<PlaceMode>('district', { nonNullable: true }),
    districts: new FormControl<string[]>([], { nonNullable: true }),
    // 入力中は文字、候補を選ぶと会場（displayWith で名前を出す）
    venue: new FormControl<string | SelectedVenue>('', {
      nonNullable: true,
      validators: venueSelectedValidator,
    }),
    genres: new FormControl<string[]>([], { nonNullable: true }),
    ongoing: new FormControl(false, { nonNullable: true }),
    upcoming: new FormControl(false, { nonNullable: true }),
    keyword: new FormControl('', { nonNullable: true }),
  });

  /** いま選んでいる場所の方法（テンプレートの切り替えに使う） */
  protected readonly placeMode = signal<PlaceMode>('district');

  /** 会場の候補（API-06）。失敗したときは候補なし */
  protected readonly venueCandidates = signal<readonly VenueCandidate[]>([]);

  constructor() {
    effect(() => {
      const condition = this.condition();
      untracked(() => this.setCondition(condition));
    });

    // 地図を表示できなくなったら「地図の範囲」を選べなくする（02 の 6.1）
    effect(() => {
      if (!this.boundsAvailable() && untracked(() => this.form.controls.placeMode.value) === 'bounds') {
        untracked(() => this.form.controls.placeMode.setValue('district'));
      }
    });

    // 場所の3つの方法は同時に使えない。別の方法を選ぶと前の方法の値を消す（02 の SC-01、P-04）
    this.form.controls.placeMode.valueChanges
      .pipe(takeUntilDestroyed(inject(DestroyRef)))
      .subscribe((mode) => {
        this.placeMode.set(mode);
        this.form.patchValue({ districts: [], venue: '' }, { emitEvent: false });
        this.venueCandidates.set([]);
      });

    this.form.controls.venue.valueChanges
      .pipe(
        map((value) => (typeof value === 'string' ? value.trim() : null)),
        debounceTime(VENUE_DEBOUNCE_MS),
        distinctUntilChanged(),
        switchMap((keyword) =>
          keyword
            ? this.performances.venues(keyword, this.language.lang()).pipe(
                map((res) => res.items),
                catchError(() => of([])),
              )
            : of([]),
        ),
        takeUntilDestroyed(inject(DestroyRef)),
      )
      .subscribe((items) => this.venueCandidates.set(items));
  }

  protected placeModeKey(mode: PlaceMode): MessageKey {
    return `search.place.${mode}`;
  }

  protected genreKey(code: GenreCode): MessageKey {
    return `genre.${code}`;
  }

  protected districtKey(district: SeoulDistrict): MessageKey {
    return `district.${district}`;
  }

  protected statusKey(status: StatusFilter): MessageKey {
    return status === 'ongoing' ? 'performance.status.ONGOING' : 'performance.status.UPCOMING';
  }

  /**
   * 期間の欄の誤りの文言（02 の SC-01、M-23）。日付の形の誤りがあるときは形の文言だけ
   * （読めない日付は値が null になり、前後は比べられない）。開始日と終了日が同じ日は誤りではない。
   */
  protected periodError(): MessageKey | null {
    const { start, end } = this.form.controls.range.controls;
    if (start.hasError('matDatepickerParse') || end.hasError('matDatepickerParse')) {
      return 'search.error.dateFormat';
    }
    if (start.hasError('matStartDateInvalid') || end.hasError('matEndDateInvalid')) {
      return 'search.error.dateOrder';
    }
    return null;
  }

  protected readonly displayVenue = (value: string | SelectedVenue | null): string =>
    typeof value === 'string' || value === null ? (value ?? '') : value.name.value;

  protected selectVenue(event: MatAutocompleteSelectedEvent): void {
    const candidate = event.option.value as VenueCandidate;
    this.form.controls.venue.setValue(
      { venueId: candidate.venueId, name: candidate.name },
      { emitEvent: false },
    );
    this.venueCandidates.set([]);
  }

  /** 入力の誤りがあるときは検索しない（条件を渡さない。02 の SC-01、M-23） */
  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitted.emit(this.toCondition());
  }

  /** 「条件をクリア」: 入力欄を最初の状態に戻す（検索は「検索」で行う） */
  protected clear(): void {
    this.setCondition(EMPTY_CONDITION);
  }

  private toCondition(): SearchCondition {
    const v = this.form.getRawValue();
    const statuses = STATUS_FILTERS.filter((s) => (s === 'ongoing' ? v.ongoing : v.upcoming));
    return {
      from: v.range.start ? toIsoDate(v.range.start) : null,
      to: v.range.end ? toIsoDate(v.range.end) : null,
      placeMode: v.placeMode,
      districts: v.placeMode === 'district' ? v.districts : [],
      // 候補を選ばない入力は検証で止まるため、ここに文字列で来るのは空（空白のみ）のときだけ
      venue: v.placeMode === 'venue' && typeof v.venue !== 'string' ? v.venue : null,
      genres: v.genres,
      statuses,
      keyword: v.keyword.trim(),
    };
  }

  private setCondition(c: SearchCondition): void {
    const mode = c.placeMode === 'bounds' && !this.boundsAvailable() ? 'district' : c.placeMode;
    this.placeMode.set(mode);
    this.form.reset(
      {
        range: {
          start: c.from ? fromIsoDate(c.from) : null,
          end: c.to ? fromIsoDate(c.to) : null,
        },
        placeMode: mode,
        districts: [...c.districts],
        venue: c.venue ?? '',
        genres: [...c.genres],
        ongoing: c.statuses.includes('ongoing'),
        upcoming: c.statuses.includes('upcoming'),
        keyword: c.keyword,
      },
      { emitEvent: false },
    );
    this.venueCandidates.set([]);
  }
}
