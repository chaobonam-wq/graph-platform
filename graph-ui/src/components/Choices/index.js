import {Link} from 'react-router-dom';
import c from './index.module.scss';

/**
 * Vài việc để chọn, mỗi việc một thẻ có lời giải thích. Dùng ở trang chủ và ở những màn hình chưa có gì, để người mới biết bắt đầu từ
 * đâu thay vì nhìn một bảng trống.
 *
 * @param items mỗi việc có `to` nếu mở trang khác, hoặc `onClick` nếu làm ngay tại chỗ
 */
const Choices = ({items, label}) => (
    <section className={c.choices} aria-label={label}>
        {items.map(({key, icon, title, about, to, onClick, disabled}) => {
            const inside = (
                <>
                    <span className={c.icon}>{icon}</span>
                    <strong>{title}</strong>
                    <span>{about}</span>
                </>
            );
            return to
                ? <Link key={key} to={to} className={c.choice}>{inside}</Link>
                : <button key={key} type='button' className={c.choice} disabled={disabled} onClick={onClick}>{inside}</button>;
        })}
    </section>
);

export default Choices;
