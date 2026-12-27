import {fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import * as api from '../../../../api';
import PlanView from './index';

jest.mock('react-i18next', () => {
    const t = (key, values) => (values ? `${key}:${JSON.stringify(values)}` : key);
    const translation = {t, i18n: {language: 'vi-VN'}};
    return {initReactI18next: {type: '3rdParty', init: jest.fn()}, useTranslation: () => translation};
});
jest.mock('../../../../api', () => ({manage: {addGraphSchema: jest.fn()}}));

const step = (operator, more) => ({operator, name: `bước ${operator}`, detail: '(n)', expected_rows: 10, rows: 7, reads: 0, micros: 100, inner: [], ...more});
const show = plan => render(<PlanView plan={{measured: true, advice: [], ...plan}} graphSpace='DEFAULT' graph='g' onRerun={show.rerun} />);

beforeEach(() => {
    show.rerun = jest.fn();
    window.matchMedia = window.matchMedia || (() => ({matches: false, addListener: jest.fn(), removeListener: jest.fn()}));
});

it('marks the step that took longest, also when it is inside a subquery', () => {
    show({steps: [step('AllNodesScan', {micros: 900}), step('Apply', {inner: [step('Expand', {micros: 5000})]})]});
    const row = screen.getByText('bước Expand').closest('tr');
    expect(within(row).getByText('analysis.plan.worst')).toBeInTheDocument();
    expect(screen.getAllByText('analysis.plan.worst')).toHaveLength(1);
    expect(screen.getByText('analysis.plan.measured_note')).toBeInTheDocument();
});

it('shows only estimates while the query has not run', () => {
    show({measured: false, steps: [step('AllNodesScan', {rows: null, reads: null, micros: null, expected_rows: null})]});
    expect(screen.getByText('analysis.plan.expected_note')).toBeInTheDocument();
    expect(screen.queryByText('analysis.plan.time')).not.toBeInTheDocument();
    expect(screen.getByText('—')).toBeInTheDocument();
});

it('leaves out what Gremlin does not measure', () => {
    show({steps: [step('VertexStep', {expected_rows: null, reads: null})]});
    expect(screen.queryByText('analysis.plan.expected')).not.toBeInTheDocument();
    expect(screen.queryByText('analysis.plan.reads')).not.toBeInTheDocument();
    expect(screen.getAllByText('analysis.plan.time').length).toBeGreaterThan(0);
});

it('adds the suggested index after asking, then offers to look at the plan again', async () => {
    api.manage.addGraphSchema.mockResolvedValue({status: 200});
    show({steps: [step('NodeByLabelScan')], advice: [{text: 'thiếu chỉ mục', script: 'schema.indexLabel(1)'}, {text: 'chỉ là lời khuyên', script: null}]});
    expect(screen.getByText('chỉ là lời khuyên')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', {name: 'analysis.plan.add_index'}));
    expect(api.manage.addGraphSchema).not.toHaveBeenCalled();
    fireEvent.click(within(await screen.findByRole('dialog')).getByRole('button', {name: 'analysis.plan.add_index'}));
    await waitFor(() => expect(api.manage.addGraphSchema).toHaveBeenCalledWith('DEFAULT', 'g', {'schema-groovy': 'schema.indexLabel(1)'}));
    fireEvent.click(await screen.findByRole('button', {name: 'analysis.plan.again'}));
    expect(show.rerun).toHaveBeenCalledTimes(1);
});
