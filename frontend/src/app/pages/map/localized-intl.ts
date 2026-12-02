import { Injectable, effect, inject } from '@angular/core';
import { DateAdapter, MAT_DATE_FORMATS, MatDateFormats, NativeDateAdapter } from '@angular/material/core';
import { MatDatepickerIntl } from '@angular/material/datepicker';
import { MatPaginatorIntl } from '@angular/material/paginator';
import { LanguageService } from '../../core/i18n/language.service';

/**
 * mat-paginator の文言を画面の辞書から出す（既定は英語のため）。
 * 表示は「1 – 20 / 128」（試作 SC-01）。件数の選択は出さない（07 の 3.）。
 */
@Injectable()
export class LocalizedPaginatorIntl extends MatPaginatorIntl {
  private readonly language = inject(LanguageService);

  constructor() {
    super();
    effect(() => {
      this.language.lang();
      this.nextPageLabel = this.language.t('paginator.next');
      this.previousPageLabel = this.language.t('paginator.previous');
      this.changes.next();
    });
    this.getRangeLabel = (page, pageSize, length) => {
      const start = length === 0 ? 0 : page * pageSize + 1;
      const end = Math.min((page + 1) * pageSize, length);
      return this.language.t('paginator.range', { start, end, total: length });
    };
  }
}

/** mat-date-range-picker の読み上げの文言を画面の辞書から出す（既定は英語のため） */
@Injectable()
export class LocalizedDatepickerIntl extends MatDatepickerIntl {
  private readonly language = inject(LanguageService);

  constructor() {
    super();
    effect(() => {
      this.language.lang();
      const t = (key: Parameters<LanguageService['t']>[0]) => this.language.t(key);
      this.calendarLabel = t('datepicker.calendar');
      this.openCalendarLabel = t('datepicker.open');
      this.closeCalendarLabel = t('datepicker.close');
      this.prevMonthLabel = t('datepicker.prevMonth');
      this.nextMonthLabel = t('datepicker.nextMonth');
      this.prevYearLabel = t('datepicker.prevYear');
      this.nextYearLabel = t('datepicker.nextYear');
      this.prevMultiYearLabel = t('datepicker.prevMultiYear');
      this.nextMultiYearLabel = t('datepicker.nextMultiYear');
      this.switchToMonthViewLabel = t('datepicker.switchToMonth');
      this.switchToMultiYearViewLabel = t('datepicker.switchToMultiYear');
      this.startDateLabel = t('search.periodStart');
      this.endDateLabel = t('search.periodEnd');
      this.changes.next();
    });
  }
}

/** 入力欄の日付の形の名前（下のアダプターが YYYY-MM-DD にする） */
const ISO_INPUT = 'yyyy-MM-dd';

/** 日付の形（07 の 3.: YYYY-MM-DD）。カレンダーの見出しなどは表示言語の書き方（Intl）のまま */
export const ISO_DATE_FORMATS: MatDateFormats = {
  parse: { dateInput: ISO_INPUT },
  display: {
    dateInput: ISO_INPUT,
    monthYearLabel: { year: 'numeric', month: 'short' },
    dateA11yLabel: { year: 'numeric', month: 'long', day: 'numeric' },
    monthYearA11yLabel: { year: 'numeric', month: 'long' },
  },
};

/** Date を YYYY-MM-DD にする（端末の時刻の日付。日付だけを扱う） */
export function toIsoDate(date: Date): string {
  const y = String(date.getFullYear()).padStart(4, '0');
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

/** YYYY-MM-DD を Date にする。形が違う・ない日付は null */
export function fromIsoDate(value: string): Date | null {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value.trim());
  if (!match) {
    return null;
  }
  const [y, m, d] = [Number(match[1]), Number(match[2]), Number(match[3])];
  const date = new Date(y, m - 1, d);
  return date.getFullYear() === y && date.getMonth() === m - 1 && date.getDate() === d
    ? date
    : null;
}

/**
 * 入力欄を YYYY-MM-DD で表示・読み取りする日付のアダプター（07 の 3.）。
 * NativeDateAdapter（@angular/material/core。新しいライブラリは使わない）の入力欄の形だけを変える。
 * カレンダーの言語は表示言語に合わせる。
 */
@Injectable()
export class IsoDateAdapter extends NativeDateAdapter {
  private readonly language = inject(LanguageService);

  constructor() {
    super();
    effect(() => this.setLocale(this.language.lang()));
  }

  override format(date: Date, displayFormat: unknown): string {
    if (displayFormat === ISO_INPUT) {
      return toIsoDate(date);
    }
    return super.format(date, displayFormat as object);
  }

  override parse(value: unknown, parseFormat?: unknown): Date | null {
    if (typeof value === 'string' && parseFormat === ISO_INPUT) {
      if (value.trim() === '') {
        return null;
      }
      // 形が違うときは無効な日付にして、入力欄の誤りにする
      return fromIsoDate(value) ?? this.invalid();
    }
    return super.parse(value, parseFormat);
  }
}

/** 期間の入力（mat-date-range-input）に要るもの */
export const DATE_PROVIDERS = [
  { provide: DateAdapter, useClass: IsoDateAdapter },
  { provide: MAT_DATE_FORMATS, useValue: ISO_DATE_FORMATS },
  { provide: MatDatepickerIntl, useClass: LocalizedDatepickerIntl },
];
