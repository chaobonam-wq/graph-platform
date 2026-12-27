import {resolveGraphspaceAccess} from './graphspaceAccess';

test.each([
    [null, false],
    [{scopes: {all_graphspaces: false, admin_graphspaces: []}}, false],
    [{scopes: {all_graphspaces: false, admin_graphspaces: ['khac']}}, false],
    [{scopes: {all_graphspaces: false, admin_graphspaces: ['space']}}, true],
    [{scopes: {all_graphspaces: true, admin_graphspaces: []}}, true],
])('chỉ quản trị không gian và quản trị hệ thống được quản lý không gian (%#)', (context, canManage) => {
    expect(resolveGraphspaceAccess(context, 'space')).toEqual({canManage});
});
