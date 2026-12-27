import {fireEvent, render, screen} from '@testing-library/react';
import TimeField from './index';

beforeAll(() => {
    window.matchMedia = jest.fn(() => ({matches: false, addListener: jest.fn(), removeListener: jest.fn()}));
});

it('hiện và trả về giờ kiểu 24 giờ', () => {
    const onChange = jest.fn();
    render(<TimeField value='14:30' onChange={onChange} />);
    const input = screen.getByRole('textbox');
    expect(input).toHaveValue('14:30');
    fireEvent.mouseDown(input);
    fireEvent.change(input, {target: {value: '2:05'}});
    fireEvent.keyDown(input, {key: 'Enter', keyCode: 13});
    expect(onChange).toHaveBeenLastCalledWith('02:05');
});
