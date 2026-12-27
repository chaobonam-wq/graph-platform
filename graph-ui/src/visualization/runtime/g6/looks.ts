/** Kiểu vẽ của hình đồ thị: hình tròn đặc màu viền trắng, cạnh cong mảnh, tên cạnh nằm trong viên thuốc. */

import type {EdgeData, NodeData} from '@antv/g6';

const ACCENT = '#f5b921';
/** Tên dài hơn thế này thì xuống dòng, để khỏi đè lên đỉnh bên cạnh. */
const LINE = 18;

/** Thư viện vẽ ngắt dòng giữa chữ có dấu ("Ngh/ề"), nên tự ngắt theo từ. Quá hai dòng thì bỏ bớt, rê chuột vào là đọc được đủ. */
export const twoLines = (text: unknown): string | undefined => {
    if (typeof text !== 'string' || text.length <= LINE || text.includes('\n')) return text as string | undefined;
    const words = text.split(' ');
    let first = words.shift()!;
    while (words.length && first.length + words[0].length < LINE) first += ` ${words.shift()}`;
    const rest = words.join(' ');
    if (!rest) return first;
    return `${first}\n${rest.length > LINE + 4 ? `${rest.slice(0, LINE + 3).trimEnd()}…` : rest}`;
};
/** Từ chừng này phần tử, cả hình bị thu nhỏ để vừa khung nên cạnh phải đậm hơn mới còn nhìn thấy. */
export const CROWDED = 200;

export const crowdedEdge = (style: EdgeData['style'] = {}) => ({
    lineWidth: Number(style.lineWidth ?? 1.4) * 1.8, strokeOpacity: Math.min(1, Number(style.strokeOpacity ?? 0.6) * 1.35),
});

export const MINIMAP = {type: 'minimap', key: 'minimap', size: [180, 120] as [number, number], position: 'left-bottom' as const,
    maskStyle: {border: '1px solid rgb(11 110 117 / 40%)', borderRadius: '4px', background: 'rgb(11 110 117 / 8%)'}};

export const looks = (theme: 'light' | 'dark' = 'light') => {
    const dark = theme === 'dark';
    const paper = dark ? '#0c2a2e' : '#ffffff';
    const brand = dark ? '#5cc3cb' : '#0b6e75';
    return {
        node: {
            size: 36, fill: '#0a9aa6', stroke: paper, lineWidth: 2,
            labelPlacement: 'bottom' as const, labelOffsetY: 3, labelFill: dark ? '#eaf4f4' : '#16282b',
            labelBackground: true, labelBackgroundFill: paper, labelBackgroundOpacity: 0.8, labelBackgroundRadius: 6,
        },
        edge: {
            stroke: '#8aa0a3', lineWidth: 1.4, endArrow: true, endArrowType: 'triangle' as const, endArrowSize: 7,
            labelFill: dark ? '#c4d6d7' : '#4a6064',
            labelBackground: true, labelBackgroundFill: paper, labelBackgroundOpacity: 0.94, labelBackgroundRadius: 9,
            labelBackgroundLineWidth: 1, labelBackgroundStrokeOpacity: 0.35,
        },
        activeNode: {halo: true, haloStroke: brand, haloLineWidth: 10, haloStrokeOpacity: 0.16, stroke: brand, lineWidth: 2.5},
        focusedNode: {haloStroke: ACCENT, haloLineWidth: 16, haloStrokeOpacity: 0.45, labelFontWeight: 700},
        selectedNode: {halo: true, haloStroke: ACCENT, haloLineWidth: 14, haloStrokeOpacity: 0.5, stroke: '#d48806', lineWidth: 3},
        dimmedNode: {opacity: 0.16},
        activeEdge: {halo: false, lineWidth: 2.6, strokeOpacity: 1},
        selectedEdge: {halo: true, haloStroke: ACCENT, haloLineWidth: 9, haloStrokeOpacity: 0.45, lineWidth: 2.6, strokeOpacity: 1},
        dimmedEdge: {opacity: 0.1},
    };
};

/** Có từng này quan hệ trở xuống thì vẽ cỡ thường. */
const USUAL = 4;
const LARGEST = 1.6;

/** Đỉnh có nhiều quan hệ thì vẽ to hơn, nhìn là thấy ai là đầu mối. */
export class Degrees {
    private counts = new Map<string, number>();

    /** Trả về true nếu có đỉnh phải đổi cỡ. */
    count(edges: ReadonlyArray<Pick<EdgeData, 'source' | 'target'>>): boolean {
        const next = new Map<string, number>();
        for (const {source, target} of edges) {
            next.set(source, (next.get(source) ?? 0) + 1);
            if (target !== source) next.set(target, (next.get(target) ?? 0) + 1);
        }
        const before = this.counts;
        this.counts = next;
        return [...new Set([...before.keys(), ...next.keys()])]
            .some(id => growth(before.get(id)) !== growth(next.get(id)));
    }

    grown({id, style}: NodeData): Partial<NonNullable<NodeData['style']>> {
        const times = growth(this.counts.get(id));
        if (times === 1 || !style) return {};
        const larger = (value: unknown) => typeof value === 'number' ? Math.round(value * times) : value;
        return Object.fromEntries(['size', 'iconWidth', 'iconHeight', 'iconFontSize'].filter(key => style[key] !== undefined)
            .map(key => [key, Array.isArray(style[key]) ? (style[key] as unknown[]).map(larger) : larger(style[key])]));
    }
}
const growth = (count = 0): number => count <= USUAL ? 1 : Math.min(LARGEST, 1 + 0.15 * Math.log2(count / USUAL));

/** Hình nhiều hơn thế này thì làm mờ cả hình mỗi lần rê chuột sẽ giật, nên thôi. */
const MOST = 400;

/** Rê chuột vào đâu thì chỗ đó và những gì nối với nó giữ nguyên, phần còn lại mờ đi. */
export class Spotlight {
    private own = new Map<string, string[]>();
    private dimmed = new Set<string>();

    /** Hình vừa thay dữ liệu, trạng thái cũ không còn. */
    forget(): void {
        this.own.clear();
        this.dimmed.clear();
    }

    /**
     * @param states trạng thái mới của những phần tử vừa đổi
     * @param everything ID của mọi phần tử, chỉ gọi khi cần
     * @returns như trên, thêm những phần tử phải mờ đi hoặc phải sáng lại
     */
    shine(states: Record<string, string[]>, everything: () => string[]): Record<string, string[]> {
        for (const [id, own] of Object.entries(states)) {
            if (own.length) this.own.set(id, own);
            else this.own.delete(id);
        }
        if (this.own.size + this.dimmed.size === 0) return states;
        const all = everything();
        // Đỉnh đang được rê chuột có thể vừa bị xóa. Không quên nó thì cả hình mờ mãi.
        const present = new Set(all);
        for (const id of this.own.keys()) if (!present.has(id)) this.own.delete(id);
        const lit = [...this.own.values()].some(own => own.includes('active'));
        const dim = new Set(lit && all.length <= MOST ? all.filter(id => !this.own.has(id)) : []);
        const next = {...states};
        for (const id of all) {
            if (dim.has(id)) next[id] = ['dimmed'];
            else if (this.dimmed.has(id)) next[id] = this.own.get(id) ?? [];
        }
        this.dimmed = dim;
        return next;
    }
}
