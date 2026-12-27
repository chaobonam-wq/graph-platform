/**
 * Chọn lại cột phân biệt các dòng của một file. File không khai báo khóa nên máy chỉ chọn sẵn, người dùng mới là người quyết định.
 * Đổi khóa là đổi cả những chỗ nối vào bảng này, nên máy phải xem lại từ đầu.
 */

import {useState} from 'react';
import {Button, Form, Select} from 'antd';
import {useTranslation} from 'react-i18next';
import {byLabel} from '../../../../utils/query/search';
import {keysOf} from '../plan';
import c from '../index.module.scss';

const KeyChoice = ({table, onKey}) => {
    const {t} = useTranslation();
    const now = keysOf(table);
    const [picked, setPicked] = useState(now);
    const same = picked.length === now.length && picked.every(column => now.includes(column));
    const options = table.fields.map(({column, distinct}) => (
        {value: column, label: distinct ? t('ingest.files.distinct', {column}) : column, title: column}
    ));
    return (
        <Form.Item label={t('ingest.files.key')} extra={t('ingest.files.key_note')}>
            <div className={c.relation}>
                <Select
                    showSearch={byLabel}
                    mode='multiple'
                    className={c.keys}
                    aria-label={t('ingest.files.key')}
                    value={picked}
                    options={options}
                    onChange={setPicked}
                />
                {!same && picked.length > 0 && <Button onClick={() => onKey(table, picked)}>{t('ingest.files.guess_again')}</Button>}
            </div>
        </Form.Item>
    );
};

export default KeyChoice;
