/**
 * Màu cho các loại đỉnh và loại cạnh. Mười màu đầu xếp sao cho hai màu kế nhau phân biệt được, kể cả với người mù màu.
 * Máy chủ cũng lấy lần lượt đúng mười màu này cho loại chưa chọn màu (SchemaDraft.COLORS), đổi thì phải đổi cả hai nơi.
 */
export const KIND_COLORS = [
    '#0a9aa6', '#ee7d1b', '#7857d6', '#0b7f3f', '#f0567a', '#2f74e0', '#c98a00', '#c04ea6', '#5aa82e', '#b3372f',
    '#5cc3cb', '#f7ae6b', '#a893e8', '#57b57f', '#f795ab', '#7eaaf0', '#e6bd55', '#dc8fcb', '#97cf73', '#d9807a',
];

const channel = (color: string, at: number): number => {
    const value = parseInt(color.slice(at, at + 2), 16) / 255;
    return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
};

/** Chữ hoặc biểu tượng đặt trên một nền màu: nền đậm thì trắng, nền nhạt thì tối, để luôn nhìn rõ. */
export const inkOn = (color?: string): string => {
    if (!color || !/^#[\da-f]{6}$/i.test(color)) return '#ffffff';
    const light = 0.2126 * channel(color, 1) + 0.7152 * channel(color, 3) + 0.0722 * channel(color, 5);
    return light > 0.45 ? '#16282b' : '#ffffff';
};
