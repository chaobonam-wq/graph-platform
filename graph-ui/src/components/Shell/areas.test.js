import {areaOf, areasFor, needsGraph, pageOf} from './areas';

jest.mock('../../utils/config/config', () => ({isAlgorithmsEnabled: jest.fn(() => true), isDataImportEnabled: jest.fn(() => true), isPdEnabled: jest.fn(() => true), isText2GqlEnabled: jest.fn(() => true), isAuthEnabled: () => true}));
const config = require('../../utils/config/config');

const ADMIN = ['data_import', 'operations_read', 'graphspace_members_manage', 'model_settings_manage'];
const keys = areas => Object.fromEntries(areas.map(area => [area.key, area.pages.map(page => page.key)]));

beforeEach(() => {
    localStorage.clear();
    Object.values(config).forEach(one => one.mockReturnValue?.(true));
});

test('an administrator sees the four areas', () => {
    expect(keys(areasFor('/navigation', ADMIN))).toEqual({
        find: ['navigation', 'explore', 'ask'],
        data: ['graphspace', 'task', 'source', 'schema', 'documents', 'proposals'],
        analysis: ['gremlin', 'algorithms', 'asyncTasks'],
        admin: ['operations', 'account', 'ai-settings'],
    });
});

test('an area without any page for this person is not shown', () => {
    expect(Object.keys(keys(areasFor('/navigation', [])))).toEqual(['find', 'data', 'analysis']);
    expect(keys(areasFor('/navigation')).data).not.toContain('task');
    expect(keys(areasFor('/navigation', ['backups_manage'])).admin).toEqual(['operations']);
});

test('switched off parts disappear', () => {
    config.isText2GqlEnabled.mockReturnValue(false);
    config.isAlgorithmsEnabled.mockReturnValue(false);
    const areas = keys(areasFor('/navigation', ADMIN));
    expect(areas.find).toEqual(['navigation', 'explore']);
    expect(areas.analysis).toEqual(['gremlin', 'asyncTasks']);
    expect(areas.data).not.toContain('documents');
});

test('analysis pages open on the graph being viewed', () => {
    const analysis = areasFor('/graphspace/DEFAULT/graph/con_nguoi/detail', ADMIN).find(({key}) => key === 'analysis');
    expect(analysis.pages[0].to).toBe('/gremlin/DEFAULT/con_nguoi');
});

test('knows which page and which area is open', () => {
    const areas = areasFor('/navigation', ADMIN);
    const open = path => [pageOf(path), areaOf(areas, path)?.key];
    expect(open('/graphspace/DEFAULT/schema')).toEqual(['schema', 'data']);
    expect(open('/graphspace/DEFAULT/graph/g/meta')).toEqual(['graphspace', 'data']);
    expect(open('/settings/ai')).toEqual(['ai-settings', 'admin']);
    expect(open('/')).toEqual(['navigation', 'find']);
    // Hồ sơ cá nhân và trang trợ giúp không thuộc khu nào, không được làm sáng một khu bất kỳ.
    expect(open('/profile')).toEqual(['profile', undefined]);
    expect(open('/help')).toEqual(['help', undefined]);
    expect(['/operations/overview', '/account/roles', '/profile', '/help/source', '/explore'].map(needsGraph)).toEqual([false, false, false, false, true]);
});
