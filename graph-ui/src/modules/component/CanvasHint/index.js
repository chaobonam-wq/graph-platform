/** Một dòng nhắc dưới khung vẽ. Bấm đúp và chuột phải là hai thao tác không nhìn thấy được, không nói thì không ai biết. */

import {useTranslation} from 'react-i18next';
import c from './index.module.scss';

const CanvasHint = () => {
    const {t} = useTranslation();
    return <p className={c.hint}><span>{t('analysis.canvas.hint')}</span></p>;
};

export default CanvasHint;
