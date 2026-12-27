import {Button, Dropdown} from 'antd';
import {DownOutlined, PlusOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {useNavigate} from 'react-router-dom';
import useWays from './useWays';

/** Một nút cho mọi cách thêm dữ liệu, thay cho một hàng nút dài. */
const AddData = ({space, graph, type = 'primary'}) => {
    const {t} = useTranslation();
    const navigate = useNavigate();
    const items = useWays(space, graph).map(({key, icon, title, to}) => ({key, icon, label: title, onClick: () => navigate(to)}));
    return <Dropdown menu={{items}} trigger={['click']}><Button type={type} icon={<PlusOutlined />}>{t('ingest.add')} <DownOutlined /></Button></Dropdown>;
};

export default AddData;
