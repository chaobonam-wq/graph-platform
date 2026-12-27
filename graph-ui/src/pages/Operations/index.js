/** Vận hành: máy chủ có khỏe không, đang chạy gì, sao lưu tới đâu, ai đã làm gì. */

import {useTranslation} from 'react-i18next';
import TabPage from '../../components/TabPage';
import Overview from './monitoring/Overview';
import Graphs from './monitoring/Graphs';
import Costly from './monitoring/Costly';
import Running from './monitoring/Running';
import Backups from './backup/Backups';
import AuditLog from './AuditLog';
import Servers from './cluster/Servers';
import {isClusterEnabled} from '../../utils/config/config';

const SCREENS = [
    {key: 'overview', needs: 'operations_read', children: <Overview />},
    {key: 'graphs', needs: 'operations_read', children: <Graphs />},
    {key: 'running', needs: 'operations_read', children: <Running />},
    {key: 'costly', needs: 'operations_read', children: <Costly />},
    {key: 'backups', needs: 'backups_manage', children: <Backups />},
    {key: 'audit', needs: 'operations_read', children: <AuditLog />},
];
const SERVERS = {key: 'servers', needs: 'operations_read', children: <Servers />};

const Operations = () => {
    const {t} = useTranslation();
    return <TabPage path='/operations' title={t('admin.operations')} screens={isClusterEnabled() ? [...SCREENS, SERVERS] : SCREENS} />;
};

export default Operations;
