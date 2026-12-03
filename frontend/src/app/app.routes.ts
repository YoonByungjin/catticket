import { Routes } from '@angular/router';
import { ErrorPage } from './pages/error/error-page';
import { PlaceholderPage } from './pages/placeholder/placeholder-page';

/**
 * 02 の 2. 画面一覧の URL。中身は Wave 2 の各 Issue で PlaceholderPage から置き換える。
 * ログインが必要な画面・管理者の画面の判定（02 の 3.5）も Wave 2 の認証の Issue で足す。
 */
export const routes: Routes = [
  // SC-01 は地図（@angular/google-maps）を含むので遅延読み込み（Issue #40 の決定）
  {
    path: '',
    pathMatch: 'full',
    loadComponent: () => import('./pages/map/map-page').then((m) => m.MapPage),
  },
  // SC-02 公演詳細（:performanceId は画面の input で受け取る）
  {
    path: 'performances/:performanceId',
    loadComponent: () =>
      import('./pages/performance-detail/performance-detail-page').then(
        (m) => m.PerformanceDetailPage,
      ),
  },
  // 画面は遅延読み込みにする（Issue #40 の決定）
  {
    path: 'rankings',
    loadComponent: () => import('./pages/rankings/rankings-page').then((m) => m.RankingsPage),
  },
  { path: 'login', component: PlaceholderPage, data: { screenId: 'SC-04' } },
  { path: 'signup', component: PlaceholderPage, data: { screenId: 'SC-05' } },
  { path: 'signup/verify', component: PlaceholderPage, data: { screenId: 'SC-06' } },
  { path: 'password-reset', component: PlaceholderPage, data: { screenId: 'SC-07' } },
  { path: 'password-reset/confirm', component: PlaceholderPage, data: { screenId: 'SC-08' } },
  { path: 'unlock', component: PlaceholderPage, data: { screenId: 'SC-09' } },
  { path: 'unlock/confirm', component: PlaceholderPage, data: { screenId: 'SC-10' } },
  { path: 'favorites', component: PlaceholderPage, data: { screenId: 'SC-11' } },
  { path: 'account', component: PlaceholderPage, data: { screenId: 'SC-12' } },
  { path: 'admin/performances', component: PlaceholderPage, data: { screenId: 'SC-13' } },
  {
    path: 'admin/performances/:performanceId',
    component: PlaceholderPage,
    data: { screenId: 'SC-14' },
  },
  // SC-99: 上にない URL（02 の 2.）
  { path: '**', component: ErrorPage, data: { reason: 'page-not-found' } },
];
