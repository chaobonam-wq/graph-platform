/** Tài liệu viết bằng Markdown, đọc được cả ở đây lẫn trên trang mã nguồn. */

import sourcePages from './sourcePages.json';

export const HOME = '/huong-dan/';

/** Các tài liệu nằm chung một thư mục. Trang đầu mang tên của cả nhóm, trang sau thêm phần riêng: `learn`, `learn-java`. */
const series = (key, folder, pages) => pages.map(([name, file]) => {
    const own = name ? `${key}-${name}` : key;
    return {key: own, to: `/help/${own}`, file: `${folder}/${file}.md`};
});

/** Trang của một module, sau nó là các trang con giải thích từng file. Tên trang đi kèm danh sách, vì cả hai cùng được sinh từ mã nguồn. */
const withPages = ({pages = [], ...own}) => {
    const [first, ...rest] = [own, ...pages].map(({key, title, file}) => ({key: `code-${key}`, to: `/help/code-${key}`, title, file: `ma-nguon/${file}`}));
    return [first, ...rest.map(page => ({...page, parent: first}))];
};

/** Mỗi nhóm xếp theo thứ tự nên đọc. Tên của nhóm và của từng tài liệu ở `help.<key>` trong i18n, trừ tài liệu tự mang `title`. */
export const GROUPS = [
    {
        key: 'about',
        documents: [
            {key: 'overview', to: '/help', file: 'toan-canh.md'},
            {key: 'start', to: '/help/start', file: 'bat-dau.md'},
            {key: 'flow', to: '/help/flow', file: 'mo-phong.md'},
            {key: 'guide', to: '/help/guide', file: 'huong-dan.md'},
            {key: 'features', to: '/help/features', file: 'chuc-nang.md'},
            {key: 'architecture', to: '/help/architecture', file: 'kien-truc.md'},
            {key: 'source', to: '/help/source', file: 'source.md'},
            {key: 'technology', to: '/help/technology', file: 'cong-nghe.md'},
            {key: 'spec', to: '/help/spec', file: 'dac-ta.md'},
            {key: 'decisions', to: '/help/decisions', file: 'thiet-ke.md'},
            {key: 'core', to: '/help/core', file: 'cot-loi.md'},
            {key: 'history', to: '/help/history', file: 'thiet-ke-lich-su.md'},
            {key: 'slides', to: '/help/slides', file: 'thuyet-trinh.md'},
        ],
    },
    {
        key: 'learning',
        documents: series('learn', 'hoc', [
            ['', '00-mo-dau'],
            ['map', 'ban-do-kien-thuc'],
            ['java', '01-java-co-ban'],
            ['threads', '02-java-nang-cao'],
            ['spring', '03-spring'],
            ['design', '04-thiet-ke'],
            ['storage', '05-luu-tru'],
            ['algorithms', '06-thuat-toan'],
            ['queries', '07-truy-van'],
            ['cluster', '08-phan-tan'],
            ['data', '09-du-lieu'],
            ['ai', '10-ai'],
            ['running', '11-kiem-thu-van-hanh'],
            ['web', '12-web-va-bao-mat'],
            ['graphs', '13-do-thi'],
            ['tools', '14-cong-cu'],
        ]),
    },
    {key: 'code', documents: sourcePages.flatMap(withPages)},
];

export const DOCUMENTS = GROUPS.flatMap(({documents}) => documents);

/** Cùng cách đặt tên mục với GitHub, nên đường dẫn giữa các mục dùng được ở cả hai nơi. */
export const slug = title => title.toLowerCase().replace(/[^\p{L}\p{N}\s_-]/gu, '').trim().replace(/\s/g, '-');

/** Các mục lớn, bỏ qua dấu # nằm trong khối mã. */
export const chapters = text => {
    let inCode = false;
    return text.split('\n').flatMap(line => {
        if (line.startsWith('```')) inCode = !inCode;
        const title = !inCode && line.startsWith('## ') ? line.slice(3).replace(/`/g, '').trim() : '';
        return title ? [{title, id: slug(title)}] : [];
    });
};

/**
 * Trong tài liệu, đường dẫn tính từ chỗ đặt file, vì trên trang mã nguồn chúng nằm cạnh nhau.
 * Trỏ tới một tài liệu khác thì mở ngay trong ứng dụng, trỏ tới ảnh hay file mẫu thì lấy file.
 */
export const address = (url, file = '') => {
    if (/^(#|\/|https?:)/.test(url)) return url;
    const {pathname, hash} = new URL(url, `http://here${HOME}${file}`);
    const other = DOCUMENTS.find(each => HOME + each.file === pathname);
    return (other?.to ?? pathname) + hash;
};
