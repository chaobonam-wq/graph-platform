import {fireEvent, render, screen} from '@testing-library/react';
import Cell from './Cell';

jest.mock('react-i18next', () => {
    const t = key => key;
    return {...jest.requireActual('react-i18next'), useTranslation: () => ({t})};
});

beforeAll(() => {
    window.matchMedia = () => ({matches: false, addListener() {}, removeListener() {}, addEventListener() {}, removeEventListener() {}});
});

const an = {id: '1:An', label: 'người', properties: {tên: 'An', ngày_sinh: '1976-09-01 00:00:00.000', thu_nhập: 12500000}};
const labels = [{name: 'người', primary_keys: ['tên']}];

it('calls a vertex by its name and shows the rest on click', async () => {
    render(<Cell name="n" value={an} labels={labels} />);
    expect(screen.queryByText(/12/)).toBeNull();
    fireEvent.click(screen.getByText('An').closest('button'));
    expect(await screen.findByText('ngày sinh', undefined, {timeout: 10000})).toBeTruthy();
    expect(screen.getByText('1:An')).toBeTruthy();
});

it('writes paths, lists, empty cells and plain values for reading', () => {
    const works = {id: 'S1', label: 'làm_ở', source: '1:An', target: '2:Mai', properties: {mã: 'HD01', từ_năm: 2024}};
    const text = value => render(<Cell name="lương" value={value} labels={labels} />).container.textContent;
    expect(text([an, works])).toBe('Anngười → làm ởtừ năm: 2024');
    expect(text(null)).toBe('—');
    expect(text(['a', 'b'])).toBe('a, b');
    expect(text({a: 1})).toBe('{"a":1}');
    expect(text('chữ')).toBe('chữ');
});
