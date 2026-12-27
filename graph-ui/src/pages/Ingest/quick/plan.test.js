import {describe as read} from './facts';
import {cleanName} from './names';
import {picture, sentence} from './picture';
import {hint, misfits, problems, propose, renameKind} from './plan';
import {write} from './write';

const seen = (columns, ...rows) => ({columns, rows: rows.map((cells, at) => ({place: `dòng ${at + 2}`, cells: Object.fromEntries(columns.map((column, i) => [column, cells[i]]))}))});
const CUSTOMERS = seen(['mã', 'tên khách', 'tuổi', 'thành phố'], ['K01', 'Nguyễn Văn Bảy', '34', 'Huế'], ['K02', 'Trần Thị Chín', '28', 'Đà Nẵng'], ['K03', 'Lê Mười', '45', 'Huế']);
const NONE = {vertices: [], edges: []};
/** Người dùng bấm tách những cột này thành quan hệ. */
const split = (plan, ...columns) => ({
    ...plan, columns: Object.fromEntries(Object.entries(plan.columns).map(([name, column]) => [name, columns.includes(name) ? {...column, use: 'link'} : column])),
});
const typesOf = (delimiter, columns, ...rows) => Object.fromEntries(read(seen(columns, ...rows), delimiter).columns.map(({name, type}) => [name, type]));

test('đoán kiểu của từng cột', () => {
    expect(typesOf(',', ['a', 'b', 'c', 'd', 'e', 'f'], ['1', '1.5', '2026-01-31', 'true', '0912', ''], ['20', '2', '2026-02-01 08:30', 'false', '0913', '']))
        .toEqual({a: 'LONG', b: 'DOUBLE', c: 'DATE', d: 'BOOLEAN', e: 'TEXT', f: 'TEXT'});
});

test('hiểu cách viết số và ngày của Việt Nam', () => {
    const facts = read(seen(['tiền', 'cân', 'ngày'], ['15.000.000', '1,5', '5/1/2026'], ['200.000', '2', '31/12/2025']), ';');
    expect(facts.columns.map(({type}) => type)).toEqual(['LONG', 'DOUBLE', 'DATE']);
    expect(facts).toMatchObject({comma: true, dateFormat: 'd/M/yyyy'});
    // Dấu chấm ở đây chỉ có thể là phần lẻ, dù file dùng dấu chấm phẩy.
    expect(read(seen(['cân'], ['1.5'], ['12.25']), ';')).toMatchObject({comma: false, columns: [{type: 'DOUBLE'}]});
});

test('hai cột viết ngày khác kiểu thì cột sau để là chữ', () => {
    expect(typesOf(',', ['sinh', 'vào làm'], ['2000-01-31', '5/1/2026'])).toEqual({sinh: 'DATE', 'vào làm': 'TEXT'});
});

test('cột nào cũng là thông tin, cột lặp lại chỉ kèm gợi ý để người dùng tự tách', () => {
    const facts = read(CUSTOMERS, ',');
    const plan = propose('Khách hàng.csv', facts, NONE);
    expect(plan).toMatchObject({kind: 'khách_hàng', key: 'mã', display: 'tên khách'});
    expect(Object.values(plan.columns).map(({use}) => use)).toEqual(['info', 'info', 'info', 'info']);
    expect(plan.columns.tuổi).toMatchObject({type: 'LONG'});
    expect(plan.columns['thành phố']).toMatchObject({to: 'thành_phố', relation: 'thành_phố', inward: false});
    expect(facts.columns.map(({name}) => hint(plan, facts, NONE, name))).toEqual([null, null, null, {code: 'repeated', distinct: 2, count: 3}]);
    expect(hint(split(plan, 'thành phố'), facts, NONE, 'thành phố')).toBeNull();
});

test('đổi phương án thành cấu trúc và quy tắc nhập', () => {
    const facts = read(CUSTOMERS, ',');
    const work = write(split(propose('khách.csv', facts, NONE), 'thành phố'), facts, NONE, []);
    expect(work.properties.map(({name, data_type: type}) => [name, type])).toEqual([['mã', 'TEXT'], ['tên_khách', 'TEXT'], ['tuổi', 'LONG'], ['thành_phố', 'TEXT']]);
    expect(work.vertices).toMatchObject([
        {name: 'khách', primary_keys: ['mã'], style: {display_fields: ['tên_khách']}, properties: [{name: 'mã', nullable: false}, {name: 'tên_khách', nullable: true}, {name: 'tuổi', nullable: true}]},
        {name: 'thành_phố', primary_keys: ['thành_phố']},
    ]);
    expect(work.edges).toMatchObject([{name: 'thành_phố', source_label: 'khách', target_label: 'thành_phố'}]);
    expect(work.mapping.vertices).toMatchObject([
        {label: 'khách', fields: {mã: 'mã', tên_khách: 'tên khách', tuổi: 'tuổi'}}, {label: 'thành_phố', fields: {thành_phố: 'thành phố'}},
    ]);
    expect(work.mapping.edges).toMatchObject([{label: 'thành_phố', source: ['mã'], target: ['thành phố']}]);
});

test('nhập thêm vào loại đã có thì chỉ khai báo phần còn thiếu', () => {
    const labels = {
        vertices: [{name: 'khách', id_strategy: 'PRIMARY_KEY', primary_keys: ['số'], properties: [{name: 'số'}, {name: 'tuổi'}]}, {name: 'thành_phố', id_strategy: 'CUSTOMIZE_STRING', primary_keys: [], properties: []}],
        edges: [{name: 'thành_phố', source_label: 'khách', target_label: 'thành_phố'}],
    };
    const known = [{name: 'số', data_type: 'TEXT', cardinality: 'SINGLE'}, {name: 'tuổi', data_type: 'INT', cardinality: 'SINGLE'}, {name: 'tên_khách', data_type: 'DATE', cardinality: 'SINGLE'}];
    const facts = read(CUSTOMERS, ',');
    const plan = split(propose('khách.csv', facts, labels), 'thành phố');
    expect(problems(plan, facts, labels)).toEqual([]);
    const work = write(plan, facts, labels, known);
    // "tên_khách" đang là ngày giờ nên cột chữ này phải mang tên khác.
    expect(work.properties).toEqual([{name: 'tên_khách_khách', data_type: 'TEXT', cardinality: 'SINGLE'}]);
    expect(work).toMatchObject({vertices: [], edges: [], changes: [{name: 'khách', form: {append_properties: [{name: 'tên_khách_khách', nullable: true}]}}]});
    expect(work.mapping.vertices).toMatchObject([{fields: {số: 'mã', tuổi: 'tuổi', tên_khách_khách: 'tên khách'}}, {label: 'thành_phố', id: 'thành phố', fields: {}}]);
});

test('một cột có thể nối tới chính loại đang nhập, như mã người quản lý; đổi chiều và đổi tên được', () => {
    const facts = read(seen(['mã', 'quản lý'], ['A', ''], ['B', 'A']), ',');
    const plan = split(propose('nhân viên.csv', facts, NONE), 'quản lý');
    expect(hint(propose('nhân viên.csv', facts, NONE), facts, NONE, 'quản lý')).toEqual({code: 'own', count: 1});
    expect(plan.columns['quản lý']).toMatchObject({to: 'nhân_viên', relation: 'quản_lý', inward: false});
    expect(write(plan, facts, NONE, []).mapping.edges).toMatchObject([{label: 'quản_lý', source: ['mã'], target: ['quản lý']}]);
    expect(picture(plan, facts, [{cells: {mã: 'B', 'quản lý': 'A'}}]).graph.edges).toMatchObject([{source: 'nhân_viên B', target: 'nhân_viên A'}]);
    Object.assign(plan.columns['quản lý'], {relation: 'phụ trách', inward: true});
    const work = write(plan, facts, NONE, []);
    expect(work.vertices).toHaveLength(1);
    expect(work.edges).toMatchObject([{name: 'phụ_trách', source_label: 'nhân_viên', target_label: 'nhân_viên'}]);
    expect(work.mapping.edges).toMatchObject([{label: 'phụ_trách', source: ['quản lý'], target: ['mã']}]);
    expect(work.mapping.vertices[1]).toMatchObject({label: 'nhân_viên', fields: {mã: 'quản lý'}});
});

test('đổi tên loại đang nhập thì cột nối về chính loại ấy đổi theo', () => {
    const facts = read(seen(['mã', 'quản lý', 'phòng'], ['A', '', 'P1'], ['B', 'A', 'P1']), ',');
    const plan = renameKind(propose('nhan-vien.csv', facts, NONE), 'nhân viên');
    expect(plan).toMatchObject({kind: 'nhân viên', columns: {'quản lý': {to: 'nhân viên'}, phòng: {to: 'phòng'}}});
});

test('lần nhập sau giữ kiểu cũ của thuộc tính, ô viết sai thành dòng phải sửa chứ không thành thuộc tính mới', () => {
    const has = (name, data_type) => ({name, data_type, cardinality: 'SINGLE'});
    const properties = [has('mã', 'TEXT'), has('tuổi', 'LONG'), has('ngày_vào', 'DATE'), has('cân_nặng', 'DOUBLE'), has('cỡ', 'LONG'), has('điểm', 'LONG')];
    const labels = {vertices: [{name: 'nhân_viên', id_strategy: 'PRIMARY_KEY', primary_keys: ['mã'], properties}], edges: []};
    const facts = read(seen(['mã', 'tuổi', 'ngày vào', 'cân nặng', 'cỡ', 'điểm'],
        ['A', '30', '1/12/2026', '50', 'to', ''], ['B', 'hai mươi lăm', 'chưa rõ', '61', 'vừa', ''], ['C', '28', '31/02/2026', '72', '3', '']), ',');
    const plan = propose('nhân viên.csv', facts, labels);
    // "cỡ" hầu hết là chữ thì đúng là thứ khác, không ép về số.
    expect(Object.entries(plan.columns).slice(1).map(([name, {type}]) => [name, type]))
        .toEqual([['tuổi', 'LONG'], ['ngày vào', 'DATE'], ['cân nặng', 'DOUBLE'], ['cỡ', 'TEXT'], ['điểm', 'LONG']]);
    expect(misfits(plan, facts)).toEqual([
        {column: 'tuổi', type: 'LONG', rows: 1, sample: 'hai mươi lăm'}, {column: 'ngày vào', type: 'DATE', rows: 2, sample: 'chưa rõ'},
    ]);
    const work = write(plan, facts, labels, properties);
    expect(work.properties.map(({name}) => name)).toEqual(['cỡ_nhân_viên']);
    expect(work.mapping).toMatchObject({date_format: 'd/M/yyyy', vertices: [{fields: {tuổi: 'tuổi', ngày_vào: 'ngày vào', cân_nặng: 'cân nặng', điểm: 'điểm'}}]});
    expect(misfits({...plan, columns: {...plan.columns, tuổi: {use: 'info', type: 'TEXT'}, 'ngày vào': {use: 'skip'}}}, facts)).toEqual([]);
});

test('lần nhập sau giữ đúng những gì người dùng đã chọn ở lần trước, dù file chỉ có một dòng', () => {
    const labels = {
        vertices: [{name: 'người', id_strategy: 'PRIMARY_KEY', primary_keys: ['số'], properties: []}, {name: 'nơi', id_strategy: 'PRIMARY_KEY', primary_keys: ['tên'], properties: []}],
        edges: [{name: 'phụ_trách', source_label: 'người', target_label: 'người'}, {name: 'ở', source_label: 'người', target_label: 'nơi'}],
    };
    const mapping = {
        vertices: [{label: 'người', fields: {số: 'mã', ghi_chú: 'ghi chú'}}, {label: 'nơi', fields: {tên: 'thành phố'}}],
        edges: [{label: 'phụ_trách', source: ['quản lý'], target: ['mã']}, {label: 'ở', source: ['mã'], target: ['thành phố']}],
    };
    const facts = read(seen(['thành phố', 'mã', 'quản lý', 'ghi chú'], ['Vinh', 'B', 'A', 'x']), ',');
    const jobs = [{name: 'khác.csv – 25/12 10:00:00', mapping: {vertices: [{label: 'nơi', fields: {tên: 'x'}}], edges: []}}, {name: 'nhân viên.csv – 24/12 10:00:00', mapping}];
    const plan = propose('nhân viên.csv', facts, labels, jobs);
    expect(plan).toMatchObject({kind: 'người', key: 'mã'});
    expect(plan.columns['quản lý']).toMatchObject({use: 'link', to: 'người', relation: 'phụ_trách', inward: true});
    expect(plan.columns['thành phố']).toMatchObject({use: 'link', to: 'nơi', relation: 'ở', inward: false});
    expect(plan.columns['ghi chú']).toMatchObject({use: 'info'});
    // File khác tên nhưng nhập vào đúng loại ấy thì cũng nhớ.
    expect(propose('người.csv', facts, labels, jobs.slice(1)).columns['thành phố']).toMatchObject({use: 'link', relation: 'ở'});
    // File không còn cột phân biệt các dòng thì coi như chưa nhập bao giờ.
    expect(propose('nhân viên.csv', read(seen(['thành phố'], ['Vinh']), ','), labels, jobs).columns['thành phố']).toMatchObject({use: 'info'});
});

test('cột phân biệt các dòng chỉ chọn theo dữ liệu, không chắc thì để người dùng chọn', () => {
    const keyOf = (columns, ...rows) => propose('x.csv', read(seen(columns, ...rows), ','), NONE).key;
    expect(keyOf(['mã khách', 'số phiếu'], ['K1', 'P1'], ['K1', 'P2'], ['K1', 'P3'], ['K2', 'P4'])).toBe('số phiếu');
    expect(keyOf(['họ', 'lương'], ['An', '5'], ['An', '6'], ['Chi', '7'])).toBeUndefined();
    // Tên cột viết bằng tiếng gì cũng như nhau.
    expect(keyOf(['품번', '이름'], ['X-1', 'a b'], ['X-2', 'a b'])).toBe('품번');
    const facts = read(seen(['mã', 'tên'], ['A1', 'An'], ['A1', 'An (2)'], ['A2', 'Bình']), ',');
    const plan = propose('x.csv', facts, NONE);
    expect(problems(plan, facts, NONE)).toEqual([{code: 'key_missing'}]);
    expect(picture(plan, facts, [{cells: {mã: 'A1'}}]).graph.vertices).toEqual([]);
    const many = Array.from({length: 200}, (_, at) => [`A${Math.max(at, 1)}`, 'x']);
    expect(keyOf(['mã', 'tên'], ...many)).toBe('mã');
});

test('số thứ tự trùng nhau chỉ là tình cờ, trừ khi tên cột cũng nhắc tới cột mã', () => {
    const facts = read(seen(['id', 'tuổi', 'manager_id'], ['1', '2', ''], ['2', '1', '1'], ['3', '3', '1']), ',');
    const plan = propose('staff.csv', facts, NONE);
    expect(hint(plan, facts, NONE, 'tuổi')).toBeNull();
    expect(hint(plan, facts, NONE, 'manager_id')).toEqual({code: 'own', count: 2});
});

test('viết một quan hệ có thật thành câu, xuôi hoặc ngược', () => {
    const {rows} = seen(['mã', 'họ tên', 'mã quản lý', 'phòng'], ['A', 'An', '', 'Kỹ thuật'], ['B', 'Bình', 'A', 'Kỹ thuật'], ['C', 'Chi', 'A', 'Kế toán']);
    const plan = propose('nhân viên.csv', read({columns: ['mã', 'họ tên', 'mã quản lý', 'phòng'], rows}, ','), NONE);
    expect(sentence(plan, 'mã quản lý', rows)).toBe('Bình mã quản lý An');
    Object.assign(plan.columns['mã quản lý'], {relation: 'quản_lý', inward: true});
    expect(sentence(plan, 'mã quản lý', rows)).toBe('An quản lý Bình');
    expect(sentence({...plan, columns: {phòng: {relation: 'thuộc', to: 'phòng'}}}, 'phòng', rows)).toBe('An thuộc Kỹ thuật');
});

test('chỉ ra những chỗ phải sửa', () => {
    const facts = read(CUSTOMERS, ',');
    const labels = {
        vertices: [{name: 'thành_phố', id_strategy: 'PRIMARY_KEY', primary_keys: ['tỉnh', 'tên'], properties: []}],
        edges: [{name: 'ở', source_label: 'x', target_label: 'y'}],
    };
    const plan = split(propose('khách.csv', facts, labels), 'thành phố');
    const link = more => ({...plan, columns: {...plan.columns, 'thành phố': {...plan.columns['thành phố'], ...more}}});
    const codes = one => problems(one, facts, labels).map(({code}) => code);
    expect(codes(plan)).toEqual(['key_many']);
    expect(codes({...plan, kind: ' '})).toEqual(['kind_missing', 'key_many']);
    expect(codes(link({to: '', relation: ''}))).toEqual(['to_missing', 'relation_missing']);
    expect(codes(link({to: 'tỉnh', relation: 'ở'}))).toEqual(['relation_taken']);
    expect(codes(link({use: 'skip'}))).toEqual([]);
});

test('vẽ vài dòng đầu: hai khách cùng ở Huế nối tới một Huế', () => {
    const facts = read(CUSTOMERS, ',');
    const {graph, kinds} = picture(split(propose('khách.csv', facts, NONE), 'thành phố'), facts, CUSTOMERS.rows);
    expect(graph.vertices.map(({properties}) => properties.tên).sort()).toEqual(['Huế', 'Lê Mười', 'Nguyễn Văn Bảy', 'Trần Thị Chín', 'Đà Nẵng'].sort());
    expect(graph.edges).toHaveLength(3);
    expect(kinds).toEqual(['khách', 'thành_phố']);
});

test('đồ thị đã có loại trùng tên cột thì gợi ý nối vào loại ấy', () => {
    const facts = read(seen(['mã', 'phòng', 'tên dự án'], ['X1', 'P1', 'A'], ['X2', 'P1', 'A'], ['X3', 'P2', 'B']), ',');
    const labels = {vertices: [{name: 'Phòng'}], edges: []};
    const plan = propose('x.csv', facts, labels);
    expect(plan).toMatchObject({key: 'mã', display: 'tên dự án', columns: {phòng: {use: 'info', to: 'Phòng', relation: 'phòng'}}});
    expect(hint(plan, facts, labels, 'phòng')).toEqual({code: 'same', kind: 'Phòng'});
});

test('tên loại lấy theo tên file, đồ thị đã có loại ấy thì viết đúng như nó', () => {
    const kindOf = (file, vertices = []) => propose(file, read(seen(['mã', 'x'], ['1', 'a'], ['2', 'b']), ','), {vertices, edges: []}).kind;
    expect(kindOf('nhan-vien.csv')).toBe('nhan_vien');
    expect(kindOf('nhan-vien.csv', [{name: 'Nhân viên'}])).toBe('Nhân viên');
});

test('bỏ những dấu mà máy chủ không nhận trong tên', () => {
    expect(cleanName(' ~tỷ lệ (%); a/b ')).toBe('tỷ_lệ_(_)_a_b');
});
