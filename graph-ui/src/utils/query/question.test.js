import {isQuestion} from './question';

test.each([
    'Nguyễn Thị Thu làm ở đâu',
    'Hà Nội?',
    'Ai quen Trần Văn Nam',
    'Có bao nhiêu người sống ở Hà Nội',
    'nguyen thi thu lam o dau',
    'NGUYEN THI THU LAM O DAU',
    'Nguyễn Thị Thu quen ai',
    'Liệt kê những công ty ở Đà Nẵng',
])('takes "%s" for a question', text => expect(isQuestion(text)).toBe(true));

test.each([
    'Nguyễn Thị Thu',
    // Bỏ dấu thì "Đào", "Ái" giống chữ để hỏi, nhưng đây là tên người.
    'Dao Thi Ai',
    'Đào Thị Ái',
    'Mai Ánh Tuyết',
    'ai đó',
    '0912345678',
    '',
    undefined,
])('takes "%s" for a name', text => expect(isQuestion(text)).toBe(false));
