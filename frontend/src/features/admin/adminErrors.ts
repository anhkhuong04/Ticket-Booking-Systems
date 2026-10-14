import { isAxiosError } from 'axios'
import i18n from '../../i18n'

const errors: Record<string, [string, string]> = {
  SHOWTIME_CONFLICT: ['Phòng đã có suất trùng thời gian. Hãy chọn phòng hoặc giờ khác.', 'This room has an overlapping showtime. Choose another room or start time.'],
  MISSING_PRICE_PROFILE: ['Chưa có bảng giá hiệu lực cho thời điểm này. Kiểm tra bảng giá hoặc nhập giá ghi đè.', 'No price profile applies at this time. Check pricing or enter an override.'],
  MISSING_PRICE_RULE: ['Thiếu quy tắc giá cho loại ghế trong phòng. Kiểm tra bảng giá hoặc nhập giá ghi đè.', 'A seat type has no matching price rule. Check pricing or enter an override.'],
  INVALID_SHOWTIME_START: ['Suất chiếu phải bắt đầu ít nhất 5 phút sau thời điểm hiện tại.', 'A showtime must start at least five minutes from now.'],
  STAFF_CODE_EXISTS: ['Mã nhân viên đã tồn tại. Hãy chọn mã khác.', 'Employee code already exists. Choose another code.'],
  STAFF_VERSION_CONFLICT: ['Hồ sơ đã được cập nhật ở nơi khác. Tải bản mới nhất trước khi lưu tiếp.', 'This record was updated elsewhere. Load the latest version before saving.'],
  BRANCH_MANAGER_EXISTS: ['Chi nhánh đã có manager. Hãy tải lại thông tin chi nhánh.', 'This branch already has a manager. Reload branch details.'],
  BRANCH_MANAGER_CONFLICT: ['Email hoặc phân công manager đã được sử dụng. Kiểm tra lại thông tin trước khi tạo.', 'The email or manager assignment is already in use. Check the details before creating.'],
  BRANCH_MANAGER_REQUIRED: ['Cần cấp một manager trước khi kích hoạt chi nhánh.', 'Assign a manager before activating this branch.'],
  LAYOUT_LOCKED_BY_SHOWTIME: ['Phòng đã có suất chiếu. Sơ đồ ghế được khóa để bảo toàn vé và booking.', 'This room has showtimes. Its layout is locked to preserve tickets and bookings.'],
}

export function adminError(error: unknown) {
  if (isAxiosError(error)) {
    const code = error.response?.data?.code
    if (typeof code === 'string' && errors[code]) return errors[code][i18n.language === 'en' ? 1 : 0]
    if (error.response?.status === 403) return 'Bạn không có quyền thực hiện thao tác này.'
    if (error.response?.status === 401) return 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.'
    if (error.response?.status === 409) return 'Dữ liệu đã thay đổi hoặc đang xung đột. Vui lòng tải lại trước khi thử tiếp.'
    if (error.response?.status === 404) return i18n.language === 'en' ? 'No matching data was found within your scope.' : 'Không tìm thấy dữ liệu trong phạm vi quản lý của bạn.'
  }
  return 'Không thể hoàn tất yêu cầu. Vui lòng thử lại; nếu vừa gửi thao tác, hãy tải lại để kiểm tra kết quả trước khi gửi tiếp.'
}
