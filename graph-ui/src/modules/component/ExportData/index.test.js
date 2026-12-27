import {fireEvent, render, screen} from '@testing-library/react';
import GraphAnalysisContext from '../../Context';
import ExportData from './index';

jest.mock('react-i18next', () => ({useTranslation: () => ({t: key => key})}));

const show = props => render(<GraphAnalysisContext.Provider value={{graph: 'cong_ty'}}><ExportData {...props} /></GraphAnalysisContext.Provider>);

test('bấm là tải về ngay, tên file theo đồ thị và ngày', async () => {
    const onExportJsonChange = jest.fn();
    const onExportPngChange = jest.fn();
    show({buttonEnable: true, onExportJsonChange, onExportPngChange});
    fireEvent.click(screen.getByRole('button', {name: /analysis.canvas.export/}));
    fireEvent.click(await screen.findByText('analysis.canvas.export_png'));
    expect(onExportPngChange).toHaveBeenCalledWith(expect.stringMatching(/^cong_ty \d{4}-\d{2}-\d{2}$/));
    fireEvent.click(screen.getByRole('button', {name: /analysis.canvas.export/}));
    fireEvent.click(await screen.findByText('analysis.canvas.export_json'));
    expect(onExportJsonChange).toHaveBeenCalledWith(expect.stringMatching(/^cong_ty /));
});

test('không có gì trên hình thì không bấm được', () => {
    show({buttonEnable: false, tooltip: 'trống'});
    expect(screen.getByRole('button', {name: /analysis.canvas.export/})).toBeDisabled();
});
