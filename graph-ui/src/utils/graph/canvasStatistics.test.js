import {canvasStatistics, neighbours} from './canvasStatistics';

const node = (id, label, labelText) => ({id, style: {labelText}, data: {raw: {id: `raw-${id}`, label}}});
const edge = (id, source, target) => ({id, source, target, data: {raw: {id: `raw-${id}`, label: 'knows'}}});
const graph = {
    nodes: [node('a', 'person', 'An'), node('b', 'person'), node('c', 'person'), node('d', 'city'), node('e', 'city'), node('f', 'city')],
    edges: [edge('1', 'a', 'b'), edge('2', 'c', 'a'), edge('3', 'd', 'e')],
};

it('counts labels, busy nodes and what stands alone', () => {
    const result = canvasStatistics(graph);
    expect(result.vertex_label).toEqual([{label: 'person', count: 3}, {label: 'city', count: 3}]);
    expect(result.edge_label).toEqual([{label: 'knows', count: 3}]);
    expect(result.highest_degree_vertices[0]).toEqual({id: 'An', degree: 2});
    expect(result.highest_degree_vertices).toHaveLength(5);
    expect(result.isolated_vertices).toEqual(['raw-f']);
    expect(result.isolated_edges).toEqual(['raw-3']);
});

it('lists the direct neighbours of a node once', () => {
    expect(neighbours('a', [...graph.edges, edge('4', 'b', 'a'), edge('5', 'a', 'a')])).toEqual(['b', 'c']);
});
