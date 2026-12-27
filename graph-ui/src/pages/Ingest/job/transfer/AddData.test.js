import {fireEvent, render, screen} from '@testing-library/react';
import {MemoryRouter, Route, Routes, useLocation} from 'react-router-dom';
import AddData from './AddData';

const mockT = key => key;
const mockRights = {canManage: true, keep: true, ai: true};
jest.mock('react-i18next', () => ({...jest.requireActual('react-i18next'), useTranslation: () => ({t: mockT})}));
jest.mock('../../../../auth/graphspaceAccess', () => ({
    useGraphspaceAccess: () => ({canManage: mockRights.canManage}),
    useGraphAccess: () => ({keep: mockRights.keep}),
}));
jest.mock('../../../../utils/config/config', () => ({...jest.requireActual('../../../../utils/config/config'), isText2GqlEnabled: () => mockRights.ai}));

const Here = () => {
    const {pathname, search} = useLocation();
    return <p>{pathname + search}</p>;
};

const open = rights => {
    Object.assign(mockRights, {canManage: true, keep: true, ai: true}, rights);
    render(
        <MemoryRouter>
            <Routes>
                <Route path='/' element={<AddData space='DEFAULT' graph='người' />} />
                <Route path='*' element={<Here />} />
            </Routes>
        </MemoryRouter>
    );
    fireEvent.click(screen.getByRole('button', {name: /ingest\.add/}));
};
const ways = async () => (await screen.findAllByRole('menuitem')).map(item => item.textContent);

test('người quản trị thấy đủ năm cách thêm dữ liệu, bấm là mở đúng đồ thị', async () => {
    open();
    expect(await ways()).toEqual(['ingest.quick.title', 'ingest.files.title', 'ingest.database.title', 'ai.proposal.create', 'ingest.job.create']);
    fireEvent.click(screen.getByText('ingest.files.title'));
    expect(await screen.findByText(`/task/files?space=DEFAULT&graph=${encodeURIComponent('người')}`)).toBeInTheDocument();
});

test('không có quyền thì cách đó không hiện, khỏi bấm vào rồi mới bị từ chối', async () => {
    open({canManage: false, keep: false, ai: false});
    expect(await ways()).toEqual(['ingest.quick.title', 'ingest.job.create']);
});
