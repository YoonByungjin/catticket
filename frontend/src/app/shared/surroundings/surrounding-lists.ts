import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { LockerItem, StationItem } from '../../api/surrounding/surrounding.types';
import { TranslatePipe } from '../../core/i18n/translate.pipe';
import { LocalizedTextView } from '../localized-text/localized-text';

/** 一覧の行の見た目（駅・コインロッカーで同じ） */
const LIST_STYLES = `
  :host {
    display: block;
  }

  .ct-sur__list {
    margin: 0;
    padding: 0;
    list-style: none;
  }

  .ct-sur__item {
    display: flex;
    gap: 12px;
    align-items: flex-start;
    padding: 8px 0;
    border-bottom: 1px solid var(--mat-sys-outline-variant);
  }

  .ct-sur__main {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
    font: var(--mat-sys-body-medium);
  }

  .ct-sur__sub,
  .ct-sur__distance {
    color: var(--mat-sys-on-surface-variant);
    font: var(--mat-sys-body-medium);
    font-variant-numeric: tabular-nums;
  }

  .ct-sur__empty {
    margin: 0;
    color: var(--mat-sys-on-surface-variant);
    font: var(--mat-sys-body-medium);
    text-align: center;
  }
`;

/**
 * 500m 以内の駅の一覧（F-05。02 の SC-01・SC-02）: 駅名（3.4）・路線・距離。距離の近い順は API の並び（03 の 8.2）。
 * 0件は「500m 以内に駅はありません」。SC-01 の会場の情報・「近くを見る」、SC-02 の周辺で使う。
 */
@Component({
  selector: 'app-station-list',
  imports: [MatIconModule, TranslatePipe, LocalizedTextView],
  template: `
    @if (stations().length === 0) {
      <p class="ct-sur__empty">{{ 'venue.noStations' | translate }}</p>
    } @else {
      <ul class="ct-sur__list">
        @for (station of stations(); track $index) {
          <li class="ct-sur__item">
            <mat-icon aria-hidden="true">train</mat-icon>
            <div class="ct-sur__main">
              <app-localized-text [text]="station.name" [withOriginal]="true" />
              <span class="ct-sur__sub">{{ 'subway.line' | translate: { line: station.line } }}</span>
            </div>
            <span class="ct-sur__distance">{{
              'distance.meters' | translate: { meters: station.distanceMeters }
            }}</span>
          </li>
        }
      </ul>
    }
  `,
  styles: LIST_STYLES,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class StationList {
  readonly stations = input.required<readonly StationItem[]>();
}

/**
 * 500m 以内のコインロッカーの一覧（F-06）: 駅名（3.4）・路線・位置の文章（翻訳だけ。F-11 ③）・距離。
 * 0件は「500m 以内にコインロッカーはありません」。
 */
@Component({
  selector: 'app-locker-list',
  imports: [MatIconModule, TranslatePipe, LocalizedTextView],
  template: `
    @if (lockers().length === 0) {
      <p class="ct-sur__empty">{{ 'venue.noLockers' | translate }}</p>
    } @else {
      <ul class="ct-sur__list">
        @for (locker of lockers(); track $index) {
          <li class="ct-sur__item">
            <mat-icon aria-hidden="true">lock</mat-icon>
            <div class="ct-sur__main">
              <app-localized-text [text]="locker.stationName" [withOriginal]="true" />
              <span class="ct-sur__sub">{{ 'subway.line' | translate: { line: locker.line } }}</span>
              <app-localized-text class="ct-sur__sub" [text]="locker.location" />
            </div>
            <span class="ct-sur__distance">{{
              'distance.meters' | translate: { meters: locker.distanceMeters }
            }}</span>
          </li>
        }
      </ul>
    }
  `,
  styles: LIST_STYLES,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LockerList {
  readonly lockers = input.required<readonly LockerItem[]>();
}
