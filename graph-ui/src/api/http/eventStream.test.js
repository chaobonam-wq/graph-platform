import {TextDecoder, TextEncoder} from 'util';
import openStream from './eventStream';

jest.mock('./request', () => ({handleRequestAuthStatus: jest.fn()}));
jest.mock('../../i18n', () => ({t: key => key, language: 'vi-VN'}));

const encoder = new TextEncoder();

/** Câu trả lời gồm những mảnh byte này, mảnh nào cũng có thể cắt giữa một dòng hoặc giữa một chữ có dấu. */
const answer = (pieces, {status = 200, body} = {}) => {
    const rest = [...pieces];
    global.fetch = jest.fn().mockResolvedValue({
        ok: status === 200, status, json: async () => body,
        body: {getReader: () => ({read: async () => (rest.length > 0 ? {done: false, value: rest.shift()} : {done: true})})},
    });
};

const cut = (text, size) => {
    const bytes = encoder.encode(text);
    return Array.from({length: Math.ceil(bytes.length / size)}, (_, i) => bytes.slice(i * size, (i + 1) * size));
};

const open = async () => {
    const events = [];
    await openStream('/x', {question: 'hỏi'}, {onEvent: event => events.push(event)});
    return events;
};

beforeAll(() => {
    global.TextDecoder = global.TextDecoder ?? TextDecoder;
});

test.each([1, 3, 7, 1000])('ghép lại đúng dù mạng cắt mỗi %i byte', async size => {
    answer(cut('data:{"type":"delta","text":"Nguyễn Văn"}\n\ndata:{"type":"result","answer":"Nguyễn Văn An"}\n\n', size));
    expect(await open()).toEqual([{type: 'delta', text: 'Nguyễn Văn'}, {type: 'result', answer: 'Nguyễn Văn An'}]);
});

test('phần lỗi, mất kết nối giữa chừng và bị từ chối đều thành lỗi có câu nói rõ', async () => {
    answer(cut('data:{"type":"error","message":"Dịch vụ quá tải"}\n\n', 9));
    await expect(open()).rejects.toThrow('Dịch vụ quá tải');
    answer(cut('data:{"type":"delta","text":"dở"}\n\n', 9));
    await expect(open()).rejects.toThrow('ai.stream_failed');
    answer([], {status: 409, body: {message: 'Chưa có mô hình nào'}});
    await expect(open()).rejects.toThrow('Chưa có mô hình nào');
});
