/** Đọc câu trả lời mà máy chủ gửi dần từng phần. Mỗi phần là một dòng `data:` chứa JSON có `type`. */

import i18n from '../../i18n';
import {withLanguageHeader} from './languageHeader';
import {handleRequestAuthStatus} from './request';
import {API_BASE} from './base';

const refused = async response => {
    handleRequestAuthStatus(response.status);
    const answer = await response.json().catch(() => null);
    return new Error(answer?.message || i18n.t('ai.stream_failed'));
};

/**
 * @param onEvent nhận từng phần theo đúng thứ tự
 * @returns Promise xong khi máy chủ gửi hết; báo lỗi nếu máy chủ từ chối, gửi phần `error` hoặc mất kết nối giữa chừng
 */
const openStream = async (path, body, {signal, onEvent}) => {
    const response = await fetch(`${API_BASE}${path}`, {
        method: 'POST',
        credentials: 'same-origin',
        signal,
        headers: withLanguageHeader({'Content-Type': 'application/json', Accept: 'text/event-stream, application/json'}),
        body: JSON.stringify(body),
    });
    if (!response.ok) throw await refused(response);
    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let rest = '';
    let last = null;
    for (;;) {
        const {done, value} = await reader.read();
        if (done) break;
        const lines = (rest + decoder.decode(value, {stream: true})).split('\n');
        rest = lines.pop();
        for (const line of lines.filter(one => one.startsWith('data:'))) {
            last = JSON.parse(line.slice(5));
            if (last.type === 'error') throw new Error(last.message);
            onEvent(last);
        }
    }
    if (last?.type !== 'result') throw new Error(i18n.t('ai.stream_failed'));
};

export default openStream;
