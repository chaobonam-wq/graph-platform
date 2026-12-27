import {WarningOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import c from '../index.module.scss';

/** Những điều nên biết về một bảng, máy chủ gửi mã, câu chữ do giao diện viết. */
const Notes = ({notes}) => {
    const {t} = useTranslation();
    return notes.map(({remark, columns, table}) => {
        const values = {columns: columns.join(', '), table};
        return (
            <p key={`${remark} ${values.columns}`} className={c.warning}>
                <WarningOutlined /> {t(`ingest.database.remarks.${remark}`, values)}
            </p>
        );
    });
};

export default Notes;
