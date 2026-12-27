import {iconNames, resolveIconName} from '../../utils/config/iconNames';
import {kindIcon} from './kindIcon';

test.each([
    ['người', 'UserOutlined'],
    ['nhân_viên', 'UserOutlined'],
    ['địa_phương', 'EnvironmentFilled'],
    ['Thành phố', 'EnvironmentFilled'],
    ['tổ_chức', 'BankOutlined'],
    ['nhà_đất', 'HomeFilled'],
    ['lượt_khám', 'MedicineBoxFilled'],
    ['chuyến_đi', 'CompassFilled'],
    ['Person', 'UserOutlined'],
    ['BankAccount', 'CreditCardFilled'],
    // Tên có hai từ khóa thì quy tắc đứng trước thắng.
    ['tài khoản người dùng', 'CreditCardFilled'],
    ['số_điện_thoại', 'MobileFilled'],
])('guesses an icon for %s', (label, icon) => {
    expect(kindIcon(label)).toBe(icon);
    expect(resolveIconName(icon, '')).toBe(icon);
    expect(Object.keys(iconNames)).toContain(icon);
});

test('matches whole words only and gives up on unknown names', () => {
    // "software" chứa "ware", "carpet" chứa "car": không được nhận nhầm.
    expect(kindIcon('carpet')).toBeUndefined();
    expect(kindIcon('Xyz')).toBeUndefined();
    expect(kindIcon('')).toBeUndefined();
    expect(kindIcon(undefined)).toBeUndefined();
});
