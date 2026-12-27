import _ from 'lodash';

/** Mỗi nhóm hiện tối đa chừng này dòng. */
export const SHOWN = 100;

const NUMBERS = ['jaccardsimilarity', 'adamic_adar', 'resource_allocation', 'weight'];
const TABLES = ['jaccardsimilarity', 'ranks', 'distances'];


/**
 * Gom các con số mà máy chủ trả kèm hình thành từng nhóm; nhóm có một giá trị, hoặc nhiều dòng.
 *
 * @param named đổi ID của đỉnh thành tên
 */
export const readScores = (data, named = id => id) => {
    const table = (title, scores, more) => (
        {title, rows: Object.entries(scores).map(([id, value]) => ({text: named(id), value})), ...more});
    const names = (title, items, more) => ({title, rows: items.map(id => ({text: named(id)})), ...more});
    const {rankslist = [], similars = {}, crosspoints, found = [], paths = [], weights} = data;
    const pairs = Array.isArray(found[0]);
    return [
        ...NUMBERS.filter(key => typeof data[key] === 'number').map(key => ({title: key, value: data[key]})),
        ...TABLES.filter(key => _.isPlainObject(data[key])).map(key => table(key, data[key])),
        ...rankslist.slice(1).map((layer, index) => table('layer', layer, {number: index + 1})),
        ...Object.entries(similars).map(([vertex, items]) => (
            {title: 'similars', vertex: named(vertex), rows: items.map(({id, score}) => ({text: named(id), value: score}))})),
        ...(crosspoints ? [names('crosspoints', crosspoints)] : []),
        ...(pairs ? found.map((items, index) => names('pair', items, {number: index + 1})) : [names('found', found)]),
        {title: 'paths', rows: paths.map((path, index) => (
            {text: path.map(named).join(' → '), value: weights ? _.sum(weights[index]) : path.length - 1}))},
    ].filter(({value, rows = []}) => value !== undefined || rows.length > 0)
        .map((group, key) => ({...group, key, rows: group.rows?.map((row, index) => ({...row, key: index}))}));
};

/** Những đỉnh cần tô nổi trên hình: chỗ bắt đầu và chỗ kết thúc. */
export const readEnds = ({paths = []}, {source, vertex, sources, target, other, targets}, view) => {
    const starts = [source ?? vertex ?? sources?.ids ?? (Array.isArray(sources) ? sources : [])].flat();
    const startNodes = _.uniq([...starts, ...(sources ? paths.map(_.first) : [])]);
    const endNodes = _.uniq([target ?? other ?? [], ...(targets ? paths.map(_.last) : [])].flat());
    const startId = view?.vertices?.find(({id}) => String(id) === String(startNodes[0]))?.id;
    return {startId, startNodes, endNodes, paths};
};
