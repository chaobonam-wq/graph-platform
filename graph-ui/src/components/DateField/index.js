/** Ô nhập ngày: gõ hay chọn trên lịch đều được, viết theo cách của ngôn ngữ đang dùng. Giá trị là chữ, đúng dạng máy chủ nhận. */

import {DatePicker} from 'antd';
import dayjs from 'dayjs';
import {useTranslation} from 'react-i18next';

const DAY = /^\d{4}-\d{2}-\d{2}/;

const midnight = day => day.hour() === 0 && day.minute() === 0 && day.second() === 0;

/** Nhận value và onChange từ Form.Item. Ngày không có giờ thì chỉ hiện và chỉ gửi phần ngày. */
const DateField = ({value, onChange, ...rest}) => {
    const {i18n} = useTranslation();
    const vietnamese = i18n.language?.startsWith('vi');
    const date = vietnamese ? 'DD/MM/YYYY' : 'YYYY-MM-DD';
    // Chữ không phải ngày thì để trống, người dùng chọn lại. Phải tự xem dạng chữ, vì trình duyệt đoán cả "khoảng năm 2020" thành ngày 1/1/2020.
    const day = DAY.test(value) ? dayjs(value) : null;
    // Khai báo cách viết bằng một hàm thì gọn hơn, nhưng khi đó antd khóa ô lại, chỉ cho chọn trên lịch.
    const shown = !day?.isValid() || midnight(day) ? date : `${date} HH:mm:ss`;
    return (
        <DatePicker
            {...rest}
            style={{width: '100%'}}
            placeholder={vietnamese ? '31/01/2026' : '2026-01-31'}
            format={[shown, date, `${date} HH:mm:ss`, `${date} HH:mm`, 'YYYY-MM-DD', 'YYYY-MM-DD HH:mm:ss']}
            value={day?.isValid() ? day : null}
            onChange={next => onChange?.(next ? next.format(midnight(next) ? 'YYYY-MM-DD' : 'YYYY-MM-DD HH:mm:ss') : null)}
        />
    );
};

export default DateField;
