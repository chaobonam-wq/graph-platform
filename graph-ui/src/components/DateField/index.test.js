import {fireEvent, render, screen} from '@testing-library/react';
import DateField from './index';

let language = 'vi-VN';
jest.mock('react-i18next', () => ({...jest.requireActual('react-i18next'), useTranslation: () => ({t: key => key, i18n: {language}})}));

beforeAll(() => {
    window.matchMedia = window.matchMedia || (() => ({matches: false, addListener: () => {}, removeListener: () => {}, addEventListener: () => {}, removeEventListener: () => {}}));
});

const type = text => {
    const box = screen.getByRole('textbox');
    expect(box).not.toHaveAttribute('readonly');
    fireEvent.mouseDown(box);
    fireEvent.change(box, {target: {value: text}});
    fireEvent.keyDown(box, {key: 'Enter', code: 'Enter', keyCode: 13});
};

test('gõ ngày theo cách của người Việt, gửi đi đúng dạng máy chủ nhận', async () => {
    language = 'vi-VN';
    const change = jest.fn();
    render(<DateField onChange={change} />);
    type('01/02/2025');
    expect(change).toHaveBeenLastCalledWith('2025-02-01');
    type('01/02/2025 08:30');
    expect(change).toHaveBeenLastCalledWith('2025-02-01 08:30:00');
});

test('chỉ hiện giờ khi có giờ, và chữ không phải ngày thì để trống', () => {
    language = 'vi-VN';
    const {rerender} = render(<DateField value='2026-08-19 00:00:00.000' />);
    expect(screen.getByRole('textbox')).toHaveValue('19/08/2026');
    rerender(<DateField value='2026-08-19 16:37:23.000' />);
    expect(screen.getByRole('textbox')).toHaveValue('19/08/2026 16:37:23');
    rerender(<DateField value='khoảng năm 2020' />);
    expect(screen.getByRole('textbox')).toHaveValue('');
});

test('tiếng Anh giữ thứ tự năm, tháng, ngày', () => {
    language = 'en-US';
    render(<DateField value='2026-08-19' />);
    expect(screen.getByRole('textbox')).toHaveValue('2026-08-19');
});
