/** Những tấm hình phẳng luôn quay mặt về người xem trong cảnh 3D: quầng sáng, vòng đánh dấu và tên. */

import {AdditiveBlending, CanvasTexture, LinearFilter, SRGBColorSpace, Sprite, SpriteMaterial} from 'three';
import theme from '../../../styles/theme';

const paint = (width, height, draw) => {
    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    draw(canvas.getContext('2d'));
    const texture = new CanvasTexture(canvas);
    texture.colorSpace = SRGBColorSpace;
    texture.minFilter = LinearFilter;
    return texture;
};

const SPOT = 128;
/** Vẽ một lần, dùng chung cho mọi đỉnh; màu thì từng đỉnh tự nhuộm. */
export const glowTexture = () => paint(SPOT, SPOT, context => {
    const light = context.createRadialGradient(SPOT / 2, SPOT / 2, SPOT * 0.12, SPOT / 2, SPOT / 2, SPOT / 2);
    light.addColorStop(0, 'rgba(255,255,255,0.75)');
    light.addColorStop(0.4, 'rgba(255,255,255,0.22)');
    light.addColorStop(1, 'rgba(255,255,255,0)');
    context.fillStyle = light;
    context.fillRect(0, 0, SPOT, SPOT);
});

export const ringTexture = () => paint(SPOT, SPOT, context => {
    context.strokeStyle = '#ffffff';
    context.lineWidth = 9;
    context.beginPath();
    context.arc(SPOT / 2, SPOT / 2, SPOT / 2 - 8, 0, Math.PI * 2);
    context.stroke();
});

export const spot = (map, color, size, {opacity = 1, shines = false} = {}) => {
    const sprite = new Sprite(new SpriteMaterial({map, color, opacity, transparent: true, depthWrite: false,
        ...(shines ? {blending: AdditiveBlending} : {})}));
    sprite.scale.set(size, size, 1);
    // Chỉ để nhìn. Để con trỏ bắt được thì quầng sáng của đỉnh này che mất đỉnh bên cạnh.
    sprite.raycast = () => {};
    return sprite;
};

const LONGEST = 30;
const PIXELS = 44;
const FONT = `600 ${PIXELS}px ${theme.token.fontFamily}`;
const EDGE = 8;

/**
 * Tên treo ngay dưới chỗ đặt nó, cỡ chữ giữ nguyên dù đứng xa hay gần.
 *
 * @param height chiều cao của dòng chữ, tính theo phần của khung hình
 */
export const nameSprite = (text, height) => {
    const words = String(text).replace(/\s+/g, ' ').trim();
    const shown = words.length > LONGEST ? `${words.slice(0, LONGEST - 1)}…` : words;
    const measure = document.createElement('canvas').getContext('2d');
    measure.font = FONT;
    const width = Math.ceil(measure.measureText(shown).width) + EDGE * 2;
    const tall = Math.ceil(PIXELS * 1.45);
    const map = paint(width, tall, context => {
        context.font = FONT;
        context.textBaseline = 'middle';
        context.lineJoin = 'round';
        context.lineWidth = EDGE;
        context.strokeStyle = 'rgba(4,24,28,0.85)';
        context.strokeText(shown, EDGE, tall / 2);
        context.fillStyle = '#f2fafa';
        context.fillText(shown, EDGE, tall / 2);
    });
    const sprite = spot(map, '#ffffff', 1);
    sprite.scale.set(height * width / tall, height, 1);
    // Tên luôn viết đè lên trên, không để quả cầu đứng trước che mất chữ.
    Object.assign(sprite.material, {sizeAttenuation: false, depthTest: false});
    sprite.renderOrder = 1;
    sprite.center.set(0.5, 1);
    return sprite;
};
