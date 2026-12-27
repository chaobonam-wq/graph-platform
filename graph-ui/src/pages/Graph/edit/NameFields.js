/** Hai ô tên của một đồ thị: tên mọi người nhìn thấy, và tên kỹ thuật dùng trong địa chỉ web và câu lệnh. */

import {useCallback, useRef} from 'react';
import {Form, Input} from 'antd';
import {useTranslation} from 'react-i18next';
import * as rules from '../../../utils/form/rules';
import technicalName from '../../../utils/format/technicalName';

/** Người dùng chưa tự đặt thì tên kỹ thuật đi theo tên đồ thị. Gọi reset mỗi khi mở lại hộp thoại. */
export const useNames = form => {
    const own = useRef(false);
    const follow = useCallback(changed => {
        if ('graph' in changed) own.current = Boolean(changed.graph);
        if ('nickname' in changed && !own.current) form.setFieldValue('graph', technicalName(changed.nickname));
    }, [form]);
    const reset = useCallback(() => {
        own.current = false;
    }, []);
    return {follow, reset};
};

/** @param fixed đồ thị đã có thì tên kỹ thuật không đổi được nữa */
const NameFields = ({fixed}) => {
    const {t} = useTranslation();
    return (
        <>
            <Form.Item
                label={t('graph.form.nickname')}
                extra={t('graph.form.nickname_help')}
                // Máy chủ cũng kiểm đúng các điều này.
                rules={[rules.isPropertyName(), {type: 'string', max: 48}]}
                name='nickname'
            >
                <Input placeholder={t('graph.form.nickname_placeholder')} autoFocus />
            </Form.Item>
            <Form.Item
                label={t('graph.form.name')}
                extra={t(fixed ? 'graph.form.name_fixed' : 'graph.form.name_help')}
                rules={[rules.required(), rules.isName, {type: 'string', max: 48}]}
                name='graph'
            >
                <Input placeholder={t('graph.form.name_placeholder')} disabled={fixed} />
            </Form.Item>
        </>
    );
};

export default NameFields;
