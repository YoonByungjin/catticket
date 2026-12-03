import { TestBed } from '@angular/core/testing';
import { LanguageService } from '../../core/i18n/language.service';
import { BROWSER_STORAGE } from '../../core/storage/safe-storage';
import {
  ISO_DATE_FORMATS,
  IsoDateAdapter,
  LocalizedDatepickerIntl,
  LocalizedPaginatorIntl,
  fromIsoDate,
  toIsoDate,
} from './localized-intl';

describe('localized-intl', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        IsoDateAdapter,
        LocalizedPaginatorIntl,
        LocalizedDatepickerIntl,
        { provide: BROWSER_STORAGE, useValue: null },
      ],
    });
  });

  afterEach(() => {
    document.documentElement.lang = '';
  });

  it('converts dates to and from YYYY-MM-DD (07 3.)', () => {
    expect(toIsoDate(new Date(2026, 0, 5))).toBe('2026-01-05');
    expect(fromIsoDate('2026-11-30')).toEqual(new Date(2026, 10, 30));
    expect(fromIsoDate(' 2026-11-30 ')).toEqual(new Date(2026, 10, 30));
    expect(fromIsoDate('2026-02-30')).toBeNull();
    expect(fromIsoDate('2026/11/30')).toBeNull();
  });

  it('formats and parses the input field as YYYY-MM-DD', () => {
    const adapter = TestBed.inject(IsoDateAdapter);
    const input = ISO_DATE_FORMATS.display.dateInput;
    const parse = ISO_DATE_FORMATS.parse.dateInput;
    expect(adapter.format(new Date(2026, 10, 6), input)).toBe('2026-11-06');
    expect(adapter.parse('2026-11-06', parse)).toEqual(new Date(2026, 10, 6));
    expect(adapter.parse('', parse)).toBeNull();
    const invalid = adapter.parse('11/06/2026', parse);
    expect(invalid !== null && adapter.isValid(invalid)).toBe(false);
  });

  it('shows the paginator labels in the display language (「1 – 20 / 128」)', () => {
    const intl = TestBed.inject(LocalizedPaginatorIntl);
    TestBed.tick();
    expect(intl.getRangeLabel(0, 20, 128)).toBe('1 – 20 / 128');
    expect(intl.getRangeLabel(6, 20, 128)).toBe('121 – 128 / 128');
    expect(intl.getRangeLabel(0, 20, 0)).toBe('0 – 0 / 0');
    expect(intl.nextPageLabel).toBe('다음 페이지');

    TestBed.inject(LanguageService).switchTo('ja');
    TestBed.tick();
    expect(intl.nextPageLabel).toBe('次のページ');
    expect(intl.previousPageLabel).toBe('前のページ');
  });

  it('shows the datepicker labels in the display language', () => {
    const intl = TestBed.inject(LocalizedDatepickerIntl);
    TestBed.tick();
    expect(intl.startDateLabel).toBe('시작일');
    TestBed.inject(LanguageService).switchTo('ja');
    TestBed.tick();
    expect(intl.endDateLabel).toBe('終了日');
  });
});
