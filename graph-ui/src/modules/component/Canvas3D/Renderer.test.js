import {act, fireEvent, render, screen} from '@testing-library/react';
import screenfull from 'screenfull';
import {openScene} from './scene';
import Renderer from './Renderer';

const mockT = key => key;
jest.mock('react-i18next', () => ({useTranslation: () => ({t: mockT})}));
jest.mock('i18next', () => ({t: key => key, language: 'vi-VN'}));
jest.mock('./scene', () => ({openScene: jest.fn()}));
jest.mock('screenfull', () => ({isEnabled: true, toggle: jest.fn()}));

const node = (id, itemType, fill, properties = {}) => ({id, itemType, label: id, style: {fill}, properties});
const data = {
    nodes: [node('An', 'người', '#111111', {họ_tên: 'An', ghi_chú: '<img src=x>'}), node('Hà Nội', 'địa_phương', '#222222'), node('Bình', 'người', '#111111')],
    edges: [{id: 'e', source: 'An', target: 'Hà Nội', label: 'có_nơi_ở', properties: {từ_năm: 2015}, metaConfig: {style: {with_arrow: true}, edgelabel_type: 'NORMAL'}}],
};
const close = jest.fn();

beforeEach(() => {
    jest.clearAllMocks();
    openScene.mockReturnValue(close);
});

test('names every kind with its colour and count, the largest first', () => {
    render(<Renderer data={data} />);
    expect(screen.getAllByRole('listitem').map(item => item.textContent)).toEqual(['người2', 'địa phương1']);
    expect(screen.getAllByRole('listitem')[1].querySelector('i')).toHaveStyle({background: '#222222'});
});

test('hands the scene its own copy, because the library writes into it', () => {
    render(<Renderer data={data} />);
    const [, graph, , still] = openScene.mock.calls[0];
    expect(graph.nodes[0]).toEqual(data.nodes[0]);
    expect(graph.nodes[0]).not.toBe(data.nodes[0]);
    expect(graph.links).toEqual([expect.objectContaining({source: 'An', target: 'Hà Nội', hasArrow: true, edgeLabelType: 'NORMAL'})]);
    expect(graph.links[0]).not.toHaveProperty('metaConfig');
    expect(still).toBe(false);
});

test('tooltips are readable and cannot carry HTML from the data', () => {
    render(<Renderer data={data} />);
    const tips = openScene.mock.calls[0][2];
    const tip = tips.node(data.nodes[0]);
    expect(tip).toContain('<strong>An</strong>');
    expect(tip).toContain('ghi chú:');
    expect(tip).toContain('&lt;img src=x&gt;');
    // Tên đã nằm ở dòng đầu thì không nhắc lại.
    expect(tip).not.toContain('họ tên');
    expect(tips.link({label: 'có_nơi_ở', edgeLabelType: 'NORMAL', properties: {từ_năm: 2015}})).toContain('có nơi ở');
    expect(tips.link({label: 'x', edgeLabelType: 'SUB', properties: {}})).toContain('edge_label_type.sub');
});

test('respects people who switched animations off', () => {
    window.matchMedia = query => ({matches: query.includes('reduce')});
    render(<Renderer data={data} />);
    expect(openScene.mock.calls[0][3]).toBe(true);
    delete window.matchMedia;
});

test('opens full screen and offers the way back', async () => {
    screenfull.toggle.mockRejectedValueOnce(new Error('denied')).mockResolvedValue(undefined);
    const {container} = render(<Renderer data={data} />);
    const frame = container.firstChild;
    const button = name => screen.getByRole('button', {name: `analysis.canvas.canvas_3d.${name}`});
    await act(async () => { fireEvent.click(button('full_screen')); });
    expect(screenfull.toggle).toHaveBeenCalledWith(frame);
    // Trình duyệt từ chối: nút vẫn như cũ.
    expect(button('full_screen')).toBeInTheDocument();
    Object.defineProperty(document, 'fullscreenElement', {configurable: true, value: frame});
    fireEvent(document, new Event('fullscreenchange'));
    expect(button('exit_full_screen')).toBeInTheDocument();
    Object.defineProperty(document, 'fullscreenElement', {configurable: true, value: null});
    fireEvent(document, new Event('fullscreenchange'));
    expect(button('full_screen')).toBeInTheDocument();
});

test('closes the scene when the picture goes away', () => {
    const {rerender, unmount} = render(<Renderer data={data} />);
    rerender(<Renderer data={{...data}} />);
    expect(close).toHaveBeenCalledTimes(1);
    expect(openScene).toHaveBeenCalledTimes(2);
    unmount();
    expect(close).toHaveBeenCalledTimes(2);
});
