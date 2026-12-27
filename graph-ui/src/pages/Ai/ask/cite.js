/**
 * Tách câu trả lời thành chữ và số nguồn, ví dụ `An làm ở Sao Mai [1]`. Số không có trong danh sách nguồn thì vẫn là chữ, để
 * người đọc thấy là mô hình viết sai chứ không bấm vào một nguồn không có.
 *
 * @returns các phần theo thứ tự, mỗi phần là {at, text} hoặc {at, number}, at là vị trí của nó trong câu trả lời
 */
const cite = (answer, sources) => {
    const known = new Set(sources.map(source => source.number));
    let end = 0;
    return answer.split(/(\[\d+])/).filter(Boolean).map(part => {
        const at = end;
        end += part.length;
        const number = Number(/^\[(\d+)]$/.exec(part)?.[1]);
        return known.has(number) ? {at, number} : {at, text: part};
    });
};

export default cite;
