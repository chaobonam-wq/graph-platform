/** Bản hướng dẫn phải khớp với ứng dụng: hình có thật, liên kết tới đúng mục, tên nút đúng như trên màn. */

import fs from 'fs';
import path from 'path';
import {chapters} from './guide';

const HOME = path.resolve(process.cwd(), 'public/huong-dan');
const WORDS = path.resolve(process.cwd(), 'src/i18n/resources/vi-VN');
const read = file => fs.readFileSync(path.join(HOME, file), 'utf8');
/** Hai bản hướng dẫn dùng (làm theo từ đầu đến cuối, tra theo từng chức năng) và trang slide: ba nơi dùng chung thư mục hình. */
const text = read('bat-dau.md') + read('huong-dan.md') + read('thuyet-trinh.md');

const all = pattern => [...text.matchAll(pattern)].map(found => found[1]);
const values = node => (typeof node === 'string' ? [node] : Object.values(node).flatMap(values));
const files = folder => fs.readdirSync(folder, {withFileTypes: true}).flatMap(one => {
    const place = path.join(folder, one.name);
    return one.isDirectory() ? files(place) : place.endsWith('.json') ? [place] : [];
});

test('hình và file mẫu nào được nhắc tới thì đều có, và không có hình thừa', () => {
    const used = new Set(all(/\]\(((?:anh|file-mau|thuyet-trinh)\/[^)]+)\)/g));
    expect(used.size).toBeGreaterThan(40);
    expect([...used].filter(file => !fs.existsSync(path.join(HOME, file)))).toEqual([]);
    expect(fs.readdirSync(path.join(HOME, 'anh')).filter(file => !used.has(`anh/${file}`))).toEqual([]);
});

test('liên kết giữa các mục trỏ tới mục có thật', () => {
    const known = new Set(chapters(text).map(({id}) => id));
    expect(all(/\]\(#([^)]+)\)/g).filter(id => !known.has(id))).toEqual([]);
});

test('tên nút và tên mục trong danh mục đúng như trên màn hình', () => {
    // Hai nút 2D, 3D gọi giống nhau ở mọi ngôn ngữ nên không nằm trong bộ chữ.
    const shown = new Set(['2D', '3D', ...files(WORDS).flatMap(file => values(JSON.parse(fs.readFileSync(file, 'utf8'))))]);
    const buttons = all(/(?:[Bb]ấm|[Cc]họn|[Vv]ào) \*\*([^*]+)\*\*/g).flatMap(words => words.split(' → '));
    // Chữ có chỗ điền số, như "Dùng cả {{count}}": trong hướng dẫn chỗ đó là một con số hoặc dấu ba chấm.
    const filled = [...shown].filter(word => word.includes('{{')).map(word => new RegExp(`^${word.split(/{{\w+}}/).map(part => part.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')).join('(\\d+|…)')}$`));
    expect(buttons.length).toBeGreaterThan(50);
    expect([...new Set(buttons.filter(word => !shown.has(word) && !filled.some(form => form.test(word))))]).toEqual([]);
});
