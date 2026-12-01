import type { LanguageCode } from '../../i18n'

type PageCopy = {
  title: string
  summary: string
  sections: readonly (readonly [title: string, text: string])[]
}

type SiteInformation = { path: string; copy: Record<LanguageCode, PageCopy> }

export const siteInformation = {
  about: {
    path: '/ve-chung-toi',
    copy: {
      vi: {
        title: 'Về chúng tôi',
        summary: 'LAK Cinema là website tra cứu lịch chiếu và đặt vé xem phim trực tuyến.',
        sections: [
          ['Tìm phim và suất chiếu', 'Xem phim đang chiếu và sắp chiếu, sau đó chọn rạp, ngày và suất còn mở bán. Thông tin phim giúp bạn kiểm tra thời lượng, phân loại độ tuổi và định dạng chiếu trước khi chọn vé.'],
          ['Đặt chỗ và nhận vé', 'Chọn ghế trên sơ đồ phòng chiếu và kiểm tra thông tin đơn trước khi thanh toán. Sau khi hệ thống xác nhận giao dịch, bạn có thể mở vé điện tử trong mục Vé của tôi.'],
          ['Blog điện ảnh', 'LAK đăng các bài về phim và trải nghiệm đi rạp trong Blog điện ảnh. Các bài có nguồn tham khảo sẽ dẫn tới tài liệu gốc.'],
        ],
      },
      en: {
        title: 'About us',
        summary: 'LAK Cinema is a website for finding screenings and booking movie tickets online.',
        sections: [
          ['Find a movie and a screening', 'Browse current and upcoming movies, then choose a cinema, date and screening with tickets on sale. Movie pages help you check the running time, age rating and screening format.'],
          ['Choose your seats and get your tickets', 'Select seats on the auditorium map and review the order before paying. Once LAK confirms the transaction, you can open your electronic tickets under My tickets.'],
          ['Cinema blog', 'Read about movies and going to the cinema. Articles based on a reference provide a link to the source.'],
        ],
      },
    },
  },
  terms: {
    path: '/thoa-thuan-su-dung',
    copy: {
      vi: {
        title: 'Thỏa thuận sử dụng',
        summary: 'Những điều cần lưu ý khi dùng tài khoản và đặt vé trên LAK Cinema.',
        sections: [
          ['Tài khoản và đơn đặt vé', 'Dùng địa chỉ email bạn có thể truy cập và giữ riêng thông tin đăng nhập. Trước khi thanh toán, kiểm tra tên phim, rạp, ngày giờ, ghế và tổng tiền hiển thị trong đơn.'],
          ['Giữ ghế và xác nhận thanh toán', 'Ghế được giữ tới thời hạn hiển thị trong quá trình đặt vé. LAK phát hành vé sau khi hệ thống xác nhận thanh toán. Khi giao dịch còn đang được xác minh, hãy xem lại trạng thái đơn trước khi thực hiện giao dịch khác.'],
          ['Vé và yêu cầu hoàn tiền', 'Bạn có thể mở vé và theo dõi đơn trong tài khoản. Khi đơn có tùy chọn yêu cầu hoàn tiền, mở chi tiết đơn để gửi yêu cầu và xem trạng thái xử lý.'],
        ],
      },
      en: {
        title: 'Terms of use',
        summary: 'What to check when using your account and booking tickets on LAK Cinema.',
        sections: [
          ['Your account and booking', 'Use an email address you can access and keep your credentials private. Review the movie, cinema, date, time, seats and total before paying.'],
          ['Seat holds and payment confirmation', 'Your selected seats are held until the deadline shown during booking. LAK issues tickets once the system confirms payment. Check the order status before starting another transaction while a payment is being verified.'],
          ['Tickets and refunds', 'Open your tickets and track your orders from your account. If the booking offers a refund request, open its details to submit a request and follow its status.'],
        ],
      },
    },
  },
  rules: {
    path: '/quy-che-hoat-dong',
    copy: {
      vi: {
        title: 'Quy chế hoạt động',
        summary: 'Các bước đặt vé, vào rạp và kiểm tra những thay đổi đối với suất chiếu.',
        sections: [
          ['Chọn suất và ghế', 'Mua vé nhanh hiển thị rạp, ngày và suất đang mở bán của phim đã chọn. Sau khi chọn suất, sơ đồ phòng chiếu cho biết ghế có thể chọn. Kiểm tra phân loại độ tuổi cho từng người xem khi mua hộ.'],
          ['Soát vé tại rạp', 'Mở mã QR trong mục Vé của tôi để nhân viên kiểm tra tại rạp và suất ghi trên vé. Mỗi vé chỉ được xác nhận sử dụng một lần. Giữ mã QR riêng tư tới lúc soát vé.'],
          ['Thay đổi lịch chiếu', 'Nếu thông tin suất chiếu thay đổi, mở lịch sử đặt vé để kiểm tra trạng thái và thông tin mới nhất của đơn. Khi có yêu cầu hoàn tiền, tiến độ được hiển thị trong chi tiết đơn.'],
        ],
      },
      en: {
        title: 'Operating rules',
        summary: 'How to book tickets, enter a screening and check for schedule changes.',
        sections: [
          ['Choose a screening and seats', 'Quick booking lists the cinemas, dates and screenings currently on sale for the selected movie. The seat map shows which seats you can choose. Check the age rating for everyone attending.'],
          ['Present your ticket at the cinema', 'Open the QR code under My tickets for staff at the cinema and screening shown on the ticket. A ticket can be checked in once. Keep its QR code private until entry.'],
          ['Schedule changes', 'If a screening changes, check your booking history for the latest order status and details. Refund requests and their progress appear in the booking details.'],
        ],
      },
    },
  },
  privacy: {
    path: '/chinh-sach-bao-mat',
    copy: {
      vi: {
        title: 'Chính sách bảo mật',
        summary: 'Thông tin tài khoản và đơn vé được dùng để vận hành website LAK Cinema.',
        sections: [
          ['Thông tin tài khoản', 'Khi đăng ký, hệ thống sử dụng họ tên, email và mật khẩu để tạo tài khoản. Mật khẩu được lưu dưới dạng đã băm. Hồ sơ có thể chứa số điện thoại và ngày sinh nếu bạn cung cấp. Ngày sinh hỗ trợ hiển thị cảnh báo phân loại độ tuổi.'],
          ['Đơn vé và hóa đơn', 'Hệ thống lưu suất chiếu, ghế, trạng thái thanh toán và vé để xử lý đơn và kiểm tra khi vào rạp. Nếu bạn nhập thông tin người nhận hóa đơn, LAK dùng thông tin đó để lưu tùy chọn hóa đơn hoặc ghi nhận yêu cầu theo đơn.'],
          ['Phiên đăng nhập và tùy chọn', 'Website dùng cookie để duy trì phiên đăng nhập và bảo vệ các yêu cầu liên quan. Tùy chọn ngôn ngữ được lưu trong trình duyệt. Bạn có thể xem hoặc cập nhật thông tin có thể chỉnh sửa trong mục Hồ sơ và Hóa đơn.'],
        ],
      },
      en: {
        title: 'Privacy policy',
        summary: 'How LAK Cinema uses account and booking information to operate this website.',
        sections: [
          ['Account information', 'LAK uses your name, email and password to create your account. Passwords are stored as hashes. Your profile may contain a phone number or date of birth if you provide them. Your date of birth helps display age-rating guidance.'],
          ['Bookings and billing', 'LAK stores screening, seat, payment status and ticket records to process orders and check tickets at entry. If you provide billing details, LAK uses them to save your preferences or record a billing request for the order.'],
          ['Sessions and preferences', 'The website uses cookies to maintain sign-in sessions and protect related requests. Your language preference is stored in your browser. Use Profile and Billing to view or update information those pages let you edit.'],
        ],
      },
    },
  },
} satisfies Record<string, SiteInformation>
