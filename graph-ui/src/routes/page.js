import {lazy, Suspense} from 'react';
import {Spin} from 'antd';

/**
 * Trang nào mở mới tải phần mã của trang đó, nên lần vào đầu tiên không phải chờ cả khung vẽ đồ thị lẫn ô viết câu lệnh.
 * Vòng xoay chỉ hiện khi tải quá một phần tư giây, để đổi trang không bị nháy.
 */
const page = load => {
    const Loaded = lazy(load);
    return function Page(props) {
        return (
            <Suspense fallback={<Spin className='workbench-page-loading' delay={250} />}>
                <Loaded {...props} />
            </Suspense>
        );
    };
};

export default page;
