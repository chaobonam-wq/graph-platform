import {useTranslation} from 'react-i18next';
import {isComputed, nameOf, readable, writeField} from '../../../utils/graph/vertexText';
import c from './index.module.scss';

/** Hiện nhiều hơn thế này thì ô nhỏ che mất hình, mà bấm vào đỉnh là xem được đủ. */
const MOST = 8;

/**
 * Ô nhỏ hiện ra khi rê chuột lên một đỉnh hoặc một cạnh.
 *
 * @param called tên đang viết trên hình, trống nếu hình đang giấu tên
 */
const Hint = ({edge, called, raw}) => {
    const {t} = useTranslation();
    const name = called || (edge ? raw.label : nameOf(raw));
    const properties = Object.entries(raw.properties ?? {});
    // Kết quả thuật toán người dùng vừa chạy để xem thì đứng trước, rồi mới tới dữ liệu có sẵn. Cái đã nằm trong tên thì khỏi nhắc lại.
    const details = [...properties.filter(([key]) => isComputed(key)), ...properties.filter(([key]) => !isComputed(key))]
        .map(([key, value]) => [key, writeField(key, value)]).filter(([, value]) => value && value !== name);
    return (
        <div className={c.hint}>
            <strong>{readable(name)}</strong>
            {!edge && <small>{readable(raw.label)}</small>}
            {details.length > 0 && (
                <dl>{details.slice(0, MOST).map(([key, value]) => <div key={key}><dt>{readable(key)}</dt><dd>{value}</dd></div>)}</dl>
            )}
            {details.length > MOST && <small>{t('analysis.canvas.element_tooltip.more', {count: details.length - MOST})}</small>}
        </div>
    );
};

export default Hint;
