import { ChangeDetectionStrategy, Component } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule } from '@angular/material/dialog';
import { TranslatePipe } from '../../core/i18n/translate.pipe';
import { Attribution } from '../../layout/attribution/attribution';

/**
 * SC-01 のスマホ表示の出典のダイアログ（02 の 3.2、07 の 4.2・4.2.1）。
 * 中身はフッターと同じ <app-attribution>（原文のまま・リンクの見えない文言を含む）。
 * 背景は Angular Material の既定の surface-container-high（07 の 4.2.1）。
 */
@Component({
  selector: 'app-map-attribution-dialog',
  imports: [MatDialogModule, MatButtonModule, TranslatePipe, Attribution],
  template: `
    <h2 mat-dialog-title>{{ 'map.attribution' | translate }}</h2>
    <mat-dialog-content>
      <app-attribution class="ct-attribution-dialog__body" />
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>{{ 'common.close' | translate }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    // 07 の 4.2: 出典の文字は on-surface-variant
    .ct-attribution-dialog__body {
      color: var(--mat-sys-on-surface-variant);
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MapAttributionDialog {}
