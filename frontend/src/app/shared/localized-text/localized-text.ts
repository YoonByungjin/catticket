import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { LocalizedText } from '../../core/api/api.types';
import { LanguageService } from '../../core/i18n/language.service';
import { TranslatePipe } from '../../core/i18n/translate.pipe';

/**
 * 外部データの文の表示（02 の 3.4、07 の 4.4・5.）。
 * - withOriginal（公演名・会場名・駅名）: 翻訳があれば、その下に原文を小さく併記する（F-11 ②）
 * - それ以外（住所・位置の文章など）: 翻訳だけ（F-11 ③）
 * - 日本語表示で翻訳がないときは原文を1回だけ出し、右に「原文」のラベル（P-06）
 */
@Component({
  selector: 'app-localized-text',
  imports: [TranslatePipe],
  template: `
    <span class="ct-lt__value" [attr.lang]="untranslated() ? 'ko' : null">{{ text().value }}</span>
    @if (untranslated()) {
      <span class="ct-lt__badge">{{ 'text.original' | translate }}</span>
    }
    @if (withOriginal() && text().translated) {
      <span class="ct-lt__original" lang="ko">{{ text().original }}</span>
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

  /** 日本語表示で翻訳がない（P-06） */
  protected readonly untranslated = computed(
    () => this.language.lang() === 'ja' && !this.text().translated,
  );
}
