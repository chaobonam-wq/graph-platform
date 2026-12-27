/** Một ô của bảng kết quả, viết để đọc: đỉnh hiện bằng tên, bấm vào thì xem đủ thông tin. */

import {Fragment} from 'react';
import {Button, Descriptions, Popover} from 'antd';
import {useTranslation} from 'react-i18next';
import {isCode, nameOf, readable, writeField} from '../../../../utils/graph/vertexText';
import {isElement, renderTableCell} from './cellText';
import c from './index.module.scss';

const isEdge = element => 'source' in element;

/** Điều đáng nói nhất về một cạnh, như số tiền chứ không phải mã giao dịch. */
const telling = element => {
    const fields = Object.entries(element.properties).map(([key, value]) => [key, writeField(key, value)]);
    return fields.find(([key, text]) => text && !(typeof element.properties[key] === 'string' && isCode(text))) ?? fields[0];
};

const Details = ({element}) => {
    const {t} = useTranslation();
    const fields = [
        ['id', 'ID', String(element.id)],
        ['label', t('analysis.query_result.type_column'), readable(element.label)],
        ...Object.entries(element.properties).map(([key, value]) => [`p-${key}`, readable(key), writeField(key, value)]),
    ];
    return (
        <Descriptions className={c.details} size="small" column={1} bordered
            items={fields.map(([key, label, children]) => ({key, label, children}))} />
    );
};

/** @param labels loại đỉnh, để biết đỉnh được gọi bằng thuộc tính nào */
const Element = ({element, labels}) => {
    const type = readable(element.label);
    const first = isEdge(element) ? telling(element) : null;
    const name = isEdge(element) ? type : nameOf(element, labels?.find(label => label.name === element.label));
    const note = isEdge(element) ? first && `${readable(first[0])}: ${first[1]}` : type;
    return (
        <Popover trigger="click" placement="bottomLeft" content={<Details element={element} />}>
            <Button type="link" size="small" className={c.element}>
                {name}
                {note && <span className={c.type}>{note}</span>}
            </Button>
        </Popover>
    );
};

const Cell = ({name, value, labels}) => {
    if (value === null || value === undefined) return <span className={c.type}>—</span>;
    if (isElement(value)) return <Element element={value} labels={labels} />;
    if (Array.isArray(value) && value.some(isElement)) {
        // Đường đi cũng là một danh sách: đỉnh, cạnh, đỉnh…
        const path = value.some(item => isElement(item) && isEdge(item));
        return value.map((item, index) => (
            // eslint-disable-next-line @eslint-react/no-array-index-key -- a list in a cell never changes order
            <Fragment key={index}>{index > 0 && (path ? ' → ' : ', ')}<Cell name={name} value={item} labels={labels} /></Fragment>
        ));
    }
    return typeof value === 'object' || typeof value === 'bigint' ? renderTableCell(value) : writeField(name, value);
};

export default Cell;
