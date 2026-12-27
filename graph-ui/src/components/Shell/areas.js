/** Bốn khu việc của ứng dụng và các trang trong mỗi khu. Thanh đầu trang và menu bên trái cùng đọc từ đây, nên không bao giờ lệch nhau. */

import {
    ApartmentOutlined,
    AuditOutlined,
    CloudUploadOutlined,
    CodeOutlined,
    CommentOutlined,
    DashboardOutlined,
    DatabaseOutlined,
    DeploymentUnitOutlined,
    ExperimentOutlined,
    FileTextOutlined,
    FundOutlined,
    HomeOutlined,
    HourglassOutlined,
    PartitionOutlined,
    RobotOutlined,
    SearchOutlined,
    TeamOutlined,
} from '@ant-design/icons';
import {isAlgorithmsEnabled, isDataImportEnabled, isPdEnabled, isText2GqlEnabled} from '../../utils/config/config';
import {getPreparationSchemaPath} from '../../utils/navigation/dataPreparationNavigation';
import {getGraphspacePath} from '../../utils/config/productMode';
import {extractWorkbenchGraphContext, readWorkbenchGraphContext, resolveWorkbenchGraphContext} from '../../utils/navigation/workbenchGraphContext';

/** Trang đang mở là trang nào. */
export const pageOf = pathname => {
    if (/^\/graphspace\/[^/]+\/schema\/?$/.test(pathname)) return 'schema';
    if (/^\/settings\/ai\/?$/.test(pathname)) return 'ai-settings';
    return pathname.split('/')[1] || 'navigation';
};

/** Những trang làm việc trên cả hệ thống, chọn đồ thị ở đó không có nghĩa gì. */
const WITHOUT_GRAPH = ['operations', 'account', 'ai-settings', 'profile', 'help'];

export const needsGraph = pathname => !WITHOUT_GRAPH.includes(pageOf(pathname));

/** Ba trang phân tích ghi đồ thị ngay trong đường dẫn. */
const analysisPath = (page, pathname) => {
    const {graphspace, graph} = resolveWorkbenchGraphContext({
        pdEnabled: isPdEnabled(),
        routeContext: extractWorkbenchGraphContext(pathname),
        storedContext: readWorkbenchGraphContext(),
    });
    return graphspace && graph ? `/${page}/${encodeURIComponent(graphspace)}/${encodeURIComponent(graph)}` : `/${page}`;
};

/**
 * Các khu và các trang mà người này dùng được. Khu không còn trang nào thì không hiện.
 *
 * @param capabilities các quyền máy chủ trả về cho người đang đăng nhập
 */
export const areasFor = (pathname, capabilities = []) => {
    const may = (...names) => names.some(name => capabilities.includes(name));
    const ai = isText2GqlEnabled();
    const imports = isDataImportEnabled() && may('data_import');
    return [
        {key: 'find', icon: <SearchOutlined />, pages: [
            {key: 'navigation', name: 'workbench.nav.home', to: '/navigation', icon: <HomeOutlined />},
            {key: 'explore', name: 'explore.title', to: '/explore', icon: <SearchOutlined />},
            ai && {key: 'ask', name: 'ai.ask.title', to: '/ask', icon: <CommentOutlined />},
        ]},
        {key: 'data', icon: <DatabaseOutlined />, pages: [
            {key: 'graphspace', name: 'workbench.nav.graphs', to: getGraphspacePath(isPdEnabled()), icon: <DeploymentUnitOutlined />},
            imports && {key: 'task', name: 'manage.task', to: '/task', icon: <CloudUploadOutlined />},
            imports && {key: 'source', name: 'manage.source', to: '/source', icon: <DatabaseOutlined />},
            {key: 'schema', name: 'data_preparation.schema', to: getPreparationSchemaPath(isPdEnabled(), pathname), icon: <ApartmentOutlined />},
            ai && {key: 'documents', name: 'ai.document.title', to: '/documents', icon: <FileTextOutlined />},
            ai && {key: 'proposals', name: 'ai.proposal.title', to: '/proposals', icon: <PartitionOutlined />},
        ]},
        {key: 'analysis', icon: <FundOutlined />, pages: [
            {key: 'gremlin', name: 'analysis.query.name', to: analysisPath('gremlin', pathname), icon: <CodeOutlined />},
            isAlgorithmsEnabled() && {key: 'algorithms', name: 'analysis.algorithm.name', to: analysisPath('algorithms', pathname), icon: <ExperimentOutlined />},
            {key: 'asyncTasks', name: 'analysis.async_task.name', to: analysisPath('asyncTasks', pathname), icon: <HourglassOutlined />},
        ]},
        {key: 'admin', icon: <AuditOutlined />, pages: [
            may('operations_read', 'backups_manage') && {key: 'operations', name: 'admin.operations', to: '/operations', icon: <DashboardOutlined />},
            may('graphspace_members_manage') && {key: 'account', name: 'admin.title', to: '/account', icon: <TeamOutlined />},
            may('model_settings_manage') && {key: 'ai-settings', name: 'ai.settings.title', to: '/settings/ai', icon: <RobotOutlined />},
        ]},
    ].map(area => ({...area, pages: area.pages.filter(Boolean)})).filter(area => area.pages.length > 0);
};

/** Khu chứa trang đang mở. Trang riêng như hồ sơ cá nhân không thuộc khu nào thì không có. */
export const areaOf = (areas, pathname) => areas.find(area => area.pages.some(page => page.key === pageOf(pathname)));
