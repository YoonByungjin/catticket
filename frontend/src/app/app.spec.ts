import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { WritableSignal, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of, throwError } from 'rxjs';
import { PerformanceService } from './api/performance/performance.service';
import { App } from './app';
import { routes } from './app.routes';
import { AuthMeResponse } from './core/api/api.types';
import { GoogleMapsApi } from './core/maps/google-maps-api';
import { BROWSER_STORAGE } from './core/storage/safe-storage';
import { ViewportService } from './core/viewport/viewport.service';

describe('App shell and routes', () => {
  const handset = signal(false);

  beforeEach(() => {
    handset.set(false);
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        { provide: ViewportService, useValue: { handset } },
        { provide: BROWSER_STORAGE, useValue: null },
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
  });

  it('renders header, main and footer', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('app-header mat-toolbar')).not.toBeNull();
    expect(el.querySelector('main router-outlet')).not.toBeNull();
    expect(el.querySelector('app-footer footer')).not.toBeNull();
  });

  // 02 の 2. 画面一覧の URL
  const screens: [string, string][] = [
    ['/login', 'SC-04'],
    ['/signup', 'SC-05'],
    ['/signup/verify', 'SC-06'],
    ['/password-reset', 'SC-07'],
    ['/password-reset/confirm', 'SC-08'],
    ['/unlock', 'SC-09'],
    ['/unlock/confirm', 'SC-10'],
    ['/favorites', 'SC-11'],
    ['/account', 'SC-12'],
    ['/admin/performances', 'SC-13'],
    ['/admin/performances/PF123456', 'SC-14'],
  ];

  it.each(screens)('routes %s to %s', async (url, screenId) => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(url);
    const section = harness.routeNativeElement?.querySelector('[data-screen-id]');
    expect(section?.getAttribute('data-screen-id')).toBe(screenId);
  });

  it('lazy-loads SC-01 at / and asks API-07 for the map key only there', async () => {
    // 一覧（API-01）は読み込みが終わるまで画面が安定しないので、すぐ返す偽物にする
    const search = vi.fn(() => of({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 }));
    TestBed.configureTestingModule({
      providers: [
        // Google へ通信しない（ADR 0018 決定4）
        { provide: GoogleMapsApi, useValue: { load: vi.fn(), onAuthFailure: vi.fn() } },
        { provide: PerformanceService, useValue: { search, markers: vi.fn() } },
      ],
    });
    const http = TestBed.inject(HttpTestingController);
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/');
    expect(harness.routeNativeElement?.tagName.toLowerCase()).toBe('app-map-page');
    http.expectOne('/api/map-config').flush({ apiKey: null });
    // ensureLoaded の Promise の続きが状態を変えてから描画する
    await new Promise((resolve) => setTimeout(resolve));
    await harness.fixture.whenStable();
    expect(harness.routeNativeElement?.querySelector('.ct-map-message')).not.toBeNull();
    // 地図を表示できなくても一覧（API-01）は読む（02 の 6.1）
    expect(search).toHaveBeenCalled();
    http.verify();
  });

  it('lazy-loads SC-02 at /performances/:performanceId and asks API-03', async () => {
    const detail = vi.fn(() =>
      throwError(() => new HttpErrorResponse({ status: 404, statusText: 'Not Found' })),
    );
    TestBed.configureTestingModule({
      providers: [{ provide: PerformanceService, useValue: { detail } }],
    });
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/performances/PF123456');
    expect(harness.routeNativeElement?.tagName.toLowerCase()).toBe('app-performance-detail-page');
    expect(detail).toHaveBeenCalledWith('PF123456', 'ko');
    expect(harness.routeNativeElement?.textContent).toContain('공연을 찾을 수 없습니다');
  });

  it('lazy-loads SC-03 at /rankings (Issue #40 decision)', async () => {
    const route = routes.find((r) => r.path === 'rankings');
    expect(route?.loadComponent).toBeDefined();
    expect(route?.component).toBeUndefined();

    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/rankings');
    expect(harness.routeNativeElement?.querySelector('h1')?.textContent?.trim()).toBe(
      '인기·트렌드',
    );
    TestBed.inject(HttpTestingController)
      .expectOne((r) => r.url === '/api/rankings')
      .flush({ periodType: 'WEEKLY', genre: 'ALL', period: null, items: [] });
  });

  it('routes an unknown URL to SC-99 (page not found)', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/no-such-page');
    expect(harness.routeNativeElement?.querySelector('h1')?.textContent?.trim()).toBe(
      '페이지를 찾을 수 없습니다',
    );
  });

  it('opens the handset menu and closes it after navigation', async () => {
    handset.set(true);
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;

    (el.querySelector('.ct-menu-button') as HTMLButtonElement).click();
    await fixture.whenStable();
    const items = Array.from(el.querySelectorAll('mat-sidenav a')).map((a) =>
      a.textContent?.trim(),
    );
    expect(items).toEqual(['지도', '인기·트렌드', '로그인', '회원가입']);
    expect(el.querySelector('.ct-menu-button')?.getAttribute('aria-expanded')).toBe('true');

    await TestBed.inject(Router).navigateByUrl('/login');
    await fixture.whenStable();
    expect(el.querySelector('.ct-menu-button')?.getAttribute('aria-expanded')).toBe('false');
  });

  it('shows "계정 (nickname)" and logout in the handset menu for a user (Issue #24 decision 4)', async () => {
    handset.set(true);
    const fixture = TestBed.createComponent(App);
    // API-30 の取得は Wave 2。枠の auth を直接一般ユーザーにする
    (fixture.componentInstance as unknown as { auth: WritableSignal<AuthMeResponse> }).auth.set({
      authenticated: true,
      role: 'USER',
      nickname: 'Cat',
    });
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;

    (el.querySelector('.ct-menu-button') as HTMLButtonElement).click();
    await fixture.whenStable();
    const items = Array.from(el.querySelectorAll('mat-sidenav a')).map((a) =>
      a.textContent?.trim(),
    );
    expect(items).toEqual(['지도', '인기·트렌드', '즐겨찾기', '계정 (Cat)']);
    // ヘッダーと同じ部品で、ニックネームの部分だけを切る（07 の 4.1.1）
    const account = el.querySelector('mat-sidenav app-account-link') as HTMLElement;
    expect(account.classList.contains('ct-account--menu')).toBe(true);
    expect(account.querySelector('.ct-account-link__name')?.textContent).toBe('Cat');
    expect(account.querySelector('a')?.getAttribute('aria-label')).toBe('계정 (Cat)');
    expect(el.querySelector('mat-sidenav button')?.textContent?.trim()).toBe('로그아웃');
  });

  // CI で起きた競合の再現: mat-sidenav は開いたことを setTimeout で遅れて通知する（openedChange）。
  // その通知が「画面を移る → メニューを閉じる」の後に届いても、閉じたままでなければならない。
  // whenStable の後に少し待ってから移ると、遅れた通知がちょうど閉じる処理の後に届く
  it.each([1, 2, 5])(
    'keeps the menu closed when the open notification arrives late (%i ms)',
    async (gapMs) => {
      handset.set(true);
      const fixture = TestBed.createComponent(App);
      await fixture.whenStable();
      const el = fixture.nativeElement as HTMLElement;

      (el.querySelector('.ct-menu-button') as HTMLButtonElement).click();
      await fixture.whenStable();
      await new Promise((resolve) => setTimeout(resolve, gapMs));
      await TestBed.inject(Router).navigateByUrl('/login');
      await fixture.whenStable();
      // 遅れて届く通知をすべて流してから確かめる
      await new Promise((resolve) => setTimeout(resolve, 20));
      await fixture.whenStable();

      expect(el.querySelector('.ct-menu-button')?.getAttribute('aria-expanded')).toBe('false');
      expect(el.querySelector('mat-sidenav')?.classList.contains('mat-drawer-opened')).toBe(false);
    },
  );
});
