import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ApplicationRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { firstValueFrom } from 'rxjs';
import { BROWSER_STORAGE } from '../../core/storage/safe-storage';
import { MapSearchDialog, SearchDialogData } from './search-dialog';
import { EMPTY_CONDITION, SearchCondition } from './search-form/search-condition';

describe('MapSearchDialog (handset conditions)', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: BROWSER_STORAGE, useValue: null },
      ],
    });
  });

  afterEach(() => TestBed.inject(MatDialog).closeAll());

  async function open(data: SearchDialogData) {
    const ref = TestBed.inject(MatDialog).open<MapSearchDialog, SearchDialogData, SearchCondition>(
      MapSearchDialog,
      { data },
    );
    const closed = firstValueFrom(ref.afterClosed());
    await TestBed.inject(ApplicationRef).whenStable();
    return {
      closed,
      dialog: document.querySelector('app-map-search-dialog') as HTMLElement,
    };
  }

  it('returns the conditions on 「검색」', async () => {
    const { closed, dialog } = await open({
      condition: { ...EMPTY_CONDITION, keyword: '고양이' },
      boundsAvailable: true,
    });
    expect(dialog.querySelector('h2')?.textContent?.trim()).toBe('검색 조건');
    expect((dialog.querySelector('input[type="search"]') as HTMLInputElement).value).toBe(
      '고양이',
    );
    (dialog.querySelector('.ct-search__submit') as HTMLButtonElement).click();
    expect(await closed).toEqual({ ...EMPTY_CONDITION, keyword: '고양이' });
  });

  it('has a labelled close button that does not return conditions', async () => {
    const { closed, dialog } = await open({ condition: EMPTY_CONDITION, boundsAvailable: false });
    const close = dialog.querySelector('button[mat-dialog-close]') as HTMLButtonElement;
    expect(close.getAttribute('aria-label')).toBe('닫기');
    close.click();
    // mat-dialog-close の値は空（条件ではない）。地図の画面は検索しない
    expect(await closed).toBeFalsy();
  });

  it('stays open and returns nothing while the conditions have an input error (M-23)', async () => {
    const { dialog } = await open({ condition: EMPTY_CONDITION, boundsAvailable: true });
    const start = dialog.querySelector('input[matStartDate]') as HTMLInputElement;
    start.value = '2026.11.06';
    start.dispatchEvent(new Event('input'));
    (dialog.querySelector('.ct-search__submit') as HTMLButtonElement).click();
    await TestBed.inject(ApplicationRef).whenStable();
    expect(TestBed.inject(MatDialog).openDialogs).toHaveLength(1);
    expect(dialog.querySelector('mat-error')?.textContent?.trim()).toBe(
      '날짜 형식이 올바르지 않습니다',
    );
  });
});
