/** Xếp những việc có ngày tháng quanh một đỉnh thành một dòng thời gian, việc mới nhất đứng trước. */

import {isMoment} from '../format/moment';
import {isComputed} from './vertexText';

/** Nhiều bảng chỉ ghi năm: "năm_vào: 1999", "từ_năm: 2015". */
const YEAR_KEY = /(^|[ _])(năm|year)([ _]|$)/i;
const isYear = (key, value) => YEAR_KEY.test(key) && Number.isInteger(value) && value > 999 && value < 3000;

const dated = (properties, withYears) => Object.entries(properties ?? {})
    .filter(([key, value]) => !isComputed(key) && (isMoment(value) || (withYears && isYear(key, value))));

/**
 * Ba nguồn: ngày ghi trên chính đỉnh này (ngày sinh), ngày ghi trên quan hệ (làm việc từ ngày), và ngày ghi trên thứ nối thẳng với nó
 * (ngày khám của một lượt khám). Đỉnh cùng loại thì bỏ qua: ngày sinh của người quen không phải là việc của người đang xem.
 *
 * @param self đỉnh đang xem
 * @param vertices Map từ ID, viết thành chữ, tới đỉnh
 * @returns [{year, at, key, edge, other}] `at` là ngày hoặc năm như máy chủ ghi, `edge` và `other` để trống khi là ngày của chính đỉnh
 */
export const timelineOf = (self, edges, vertices) => {
    const events = dated(self.properties, false).map(([key, at]) => ({at, key}));
    for (const edge of edges) {
        const other = vertices.get(String(String(edge.source) === String(self.id) ? edge.target : edge.source));
        const own = dated(edge.properties, true);
        for (const [key, at] of own) events.push({at, key, edge, other});
        if (own.length === 0 && other && other.label !== self.label) {
            for (const [key, at] of dated(other.properties, false)) events.push({at, key, edge, other});
        }
    }
    // Cùng một năm thì việc biết rõ ngày đứng trước việc chỉ biết năm.
    return events.map(event => ({...event, year: String(event.at).slice(0, 4)}))
        .sort((one, two) => two.year.localeCompare(one.year) || String(two.at).localeCompare(String(one.at)));
};
