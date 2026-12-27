import {Input, InputNumber, Select} from 'antd';
import {useTranslation} from 'react-i18next';
import DateField from '../../../components/DateField';
import {byLabel} from '../../../utils/query/search';

/** Ô nhập giá trị cần so, hợp với kiểu dữ liệu. Nhận value và onChange từ Form.Item. */
const Value = ({type, names, ...rest}) => {
    const {t} = useTranslation();
    switch (type) {
        case 'LABEL': return <Select showSearch={byLabel} {...rest} options={names.map(value => ({value, label: value}))} />;
        case 'BOOLEAN': return <Select {...rest} options={['true', 'false'].map(value => ({value, label: t(`analysis.canvas.filter_drawer.rule_option.${value}`)}))} />;
        case 'DATE': return <DateField {...rest} />;
        // stringMode giữ đúng số nguyên dài hơn 15 chữ số.
        case 'LONG': return <InputNumber {...rest} stringMode precision={0} style={{width: '100%'}} />;
        case 'BYTE':
        case 'INT': return <InputNumber {...rest} precision={0} style={{width: '100%'}} />;
        case 'FLOAT':
        case 'DOUBLE': return <InputNumber {...rest} style={{width: '100%'}} />;
        default: return <Input {...rest} />;
    }
};

export default Value;
