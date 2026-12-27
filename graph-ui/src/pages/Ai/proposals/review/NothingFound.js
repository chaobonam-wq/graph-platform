import {Empty} from 'antd';
import {EditOutlined, PartitionOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import Choices from '../../../../components/Choices';
import useLabels from '../../../../customHook/graph/useLabels';
import useTarget from '../../../../customHook/graph/useTarget';
import {readable} from '../../../../utils/graph/vertexText';
import c from '../../index.module.scss';

/** AI đọc hết văn bản mà không thấy gì. Bảng trống thì người dùng không biết vì sao, nên nói rõ và chỉ cách đi tiếp. */
const NothingFound = ({proposal, status, onRead, onDesign}) => {
    const {t} = useTranslation();
    const {space, graph} = useTarget();
    const {data: labels} = useLabels(space, graph);
    const kinds = labels?.vertices.map(({name}) => readable(name)).join(', ');
    const {document_id: document, text, note} = proposal;
    const start = document ? {from: 'document', document_id: document, note} : {from: 'text', text, note};
    return (
        <>
            <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={<strong>{t('ai.proposal.nothing.title')}</strong>} />
            {kinds && <p className={c.note}>{t('ai.proposal.nothing.about', {kinds})}</p>}
            {(document || text) && (
                <Choices
                    label={t('ai.proposal.nothing.title')}
                    items={[
                        {
                            key: 'schema',
                            icon: <PartitionOutlined />,
                            title: t('ai.proposal.nothing.schema'),
                            about: t('ai.proposal.nothing.schema_about'),
                            disabled: !status?.schema.available,
                            onClick: () => onDesign(start),
                        },
                        {
                            key: 'text',
                            icon: <EditOutlined />,
                            title: t('ai.proposal.nothing.again'),
                            about: t('ai.proposal.nothing.again_about'),
                            disabled: !status?.extract.available,
                            onClick: () => onRead(start),
                        },
                    ]}
                />
            )}
        </>
    );
};

export default NothingFound;
