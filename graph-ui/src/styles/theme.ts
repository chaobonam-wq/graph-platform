/*
 * Bảng màu, độ bo góc và cỡ chữ của cả giao diện. antd đọc từ đây; phần scss đọc các biến --workbench-* ở workbench.scss.
 * Hai nơi phải khớp nhau, theme.test.js giữ việc đó.
 */
export const COLORS = {
    brand: '#0b6e75',
    'brand-strong': '#084f55',
    'brand-soft': '#e2f2f2',
    text: '#16282b',
    'text-secondary': '#4a6064',
    'text-tertiary': '#64797d',
    border: '#d9e4e4',
    surface: '#ffffff',
    canvas: '#f3f7f6',
    'surface-muted': '#f5f9f9',
    /** Vàng nghệ: chỉ để đánh dấu một chỗ đang được chọn, không dùng cho chữ. */
    accent: '#f5b921',
};

/** Be Vietnam Pro được vẽ cho tiếng Việt: dấu chồng như "ế", "ữ" vẫn rõ ở cỡ chữ nhỏ. Phông nằm sẵn trong bản dựng, không tải từ ngoài. */
const FONT = '"Be Vietnam Pro", "Segoe UI", system-ui, -apple-system, Roboto, "Helvetica Neue", Arial, sans-serif';

const theme = {
    token: {
        colorPrimary: COLORS.brand,
        colorInfo: COLORS.brand,
        colorLink: COLORS.brand,
        colorSuccess: '#2f8132',
        colorWarning: '#c77700',
        colorError: '#d13438',
        // Nền nhạt tự khai: màu antd tính ra từ các màu trên bị xám, nhãn "Thành công" trông như đang tắt.
        colorSuccessBg: '#eaf6e8',
        colorSuccessBorder: '#bfe0ba',
        colorWarningBg: '#fff5e3',
        colorWarningBorder: '#fbdca4',
        colorErrorBg: '#fdeeee',
        colorErrorBorder: '#f4c4c6',
        colorInfoBg: COLORS['brand-soft'],
        colorInfoBorder: '#b5dadb',
        // Nhãn màu có sẵn của antd như blue cũng theo bảng màu này.
        blue: COLORS.brand,
        colorTextBase: COLORS.text,
        colorText: COLORS.text,
        colorTextSecondary: COLORS['text-secondary'],
        colorTextDescription: COLORS['text-secondary'],
        colorBorder: '#c6d5d6',
        colorBorderSecondary: COLORS.border,
        colorBgLayout: COLORS.canvas,
        borderRadius: 8,
        borderRadiusLG: 12,
        borderRadiusSM: 6,
        controlHeight: 36,
        fontFamily: FONT,
        boxShadowTertiary: '0 1px 2px rgba(6, 50, 54, 0.06)',
    },
    components: {
        Button: {fontWeight: 500, primaryShadow: 'none', defaultShadow: 'none', dangerShadow: 'none'},
        Card: {headerFontSize: 15},
        Menu: {
            activeBarBorderWidth: 0,
            itemHeight: 38,
            itemMarginBlock: 2,
            iconMarginInlineEnd: 12,
            itemColor: '#2c4246',
            itemHoverBg: '#eef5f5',
            itemSelectedBg: COLORS['brand-soft'],
            itemSelectedColor: COLORS['brand-strong'],
            subMenuItemBg: COLORS.surface,
        },
        Table: {
            headerBg: COLORS['surface-muted'],
            headerColor: '#3d5357',
            headerSplitColor: 'transparent',
            rowHoverBg: '#f1f8f8',
            borderColor: '#e5eded',
            cellPaddingBlock: 12,
        },
        Tabs: {horizontalItemGutter: 28, titleFontSize: 14},
        Tooltip: {colorBgSpotlight: '#1d3a3e'},
    },
};

export default theme;
