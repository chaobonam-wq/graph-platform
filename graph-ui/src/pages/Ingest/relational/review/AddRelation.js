/** Người dùng tự khai báo một mối nối mà nguồn không khai báo và máy cũng không thấy. */

import {useState} from 'react';
import {Button, Select} from 'antd';
import {PlusOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {byLabel} from '../../../../utils/query/search';
import {readable} from '../../../../utils/graph/vertexText';
import {freeColumns, keysOf, nameOf, newLink} from '../plan';
import c from '../index.module.scss';

const AddRelation = ({plan, table, onAdd}) => {
    const {t} = useTranslation();
    const [open, setOpen] = useState(false);
    const [targetName, setTargetName] = useState(null);
    /** Cột khóa của bảng kia → cột của bảng này ghi khóa ấy. */
    const [pairs, setPairs] = useState({});
    const targets = plan.tables.filter(({use}) => use === 'VERTEX');
    const target = targets.find(one => nameOf(one) === targetName);
    const columns = target ? keysOf(target).map(key => pairs[key]).filter(Boolean) : [];
    const complete = target && columns.length === keysOf(target).length;

    const close = () => {
        setOpen(false);
        setTargetName(null);
        setPairs({});
    };
    const add = () => {
        onAdd(newLink(target, columns));
        close();
    };

    if (!open) {
        return <Button type='link' className={c.add} icon={<PlusOutlined />} onClick={() => setOpen(true)}>{t('ingest.database.add_link')}</Button>;
    }
    const options = freeColumns(table).map(value => ({value, label: value}));
    return (
        <div className={c.adding}>
            <span>{t('ingest.database.link_to')}</span>
            <Select
                showSearch={byLabel}
                aria-label={t('ingest.database.link_to')}
                placeholder={t('ingest.source.table')}
                value={targetName}
                options={targets.map(one => ({value: nameOf(one), label: readable(one.table)}))}
                onChange={name => {
                    setTargetName(name);
                    setPairs({});
                }}
            />
            {target && keysOf(target).map(key => (
                <Select
                    key={key}
                    showSearch={byLabel}
                    aria-label={t('ingest.database.link_column', {key})}
                    placeholder={t('ingest.database.link_column', {key})}
                    value={pairs[key]}
                    options={options}
                    onChange={column => setPairs({...pairs, [key]: column})}
                />
            ))}
            <Button type='primary' disabled={!complete} onClick={add}>{t('ingest.database.link_add')}</Button>
            <Button onClick={close}>{t('common.verify.cancel')}</Button>
        </div>
    );
};

export default AddRelation;
