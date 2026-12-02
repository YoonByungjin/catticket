import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { TranslatePipe } from '../../core/i18n/translate.pipe';
import { SearchCondition } from './search-form/search-condition';
import { SearchForm } from './search-form/search-form';

/** スマホ表示の条件のダイアログに渡す値 */
export interface SearchDialogData {
  condition: SearchCondition;
  boundsAvailable: boolean;
}

/**
 * スマホ表示の条件の全画面のダイアログ（02 の SC-01、07 の 3.: MatDialog（全画面））。
 * 「検索」で条件を返して閉じる。閉じるボタン（close）は条件を変えずに閉じる。
 */
@Component({
  selector: 'app-map-search-dialog',
  imports: [MatDialogModule, MatButtonModule, MatIconModule, TranslatePipe, SearchForm],
  template: `
    <div class="ct-search-dialog__head">
      <h2 mat-dialog-title class="ct-search-dialog__title">{{ 'search.title' | translate }}</h2>
      <button
        mat-icon-button
        type="button"
        mat-dialog-close
        [aria-label]="'common.close' | translate"
      >
        <mat-icon>close</mat-icon>
      </button>
    </div>
    <mat-dialog-content>
      <app-search-form
        [condition]="data.condition"
        [boundsAvailable]="data.boundsAvailable"
        (submitted)="close($event)"
      />
    </mat-dialog-content>
  `,
  styles: `
    .ct-search-dialog__head {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding-right: 8px;
    }

    .ct-search-dialog__title {
      flex: 1;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MapSearchDialog {
  protected readonly data = inject<SearchDialogData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<MapSearchDialog, SearchCondition>>(MatDialogRef);

  protected close(condition: SearchCondition): void {
    this.dialogRef.close(condition);
  }
}
