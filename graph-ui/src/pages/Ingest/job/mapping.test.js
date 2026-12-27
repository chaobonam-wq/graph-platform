import {edgeRule, guess, mergesFor, readSchedule, readValues, vertexRule, writeJob} from './mapping';

const property = (name, extra) => ({name, data_type: 'TEXT', cardinality: 'SINGLE', nullable: true, ...extra});
const person = {name: 'người', id_strategy: 'PRIMARY_KEY', primary_keys: ['số_giấy_tờ'], properties: [property('số_giấy_tờ'), property('họ_tên')]};
const phone = {name: 'thuê_bao', id_strategy: 'CUSTOMIZE_STRING', primary_keys: [], properties: [property('nhà_mạng')]};
const uses = {name: 'dùng', source_label: 'người', target_label: 'thuê_bao', sort_keys: [], properties: [property('từ_ngày', {data_type: 'DATE'})]};

describe('đoán cột', () => {
    test('không phân biệt hoa thường, dấu và dấu nối', () => {
        expect(guess(['Ho Ten', 'SO-GIAY-TO'], 'số_giấy_tờ')).toBe('SO-GIAY-TO');
        expect(guess(['Địa chỉ'], 'dia_chi')).toBe('Địa chỉ');
        expect(guess(['a'], 'b')).toBeUndefined();
    });

    test('tên đứng trước được ưu tiên', () => {
        expect(guess(['id', '~id'], '~id', 'id')).toBe('~id');
    });

    test('đỉnh tự đặt ID thì tìm cột ID, đỉnh có khóa chính thì không cần', () => {
        expect(vertexRule(phone, ['ID', 'Nhà mạng'])).toMatchObject({id: 'ID', fields: {'nhà_mạng': 'Nhà mạng'}});
        expect(vertexRule(person, ['id', 'họ tên']).id).toBeUndefined();
    });

    test('hai đầu cạnh lấy theo từ đứng trước tên khóa, hoặc cột mang đúng tên đầu đó', () => {
        const rule = edgeRule(uses, ['từ số giấy tờ', 'to', 'từ ngày'], [person, phone]);
        expect(rule).toMatchObject({source: ['từ số giấy tờ'], target: ['to'], fields: {'từ_ngày': 'từ ngày'}});
        expect(edgeRule(uses, ['x'], [person, phone])).toMatchObject({source: [null], target: [null]});
    });
});

test('mỗi kiểu dữ liệu chỉ có những cách gộp hợp lý', () => {
    expect(mergesFor(property('tiền', {data_type: 'DOUBLE'}))).toContain('SUM');
    expect(mergesFor(property('tên'))).not.toContain('SUM');
    expect(mergesFor(property('ảnh', {data_type: 'BLOB'}))).toEqual(['OVERRIDE']);
    expect(mergesFor(property('biệt_danh', {cardinality: 'SET'}))).toContain('UNION');
});

describe('nội dung gửi lên máy chủ', () => {
    const form = {name: 'việc', datasource_id: 7, kind: 'none', max_errors: 0, list_separator: ','};
    const rule = {key: 3, label: 'người', fields: {'họ_tên': 'tên', 'tuổi': null}, exists: 'MERGE', merges: {'họ_tên': 'OVERRIDE', 'tuổi': 'SUM'}};

    test('bỏ ô để trống, cách gộp mặc định và số thứ tự của màn hình', () => {
        const {mapping} = writeJob({vertices: [rule], edges: []}, form);
        expect(mapping.vertices).toEqual([{label: 'người', fields: {'họ_tên': 'tên'}, exists: 'MERGE', merges: {}}]);
        expect(mapping.max_errors).toBe(0);
    });

    test('chỉ giữ cách gộp khi thật sự gộp', () => {
        const summed = {...rule, fields: {'tuổi': 't'}};
        const merges = exists => writeJob({vertices: [{...summed, exists}], edges: []}, form).mapping.vertices[0].merges;
        expect(merges('MERGE')).toEqual({'tuổi': 'SUM'});
        expect(merges('REPLACE')).toEqual({});
    });

    test('bảng chữ cần thay đi rồi về vẫn như cũ', () => {
        const rows = [{column: 'giới tính', from: '1', to: 'nam'}, {column: 'giới tính', from: '0', to: 'nữ'}, {column: 'mã', from: 'x', to: ''}];
        const {mapping} = writeJob({vertices: [], edges: []}, {...form, values: [...rows, {column: 'thiếu'}, undefined]});
        expect(readValues(mapping.values)).toEqual(expect.arrayContaining(rows));
        expect(readValues(mapping.values)).toHaveLength(3);
    });

    test.each([
        ['bấm tay', {schedule: 'MANUAL', cron: null, enabled: false, only_new: false}, 'none'],
        ['chạy suốt', {schedule: 'LIVE', cron: null, enabled: false, only_new: false}, 'live'],
        ['hằng ngày', {schedule: 'CRON', cron: '0 30 2 * * *', enabled: true, only_new: true}, 'daily'],
        ['hằng tuần đang tắt', {schedule: 'CRON', cron: '0 0 5 * * MON', enabled: false, only_new: false}, 'weekly'],
        ['biểu thức riêng', {schedule: 'CRON', cron: '0 0 */6 * * *', enabled: true, only_new: false}, 'custom'],
    ])('lịch %s đi rồi về vẫn như cũ', (_, job, kind) => {
        const schedule = readSchedule(job);
        expect(schedule.kind).toBe(kind);
        expect(writeJob({vertices: [], edges: []}, {...form, ...schedule})).toMatchObject(job);
    });
});
