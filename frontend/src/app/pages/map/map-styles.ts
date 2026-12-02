/// <reference types="google.maps" />
import { ColorScheme } from '../../core/theme/theme.service';

/** 最初の地図の中心: ソウル市庁の付近（02 の SC-01） */
export const SEOUL_CITY_HALL: google.maps.LatLngLiteral = { lat: 37.5663, lng: 126.9779 };
/** 最初のズーム（ソウルの中心部が入る大きさ） */
export const INITIAL_ZOOM = 12;
/** 会場を選んだときに、半径 500m の円が見える大きさまで寄せる */
export const VENUE_ZOOM = 15;
/** 周辺の半径（03 の 4.5） */
export const SURROUNDING_RADIUS_METERS = 500;

/**
 * map ID のない地図が colorScheme で暗くなるか（02 の 3.8「実装で確かめること」）。
 * 実際の地図で暗くならなければ false にする: 地図だけライト表示のまま、印・円もライトの値になる（07 の 4.5）。
 */
export const DARK_MAP_SUPPORTED = true;

/** 地図の上の自作の部分の色（07 の 2.1.1・2.1.3 の参考の値。地図は CSS の変数を読めないため値で持つ） */
interface MapPalette {
  readonly primary: string;
  readonly onPrimary: string;
  readonly surface: string;
  readonly onSurface: string;
}

const PALETTES: Record<ColorScheme, MapPalette> = {
  light: { primary: '#5148D7', onPrimary: '#FFFFFF', surface: '#F8F9FF', onSurface: '#121C2A' },
  dark: { primary: '#C3C0FF', onPrimary: '#1F00A4', surface: '#091421', onSurface: '#D9E3F6' },
};

/** 地図を作るときの表示。印・円の色はアプリではなく地図の表示に合わせる（02 の 3.8、07 の 4.5） */
export function mapSchemeFor(appScheme: ColorScheme): ColorScheme {
  return DARK_MAP_SUPPORTED ? appScheme : 'light';
}

/** 地図の設定。colorScheme は地図を作るときにだけ効く（02 の 3.8） */
export function mapOptions(
  scheme: ColorScheme,
  view: { center: google.maps.LatLngLiteral; zoom: number },
): google.maps.MapOptions {
  return {
    center: view.center,
    zoom: view.zoom,
    colorScheme: scheme === 'dark' ? 'DARK' : 'LIGHT',
  };
}

/** 押せる範囲 44px の箱（07 の 2.6・4.5） */
const HIT_BOX = 44;

function svgUrl(body: string): string {
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${HIT_BOX}" height="${HIT_BOX}" viewBox="0 0 ${HIT_BOX} ${HIT_BOX}">${body}</svg>`;
  return 'data:image/svg+xml;charset=UTF-8,' + encodeURIComponent(svg);
}

function boxIcon(body: string): google.maps.Icon {
  const center = HIT_BOX / 2;
  return {
    url: svgUrl(body),
    size: new google.maps.Size(HIT_BOX, HIT_BOX),
    scaledSize: new google.maps.Size(HIT_BOX, HIT_BOX),
    anchor: new google.maps.Point(center, center),
    labelOrigin: new google.maps.Point(center, center),
  };
}

/**
 * 会場の印（07 の 4.5）: 見た目 32px の円（背景 primary）、押せる範囲 44px。
 * 選択中は 40px にし、surface の色の枠（2px）を付ける。中に公演の数（on-primary、label-medium）。
 */
export function venueMarkerOptions(
  scheme: ColorScheme,
  count: number,
  title: string,
  selected: boolean,
): google.maps.MarkerOptions {
  const p = PALETTES[scheme];
  const c = HIT_BOX / 2;
  const body = selected
    ? `<circle cx="${c}" cy="${c}" r="19" fill="${p.primary}" stroke="${p.surface}" stroke-width="2"/>`
    : `<circle cx="${c}" cy="${c}" r="16" fill="${p.primary}"/>`;
  return {
    title,
    // キーボードで選べるようにする（Tab で印へ、矢印キーで印の間を移り、Enter・Space で選ぶ）。
    // 最適化した印は1つの静的な描画にまとめられ、フォーカスを受け取れない。公式の例（Marker Accessibility）は
    // title・click のリスナー・optimized: false の3つで印をフォーカスできるようにしている（click は (mapClick) で付く）
    optimized: false,
    icon: boxIcon(body),
    label: { text: String(count), color: p.onPrimary, fontSize: '12px', fontWeight: '500' },
    // 選択中の印を上に出す
    zIndex: selected ? 2 : 1,
  };
}

/** 駅の印の円の直径。07 の 4.5 に大きさの指定がないので、会場の印（32px）より小さくして区別する */
const STATION_DIAMETER = 28;

/**
 * 駅の印（07 の 4.5）: on-surface の円に surface の色の train アイコン。
 * アイコンは同梱の Material Symbols のフォント（ADR 0016）を印の文字に使う。
 * 押せない（駅の情報は会場の情報の一覧に出す）ので、44px の決まり（07 の 2.6）の対象外。
 */
export function stationMarkerOptions(
  scheme: ColorScheme,
  title: string,
): google.maps.MarkerOptions {
  const p = PALETTES[scheme];
  const c = HIT_BOX / 2;
  return {
    title,
    clickable: false,
    icon: boxIcon(
      `<circle cx="${c}" cy="${c}" r="${STATION_DIAMETER / 2}" fill="${p.onSurface}"/>`,
    ),
    label: {
      text: 'train',
      color: p.surface,
      fontSize: '18px',
      fontFamily: 'Material Symbols Outlined',
    },
    // 会場の印（1・2）の下に置く
    zIndex: 0,
  };
}

/** 現在地の印の円の直径。07 の 4.5 に大きさの指定がないので、会場の印（32px）・駅の印（28px）より小さくして区別する */
const CURRENT_LOCATION_DIAMETER = 20;

/**
 * 現在地の印（07 の 4.5）: primary の円に surface の色の枠。押せない（44px の決まりの対象外）。
 * 会場の印・駅の印より上に出す（現在地を見失わないため）。
 */
export function currentLocationMarkerOptions(
  scheme: ColorScheme,
  title: string,
): google.maps.MarkerOptions {
  const p = PALETTES[scheme];
  const c = HIT_BOX / 2;
  return {
    title,
    clickable: false,
    icon: boxIcon(
      `<circle cx="${c}" cy="${c}" r="${CURRENT_LOCATION_DIAMETER / 2}" fill="${p.primary}" stroke="${p.surface}" stroke-width="3"/>`,
    ),
    zIndex: 3,
  };
}

/** 半径 500m の円（07 の 4.5）: 線 primary、塗り primary の 12% */
export function surroundingCircleOptions(scheme: ColorScheme): google.maps.CircleOptions {
  const p = PALETTES[scheme];
  return {
    strokeColor: p.primary,
    strokeWeight: 2,
    fillColor: p.primary,
    fillOpacity: 0.12,
    clickable: false,
  };
}
