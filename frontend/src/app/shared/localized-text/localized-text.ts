import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { LocalizedText } from '../../core/api/api.types';
import { LanguageService } from '../../core/i18n/language.service';
import { Lang } from '../../core/i18n/messages';
import { TranslatePipe } from '../../core/i18n/translate.pipe';

/** 外部データの文の表示の形（02 の 3.4・P-06、03 の 7.2） */
export interface LocalizedDisplay {
  /** 大きく出す文 */
  value: string;
  /** 下に小さく併記する原文。併記しないときは null */
  original: string | null;
  /** 翻訳がないことを示す「原文」の印を出すか（日本語表示だけ） */
  untranslated: boolean;
}

/**
 * LocalizedText をどう出すかを決める。
 * withOriginal は公演名・会場名・駅名（翻訳の下に原文を併記する項目。F-11 ②）のとき true。
 * 翻訳がないときは原文を1回だけ出し「原文」と示す（P-06）。韓国語表示では印を出さない。
 */
export function localizedDisplay(
  text: LocalizedText,
  lang: Lang,
  withOriginal: boolean,
): LocalizedDisplay {
  if (lang === 'ko') {
    return { value: text.value, original: null, untranslated: false };
  }
  if (!text.translated) {
    return { value: text.value, original: null, untranslated: true };
  }
  return { value: text.value, original: withOriginal ? text.original : null, untranslated: false };
}

/**
 * 外部データの文の表示（02 の 3.4、07 の 4.4・5.）。表示の決まりは localizedDisplay と同じ（1か所で決める）。
 * - withOriginal（公演名・会場名・駅名）: 翻訳があれば、その下に原文を小さく併記する（F-11 ②）
 * - それ以外（住所・位置の文章など）: 翻訳だけ（F-11 ③）
 * - 日本語表示で翻訳がないときは原文を1回だけ出し、右に「原文」のラベル（P-06）
 */
@Component({
  selector: 'app-localized-text',
  imports: [TranslatePipe],
  template: `
    @let d = display();
    <span class="ct-lt__value" [attr.lang]="d.untranslated ? 'ko' : null">{{ d.value }}</span>
    @if (d.untranslated) {
      <span class="ct-lt__badge">{{ 'text.original' | translate }}</span>
    }
    @if (d.original !== null) {
      <span class="ct-lt__original" lang="ko">{{ d.original }}</span>
    }
  `,
  styles: `
    .ct-lt__badge {
      display: inline-block;
      margin-inline-start: 8px;
      padding: 0 8px;
      border-radius: 8px;
      background: var(--mat-sys-surface-container);
      color: var(--mat-sys-on-surface);
      font: var(--mat-sys-label-medium);
      vertical-align: middle;
    }

    .ct-lt__original {
      display: block;
      color: var(--mat-sys-on-surface-variant);
      font: var(--mat-sys-body-small);
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LocalizedTextView {
  readonly text = input.required<LocalizedText>();
  /** 原文を併記する項目（公演名・会場名・駅名）か */
  readonly withOriginal = input(false);

  private readonly language = inject(LanguageService);

  protected readonly display = computed(() =>
    localizedDisplay(this.text(), this.language.lang(), this.withOriginal()),
  );
}
