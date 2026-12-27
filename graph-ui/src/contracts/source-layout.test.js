import fs from 'fs';
import path from 'path';

const src = path.join(__dirname, '..');

test.each([
    ['utils', []],
    ['customHook', []],
    ['api', ['index.js']],
])('mã trong %s được xếp theo trách nhiệm, chỉ để điểm vào ở gốc', (folder, entryPoints) => {
    const looseFiles = fs.readdirSync(path.join(src, folder), {withFileTypes: true})
        .filter(entry => entry.isFile() && /\.[jt]sx?$/.test(entry.name))
        .map(entry => entry.name);
    expect(looseFiles).toEqual(entryPoints);
});
