import {readAccounts} from './users/csv';
import {changeGraph, EVERY, newGrant, nextGraph, prefixOf, toGrant, toRow} from './access/grants';

test('đọc CSV có dòng tên cột, ô trong ngoặc kép và BOM', () => {
    expect(readAccounts('\uFEFFusername,password,nickname\r\nminh,mk,"Minh, ""kế toán"""\r\n\r\n')).toEqual([
        {username: 'minh', password: 'mk', nickname: 'Minh, "kế toán"', description: ''},
    ]);
});

test('không có dòng tên cột thì hiểu theo thứ tự mặc định, dấu chấm phẩy cũng được', () => {
    expect(readAccounts('lan;mk;Lan;Tổ 1')).toEqual([{username: 'lan', password: 'mk', nickname: 'Lan', description: 'Tổ 1'}]);
});

test('ô có xuống dòng vẫn là một ô, file rỗng thì không có dòng nào', () => {
    expect(readAccounts('lan,mk,Lan,"dòng 1\ndòng 2"')).toHaveLength(1);
    expect(readAccounts('')).toEqual([]);
});

test('hai dòng quyền trên cùng một đồ thị vẫn là hai dòng, sửa dòng này không đụng dòng kia, và gửi đi đúng như lúc nhận về', () => {
    const read = newGrant('g');
    const write = {...newGrant('g'), write: true, vertex_labels: ['Person']};
    const rows = [read, write].map(toRow);
    expect(new Set(rows.map(row => row.key)).size).toBe(2);
    expect(rows.map(toGrant)).toEqual([read, write]);
});

test('dòng mới lấy đồ thị chưa có dòng nào, hết thì lấy lại đồ thị đầu', () => {
    expect(nextGraph(['a', 'b'], [newGrant('a')])).toBe('b');
    expect(nextGraph(['a', 'b'], [newGrant('a'), newGrant('b')])).toBe('a');
    expect(nextGraph([], [])).toBe(EVERY);
});

test('nhận ra dòng quyền theo tên bắt đầu của bản cũ', () => {
    expect(prefixOf('ban_hang*')).toBe('ban_hang');
    expect(prefixOf(EVERY)).toBeNull();
    expect(prefixOf('ban_hang')).toBeNull();
});

test('chọn giấu nhưng không giấu gì thì như không chọn; đổi đồ thị thì phần giấu vẫn còn', () => {
    expect(toGrant(toRow({...newGrant('a'), hidden_properties: []}))).toEqual(newGrant('a'));
    const hiding = {...newGrant('a'), hidden_properties: ['lương']};
    expect(toGrant(toRow(hiding))).toEqual(hiding);
    expect(changeGraph(hiding, 'b').hidden_properties).toEqual(['lương']);
});

test('đổi sang đồ thị khác thì bỏ các loại đã chọn, giữ nguyên quyền ghi và xóa', () => {
    const grant = {...newGrant('a'), write: true, vertex_labels: ['người']};
    expect(changeGraph(grant, EVERY)).toEqual({...grant, graph: EVERY, vertex_labels: null, edge_labels: null});
    expect(changeGraph(grant, 'a').vertex_labels).toEqual(['người']);
});
