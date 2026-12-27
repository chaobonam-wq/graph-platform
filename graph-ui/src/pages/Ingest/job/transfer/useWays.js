import {CloudUploadOutlined, DatabaseOutlined, FileSearchOutlined, FolderOpenOutlined, PlusOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {useGraphAccess, useGraphspaceAccess} from '../../../../auth/graphspaceAccess';
import {isText2GqlEnabled} from '../../../../utils/config/config';

/** Những cách đưa dữ liệu vào một đồ thị mà mình dùng được. */
const useWays = (space, graph) => {
    const {t} = useTranslation();
    const {canManage} = useGraphspaceAccess(space);
    const {keep} = useGraphAccess(space, graph);
    const target = `?${new URLSearchParams({space, graph})}`;
    return [
        {key: 'quick', icon: <CloudUploadOutlined />, title: t('ingest.quick.title'), to: `/task/quick${target}`},
        ...(keep ? [{key: 'files', icon: <FolderOpenOutlined />, title: t('ingest.files.title'), to: `/task/files${target}`}] : []),
        ...(canManage ? [{key: 'database', icon: <DatabaseOutlined />, title: t('ingest.database.title'), to: `/task/database${target}`}] : []),
        ...(isText2GqlEnabled() ? [{key: 'text', icon: <FileSearchOutlined />, title: t('ai.proposal.create'), to: `/proposals${target}`}] : []),
        {key: 'manual', icon: <PlusOutlined />, title: t('ingest.job.create'), to: `/task/edit${target}`},
    ].map(way => ({...way, about: t(`ingest.job.ways.${way.key}`)}));
};

export default useWays;
