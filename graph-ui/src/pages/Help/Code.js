/** Khối mã trong tài liệu, tô màu vừa đủ để mắt tách được chữ khóa, chuỗi và lời giải thích. */

import c from './Code.module.scss';

const WORDS = new Set(('abstract as assert async await boolean break byte case catch char class const continue default do double else enum export extends '
    + 'false final finally float for from function if implements import instanceof int interface let long new null of package permits private '
    + 'protected public record return sealed short static super switch synchronized this throw throws true try typeof undefined var void volatile when while yield '
    + 'CREATE TABLE ALTER ADD COLUMN DROP PRIMARY KEY FOREIGN REFERENCES UNIQUE NOT NULL INDEX ON DELETE CASCADE SELECT FROM WHERE INSERT INTO UPDATE SET '
    + 'ORDER GROUP BY LIMIT DEFAULT CONSTRAINT AND OR IN AS').split(' '));

/** Thứ tự có nghĩa: lời giải thích và chuỗi đứng trước, để chữ bên trong chúng không bị tô theo kiểu khác. */
const PIECES = /(\/\*[\s\S]*?\*\/|\/\/[^\n]*|--[^\n]*|<!--[\s\S]*?-->)|("""[\s\S]*?"""|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'|`[^`]*`)|(@\w+)|\b(\d[\w.]*)\b|([A-Za-z_]\w*)/g;
const HASH_COMMENTS = /(#[^\n]*)|("(?:\\.|[^"\\\n])*")|(?!)(@)|(?!)(\d)|(?!)(\w)/g;

/** @returns những đoạn nối lại thì ra đúng `text`, đoạn nào cần tô thì có `kind` */
export const paint = (text, language) => {
    const parts = [];
    let done = 0;
    for (const [piece, comment, string, mark, number, word] of text.matchAll(['properties', 'yaml', 'powershell'].includes(language) ? HASH_COMMENTS : PIECES)) {
        const at = text.indexOf(piece, done);
        const kind = (comment && 'comment') || (string && 'string') || (mark && 'mark') || (number && 'number') || (WORDS.has(word) && 'word');
        if (!kind) continue;
        if (at > done) parts.push({text: text.slice(done, at)});
        parts.push({text: piece, kind, at});
        done = at + piece.length;
    }
    return done < text.length ? [...parts, {text: text.slice(done)}] : parts;
};

/** @param from số của dòng đầu tiên. Có số thì hiện cột số dòng, để lời giải thích bên dưới trỏ đúng vào từng dòng. */
const Code = ({className, from, children}) => {
    const language = /language-(\w+)/.exec(className ?? '')?.[1];
    if (!language || (language === 'text' && !from)) return <code>{children}</code>;
    const lines = from ? String(children).trimEnd().split('\n').map((_, at) => from + at).join('\n') : '';
    const painted = language === 'text' ? children : paint(String(children), language).map(({text, kind, at}) => (kind ? <span key={at} className={c[kind]}>{text}</span> : text));
    return <code>{lines ? <span className={c.numbered}><span className={c.lines} aria-hidden>{lines}</span><span>{painted}</span></span> : painted}</code>;
};

export default Code;
