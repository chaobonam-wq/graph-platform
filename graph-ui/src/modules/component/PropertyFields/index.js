/** Các ô điền thuộc tính của một đỉnh hay một cạnh. Ô bắt buộc nằm trước, kiểu dữ liệu quyết định cách nhập. */

import {Form, Input, Select} from 'antd';
import {useTranslation} from 'react-i18next';
import DateField from '../../../components/DateField';
import {readable} from '../../../utils/graph/vertexText';

const NUMBERS = ['BYTE', 'INT', 'LONG', 'FLOAT', 'DOUBLE'];

/** Ô chữ của thuộc tính nhiều giá trị: các giá trị viết cách nhau bằng dấu phẩy. */
export const editable = value => (Array.isArray(value) ? value.join(', ') : value);

/**
 * @param properties [{name, nullable, data_type, cardinality}]
 * @param base đường dẫn của nhóm ô trong biểu mẫu
 */
const PropertyFields = ({properties, base = []}) => {
    const {t} = useTranslation();
    const hint = ({data_type: type, cardinality}) => {
        if (cardinality && cardinality !== 'SINGLE') return t('analysis.canvas.property.several');
        return t(NUMBERS.includes(type) ? 'analysis.canvas.property.number' : 'analysis.canvas.property.text');
    };
    const yesNo = [{value: true, label: t('common.yes')}, {value: false, label: t('common.no')}];
    const single = ({cardinality}) => !cardinality || cardinality === 'SINGLE';
    const sorted = [...properties].sort((a, b) => Number(Boolean(a.nullable)) - Number(Boolean(b.nullable)));

    const field = property => {
        if (single(property) && property.data_type === 'DATE') return <DateField />;
        return property.data_type === 'BOOLEAN' && single(property)
            ? <Select allowClear={Boolean(property.nullable)} options={yesNo} placeholder={t('analysis.canvas.property.choose')} />
            : <Input allowClear placeholder={hint(property)} />;
    };

    return sorted.map(property => (
        <Form.Item key={property.name} name={[...base, property.name]} label={readable(property.name)}
            rules={property.nullable ? [] : [{required: true, message: t('analysis.canvas.dynamic_add.required')}]}>
            {field(property)}
        </Form.Item>
    ));
};

export default PropertyFields;
