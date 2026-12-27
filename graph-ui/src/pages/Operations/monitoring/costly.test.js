import {fireEvent, render, screen} from '@testing-library/react';
import {MemoryRouter, Route, Routes, useLocation} from 'react-router-dom';
import * as api from '../../../api';
import Costly from './Costly';
import {took} from '../../../utils/format/units';

jest.mock('react-i18next', () => {
    const t = key => key;
    const translation = {t, i18n: {language: 'vi-VN'}};
    return {initReactI18next: {type: '3rdParty', init: jest.fn()}, useTranslation: () => translation};
});
jest.mock('../../../api', () => ({operations: {getCostlyQueries: jest.fn()}}));

const ROW = {space: 'DEFAULT', graph: 'g', place: 'Mặc định / Tập đoàn', times: 3, average: 10, longest: 20, total: 30, share: 0.5, reads: 9, failed: 0, last_run: '2026-12-24 09:00:00'};

const Target = () => {
    const {pathname, search, state} = useLocation();
    return <p>{`${pathname}${search} ${JSON.stringify(state)}`}</p>;
};

const show = () => render(
    <MemoryRouter initialEntries={['/']}>
        <Routes>
            <Route path='/' element={<Costly />} />
            <Route path='*' element={<Target />} />
        </Routes>
    </MemoryRouter>
);

beforeEach(() => {
    window.matchMedia = window.matchMedia || (() => ({matches: false, addListener: jest.fn(), removeListener: jest.fn()}));
    api.operations.getCostlyQueries.mockResolvedValue({status: 200, data: [
        {...ROW, language: 'CYPHER', shape: 'MATCH (n {x: ?}) RETURN n', sample: 'MATCH (n {x: 5}) RETURN n'},
        {...ROW, language: 'ALGORITHM', shape: '{"algorithm":"lạ"}', sample: '{}'},
    ]});
});

test('mở câu ra xem vì sao tốn: mang theo nguyên văn của lần chạy lâu nhất', async () => {
    show();
    expect(await screen.findByText('MATCH (n {x: ?}) RETURN n')).toBeInTheDocument();
    expect(api.operations.getCostlyQueries).toHaveBeenCalledWith(24);
    // Thuật toán không có gì để giải thích nên không có nút.
    expect(screen.getAllByRole('link')).toHaveLength(1);
    fireEvent.click(screen.getByRole('link', {name: 'admin.costly.why'}));
    expect(await screen.findByText('/gremlin/DEFAULT/g?language=cypher {"query":"MATCH (n {x: 5}) RETURN n","explain":true}')).toBeInTheDocument();
});

test('lọc theo tên đồ thị, gõ không dấu cũng được', async () => {
    show();
    await screen.findByText('MATCH (n {x: ?}) RETURN n');
    fireEvent.change(screen.getByRole('searchbox'), {target: {value: 'tap doan'}});
    expect(screen.getByText('MATCH (n {x: ?}) RETURN n')).toBeInTheDocument();
    fireEvent.change(screen.getByRole('searchbox'), {target: {value: 'nơi khác'}});
    expect(screen.queryByText('MATCH (n {x: ?}) RETURN n')).not.toBeInTheDocument();
});

test.each([[0, '0 milliseconds'], [999, '999 milliseconds'], [1234, '1,2 seconds'], [90_000, '1,5 minutes']])('%d ms viết là %s', (value, expected) => {
    expect(took(value, (key, values) => `${values.value} ${key.split('.').pop()}`, 'vi')).toBe(expected);
});
