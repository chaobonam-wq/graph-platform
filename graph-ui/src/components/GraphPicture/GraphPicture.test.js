import {fireEvent, render, screen} from '@testing-library/react';
import GraphPicture from './index';

const t = key => key;
jest.mock('react-i18next', () => ({...jest.requireActual('react-i18next'), useTranslation: () => ({t})}));
jest.mock('../../visualization/react', () => ({GraphCanvas: () => <canvas data-testid='hình' />}));

test('lăn chuột qua hình thì trang cuộn chứ hình không co lại, giữ Ctrl mới phóng to', () => {
    render(<GraphPicture id='a' graph={{vertices: [], edges: []}} />);
    const drawing = screen.getByTestId('hình');
    const zoom = jest.fn();
    drawing.addEventListener('wheel', zoom);
    fireEvent.wheel(drawing, {deltaY: 100});
    expect(zoom).not.toHaveBeenCalled();
    fireEvent.wheel(drawing, {deltaY: 100, ctrlKey: true});
    expect(zoom).toHaveBeenCalledTimes(1);
    expect(screen.getByText('analysis.canvas.picture_hint')).toBeInTheDocument();
});
