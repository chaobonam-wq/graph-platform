/** Đếm những gì đang có trên khung vẽ. Kết quả truy vấn không kèm số liệu nào, nên phải đếm tại chỗ. */

const TOP = 10;

const countLabels = elements => {
    const counts = new Map();
    elements.forEach(({data: {raw}}) => counts.set(raw.label, (counts.get(raw.label) ?? 0) + 1));
    return [...counts].map(([label, count]) => ({label, count})).sort((a, b) => a.count - b.count);
};

const ends = ({source, target}) => (source === target ? [source] : [source, target]);

/** Các đỉnh nối thẳng với một đỉnh, theo mã trên khung vẽ. */
export const neighbours = (id, edges) => [...new Set(edges.filter(edge => ends(edge).includes(id)).flatMap(ends))].filter(other => other !== id);

/** @param graph dữ liệu của khung vẽ. Tên đỉnh là chữ đang hiện trên hình, để người xem nhận ra. */
export const canvasStatistics = ({nodes, edges}) => {
    const degrees = new Map(nodes.map(({id}) => [id, 0]));
    edges.forEach(edge => ends(edge).forEach(id => degrees.set(id, (degrees.get(id) ?? 0) + 1)));
    return {
        vertex_label: countLabels(nodes),
        edge_label: countLabels(edges),
        highest_degree_vertices: nodes.map(node => ({id: node.style?.labelText || node.data.raw.id, degree: degrees.get(node.id)}))
            .filter(({degree}) => degree > 0).sort((a, b) => b.degree - a.degree).slice(0, TOP),
        isolated_vertices: nodes.filter(({id}) => degrees.get(id) === 0).map(({data: {raw}}) => raw.id),
        isolated_edges: edges.filter(edge => ends(edge).every(id => degrees.get(id) === 1)).map(({data: {raw}}) => raw.id),
    };
};
