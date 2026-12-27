import {changeTable, freeColumns, infoOf, linksOf, nameOf, newLink, picture, problems, relationsOf, subjectOf, suggestionsOf, usesOf} from './plan';

const field = (column, key = false) => ({column, type: 'TEXT', key, use: true});
const link = (column, table, label, more) => ({columns: [column], schema: 'public', table, label, inward: false, use: true, ...more});
const table = (name, use, label, fields, links = []) => ({schema: 'public', table: name, use, label, display: null, fields, links, notes: []});

const company = () => ({
    tables: [
        table('phong_ban', 'VERTEX', 'phòng_ban', [field('ma', true), field('ten')]),
        table('nhan_vien', 'VERTEX', 'nhân_viên', [field('ma', true), field('ten'), field('ma_phong')], [link('ma_phong', 'phong_ban', 'thuộc')]),
        table('du_an', 'VERTEX', 'dự_án', [field('ma', true)]),
        table('tham_gia', 'EDGE', 'tham_gia', [field('ma_nv', true), field('ma_da', true), field('vai_tro')],
            [link('ma_nv', 'nhan_vien', 'a'), link('ma_da', 'du_an', 'b')]),
    ],
});
const codes = plan => problems(plan).map(({code}) => code);

test('cột đã thành quan hệ thì không còn là thông tin', () => {
    const plan = company();
    expect(infoOf(plan, plan.tables[1]).map(({column}) => column)).toEqual(['ma', 'ten']);
    expect(infoOf(plan, plan.tables[3]).map(({column}) => column)).toEqual(['vai_tro']);
    expect(problems(plan)).toEqual([]);
});

test('bỏ một bảng thì mối nối tới nó trở lại làm thông tin, và quan hệ thiếu một đầu bị báo', () => {
    const plan = changeTable(company(), 'public.phong_ban', {use: 'SKIP'});
    expect(linksOf(plan, plan.tables[1])).toEqual([]);
    expect(infoOf(plan, plan.tables[1]).map(({column}) => column)).toContain('ma_phong');
    expect(codes(plan)).toEqual([]);
    expect(problems(changeTable(company(), 'public.du_an', {use: 'SKIP'}))).toEqual([{code: 'ends', table: 'public.tham_gia'}]);
});

test('bảng thành quan hệ chỉ giữ hai mối nối', () => {
    const three = table('giao_hang', 'VERTEX', 'giao_hàng', [field('ma', true)],
        [link('a', 'phong_ban', 'x', {use: false}), link('b', 'nhan_vien', 'y'), link('c', 'du_an', 'z')]);
    const plan = changeTable({tables: [...company().tables, three]}, nameOf(three), {use: 'EDGE'});
    expect(plan.tables.at(-1).links.map(({use}) => use)).toEqual([false, true, true]);
    expect(usesOf(three)).toEqual(['VERTEX', 'EDGE', 'SKIP']);
    expect(usesOf(company().tables[0])).toEqual(['VERTEX', 'SKIP']);
    expect(usesOf({fields: [field('a')], links: []})).toEqual(['SKIP']);
});

test('gợi ý chưa được chọn thì chưa thành quan hệ', () => {
    const plan = company();
    plan.tables[1].links[0] = link('ma_phong', 'phong_ban', 'ma_phong', {use: false, evidence: {matched: 3, checked: 3, partial: false}});
    expect(suggestionsOf(plan.tables[1])).toHaveLength(1);
    expect(infoOf(plan, plan.tables[1]).map(({column}) => column)).toContain('ma_phong');
    expect(picture(plan).edges.map(({label}) => label)).toEqual(['tham_gia']);
    plan.tables[1].links[0].use = true;
    expect(suggestionsOf(plan.tables[1])).toEqual([]);
    expect(picture(plan).edges.map(({label}) => label)).toEqual(['ma_phong', 'tham_gia']);
});

test('tự thêm mối nối: tên là tên cột, cột đã nối rồi thì không chọn lại', () => {
    const [room, person] = company().tables;
    expect(freeColumns(person)).toEqual(['ma', 'ten']);
    expect(newLink(room, ['nơi làm', 'tầng'])).toEqual({
        columns: ['nơi làm', 'tầng'], schema: 'public', table: 'phong_ban', label: 'nơi_làm_tầng', inward: false, use: true,
    });
});

test('báo tên thiếu và tên trùng', () => {
    expect(codes(changeTable(company(), 'public.du_an', {label: ' '}))).toEqual(['label_missing']);
    expect(codes(changeTable(company(), 'public.du_an', {label: 'phòng ban'}))).toEqual(['label_twice']);
    expect(codes(changeTable(company(), 'public.tham_gia', {label: ''}))).toEqual(['relation_missing']);
    expect(codes(changeTable(company(), 'public.tham_gia', {label: 'thuộc'}))).toEqual(['relation_twice']);
    expect(codes({tables: company().tables.map(one => ({...one, use: 'SKIP'}))})).toEqual(['none']);
});

test('hình vẽ đúng chiều đã chọn', () => {
    const drawn = picture(company());
    expect(drawn.vertices.map(({properties}) => properties.tên)).toEqual(['phòng ban', 'nhân viên', 'dự án']);
    const ends = ({edges}) => edges.map(({label, source, target}) => `${source} ${label} ${target}`);
    expect(ends(drawn)).toEqual(['public.nhan_vien thuộc public.phong_ban', 'public.nhan_vien tham_gia public.du_an']);
    const plan = company();
    plan.tables[1].links[0].inward = true;
    plan.tables[3].links.reverse();
    expect(ends(picture(plan))).toEqual(['public.phong_ban thuộc public.nhan_vien', 'public.du_an tham_gia public.nhan_vien']);
});

const people = () => ({
    tables: [
        table('nguoi', 'VERTEX', 'người', [field('ma', true), field('ten')]),
        table('phong_kham', 'VERTEX', 'phòng_khám', [field('ma', true)]),
        table('suc_khoe', 'EXTEND', 'người', [field('ma_nguoi', true), field('chieu_cao'), field('noi_kham')],
            [link('ma_nguoi', 'nguoi', 'có_người'), link('noi_kham', 'phong_kham', 'khám_tại')]),
    ],
});

test('bảng chỉ thêm thông tin thì ghi vào đỉnh của bảng kia, quan hệ còn lại đi từ đỉnh ấy', () => {
    const plan = people();
    const health = plan.tables[2];
    expect(usesOf(health)).toEqual(['VERTEX', 'EDGE', 'EXTEND', 'SKIP']);
    expect(problems(plan)).toEqual([]);
    expect(subjectOf(plan, health)).toBe('người');
    expect(relationsOf(health).map(({label}) => label)).toEqual(['khám_tại']);
    expect(infoOf(plan, health).map(({column}) => column)).toEqual(['chieu_cao']);
    const {vertices, edges} = picture(plan);
    expect(vertices).toHaveLength(2);
    expect(edges.map(({label, source, target}) => [label, source, target])).toEqual([['khám_tại', 'public.nguoi', 'public.phong_kham']]);
});

test('bảng được thêm thông tin mà không nhập thì báo, thành đối tượng riêng thì có tên riêng', () => {
    expect(problems(changeTable(people(), 'public.nguoi', {use: 'SKIP'}))).toEqual([{code: 'extend', table: 'public.suc_khoe', other: 'nguoi'}]);
    const apart = changeTable(people(), 'public.suc_khoe', {use: 'VERTEX'});
    expect(apart.tables[2].label).toBe('suc_khoe');
    expect(problems(apart)).toEqual([]);
    apart.tables[2].links[0].use = false;
    expect(changeTable(apart, 'public.suc_khoe', {use: 'EXTEND'}).tables[2].links.map(({use}) => use)).toEqual([true, true]);
});
