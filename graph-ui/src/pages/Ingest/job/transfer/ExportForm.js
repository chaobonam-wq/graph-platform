/** Chọn một loại đỉnh hoặc loại cạnh để tải về dạng CSV. */

import {useState} from 'react';
import {Modal, Radio, Select} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../../api';
import useLabels from '../../../../customHook/graph/useLabels';
import {byLabel} from '../../../../utils/query/search';
import c from '../../index.module.scss';

const ExportForm = ({space, graph, onClose}) => {
    const {t} = useTranslation();
    const {data} = useLabels(space, graph);
    const [edges, setEdges] = useState(false);
    const [label, setLabel] = useState();
    return (
        <Modal
            open
            title={t('ingest.export.title')}
            okText={t('ingest.export.download')}
            okButtonProps={{disabled: !label, href: label && api.ingest.exportFile(space, graph, edges, label)}}
            onOk={onClose}
            onCancel={onClose}
        >
            <p className={c.note}>{t('ingest.export.note')}</p>
            <div className={c.bar}>
                <Radio.Group
                    optionType='button'
                    value={edges}
                    options={[false, true].map(value => ({value, label: t(value ? 'ingest.rule.edge' : 'ingest.rule.vertex')}))}
                    onChange={event => {
                        setEdges(event.target.value);
                        setLabel(undefined);
                    }}
                />
                <Select
                    showSearch={byLabel}
                    style={{minWidth: 220}}
                    aria-label={t('ingest.source.label')}
                    placeholder={t('ingest.source.label')}
                    value={label}
                    options={(edges ? data?.edges : data?.vertices)?.map(({name}) => ({value: name, label: name}))}
                    onChange={setLabel}
                />
            </div>
        </Modal>
    );
};

export default ExportForm;
