import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormGroup } from '@angular/forms';
import { LanguageService } from '../../../core/i18n/language.service';
import { BROWSER_STORAGE } from '../../../core/storage/safe-storage';
import { ko } from '../testing/fixtures';
import { EMPTY_CONDITION, SearchCondition } from './search-condition';
import { SearchForm } from './search-form';

/** テストからフォームの値を入れる（画面の部品の操作の代わり） */
interface FormAccess {
  form: FormGroup;
}

interface View {
  fixture: ComponentFixture<SearchForm>;
  el: HTMLElement;
  form: FormGroup;
  emitted: SearchCondition[];
}

describe('SearchForm (02 SC-01 search conditions)', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: BROWSER_STORAGE, useValue: null },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    document.documentElement.lang = '';
  });

  async function create(
    inputs: { condition?: SearchCondition; boundsAvailable?: boolean } = {},
  ): Promise<View> {
    const fixture = TestBed.createComponent(SearchForm);
    if (inputs.condition) {
      fixture.componentRef.setInput('condition', inputs.condition);
    }
    if (inputs.boundsAvailable !== undefined) {
      fixture.componentRef.setInput('boundsAvailable', inputs.boundsAvailable);
    }
    const emitted: SearchCondition[] = [];
    fixture.componentInstance.submitted.subscribe((c) => emitted.push(c));
    await fixture.whenStable();
    const form = (fixture.componentInstance as unknown as FormAccess).form;
    return { fixture, el: fixture.nativeElement as HTMLElement, form, emitted };
  }

  function submit(el: HTMLElement): void {
    (el.querySelector('.ct-search__submit') as HTMLButtonElement).click();
  }

  it('has labelled fields and buttons (ko)', async () => {
    const { el } = await create();
    const labels = Array.from(el.querySelectorAll('mat-label')).map((l) => l.textContent?.trim());
    expect(labels).toEqual(['기간', '구', '장르', '키워드(공연명)']);
    expect(
      Array.from(el.querySelectorAll('.ct-search__place-option')).map((b) =>
        b.textContent?.trim(),
      ),
    ).toEqual(['구', '지도 범위', '공연장']);
    expect(el.querySelector('.ct-search__group[role="group"]')?.getAttribute('aria-labelledby')).toBe(
      'ct-search-status',
    );
    expect(el.querySelector('.ct-search__submit')?.textContent?.trim()).toBe('검색');
    expect(el.querySelector('.ct-search__clear')?.textContent?.trim()).toBe('조건 지우기');
    expect(el.querySelector('input[type="search"]')?.getAttribute('maxlength')).toBe('100');
  });

  it('shows the labels in Japanese', async () => {
    TestBed.inject(LanguageService).switchTo('ja');
    const { el } = await create();
    expect(el.querySelector('.ct-search__submit')?.textContent?.trim()).toBe('検索');
    expect(el.querySelector('.ct-search__clear')?.textContent?.trim()).toBe('条件をクリア');
  });

  it('emits the conditions only when 「검색」 is pressed', async () => {
    const { fixture, el, form, emitted } = await create();
    form.patchValue({
      range: { start: new Date(2026, 10, 6), end: new Date(2026, 10, 30) },
      districts: ['종로구', '마포구'],
      genres: ['GGGA'],
      upcoming: true,
      keyword: '  유령  ',
    });
    await fixture.whenStable();
    expect(emitted).toHaveLength(0);
    submit(el);
    expect(emitted).toEqual([
      {
        from: '2026-11-06',
        to: '2026-11-30',
        placeMode: 'district',
        districts: ['종로구', '마포구'],
        venue: null,
        genres: ['GGGA'],
        statuses: ['upcoming'],
        keyword: '유령',
      },
    ]);
  });

  it('clears the previous place value when another place mode is chosen (P-04)', async () => {
    const { fixture, el, form, emitted } = await create();
    form.patchValue({ districts: ['종로구'] });
    form.get('placeMode')?.setValue('bounds');
    await fixture.whenStable();
    expect(el.querySelector('mat-select[formcontrolname="districts"]')).toBeNull();
    submit(el);
    expect(emitted[0].placeMode).toBe('bounds');
    expect(emitted[0].districts).toEqual([]);
  });

  it('cannot choose the map range when the map is unavailable (02 6.1)', async () => {
    const { el, emitted } = await create({
      condition: { ...EMPTY_CONDITION, placeMode: 'bounds' },
      boundsAvailable: false,
    });
    const buttons = Array.from(
      el.querySelectorAll('.ct-search__place-option button'),
    ) as HTMLButtonElement[];
    expect(buttons.map((b) => b.disabled)).toEqual([false, true, false]);
    // 地図の範囲の条件は区の方法に戻る
    expect(el.querySelector('mat-select[formcontrolname="districts"]')).not.toBeNull();
    submit(el);
    expect(emitted[0].placeMode).toBe('district');
  });

  it('「조건 지우기」 resets the fields without searching', async () => {
    const { fixture, el, emitted } = await create({
      condition: { ...EMPTY_CONDITION, keyword: '고양이', genres: ['GGGA'] },
    });
    const keyword = el.querySelector('input[type="search"]') as HTMLInputElement;
    expect(keyword.value).toBe('고양이');
    (el.querySelector('.ct-search__clear') as HTMLButtonElement).click();
    await fixture.whenStable();
    expect(keyword.value).toBe('');
    expect(emitted).toHaveLength(0);
    submit(el);
    expect(emitted[0]).toEqual(EMPTY_CONDITION);
  });

  it('looks up venues with API-06 and uses the chosen one as venueId', async () => {
    const { fixture, el, form, emitted } = await create();
    vi.useFakeTimers();
    try {
      form.get('placeMode')?.setValue('venue');
      form.get('venue')?.setValue('  샤롯데 ');
      vi.advanceTimersByTime(300);
      const req = http.expectOne((r) => r.url === '/api/venues');
      expect(req.request.params.get('keyword')).toBe('샤롯데');
      expect(req.request.params.get('lang')).toBe('ko');
      req.flush({ items: [{ venueId: 'FC001247', name: ko('샤롯데씨어터') }] });

      // 候補を選ばずに文字だけのときは会場の条件にしない
      submit(el);
      expect(emitted[0].venue).toBeNull();

      form
        .get('venue')
        ?.setValue({ venueId: 'FC001247', name: ko('샤롯데씨어터') }, { emitEvent: false });
      fixture.detectChanges();
      submit(el);
      expect(emitted[1].venue?.venueId).toBe('FC001247');
      expect(emitted[1].placeMode).toBe('venue');
    } finally {
      vi.useRealTimers();
    }
  });
});
