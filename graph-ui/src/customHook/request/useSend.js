import {useState} from 'react';
import {useTranslation} from 'react-i18next';
import {reasonOf} from '../../utils/form/publicError';

/**
 * Gửi một việc rồi đợi. {@code busy} là việc đang làm, {@code problem} là lý do lần gửi vừa rồi không được. Lý do ở lại trên màn tới lần
 * gửi sau: câu báo tự tắt thì người đọc chậm không kịp xem, mà những lý do này thường dài.
 */
const useSend = () => {
    const {t} = useTranslation();
    const [state, setState] = useState({busy: '', problem: ''});

    const send = async (kind, call, done) => {
        setState({busy: kind, problem: ''});
        const answer = await call().catch(error => error);
        const good = answer?.status === 200;
        setState({busy: '', problem: good ? '' : reasonOf(answer, t('request.failed'))});
        if (good) done(answer.data);
    };
    return {...state, send};
};

export default useSend;
