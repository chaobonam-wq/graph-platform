import {render, screen} from '@testing-library/react';
import i18n from '../../../../i18n';
import {readEnds, readScores} from './scores';
import Scores from './index';

const texts = data => readScores(data).map(({title, value, rows, number, vertex}) => [title, value ?? rows.map(row => [row.text, row.value]), number ?? vertex]);

test('reads single scores, tables, layers and lists', () => {
    expect(texts({jaccardsimilarity: 0.25})).toEqual([['jaccardsimilarity', 0.25, undefined]]);
    expect(texts({jaccardsimilarity: {'1:B': 0.5}})).toEqual([['jaccardsimilarity', [['1:B', 0.5]], undefined]]);
    expect(texts({rankslist: [{A: 1}, {B: 0.4}, {}]})).toEqual([['layer', [['B', 0.4]], 1]]);
    expect(texts({similars: {A: [{id: 'B', score: 1}]}})).toEqual([['similars', [['B', 1]], 'A']]);
    expect(texts({found: [['X'], []]})).toEqual([['pair', [['X', undefined]], 1]]);
    expect(texts({found: ['X', 5]})).toEqual([['found', [['X', undefined], [5, undefined]], undefined]]);
    expect(texts({weight: 0, limit_reached: false})).toEqual([['weight', 0, undefined]]);
    expect(texts({})).toEqual([]);
});

test('shows a path with its length, or with its weight when there is one', () => {
    const paths = [['A', 'B', 'C']];
    expect(texts({paths})).toEqual([['paths', [['A → B → C', 2]], undefined]]);
    expect(texts({paths, weights: [[1.5, 2]]})).toEqual([['paths', [['A → B → C', 3.5]], undefined]]);
});

test('knows where paths start and end', () => {
    const view = {vertices: [{id: 7}, {id: 'B'}]};
    expect(readEnds({}, {source: '7', target: 'B'}, view)).toEqual({startId: 7, startNodes: ['7'], endNodes: ['B'], paths: []});
    expect(readEnds({}, {sources: ['B', '7']}, view)).toMatchObject({startId: 'B', startNodes: ['B', '7'], endNodes: []});
    const paths = [['A', 'X', 'C'], ['B', 'C']];
    expect(readEnds({paths}, {sources: {label: ['người']}, targets: {label: ['người']}}, view)).toMatchObject({startNodes: ['A', 'B'], endNodes: ['C']});
    expect(readEnds({paths}, {sources: {ids: ['A']}}, undefined)).toMatchObject({startId: undefined, startNodes: ['A', 'B'], endNodes: []});
});

test('cuts long lists and says when the search stopped early', async () => {
    await i18n.changeLanguage('vi-VN');
    const {container, rerender} = render(<Scores result={{found: Array.from({length: 130}, (_, i) => 'v' + i), limit_reached: true}} />);
    expect(screen.getAllByRole('listitem')).toHaveLength(100);
    expect(screen.getByText('và 30 dòng nữa')).toBeInTheDocument();
    expect(screen.getByText('Đã đủ số lượng tối đa nên dừng lại, có thể còn nữa')).toBeVisible();
    rerender(<Scores result={{}} />);
    expect(container).toBeEmptyDOMElement();
});

test('writes names instead of IDs and stays folded when there are only names to show', async () => {
    await i18n.changeLanguage('vi-VN');
    const nodes = [{id: 'node:1:NG1', data: {raw: {id: '1:NG1'}}, style: {labelText: 'Trần Văn Mẫu'}}];
    const {container, rerender} = render(<Scores result={{found: ['1:NG1']}} nodes={nodes} />);
    expect(screen.getByText('Trần Văn Mẫu')).toBeInTheDocument();
    expect(container.querySelector('details')).not.toHaveAttribute('open');
    rerender(<Scores key='again' result={{jaccardsimilarity: {'1:NG1': 0.5}}} nodes={nodes} />);
    expect(container.querySelector('details')).toHaveAttribute('open');
});
