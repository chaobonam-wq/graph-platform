import {act, renderHook} from '@testing-library/react';
import useSend from './useSend';

const t = key => key;
jest.mock('react-i18next', () => ({...jest.requireActual('react-i18next'), useTranslation: () => ({t})}));

test('hỏng thì giữ lại lý do, gửi lại được thì lý do biến mất', async () => {
    const {result} = renderHook(() => useSend());
    const done = jest.fn();
    await act(() => result.current.send('nối', async () => ({status: 502, message: 'Không nối được tới 10.0.0.5:5432'}), done));
    expect(result.current).toMatchObject({busy: '', problem: 'Không nối được tới 10.0.0.5:5432'});
    expect(done).not.toHaveBeenCalled();

    let answer;
    let sent;
    act(() => { sent = result.current.send('nối', () => new Promise(resolve => { answer = resolve; }), done); });
    expect(result.current).toMatchObject({busy: 'nối', problem: ''});
    await act(async () => { answer({status: 200, data: [1]}); await sent; });
    expect(result.current).toMatchObject({busy: '', problem: ''});
    expect(done).toHaveBeenCalledWith([1]);
});

test('mất mạng thì có câu chung, không kẹt ở trạng thái đang làm', async () => {
    const {result} = renderHook(() => useSend());
    await act(() => result.current.send('nối', () => Promise.reject(new Error('Network Error')), () => {}));
    expect(result.current).toMatchObject({busy: '', problem: 'request.failed'});
});
