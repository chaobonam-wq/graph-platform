import fs from 'fs';
import path from 'path';
import {API_BASE} from './base';

const files = folder => fs.readdirSync(folder, {withFileTypes: true}).flatMap(entry => {
    const full = path.join(folder, entry.name);
    return entry.isDirectory() ? files(full) : [full];
});

test('địa chỉ gốc của API chỉ ghi ở một file', () => {
    const src = path.join(process.cwd(), 'src');
    const others = files(src).filter(file => /\.jsx?$/.test(file) && !/\.test\.jsx?$/.test(file)
        && fs.readFileSync(file, 'utf8').includes(API_BASE)).map(file => path.relative(src, file).replace(/\\/g, '/'));
    expect(others).toEqual(['api/http/base.js']);
});
