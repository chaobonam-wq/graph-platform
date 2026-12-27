import {render, screen} from '@testing-library/react';
import {Form} from 'antd';
import {Schedule} from './OptionFields';

const mockT = key => key;
jest.mock('react-i18next', () => ({...jest.requireActual('react-i18next'), useTranslation: () => ({t: mockT})}));

beforeAll(() => {
    window.matchMedia = window.matchMedia || (() => ({matches: false, addListener: jest.fn(), removeListener: jest.fn(), addEventListener: jest.fn(), removeEventListener: jest.fn()}));
});

const open = (type, kind) => render(<Form initialValues={{kind, time: '02:00'}}><Schedule type={type} /></Form>);

test('đặt lịch cho nguồn là file thì được nhắc rằng máy chỉ đọc lại file đang lưu', () => {
    open('FILE', 'daily');
    expect(screen.getByText('ingest.schedule.file_note')).toBeInTheDocument();
});

test.each([['FILE', 'none'], ['DATABASE', 'daily']])('nguồn %s, lịch %s thì không cần nhắc', (type, kind) => {
    open(type, kind);
    expect(screen.queryByText('ingest.schedule.file_note')).not.toBeInTheDocument();
});

test('chỉ nguồn Kafka mới chạy suốt được', () => {
    const {unmount} = open('DATABASE', 'none');
    expect(screen.queryByText('ingest.schedule.live')).not.toBeInTheDocument();
    unmount();
    open('KAFKA', 'live');
    expect(screen.getByText('ingest.schedule.live')).toBeInTheDocument();
    expect(screen.getByText('ingest.schedule.live_note')).toBeInTheDocument();
    expect(screen.queryByText('ingest.schedule.only_new')).not.toBeInTheDocument();
});
