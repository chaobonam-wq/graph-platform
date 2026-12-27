/** Nhận ra một câu hỏi, để ô tìm biết nên đi tìm tên hay nên đưa cho AI trả lời. */

const LETTER = '[\\p{L}\\p{N}]';
const ASKING = ['ai', 'gì', 'nào', 'đâu', 'mấy', 'bao nhiêu', 'bao lâu', 'khi nào', 'vì sao', 'tại sao', 'thế nào', 'ra sao', 'có phải', 'liệt kê', 'cho biết', 'kể về', 'so sánh'];
/** Người gõ không dấu: chỉ nhận những cụm không trùng với tên người, vì "Đào", "Đậu", "Ái" bỏ dấu cũng thành chữ hỏi. */
const ASKING_BARE = ['nhung ai', 'la ai', 'nhung gi', 'lam gi', 'o dau', 'bao nhieu', 'khi nao', 'vi sao', 'tai sao', 'the nao', 'liet ke', 'cho biet'];

const anyOf = words => new RegExp(`(?<!${LETTER})(${words.join('|')})(?!${LETTER})`, 'iu');
const MARKED = anyOf(ASKING);
const BARE = anyOf(ASKING_BARE);
/** Chữ nào cũng viết hoa thì là tên: "Dao Thi Ai" là một người, còn "Ai quen Nam" là câu hỏi. */
const isName = words => words.every(word => /^\p{Lu}/u.test(word));
/** Ngắn hơn thế này thì là một cái tên. */
const SHORTEST = 3;

export const isQuestion = text => {
    const said = (text ?? '').normalize('NFC').trim();
    if (/[?？]$/.test(said)) return true;
    const words = said.split(/\s+/);
    if (words.length < SHORTEST) return false;
    return BARE.test(said) || (MARKED.test(said) && !isName(words));
};
