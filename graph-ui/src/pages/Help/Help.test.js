import {existsSync, readFileSync} from 'node:fs';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {matchPath, MemoryRouter, Route, Routes} from 'react-router-dom';
import Code, {paint} from './Code';
import {address, chapters, DOCUMENTS, HOME, slug} from './guide';
import Help, {Block, Reference} from './Help';

const mockT = key => key;
jest.mock('react-i18next', () => ({...jest.requireActual('react-i18next'), useTranslation: () => ({t: mockT})}));
// Bộ đọc Markdown là thư viện ngoài, ở đây chỉ cần biết nó nhận đúng nội dung.
jest.mock('react-markdown', () => ({__esModule: true, default: ({children}) => <div>{children}</div>}));
jest.mock('remark-gfm', () => ({__esModule: true, default: () => {}}));

beforeAll(() => {
    window.matchMedia = window.matchMedia || (() => ({matches: false, addListener: jest.fn(), removeListener: jest.fn()}));
    window.scrollTo = jest.fn();
});

const open = (answer, at = '/help') => {
    global.fetch = jest.fn().mockResolvedValue(answer);
    render(<MemoryRouter initialEntries={[at]}><Routes><Route path='/help/:page?' element={<Help />} /></Routes></MemoryRouter>);
};
const saying = text => ({ok: true, text: () => Promise.resolve(text)});

test('đặt tên mục giống GitHub, kể cả chữ có dấu', () => {
    expect(slug('2. Nhập nhanh từ file (Excel, CSV)')).toBe('2-nhập-nhanh-từ-file-excel-csv');
});

test('mục lục lấy các mục lớn, bỏ dấu # nằm trong khối mã', () => {
    expect(chapters('# Tên\n## Một\n### Nhỏ\n```\n## không phải mục\n```\n## Hai')).toEqual([
        {title: 'Một', id: 'một'}, {title: 'Hai', id: 'hai'}]);
});

test('ảnh và file mẫu nằm cạnh bản hướng dẫn, đường dẫn khác thì giữ nguyên', () => {
    expect(['anh/a.png', '#mục', '/task', 'https://vi.du/'].map(url => address(url, 'huong-dan.md')))
        .toEqual(['/huong-dan/anh/a.png', '#mục', '/task', 'https://vi.du/']);
});

test('trỏ tới tài liệu khác thì mở ngay trong ứng dụng, tính từ thư mục của tài liệu đang đọc', () => {
    expect(['03-spring.md', '../kien-truc.md', '../huong-dan.md', '05-luu-tru.md#rocksdb'].map(url => address(url, 'hoc/01-java-co-ban.md')))
        .toEqual(['/help/learn-spring', '/help/architecture', '/help/guide', '/help/learn-storage#rocksdb']);
});

test('tô màu không được làm mất hay đổi chữ nào của đoạn mã', () => {
    const code = '/** Ghi. */\n@Audit("tạo")\npublic int add(String a) { // 1 dòng\n    return a == null ? 0 : 12;\n}\n';
    const parts = paint(code, 'java');
    expect(parts.map(({text}) => text).join('')).toBe(code);
    expect(parts.filter(({kind}) => kind).map(({text, kind}) => `${kind} ${text}`)).toEqual(['comment /** Ghi. */', 'mark @Audit', 'string "tạo"',
        'word public', 'word int', 'comment // 1 dòng', 'word return', 'word null', 'number 0', 'number 12']);
});

test('mở ra là trang toàn cảnh kèm mục lục, mọi nhóm đều mở để thấy có những gì', async () => {
    open({ok: true, text: () => Promise.resolve('# Tên\n## Bắt đầu\nNội dung')});
    expect(await screen.findByRole('link', {name: 'Bắt đầu'})).toHaveAttribute('href', '#bắt-đầu');
    expect(screen.getByRole('article')).toHaveTextContent('Nội dung');
    expect(fetch).toHaveBeenLastCalledWith('/huong-dan/toan-canh.md');
    expect(screen.getAllByRole('group').map(group => group.open)).toEqual([true, true, true]);
});

test('mỗi địa chỉ mở đúng một tài liệu, chuyển qua lại và đọc tiếp được', async () => {
    open(saying('## Bắt đầu'), '/help/architecture');
    expect(await screen.findByRole('heading', {name: 'help.architecture'})).toBeInTheDocument();
    expect(fetch).toHaveBeenLastCalledWith('/huong-dan/kien-truc.md');
    expect(screen.getByRole('link', {name: 'help.architecture'})).toHaveAttribute('aria-current', 'page');

    await userEvent.click(await screen.findByRole('link', {name: /^help.next/}));
    expect(screen.getByRole('heading', {name: 'help.source'})).toBeInTheDocument();
    await userEvent.click(screen.getByRole('link', {name: 'help.technology'}));
    await waitFor(() => expect(fetch).toHaveBeenLastCalledWith('/huong-dan/cong-nghe.md'));
    expect(await screen.findByRole('article')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('link', {name: 'help.slides'}));
    await waitFor(() => expect(fetch).toHaveBeenLastCalledWith('/huong-dan/thuyet-trinh.md'));
    expect(await screen.findByRole('article')).toBeInTheDocument();
    expect(screen.queryByRole('link', {name: /^help.next/})).not.toBeInTheDocument();
});

test('đọc một trang thì chỉ nhóm của nó mở sẵn, nhóm khác mở ra được', async () => {
    open(saying('## Bắt đầu'), '/help/learn');
    expect(await screen.findByRole('link', {name: 'help.learn-spring'})).toHaveAttribute('href', '/help/learn-spring');
    expect(screen.getAllByRole('group').map(group => group.open)).toEqual([false, true, false]);
    await userEvent.click(screen.getByText('help.about'));
    expect(screen.getAllByRole('group')[0].open).toBe(true);
    expect(screen.getByRole('link', {name: 'help.architecture'})).toHaveAttribute('href', '/help/architecture');
});

test('tài liệu mã nguồn: trang con chỉ hiện dưới module đang đọc', async () => {
    open(saying('## Bắt đầu'), '/help/code-catalog-dich-vu');
    expect(await screen.findByRole('link', {name: /^catalog/})).toHaveAttribute('href', '/help/code-catalog');
    const links = () => screen.getAllByRole('link').map(link => link.getAttribute('href'));
    expect(links()).toContain('/help/code-catalog-luat-va-bang');
    expect(links().filter(to => to.startsWith('/help/code-schema-'))).toEqual([]);
    expect(address('../schema/khai-bao.md#x', 'ma-nguon/catalog/dich-vu.md')).toMatch(/schema/);
});

test('khối mã có số dòng thật của file, lời trong mã không đổi', () => {
    const {container} = render(<Code className='language-java' from={45}>{'int a;\nint b;\n'}</Code>);
    expect(container).toHaveTextContent('45 46int a; int b;');
});

test('câu truy vấn mẫu có nút mở sẵn câu đó, khối mã thường thì không', () => {
    const block = (meta, value) => <Block node={{children: [{data: {meta}, properties: {className: ['language-cypher']}, children: [{value}]}]}}>{value}</Block>;
    const {rerender} = render(block('thử', 'MATCH (n) RETURN n\n'));
    expect(screen.getByRole('link', {name: /help.try_query/})).toHaveAttribute('href', '/gremlin?language=cypher&query=MATCH+%28n%29+RETURN+n');
    rerender(block(undefined, 'MATCH (n) RETURN n'));
    expect(screen.queryByRole('link')).not.toBeInTheDocument();
});

test('bản trình chiếu mở ở tab mới, file thì tải về', () => {
    render(<><Reference href={address('thuyet-trinh/trinh-chieu.html', 'thuyet-trinh.md')}>Chiếu</Reference><Reference href={address('thuyet-trinh/a.pptx', 'thuyet-trinh.md')}>Tải</Reference></>);
    const show = screen.getByRole('link', {name: 'Chiếu'});
    expect(show).toHaveAttribute('target', '_blank');
    expect(show).not.toHaveAttribute('download');
    expect(screen.getByRole('link', {name: 'Tải'})).toHaveAttribute('download');
});

test('địa chỉ lạ thì về trang toàn cảnh', async () => {
    open(saying('## Bắt đầu'), '/help/khong-co');
    expect(await screen.findByRole('heading', {name: 'help.overview'})).toBeInTheDocument();
});

test('mọi hình, mọi đường dẫn trong các tài liệu đều có thật', () => {
    // Trang của ứng dụng thì phải có trong bảng đường dẫn, ví dụ /graphspace/:graphspace nhận /graphspace/DEFAULT.
    const pages = [...readFileSync('src/routes/index.js', 'utf8').matchAll(/path=['"](\/[^'"]+)['"]/g)].map(([, path]) => path);
    const isPage = place => pages.some(path => matchPath(path, place.split('?')[0]));
    const wrong = DOCUMENTS.flatMap(({file}) => {
        const text = readFileSync(`public/huong-dan/${file}`, 'utf8');
        const here = chapters(text).map(({id}) => `#${id}`).concat([...text.matchAll(/^### (.+)$/gm)].map(([, title]) => `#${slug(title)}`));
        return [...text.replace(/^```[\s\S]*?^```/gm, '').matchAll(/\]\(([^)\s]+)\)/g)].map(([, url]) => url).filter(url => {
            if (/^https?:/.test(url)) return false;
            if (url.startsWith('#')) return !here.includes(url);
            const [place] = address(url, file).split('#');
            return place.startsWith(HOME) ? !existsSync(`public${place}`) : !DOCUMENTS.some(({to}) => to === place) && !isPage(place);
        }).map(url => `${file}: ${url}`);
    });
    expect(wrong).toEqual([]);
});

test('không tải được thì cho thử lại', async () => {
    open({ok: false, status: 503});
    expect(await screen.findByText('common.msg.load_failed')).toBeInTheDocument();
    expect(screen.getByRole('button', {name: 'admin.retry'})).toBeInTheDocument();
});
