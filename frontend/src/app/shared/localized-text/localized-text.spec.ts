import { TestBed } from '@angular/core/testing';
import { LocalizedText } from '../../core/api/api.types';
import { LanguageService } from '../../core/i18n/language.service';
import { BROWSER_STORAGE } from '../../core/storage/safe-storage';
import { LocalizedTextView, localizedDisplay } from './localized-text';

const TRANSLATED: LocalizedText = {
  value: 'シャルロッテシアター',
  original: '샤롯데씨어터',
  translated: true,
};
const ORIGINAL: LocalizedText = {
  value: '샤롯데씨어터',
  original: '샤롯데씨어터',
  translated: false,
};

describe('LocalizedTextView (02 3.4, P-06)', () => {
  beforeEach(() => {
    // 記憶できないブラウザとして扱い、言語の切り替えをその場で反映させる
    TestBed.configureTestingModule({ providers: [{ provide: BROWSER_STORAGE, useValue: null }] });
  });

  afterEach(() => (document.documentElement.lang = ''));

  async function render(text: LocalizedText, withOriginal: boolean, lang: 'ko' | 'ja') {
    TestBed.inject(LanguageService).switchTo(lang);
    const fixture = TestBed.createComponent(LocalizedTextView);
    fixture.componentRef.setInput('text', text);
    fixture.componentRef.setInput('withOriginal', withOriginal);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('shows the translation with the original below for names (F-11 2)', async () => {
    const el = await render(TRANSLATED, true, 'ja');
    expect(el.querySelector('.ct-lt__value')?.textContent).toBe('シャルロッテシアター');
    expect(el.querySelector('.ct-lt__original')?.textContent).toBe('샤롯데씨어터');
    expect(el.querySelector('.ct-lt__badge')).toBeNull();
  });

  it('shows only the translation for other texts (F-11 3)', async () => {
    const el = await render(TRANSLATED, false, 'ja');
    expect(el.querySelector('.ct-lt__original')).toBeNull();
  });

  it('shows the original once with the 原文 label when not translated in Japanese', async () => {
    const el = await render(ORIGINAL, true, 'ja');
    expect(el.querySelectorAll('.ct-lt__value, .ct-lt__original')).toHaveLength(1);
    expect(el.querySelector('.ct-lt__badge')?.textContent).toBe('原文');
  });

  it('shows the original without a label in Korean', async () => {
    const el = await render(ORIGINAL, true, 'ko');
    expect(el.textContent?.trim()).toBe('샤롯데씨어터');
    expect(el.querySelector('.ct-lt__badge')).toBeNull();
  });
});

describe('localizedDisplay (02 3.4, P-06)', () => {
  const translated = { value: 'オペラ座の怪人', original: '오페라의 유령', translated: true };
  const untranslated = { value: '오페라의 유령', original: '오페라의 유령', translated: false };

  it('shows the original only in Korean', () => {
    expect(localizedDisplay(untranslated, 'ko', true)).toEqual({
      value: '오페라의 유령',
      original: null,
      untranslated: false,
    });
  });

  it('shows the translation with the original below in Japanese (F-11 ②)', () => {
    expect(localizedDisplay(translated, 'ja', true)).toEqual({
      value: 'オペラ座の怪人',
      original: '오페라의 유령',
      untranslated: false,
    });
  });

  it('shows only the translation for items without the original (F-11 ③)', () => {
    expect(localizedDisplay(translated, 'ja', false).original).toBeNull();
  });

  it('shows the original once with the "original" mark when not translated (P-06)', () => {
    expect(localizedDisplay(untranslated, 'ja', true)).toEqual({
      value: '오페라의 유령',
      original: null,
      untranslated: true,
    });
  });
});
