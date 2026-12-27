/**
 * Cảnh 3D của đồ thị: nền trời đêm, mỗi đỉnh là một quả cầu phát sáng có tên bên dưới, hạt sáng chạy dọc cạnh
 * theo chiều của quan hệ. Cảnh tự xoay chậm để thấy chiều sâu, người xem vừa chạm vào là dừng.
 */

import ForceGraph3D from '3d-force-graph';
import {BufferAttribute, BufferGeometry, Color, Fog, Group, Mesh, MeshLambertMaterial, Points, PointsMaterial, SphereGeometry,
    Vector3} from 'three';
import {Degrees} from '../../../visualization/runtime/g6/looks';
import {glowTexture, nameSprite, ringTexture, spot} from './sprites';
import {observeCanvasSize} from './utils';

/** Nhiều đỉnh hơn thế này thì chỉ những đỉnh nhiều quan hệ nhất có tên, cho nhẹ máy. */
const MOST_NAMES = 220;
/** Chiều cao dòng tên, tính bằng điểm ảnh. */
const LINE = 17;
/** Chừng này mili giây mới xếp lại tên một lần, mắt không kịp thấy mà máy đỡ việc. */
const TIDY_EVERY = 150;
/** Nhiều cạnh hơn thế này thì vẽ cạnh bằng nét mảnh và bỏ hạt sáng, cho máy yếu vẫn xoay mượt. */
const MOST_TUBES = 600;
const NIGHT = '#0a2a2f';
const WHITE = new Color('#ffffff');

/** Màu trong schema chọn để nhìn trên nền trắng. Lên nền tối phải pha sáng hơn. */
const lit = color => new Color(color).lerp(WHITE, 0.2);
const glowing = color => `#${lit(color).getHexString()}`;

const sky = () => {
    const COUNT = 700;
    const FAR = 6000;
    const places = new Float32Array(COUNT * 3);
    for (let star = 0; star < COUNT; star++) {
        // Rải đều trên mặt cầu theo góc vàng. Không cần ngẫu nhiên, nên lần nào mở cũng một bầu trời.
        const height = 1 - 2 * (star + 0.5) / COUNT;
        const angle = star * 2.39996;
        const reach = FAR * (0.7 + 0.3 * Math.sin(star * 12.9898) ** 2);
        places.set([Math.cos(angle) * Math.sqrt(1 - height * height) * reach, height * reach,
            Math.sin(angle) * Math.sqrt(1 - height * height) * reach], star * 3);
    }
    const geometry = new BufferGeometry();
    geometry.setAttribute('position', new BufferAttribute(places, 3));
    return new Points(geometry, new PointsMaterial({color: '#9fdce0', size: 1.5, sizeAttenuation: false,
        transparent: true, opacity: 0.5, fog: false}));
};

/** Ống kính của thư viện mở 50 độ. */
const HALF_ANGLE = Math.PI * 25 / 180;
/** Đổi chiều cao dòng tên từ điểm ảnh ra phần của khung hình. */
const lineIn = height => LINE / Math.max(1, height) * 2 * Math.tan(HALF_ANGLE);

/**
 * Trả về hàm dựng hình cho từng đỉnh. Khối cầu, quầng sáng và vòng được dùng chung.
 *
 * @param height chiều cao của khung, tính bằng điểm ảnh
 */
const vertexMaker = (nodes, links, height) => {
    let line = lineIn(height);
    const degrees = new Degrees();
    degrees.count(links);
    const connections = new Map();
    links.forEach(({source, target}) => [source, target].forEach(id => connections.set(id, (connections.get(id) ?? 0) + 1)));
    const ranked = [...nodes].sort((one, other) => (connections.get(other.id) ?? 0) - (connections.get(one.id) ?? 0)).map(({id}) => id);
    const named = new Set(ranked.slice(0, MOST_NAMES));
    const names = new Map();
    const ball = new SphereGeometry(1, 28, 20);
    const glow = glowTexture();
    const ring = ringTexture();
    const skins = new Map();
    const radiusOf = ({id, size = 36}) => {
        const drawn = degrees.grown({id, style: {size}}).size ?? size;
        return (Array.isArray(drawn) ? Math.max(...drawn) : drawn) / 4.8;
    };
    const build = node => {
        const {fill = '#0a9aa6', fillOpacity = 1, stroke} = node.style ?? {};
        const radius = radiusOf(node);
        const key = `${fill}/${fillOpacity}`;
        if (!skins.has(key)) {
            skins.set(key, new MeshLambertMaterial({color: lit(fill), emissive: new Color(fill), emissiveIntensity: 0.45,
                transparent: fillOpacity < 1, opacity: fillOpacity}));
        }
        const body = new Mesh(ball, skins.get(key));
        body.scale.setScalar(radius);
        const group = new Group();
        group.add(body, spot(glow, lit(fill), radius * 5, {opacity: 0.55, shines: true}));
        // Viền trắng là viền mặc định. Viền màu khác nghĩa là chỗ bắt đầu, chỗ kết thúc, hoặc do người dùng chọn.
        if (stroke && !['#fff', '#ffffff', fill].includes(stroke)) group.add(spot(ring, lit(stroke), radius * 3));
        if (named.has(node.id)) {
            const name = nameSprite(node.label, line);
            name.position.y = -radius * 1.15;
            names.set(node.id, name);
            group.add(name);
        }
        return group;
    };
    /** Tên của đỉnh nhiều quan hệ được giữ, tên nào đè lên nó thì tạm giấu. Lại gần thì chỗ rộng ra và tên hiện thêm. */
    const tidy = (camera, width, height) => {
        const taken = [];
        const place = new Vector3();
        ranked.forEach(id => {
            const name = names.get(id);
            if (!name) return;
            name.getWorldPosition(place).project(camera);
            const half = LINE * name.scale.x / name.scale.y / 2;
            const left = (place.x + 1) / 2 * width - half;
            const top = (1 - place.y) / 2 * height;
            const free = place.z < 1 && taken.every(other => left > other.left + other.wide || left + half * 2 < other.left
                || top > other.top + LINE || top + LINE < other.top);
            if (free) taken.push({left, top, wide: half * 2});
            name.visible = free;
        });
    };
    /** Khung đổi cỡ thì chữ vẫn to như cũ. */
    const resize = now => {
        line = lineIn(now);
        names.forEach(({scale}) => scale.set(line * scale.x / scale.y, line, 1));
    };
    return {build, radiusOf, tidy, resize, dispose: () => [ball, glow, ring, ...skins.values()].forEach(item => item.dispose())};
};

/** Lùi ống kính vừa đủ để thấy hết các đỉnh. Hàm có sẵn của thư viện tính cả quầng sáng nên hình bé đi một nửa. */
const showAll = (graph, nodes, radiusOf, duration) => {
    if (nodes.length === 0) return;
    const middle = {};
    ['x', 'y', 'z'].forEach(axis => {
        const places = nodes.map(node => node[axis]);
        middle[axis] = (Math.min(...places) + Math.max(...places)) / 2;
    });
    const reach = Math.max(...nodes.map(node => Math.hypot(node.x - middle.x, node.y - middle.y, node.z - middle.z) + radiusOf(node) * 2));
    const camera = graph.camera().position;
    const away = Math.max(60, reach / Math.sin(HALF_ANGLE));
    const now = Math.hypot(camera.x - middle.x, camera.y - middle.y, camera.z - middle.z) || 1;
    const place = axis => middle[axis] + (camera[axis] - middle[axis]) * away / now;
    graph.cameraPosition({x: place('x'), y: place('y'), z: place('z')}, middle, duration);
};

/** Thư viện chỉ lật ô thông tin lên trên khi chuột sát đáy. Ô cao hơn thế thì bị cắt, nên tự xếp lại cho lọt khung. */
const keepInside = element => {
    const tip = element.querySelector('.float-tooltip-kap');
    if (!tip) return;
    tip.style.translate = '';
    const box = tip.getBoundingClientRect();
    const frame = element.getBoundingClientRect();
    const over = box.bottom - frame.bottom + 8;
    if (over <= 0) return;
    const above = box.height + 34;
    tip.style.translate = `0 ${-(box.top - above > frame.top ? above : over)}px`;
};

/**
 * @param element khung chứa cảnh
 * @param nodes đỉnh, @param links cạnh; thư viện ghi tọa độ thẳng vào chúng nên phải là bản riêng
 * @param tips hai hàm node(đỉnh), link(cạnh) trả về HTML của ô thông tin, phần chữ đã được làm sạch
 * @param still người dùng đã tắt hiệu ứng chuyển động trong máy
 * @returns hàm đóng cảnh
 */
export const openScene = (element, {nodes, links}, tips, still) => {
    const vertices = vertexMaker(nodes, links, element.offsetHeight);
    const tubes = links.length <= MOST_TUBES;
    let near = null;
    const touches = ({source, target}) => near === null || source.id === near || target.id === near;
    const linkColor = link => touches(link) ? glowing(link.style?.stroke ?? '#8aa0a3') : 'rgba(120,150,155,0.25)';
    const linkWidth = link => tubes ? (link.style?.lineWidth ?? 1.4) * (near !== null && touches(link) ? 0.8 : 0.42) : 0;

    const graph = new ForceGraph3D(element, {controlType: 'orbit'})
        .width(element.offsetWidth).height(element.offsetHeight)
        .backgroundColor('rgba(0,0,0,0)').showNavInfo(false)
        .nodeRelSize(1).nodeVal(node => vertices.radiusOf(node) ** 3)
        .nodeThreeObject(vertices.build).nodeLabel(tips.node)
        .linkLabel(tips.link).linkOpacity(0.7).linkColor(linkColor).linkWidth(linkWidth)
        .linkCurvature(link => link.curvature || 0.08).linkCurveRotation('rotation')
        .linkDirectionalArrowLength(link => link.hasArrow ? 4.5 : 0).linkDirectionalArrowRelPos(1)
        .linkDirectionalParticles(link => link.hasArrow && tubes && !still ? 2 : 0)
        .linkDirectionalParticleWidth(2.4).linkDirectionalParticleSpeed(0.004)
        .warmupTicks(nodes.length <= 500 ? 60 : 10).cooldownTime(4000);
    graph.d3Force('link').distance(nodes.length <= 60 ? 58 : 40);
    graph.d3Force('charge').strength(nodes.length <= 60 ? -140 : -70);
    // Đỉnh không nối với ai sẽ bị đẩy đi rất xa, cả hình phải thu bé lại mới vừa khung. Kéo nhẹ mọi thứ về giữa.
    graph.d3Force('gather', strength => nodes.forEach(node => ['x', 'y', 'z'].forEach(axis => {
        node[`v${axis}`] -= node[axis] * 0.12 * strength;
    })));

    const stars = sky();
    const fog = new Fog(NIGHT, 1, 10_000);
    graph.scene().add(stars);
    graph.scene().fog = fog;

    const controls = graph.controls();
    // Đỉnh ở xa mờ dần vào nền, kể cả khi người xem tiến lại gần hay lùi ra xa.
    let tidied = 0;
    const haze = () => {
        const reach = graph.camera().position.distanceTo(controls.target);
        fog.near = reach * 0.75;
        fog.far = reach * 2.8;
        if (performance.now() - tidied > TIDY_EVERY) {
            tidied = performance.now();
            vertices.tidy(graph.camera(), element.offsetWidth, element.offsetHeight);
        }
    };
    controls.addEventListener('change', haze);
    controls.autoRotate = !still;
    controls.autoRotateSpeed = 0.5;
    let touched = false;
    const stop = () => {
        touched = true;
        controls.autoRotate = false;
    };
    // Chuột đang ở trong hình thì đứng yên, không thì đỉnh trượt đi trước khi kịp bấm.
    const pause = () => { controls.autoRotate = false; };
    const resume = () => { controls.autoRotate = !still && !touched; };
    const fit = () => requestAnimationFrame(() => keepInside(element));
    const listeners = {pointerdown: stop, wheel: stop, pointerenter: pause, pointerleave: resume, pointermove: fit};
    Object.entries(listeners).forEach(([name, listener]) => element.addEventListener(name, listener, {passive: true}));

    // Kéo một đỉnh xong, thư viện giả thêm một lần nhả chuột không ghi của con trỏ nào, làm bộ xoay báo lỗi.
    // Lần nhả chuột thật vẫn tới nơi nên chặn lần giả là đủ.
    const page = element.ownerDocument;
    const onlyReal = event => { if (!event.isTrusted && event.target === page) event.stopImmediatePropagation(); };
    page.addEventListener('pointerup', onlyReal, true);

    const show = duration => {
        if (!touched) showAll(graph, nodes, vertices.radiusOf, duration);
    };
    const first = setTimeout(show, 300, still ? 0 : 700);
    // Lúc các đỉnh còn đang tự xếp chỗ thì ống kính đứng yên, nên phải xếp lại tên theo giờ.
    const tidying = setInterval(haze, 400);
    graph.onEngineStop(() => show(still ? 0 : 700));
    graph.onNodeHover(node => {
        near = node?.id ?? null;
        element.style.cursor = node ? 'pointer' : '';
        graph.linkColor(linkColor).linkWidth(linkWidth);
        fit();
    });
    graph.onLinkHover(fit);
    graph.onNodeClick(node => {
        const away = 1 + 110 / (Math.hypot(node.x, node.y, node.z) || 1);
        graph.cameraPosition({x: node.x * away, y: node.y * away, z: node.z * away || 110}, node, still ? 0 : 1200);
    });
    graph.graphData({nodes, links});

    const stopObserving = observeCanvasSize(element, graph, globalThis.ResizeObserver, vertices.resize);
    return () => {
        clearTimeout(first);
        stopObserving();
        clearInterval(tidying);
        page.removeEventListener('pointerup', onlyReal, true);
        Object.entries(listeners).forEach(([name, listener]) => element.removeEventListener(name, listener));
        controls.removeEventListener('change', haze);
        graph.scene().remove(stars);
        stars.geometry.dispose();
        stars.material.dispose();
        graph.pauseAnimation();
        graph._destructor();
        vertices.dispose();
    };
};
