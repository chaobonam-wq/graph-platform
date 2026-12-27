import en from '../../../i18n/resources/en-US/modules/analysis.json';
import {OLAP_GROUPS, OLTP_GROUPS} from './algorithms';
import {explain, startValues, toRequest} from './request';

const find = name => [...OLTP_GROUPS, ...OLAP_GROUPS].flatMap(({items}) => items).find(item => item.name === name);
const all = ({fields, more}) => [...fields, ...more];
const t = key => key.split('.').reduce((value, part) => value?.[part], en);

test('sends only what was entered, trimmed, and keeps zero and false', () => {
    const fields = all(find('kout_post'));
    expect(toRequest(fields, {...startValues(fields), source: ' 1:An ', nearest: false, capacity: null, steps: {direction: 'in', skip_degree: undefined}}))
        .toEqual({source: '1:An', max_depth: 2, limit: 1000, nearest: false, steps: {direction: 'in'}});
});

test('turns condition rows into a map and pairs into arrays, and drops empty rules', () => {
    expect(toRequest(all(find('kneighbor_post')), {steps: {
        edge_steps: [{label: ['quen'], properties: [{property: 'từ_năm', value: ' 2020 '}]}, {label: [], properties: []}], vertex_steps: [],
    }})).toEqual({steps: {edge_steps: [{label: ['quen'], properties: {'từ_năm': '2020'}}]}});
    expect(toRequest(all(find('sameneighborsbatch')), {vertex_list: [{vertex: 'An', other: 'Bình'}]})).toEqual({vertex_list: [['An', 'Bình']]});
});

test('starts with one step where a path needs steps, and nests patterns', () => {
    const fields = all(find('customizedcrosspoints'));
    expect(startValues(fields).path_patterns).toEqual([{steps: [{direction: 'both', properties: []}]}]);
    expect(toRequest(fields, {sources: {ids: ['An']}, path_patterns: [{steps: [{direction: 'out', labels: ['quen']}]}]}))
        .toEqual({sources: {ids: ['An']}, path_patterns: [{steps: [{direction: 'out', labels: ['quen']}]}]});
});

test('keeps dotted names of whole-graph parameters in one piece', () => {
    const fields = all(find('pagerank'));
    expect(toRequest(fields, startValues(fields))).toEqual({'pagerank.damping': 0.85, 'compute.max_step': 50, 'pagerank.diff_threshold': 0.00001});
});

test('explains server messages with the names people see', () => {
    expect(explain("Không có đỉnh 'An' ở 'source'", find('shortestPath'), t)).toBe('Không có đỉnh \'An\' ở "Start vertex"');
    expect(explain("'pagerank.damping' phải là số", find('pagerank'), t)).toBe('"Damping factor" phải là số');
    expect(explain(undefined, undefined, t)).toBeUndefined();
});

test('has a name, an explanation and a label for everything it shows', () => {
    for (const [engine, groups] of Object.entries({oltp: OLTP_GROUPS, olap: OLAP_GROUPS})) {
        const {name, about} = en.analysis.algorithm[engine];
        const shown = groups.flatMap(({items}) => items.map(item => item.name));
        expect(Object.keys(name).sort()).toEqual([...shown].sort());
        expect(Object.keys(about).sort()).toEqual([...shown].sort());
        const visit = field => {
            expect(en.analysis.algorithm.field[field.label]).toEqual(expect.any(String));
            [...field.item || [], ...field.more || []].forEach(visit);
        };
        groups.flatMap(({items}) => items).flatMap(all).forEach(visit);
    }
});
