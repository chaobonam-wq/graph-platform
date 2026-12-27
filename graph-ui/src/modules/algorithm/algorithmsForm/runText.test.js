import i18n from '../../../i18n';
import {OLAP_GROUPS, OLTP_GROUPS} from './algorithms';
import {startValues, toRequest} from './request';
import {describe as write, readRun, toValues} from './runText';

const read = (algorithm, params) => readRun(JSON.stringify({algorithm, params}));
const texts = ({algorithm, params}) => write(algorithm, params, i18n.getFixedT('vi-VN')).map(({label, text}) => `${label}: ${text}`);

test('writes a run the way its form shows it, leaving out what was not changed', () => {
    expect(texts(read('shortestPath', {source: '1:Nguyễn Văn An', target: '2:Sao Mai', max_depth: 10, direction: 'out'})))
        .toEqual(['Đỉnh bắt đầu: Nguyễn Văn An', 'Đỉnh kết thúc: Sao Mai', 'Đi theo chiều cạnh: Chiều đi ra']);
    expect(texts(read('sameneighborsbatch', {vertex_list: [['1:An', '1:Bình'], [5, 6]], direction: 'both'})))
        .toEqual([expect.stringMatching(/: An – Bình; 5 – 6$/)]);
    expect(texts(read('sssp', {'sssp.source': '1:An'}))).toEqual(['Đỉnh bắt đầu: An']);
});

test('ignores what is not an algorithm known here', () => {
    expect(readRun('g.V()')).toBeNull();
    expect(readRun('null')).toBeNull();
    expect(read('old_one', {})).toBeNull();
    expect(read('sssp', {}).engine).toBe('olap');
});

test('puts the parameters back into the form so that running again sends the same', () => {
    const same = (name, params) => {
        const {algorithm} = read(name, params);
        const fields = [...algorithm.fields, ...algorithm.more];
        expect(toRequest(fields, toValues(algorithm, params))).toEqual(params);
    };
    same('kout_post', {source: '1:An', max_depth: 3, nearest: false, steps: {direction: 'in', edge_steps: [{label: ['quen'], properties: {từ_năm: '2020'}}]}});
    same('sameneighborsbatch', {vertex_list: [['An', 'Bình']], direction: 'both'});
    same('customizedpaths', {sources: {label: ['người'], properties: {tên: 'An'}}, steps: [{direction: 'out', labels: ['quen']}], sort_by: 'incr'});
    for (const algorithm of [...OLTP_GROUPS, ...OLAP_GROUPS].flatMap(({items}) => items)) {
        const fields = [...algorithm.fields, ...algorithm.more];
        same(algorithm.name, toRequest(fields, startValues(fields)));
    }
});

test('keeps an emptied limit empty instead of filling the usual one in again', () => {
    expect(toValues(read('kout_post', {source: 'An'}).algorithm, {source: 'An'})).toMatchObject({limit: null});
});
