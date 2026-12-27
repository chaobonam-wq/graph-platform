import {InboxOutlined} from '@ant-design/icons';
import {Progress, Upload} from 'antd';
import {useTranslation} from 'react-i18next';
import c from './index.module.scss';

/**
 * Ô lớn để bấm chọn hoặc kéo thả file. File không tự gửi đi: nơi dùng nhận file rồi tự quyết định làm gì.
 *
 * @param title mặc định là lời mời chọn file
 * @param note loại file nhận được
 * @param percent phần đã tải lên, không có thì không hiện thanh tiến độ
 */
const DropFile = ({title, note, percent, onPick, ...rest}) => {
    const {t} = useTranslation();
    return (
        <Upload.Dragger
            rootClassName={c.drop}
            {...rest}
            showUploadList={false}
            beforeUpload={file => {
                onPick(file);
                return false;
            }}
        >
            <InboxOutlined className={c.icon} />
            <p><strong>{title ?? t('common.drop_file')}</strong></p>
            <p className={c.note}>{note}</p>
            {percent !== undefined && <Progress percent={percent} />}
        </Upload.Dragger>
    );
};

export default DropFile;
