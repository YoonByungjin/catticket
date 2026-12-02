import { ja } from '../i18n/messages.ja';
import { ko } from '../i18n/messages.ko';
import { SEOUL_DISTRICTS } from './district';

describe('district names (02 3.4, M-21)', () => {
  // 02 の 3.4「区の名前」の表の日本語表示（並びは SEOUL_DISTRICTS の順）
  const JA_NAMES = [
    '鍾路区',
    '中区',
    '龍山区',
    '城東区',
    '広津区',
    '東大門区',
    '中浪区',
    '城北区',
    '江北区',
    '道峰区',
    '蘆原区',
    '恩平区',
    '西大門区',
    '麻浦区',
    '陽川区',
    '江西区',
    '九老区',
    '衿川区',
    '永登浦区',
    '銅雀区',
    '冠岳区',
    '瑞草区',
    '江南区',
    '松坡区',
    '江東区',
  ];

  it('shows the 25 Japanese names of the 02 table', () => {
    expect(SEOUL_DISTRICTS.map((d) => ja[`district.${d}`])).toEqual(JA_NAMES);
  });

  it('uses 鍾 (U+937E), not 鐘 (U+9418), for 종로구', () => {
    expect(ja['district.종로구'].codePointAt(0)).toBe(0x937e);
  });

  it('shows the API value (Korean name) as is in Korean', () => {
    expect(SEOUL_DISTRICTS.map((d) => ko[`district.${d}`])).toEqual([...SEOUL_DISTRICTS]);
  });
});
