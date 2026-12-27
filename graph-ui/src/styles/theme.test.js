import fs from 'fs';
import path from 'path';
import {COLORS} from './theme';

const workbench = fs.readFileSync(path.join(__dirname, 'workbench.scss'), 'utf8');

test.each(Object.entries(COLORS))('màu %s ở scss và ở antd là một', (name, color) => {
    expect(workbench).toContain(`--workbench-color-${name}: ${color};`);
});
