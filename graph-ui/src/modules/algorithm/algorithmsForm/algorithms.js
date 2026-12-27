/**
 * Mọi thuật toán chạy được từ giao diện: tên mà máy chủ biết, và những ô cần nhập. Thêm thuật toán thì chỉ thêm vào đây.
 *
 * Mỗi ô có `kind` (cách nhập, xem Field.js), `label` (chữ hiện ra, ở analysis.algorithm.field) và `name` (tên tham số, viết
 * thành mảng khi nó nằm trong một tham số khác). Ô `list` gồm nhiều dòng, mỗi dòng có các ô trong `item`.
 */

const number = (label, name, initial, min, max, step = 1) => ({kind: 'number', label, name, initial, min, max, step});
const limit = (label, name = label, initial = undefined) => ({...number(label, name, initial, 1), unlimited: true});
const share = (label, name, initial, min = 0, step = 0.05) => number(label, name, initial, min, 1, step);
const choice = (label, name, options, initial = options[0]) => ({kind: 'choice', label, name, options, initial});
const flag = (label, name, initial) => ({kind: 'flag', label, name, initial});
const vertex = (label, name = label) => ({kind: 'vertex', label, name, required: true});
const property = (label, name, type) => ({kind: 'property', label, name, type});
const cypher = (label, name, example, required = false) => ({kind: 'cypher', label, name, example, required});
const list = (label, name, item, rest) => ({kind: 'list', label, name, item, ...rest});

const inside = (parent, name) => parent ? [parent, name] : name;
const direction = (name, initial = 'both') => choice('direction', name, ['out', 'in', 'both'], initial);
const conditions = name => list('conditions', name, [
    {...property('property', 'property'), required: true}, {kind: 'text', label: 'value', name: 'value', required: true},
], {inline: true, as: 'map'});

/* ---- Thuật toán đi từ vài đỉnh, có kết quả ngay ---- */

const SOURCE = vertex('source');
const TARGET = vertex('target');
const PAIR = [vertex('vertex'), vertex('other')];
const CAPACITY = limit('capacity');
const depth = (initial, least = 1, most = 5000) => number('max_depth', 'max_depth', initial, least, most);
const some = initial => limit('limit', 'limit', initial);

/** Đi theo những cạnh nào. */
const walk = parent => [
    direction(inside(parent, 'direction')),
    {kind: 'labels', label: 'edge_labels', name: inside(parent, 'labels'), of: 'edge'},
];
const degrees = parent => [
    limit('max_degree', inside(parent, 'max_degree')), number('skip_degree', inside(parent, 'skip_degree'), undefined, 1, 10000000),
];
const narrow = parent => [conditions(inside(parent, 'properties')), ...degrees(parent)];
/** Như trên, nhưng mỗi loại cạnh và mỗi loại đỉnh có điều kiện riêng. */
const rules = parent => [
    direction(inside(parent, 'direction')),
    list('edge_rules', inside(parent, 'edge_steps'), [
        {kind: 'labels', label: 'edge_labels', name: 'label', of: 'edge'}, conditions('properties')]),
    list('vertex_rules', inside(parent, 'vertex_steps'), [
        {kind: 'labels', label: 'vertex_labels', name: 'label', of: 'vertex'}, conditions('properties')]),
];
/** Chọn một nhóm đỉnh bằng ID, hoặc bằng loại và thuộc tính. */
const pick = name => ({kind: 'group', label: name, name, item: [
    {kind: 'vertices', label: 'ids', name: 'ids'}, {kind: 'labels', label: 'vertex_labels', name: 'label', of: 'vertex'},
    conditions('properties'),
]});
const path = extra => list('steps', 'steps', [...walk(), ...extra], {more: narrow(), least: 1});

export const OLTP_GROUPS = [
    {key: 'neighbors', items: [
        {name: 'kout_post', layout: 'radial', fields: [SOURCE, depth(2), ...rules('steps')],
            more: [flag('nearest', 'nearest', true), some(1000), ...degrees('steps'), CAPACITY]},
        {name: 'kneighbor_post', layout: 'radial', fields: [SOURCE, depth(2), ...rules('steps')],
            more: [some(1000), ...degrees('steps'), CAPACITY]},
        {name: 'sameNeighbors', layout: 'relationship', fields: [...PAIR, ...walk()], more: [some(), ...narrow()]},
        {name: 'sameneighborsbatch', layout: 'relationship', fields: [
            list('vertex_list', 'vertex_list', PAIR, {inline: true, as: 'pairs', least: 1}), ...walk()], more: [some(), ...narrow()]},
        {name: 'egonet', fields: [{kind: 'vertices', label: 'sources', name: 'sources', required: true}, depth(1), ...rules('steps')],
            more: [some(1000), ...degrees('steps'), CAPACITY]},
    ]},
    {key: 'paths', items: [
        {name: 'shortestPath', layout: 'relationship', fields: [SOURCE, TARGET, depth(10), ...walk()], more: [...narrow(), CAPACITY]},
        {name: 'allshortestpaths', fields: [SOURCE, TARGET, depth(10), ...walk()], more: [...narrow(), CAPACITY]},
        {name: 'weightedshortestpath', fields: [SOURCE, TARGET, property('weight', 'weight', 'number'), ...walk()],
            more: [...narrow(), CAPACITY]},
        {name: 'singlesourceshortestpath', fields: [SOURCE, property('weight', 'weight', 'number'), ...walk(), some(100)],
            more: [...narrow(), CAPACITY]},
        {name: 'multinodeshortestpath', layout: 'relationship', fields: [pick('vertices'), depth(10), ...walk('step')],
            more: [...narrow('step'), CAPACITY]},
        {name: 'paths', fields: [SOURCE, TARGET, depth(5), ...walk(), some(100)], more: [...narrow(), CAPACITY]},
        {name: 'advancedPaths', layout: 'relationship', fields: [
            pick('sources'), pick('targets'), depth(5), flag('nearest', 'nearest', true), ...walk('step'), some(100)],
        more: [...narrow('step'), CAPACITY]},
        {name: 'customizedpaths', layout: 'forceAtlas', fields: [
            pick('sources'),
            path([property('weight', 'weight_by', 'number'), number('default_weight', 'default_weight', undefined, 0), limit('sample')]),
            choice('sort_by', 'sort_by', ['none', 'incr', 'decr']), some(100)], more: [CAPACITY]},
        {name: 'templatepaths', layout: 'forceAtlas', fields: [
            pick('sources'), pick('targets'), path([number('max_times', 'max_times', 1, 1, 5000)]),
            flag('with_ring', 'with_ring', false), some(100)], more: [CAPACITY]},
        {name: 'crosspoints', layout: 'grid', fields: [SOURCE, TARGET, depth(5), ...walk(), some(100)], more: [...narrow(), CAPACITY]},
        {name: 'customizedcrosspoints', layout: 'relationship', fields: [
            pick('sources'), list('path_patterns', 'path_patterns', [path([])], {least: 1}), some(100)], more: [CAPACITY]},
        {name: 'rings', fields: [SOURCE, depth(5), flag('source_in_ring', 'source_in_ring', true), ...walk(), some(100)],
            more: [...narrow(), CAPACITY]},
        {name: 'rays', layout: 'forceAtlas', fields: [SOURCE, depth(3), ...walk(), some(100)], more: [...narrow(), CAPACITY]},
    ]},
    {key: 'similarity', items: [
        {name: 'jaccardSimilarity', layout: 'relationship', fields: [...PAIR, ...walk()], more: narrow()},
        {name: 'jaccardSimilarity_post', fields: [vertex('vertex'), ...rules('step'), limit('limit', 'top', 10)], more: [...degrees('step'), CAPACITY]},
        {name: 'adamicadar', layout: 'relationship', fields: [...PAIR, ...walk()], more: narrow()},
        {name: 'resourceallocation', layout: 'relationship', fields: [...PAIR, ...walk()], more: narrow()},
        {name: 'fusiformsimilarity', fields: [
            pick('sources'), ...walk(), share('shared', 'alpha', 0.5, 0.01), number('min_neighbors', 'min_neighbors', 2, 1),
            flag('with_intermediary', 'with_intermediary', true), some(100)],
        more: [limit('top'), number('min_similars', 'min_similars', undefined, 1), property('group_property', 'group_property'),
            number('min_groups', 'min_groups', undefined, 1), ...narrow(), CAPACITY]},
        {name: 'personalrank', fields: [
            SOURCE, {kind: 'label', label: 'edge_label', name: 'label', of: 'edge', required: true}, share('damping', 'alpha', 0.85, 0.01),
            depth(5, 2, 50), choice('with_label', 'with_label', ['both_label', 'same_label', 'other_label']), some(100)],
        more: [share('threshold', 'max_diff', 0.0001, 0.000001, 0.0001), ...narrow(), CAPACITY]},
        {name: 'neighborrank', fields: [
            SOURCE, share('damping', 'alpha', 0.85, 0.01), path([number('top', 'top', 100, 1, 1000)])], more: [CAPACITY]},
    ]},
];

/* ---- Thuật toán tính trên toàn đồ thị, chạy nền ---- */

const rounds = initial => number('max_step', 'compute.max_step', initial, 1, 10000);
const threshold = (name, initial) => share('threshold', name, initial, 0, 0.00001);
const sampleRate = name => share('sample_rate', name, 1, 0, 0.1);
const most = name => number('limit', name, 1000, 1, 100000);

/** Tính trên một phần đồ thị, và dùng bao nhiêu nhân máy. */
const PART = [
    cypher('vertex_filter', 'filter.vertex_expr', 'n:người AND n.tuổi >= 18'),
    cypher('edge_filter', 'filter.edge_expr', "type(r) = 'quen'"),
    {...number('threads', 'compute.parallel', undefined, 1, 1000), automatic: true},
];
const modularity = name => [
    property('weight', `${name}.edge_weight_property`, 'number'), number('resolution', `${name}.resolution`, 1, 0, 1000, 0.1),
    rounds(10), number('passes', `${name}.step`, 10, 1, 10000), share('gain', `${name}.threshold`, 0.0000001, 0, 0.0000001),
];
const likeness = (name, shared, least, top) => [
    direction(`${name}.direction`), share('shared', `${name}.alpha`, shared, 0.01), number('min_neighbors', `${name}.min_neighbors`, least, 1),
    number('top', `${name}.top`, top, 1, 1000),
];
const busy = name => number('skip_degree', `${name}.skip_degree`, 1000, 1);
const onPart = items => items.map(item => ({more: PART, ...item}));

export const OLAP_GROUPS = [
    {key: 'importance', items: onPart([
        {name: 'pagerank', fields: [
            share('damping', 'pagerank.damping', 0.85), rounds(50), threshold('pagerank.diff_threshold', 0.00001)]},
        {name: 'ppr', fields: [
            vertex('source', 'ppr.source'), share('damping', 'ppr.damping', 0.85), rounds(50), threshold('ppr.diff_threshold', 0.00001)]},
        {name: 'degree', fields: [direction('degree.direction')]},
        {name: 'closeness_centrality', fields: [
            flag('improved', 'closeness_centrality.wf_improved', true), sampleRate('closeness_centrality.sample_rate')]},
        {name: 'betweenness_centrality', fields: [
            flag('endpoints', 'betweenness_centrality.use_endpoint', false), sampleRate('betweenness_centrality.sample_rate')]},
        {name: 'stress_centrality', fields: [sampleRate('stress_centrality.sample_rate')]},
        {name: 'eigenvector_centrality', fields: [
            direction('eigenvector_centrality.direction', 'in'), rounds(100),
            threshold('eigenvector_centrality.diff_threshold', 0.000001)]},
        {name: 'hits', fields: [
            choice('score', 'hits.score', ['authority', 'hub']), rounds(100), threshold('hits.diff_threshold', 0.000001)]},
        {name: 'articulation_points', fields: []},
    ])},
    {key: 'communities', items: onPart([
        {name: 'leiden', fields: modularity('leiden')},
        {name: 'louvain', fields: modularity('louvain')},
        {name: 'lpa', fields: [rounds(20)]},
        {name: 'slpa', fields: [
            number('labels', 'slpa.k', 3, 1, 1000), choice('speaker', 'slpa.select_method', ['max', 'random']), rounds(20)]},
        {name: 'wcc', fields: []},
        {name: 'scc', fields: []},
        {name: 'kcore', fields: [number('neighbors', 'kcore.degree_k', 3, 1, 1000000)]},
    ])},
    {key: 'distance', items: onPart([
        {name: 'sssp', fields: [vertex('source', 'sssp.source')]},
        {name: 'kout', fields: [vertex('source', 'kout.source'), direction('kout.direction'),
            number('max_depth', 'compute.max_step', 3, 1, 10000)]},
        {name: 'depth', fields: []},
    ])},
    {key: 'similarity', items: onPart([
        {name: 'jaccard', fields: [vertex('vertex', 'jaccard.source')]},
        {name: 'node_similarity', column: 'similar', fields: likeness('node_similarity', 0.5, 1, 10), more: [busy('node_similarity'), ...PART]},
        {name: 'fusiform_similarity', column: 'similar', fields: [
            ...likeness('fusiform_similarity', 0.8, 10, 100), number('min_similars', 'fusiform_similarity.min_similars', 1, 1)],
        more: [busy('fusiform_similarity'), ...PART]},
        // Vector phải tính trên cả đồ thị, và dùng ở màn hình Xem dữ liệu.
        {name: 'fastrp', fields: [], more: []},
    ])},
    {key: 'structure', items: onPart([
        {name: 'subgraph_stat', fields: []},
        {name: 'bridges', fields: []},
        {name: 'minimum_spanning_tree', fields: [
            {...property('weight', 'spanning_tree.weight_property', 'number'), required: true}, flag('largest', 'spanning_tree.largest', false)]},
        {name: 'triangle_count', fields: []},
        {name: 'clustering_coefficient', fields: []},
        {name: 'cycle_detection', fields: [
            flag('directed', 'cycle.directed', true), number('min_length', 'cycle.min_length', 2, 2, 100),
            number('max_length', 'cycle.max_length', 5, 2, 100), most('cycle.max_cycles')]},
        {name: 'links', fields: [
            cypher('start', 'links.start', "id(n) = 'An'", true), cypher('end', 'links.end', 'n.tuổi > 60', true),
            number('max_length', 'links.max_length', 5, 1, 100), choice('compare', 'links.compare', ['none', 'increase', 'decrease']),
            property('compare_property', 'links.compare_property', 'ordered'), most('links.max_results')]},
        {name: 'subgraph_match', more: [], fields: [
            cypher('pattern', 'subgraph.pattern', '(a:người)-[:quen]->(b:người)-[:quen]->(c:người), (c)-[:quen]->(a)', true),
            most('subgraph.max_results')]},
        {name: 'random_walk', fields: [
            direction('random_walk.direction', 'out'), number('per_vertex', 'random_walk.per_vertex', 1, 1, 1000),
            number('max_depth', 'random_walk.length', 10, 1, 1000), property('weight', 'random_walk.weight_property', 'number')],
        more: [
            number('return_factor', 'random_walk.return_factor', 1, 0.01, 1000, 0.1),
            number('inout_factor', 'random_walk.inout_factor', 1, 0.01, 1000, 0.1), ...PART]},
    ])},
];

export const olapAlgorithm = name => OLAP_GROUPS.flatMap(({items}) => items).find(item => item.name === name);
