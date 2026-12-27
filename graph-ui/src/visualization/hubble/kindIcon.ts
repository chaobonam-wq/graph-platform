/**
 * Đoán biểu tượng từ tên loại đỉnh, cho loại chưa ai chọn biểu tượng. Nhìn hình người, hình xe thì hiểu ngay,
 * khỏi phải dò màu trong chú giải. Từ khóa viết không dấu, có cả tiếng Việt lẫn tiếng Anh.
 */

/** Xét từ trên xuống: "tài khoản người dùng" là tài khoản chứ không phải người, nên tài khoản đứng trước. */
const KINDS: ReadonlyArray<readonly [icon: string, words: string]> = [
    ['CreditCardFilled', 'tai khoan, the ngan hang, so tiet kiem, account, card, wallet, vi dien tu'],
    ['MobileFilled', 'dien thoai, so dien thoai, sim, phone, mobile, thue bao'],
    ['MailOutlined', 'email, thu dien tu, hop thu, mail'],
    ['CarFilled', 'phuong tien, xe, xe may, o to, bien so, vehicle, car, truck, tau, may bay'],
    ['UserOutlined', 'nguoi, nhan vien, khach hang, benh nhan, hoc sinh, sinh vien, cong dan, bac si, giao vien, tac gia, thanh vien, '
        + 'nguoi dung, can bo, dien vien, dao dien, person, people, user, customer, employee, student, patient, author, actor, member, staff'],
    ['TeamOutlined', 'nhom, phong ban, phong, ban, bo phan, doi, gia dinh, ho gia dinh, team, group, department, family'],
    ['EnvironmentFilled', 'dia phuong, dia chi, dia diem, tinh, thanh pho, quan, huyen, xa, phuong, quoc gia, nuoc, noi, vi tri, '
        + 'location, place, city, country, province, address, region'],
    ['ShopOutlined', 'nha cung cap, cua hang, chi nhanh, kho, supplier, store, shop, warehouse, branch'],
    ['BankOutlined', 'to chuc, cong ty, doanh nghiep, ngan hang, co quan, don vi, truong, truong hoc, '
        + 'organization, company, bank, school, university, agency'],
    ['HomeFilled', 'nha dat, nha, can ho, bat dong san, thua dat, dat, house, property, apartment, land'],
    ['MedicineBoxFilled', 'luot kham, kham, benh, benh vien, thuoc, benh an, chan doan, trieu chung, visit, disease, hospital, drug, medicine'],
    ['CompassFilled', 'chuyen di, chuyen bay, hanh trinh, du lich, tuyen, trip, flight, travel, route'],
    ['ProjectFilled', 'du an, cong viec, nhiem vu, project, task, job'],
    ['TransactionOutlined', 'giao dich, hoa don, don hang, thanh toan, hop dong, transaction, invoice, order, payment, contract'],
    ['ShoppingOutlined', 'san pham, hang hoa, hang, mat hang, product, item, goods'],
    ['BookFilled', 'sach, tai lieu, bai bao, bai viet, van ban, ho so, book, document, article, paper, file, page'],
    ['CalendarFilled', 'su kien, lich, cuoc hop, event, meeting, calendar'],
    ['LaptopOutlined', 'thiet bi, may tinh, may chu, may, device, computer, server, host, machine, ip'],
    ['AppstoreFilled', 'phan mem, ung dung, dich vu, he thong, mo dun, software, application, app, service, system, module, library'],
    ['StarOutlined', 'ky nang, chung chi, bang cap, skill, certificate, degree'],
    ['TagFilled', 'the loai, loai, nhan, chu de, danh muc, tag, category, topic, genre, type'],
];
const WORDS = KINDS.map(([icon, words]) => [icon, words.split(',').map(word => ` ${word.trim()} `)] as const);

const plain = (name: string): string => ` ${name.replace(/(\p{Ll})(\p{Lu})/gu, '$1 $2').normalize('NFD').replace(/\p{M}/gu, '')
    .replace(/đ/gi, 'd').toLowerCase().replace(/[^a-z0-9]+/g, ' ').trim()} `;

/** Tên không gợi ra điều gì thì trả về undefined, khi đó hình viết chữ cái đầu của tên loại. */
export const kindIcon = (label: string | undefined): string | undefined => {
    if (!label) return undefined;
    const name = plain(label);
    return WORDS.find(([, words]) => words.some(word => name.includes(word)))?.[0];
};
