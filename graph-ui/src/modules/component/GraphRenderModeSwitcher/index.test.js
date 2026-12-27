import {fireEvent, render, screen} from '@testing-library/react';
import {GRAPH_RENDER_MODE} from '../../../utils/config/constants';
import GraphRenderModeSwitcher from './index';

jest.mock('react-i18next', () => {
    const t = key => key;
    return {useTranslation: () => ({t})};
});

const {CANVAS2D, CANVAS3D} = GRAPH_RENDER_MODE;

test('switches between the flat and the 3D picture', () => {
    const onChange = jest.fn();
    const {rerender} = render(<GraphRenderModeSwitcher onChange={onChange} />);
    expect(screen.getByRole('radio', {name: '2D'})).toBeChecked();
    fireEvent.click(screen.getByRole('radio', {name: '3D'}));
    expect(onChange).toHaveBeenCalledWith(CANVAS3D);
    rerender(<GraphRenderModeSwitcher value={CANVAS3D} onChange={onChange} />);
    fireEvent.click(screen.getByRole('radio', {name: '2D'}));
    expect(onChange).toHaveBeenLastCalledWith(CANVAS2D);
});

test('cannot be used while there is no picture', () => {
    const onChange = jest.fn();
    render(<GraphRenderModeSwitcher disabled onChange={onChange} />);
    expect(screen.getByRole('radio', {name: '3D'})).toBeDisabled();
});
