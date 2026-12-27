import {useEffect, useRef} from 'react';
import page from '../index.module.scss';
import c from './index.module.scss';

/** Làm xong một bước thì đưa mắt người dùng tới bước kế, khỏi phải tự cuộn đi tìm. */
const Step = ({title, children}) => {
    const box = useRef(null);
    useEffect(() => {
        // Trình duyệt mới trả về một Promise, để lọt ra ngoài thì React tưởng đó là hàm dọn dẹp.
        box.current?.scrollIntoView?.({behavior: 'smooth', block: 'start'});
    }, []);
    return <section ref={box} className={`${page.section} ${c.step}`}><h3>{title}</h3>{children}</section>;
};

export default Step;
