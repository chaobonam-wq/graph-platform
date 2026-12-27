import {fireEvent, render, screen, waitFor} from '@testing-library/react';
import {useState} from 'react';
import * as api from '../../api';
import VertexInput from './index';

jest.mock('../../api', () => ({explore: {search: jest.fn()}}));

const kinds = [{name: 'người', primary_keys: ['tên']}];
const Box = props => {
    const [value, setValue] = useState();
    return <><VertexInput aria-label='đỉnh' space='s' graph='g' kinds={kinds} value={value} onChange={setValue} {...props} /><output>{JSON.stringify(value)}</output></>;
};

beforeEach(() => api.explore.search.mockResolvedValue({status: 200, data: {vertices: ['Bình', 'Lan'].map(name => ({id: `1:${name}`, label: 'người', properties: {tên: name}}))}}));

test('gõ tên, chọn trong danh sách thì nhận được ID', async () => {
    render(<Box />);
    const box = screen.getByRole('combobox', {name: 'đỉnh'});
    fireEvent.mouseDown(box);
    fireEvent.change(box, {target: {value: 'bin'}});
    await waitFor(() => expect(api.explore.search).toHaveBeenLastCalledWith('s', 'g', {text: 'bin', size: 10}));
    fireEvent.click(await screen.findByText('Bình (người)'));
    expect(screen.getByText('"1:Bình"')).toBeInTheDocument();
});

test('chọn được nhiều đỉnh, gõ nhanh rồi Enter không lấy nhầm đỉnh của lần tìm trước', async () => {
    render(<Box many />);
    const box = screen.getByRole('combobox', {name: 'đỉnh'});
    fireEvent.mouseDown(box);
    fireEvent.click(await screen.findByText('Bình (người)'));
    fireEvent.click(await screen.findByText('Lan (người)'));
    fireEvent.change(box, {target: {value: 'gõ dở'}});
    fireEvent.keyDown(box, {key: 'Enter', keyCode: 13});
    expect(screen.getByText('["1:Bình","1:Lan"]')).toBeInTheDocument();
});
