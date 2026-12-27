import {isCode} from '../../utils/graph/vertexText';
import c from './index.module.scss';

/** Hai chữ đầu của họ và tên. Mã số hay tên một chữ thì lấy chữ đầu của loại, như "điện thoại" là Đ. */
const lettersOf = (name, kind) => {
    const words = isCode(name) ? [] : name.split(/[^\p{L}]+/u).filter(Boolean);
    const letters = words.length > 1 ? [words[0], words.at(-1)] : [words[0] ?? kind];
    return letters.map(word => Array.from(word)[0] ?? '').join('').toLocaleUpperCase('vi');
};

/** Hình tròn có chữ thay cho ảnh, viền theo màu của loại, để nhìn lướt cũng phân biệt được người với công ty. */
const Face = ({name, kind, color, large = false}) => (
    <span className={`${c.face} ${large ? c.large : ''}`} style={{'--kind': color}} aria-hidden='true'>{lettersOf(name, kind)}</span>
);

export default Face;
