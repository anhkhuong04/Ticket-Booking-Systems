import i18n from '../../i18n'

const messages = {
  en: {
    adminVouchers: 'Vouchers', voucherCreate: 'Create voucher', voucherEdit: 'Edit {{code}}', voucherHint: 'Manage discounts, movie and cinema conditions. Times are shown in Vietnam time.',
    voucherCode: 'Code', voucherType: 'Discount type', voucherFixed: 'Fixed amount (VND)', voucherPercent: 'Percentage', voucherValue: 'Discount value', voucherMinimum: 'Minimum order (VND)', voucherCap: 'Maximum discount (blank = no cap)',
    voucherStarts: 'Starts (Vietnam time)', voucherEnds: 'Ends (Vietnam time)', voucherQuota: 'Total quota (blank = unlimited)', voucherPerUser: 'Per-user quota (blank = unlimited)',
    voucherStatus: 'Status', voucherActive: 'Active', voucherInactive: 'Inactive', voucherExpired: 'Expired', voucherScheduled: 'Not started', voucherUsage: 'Usage', voucherWindow: 'Validity (Vietnam time)', voucherDiscount: 'Discount', voucherActions: 'Actions', voucherUnlimited: 'Unlimited',
    voucherMovies: 'Allowed movies', voucherCinemas: 'Allowed cinemas', voucherScopeHint: 'Select up to 50 in each set. Empty means all. A booking must match both sets.', voucherLocked: 'This voucher has redemption history. Rules are locked; only status and an increased or unlimited total quota can change.',
    voucherSave: 'Save', voucherCancel: 'Cancel', voucherConfirm: 'Confirm', voucherActivate: 'Activate {{code}}', voucherDeactivate: 'Deactivate {{code}}', voucherStatusConfirm: 'Change the status of {{code}}?',
    voucherConflict: 'This voucher changed. Reload it before saving.', voucherReload: 'Reload voucher', voucherReloadHint: 'Reload discards edits and uses the latest server rules and version.',
    voucherLoadError: 'Unable to load vouchers.', voucherSaveError: 'Unable to save voucher. Please try again.', voucherDetailError: 'Unable to load voucher details.', voucherOptionsError: 'Unable to load movie or cinema options.', voucherEmpty: 'No matching vouchers.', voucherLoading: 'Loading vouchers…',
    voucherSearch: 'Search code', voucherFrom: 'Valid from date', voucherTo: 'Valid through date', voucherApplyFilters: 'Apply filters', voucherFilters: 'Filters', voucherAllStatus: 'All statuses', voucherSort: 'Sort', voucherNewest: 'Newest first', voucherCodeSort: 'Code A–Z',
    voucherValidation: 'Check integer amounts, quotas, scope limits and the validity window.', voucherDateValidation: 'The end date must not precede the start date.', voucherRulesError: 'Redeemed voucher rules cannot be changed. Reload the voucher.', voucherQuotaError: 'Quota cannot decrease after redemption or fall below current usage.', voucherCodeExists: 'This code already exists.', voucherScopeError: 'Some selected movies or cinemas no longer exist. Reload the options.', voucherSaved: 'Voucher saved.', voucherStatusSaved: 'Voucher status updated.', adminCloseDialog: 'Close dialog',
  },
  vi: {
    adminVouchers: 'Voucher', voucherCreate: 'Tạo voucher', voucherEdit: 'Sửa {{code}}', voucherHint: 'Quản trị giảm giá và điều kiện phim/rạp. Thời gian hiển thị theo giờ Việt Nam.',
    voucherCode: 'Mã', voucherType: 'Loại giảm giá', voucherFixed: 'Số tiền cố định (VND)', voucherPercent: 'Phần trăm', voucherValue: 'Giá trị giảm', voucherMinimum: 'Đơn tối thiểu (VND)', voucherCap: 'Giảm tối đa (trống = không giới hạn)',
    voucherStarts: 'Bắt đầu (giờ Việt Nam)', voucherEnds: 'Kết thúc (giờ Việt Nam)', voucherQuota: 'Quota tổng (trống = không giới hạn)', voucherPerUser: 'Quota mỗi người (trống = không giới hạn)',
    voucherStatus: 'Trạng thái', voucherActive: 'Đang bật', voucherInactive: 'Đã tắt', voucherExpired: 'Hết hạn', voucherScheduled: 'Chưa bắt đầu', voucherUsage: 'Lượt dùng', voucherWindow: 'Hiệu lực (giờ Việt Nam)', voucherDiscount: 'Giảm giá', voucherActions: 'Thao tác', voucherUnlimited: 'Không giới hạn',
    voucherMovies: 'Phim áp dụng', voucherCinemas: 'Rạp áp dụng', voucherScopeHint: 'Chọn tối đa 50 mục mỗi tập. Trống nghĩa là tất cả. Booking phải khớp cả hai tập.', voucherLocked: 'Voucher đã có lịch sử sử dụng. Điều kiện được khóa; chỉ đổi trạng thái hoặc tăng/bỏ giới hạn quota tổng.',
    voucherSave: 'Lưu', voucherCancel: 'Hủy', voucherConfirm: 'Xác nhận', voucherActivate: 'Bật {{code}}', voucherDeactivate: 'Tắt {{code}}', voucherStatusConfirm: 'Đổi trạng thái voucher {{code}}?',
    voucherConflict: 'Voucher đã thay đổi. Hãy tải lại trước khi lưu.', voucherReload: 'Tải lại voucher', voucherReloadHint: 'Tải lại sẽ bỏ chỉnh sửa và dùng điều kiện/version mới nhất từ server.',
    voucherLoadError: 'Không thể tải voucher.', voucherSaveError: 'Không thể lưu voucher. Vui lòng thử lại.', voucherDetailError: 'Không thể tải chi tiết voucher.', voucherOptionsError: 'Không thể tải danh sách phim hoặc rạp.', voucherEmpty: 'Không có voucher phù hợp.', voucherLoading: 'Đang tải voucher…',
    voucherSearch: 'Tìm theo mã', voucherFrom: 'Hiệu lực từ ngày', voucherTo: 'Hiệu lực đến ngày', voucherApplyFilters: 'Áp dụng bộ lọc', voucherFilters: 'Bộ lọc', voucherAllStatus: 'Mọi trạng thái', voucherSort: 'Sắp xếp', voucherNewest: 'Mới nhất trước', voucherCodeSort: 'Mã A–Z',
    voucherValidation: 'Kiểm tra số tiền nguyên, quota, giới hạn phạm vi và thời hạn.', voucherDateValidation: 'Ngày kết thúc không được trước ngày bắt đầu.', voucherRulesError: 'Không thể đổi điều kiện voucher đã dùng. Hãy tải lại.', voucherQuotaError: 'Không thể giảm quota sau khi dùng hoặc thấp hơn lượt dùng hiện tại.', voucherCodeExists: 'Mã này đã tồn tại.', voucherScopeError: 'Một số phim/rạp đã không còn tồn tại. Hãy tải lại danh sách.', voucherSaved: 'Đã lưu voucher.', voucherStatusSaved: 'Đã cập nhật trạng thái voucher.', adminCloseDialog: 'Đóng hộp thoại',
  },
}
for (const language of ['vi', 'en'] as const) i18n.addResourceBundle(language, 'translation', messages[language], true, true)
