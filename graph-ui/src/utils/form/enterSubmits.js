/** Những kiểu ô mà nhấn Enter nghĩa là "xong rồi", không phải để xuống dòng hay để chọn. */
const TYPED = ['text', 'password', 'email', 'url', 'tel', 'number'];
/** Những ô tự dùng phím Enter cho việc của mình: chọn một mục, chốt ngày, tìm. */
const OWN = '[role="combobox"], .ant-select, .ant-picker, .ant-input-search';

/**
 * Nhấn Enter trong một hộp nhập là bấm nút chính của hộp đó. Trình duyệt chỉ tự làm khi nút nằm trong form, mà nút của hộp thì nằm ngoài.
 */
const enterSubmits = event => {
    const {target} = event;
    if (event.key !== 'Enter' || event.defaultPrevented || event.isComposing
        || event.ctrlKey || event.altKey || event.metaKey || event.shiftKey) return;
    if (!(target instanceof HTMLInputElement) || !TYPED.includes(target.type) || !target.form || target.closest(OWN)) return;
    const button = target.closest('.ant-modal')?.querySelector('.ant-modal-footer .ant-btn-primary');
    if (!button || target.form.querySelector('[type="submit"]')) return;
    // Form chỉ có một ô thì trình duyệt vẫn tự gửi, để yên là gửi hai lần.
    event.preventDefault();
    if (!button.disabled) button.click();
};

export default enterSubmits;
