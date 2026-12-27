import {useState} from 'react';
import {createEvent, fireEvent, render, screen} from '@testing-library/react';
import enterSubmits from './enterSubmits';

const save = jest.fn();
const Box = ({disabled = false, children}) => {
    const [text, setText] = useState('');
    return (
        <div className='ant-modal'>
            <form>
                <input aria-label='tên' value={text} onChange={event => setText(event.target.value)} />
                <textarea aria-label='ghi chú' />
                <div className='ant-select'><input aria-label='chọn' role='combobox' aria-expanded='false' aria-controls='none' /></div>
                {children}
            </form>
            <div className='ant-modal-footer'>
                <button>Hủy</button>
                <button className='ant-btn-primary' disabled={disabled} onClick={save}>Lưu</button>
            </div>
        </div>
    );
};
const enter = (name, more) => fireEvent.keyDown(screen.getByLabelText(name), {key: 'Enter', ...more});

beforeEach(() => {
    save.mockClear();
    document.addEventListener('keydown', enterSubmits);
});
afterEach(() => document.removeEventListener('keydown', enterSubmits));

it('presses the main button once and stops the browser from sending the form again', () => {
    render(<Box />);
    const field = screen.getByLabelText('tên');
    const event = createEvent.keyDown(field, {key: 'Enter'});
    fireEvent(field, event);
    expect(save).toHaveBeenCalledTimes(1);
    expect(event.defaultPrevented).toBe(true);
});

it('leaves alone the fields that need Enter for themselves, and half-typed words', () => {
    render(<Box />);
    enter('ghi chú');
    enter('chọn');
    enter('tên', {isComposing: true});
    enter('tên', {shiftKey: true});
    expect(save).not.toHaveBeenCalled();
});

it('does nothing when the button is off or the form sends itself', () => {
    const {rerender} = render(<Box disabled />);
    enter('tên');
    rerender(<Box><button type='submit'>Gửi</button></Box>);
    enter('tên');
    expect(save).not.toHaveBeenCalled();
});
