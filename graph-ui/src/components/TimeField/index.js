import {TimePicker} from 'antd';
import dayjs from 'dayjs';

const FORMAT = 'HH:mm';

/**
 * Ô nhập giờ và phút theo kiểu 24 giờ. Ô giờ có sẵn của trình duyệt hiện "02:00 AM" hay "02:00 SA" tùy máy, dễ nhầm sáng với chiều.
 * Nhận value và onChange từ Form.Item, giá trị là chữ như "02:00".
 */
const TimeField = ({value, onChange, ...rest}) => (
    <TimePicker
        {...rest}
        needConfirm={false}
        showNow={false}
        minuteStep={5}
        format={[FORMAT, 'H:mm']}
        placeholder='02:00'
        value={value ? dayjs(`2000-01-01 ${value}`) : null}
        onChange={next => onChange?.(next ? next.format(FORMAT) : undefined)}
    />
);

export default TimeField;
