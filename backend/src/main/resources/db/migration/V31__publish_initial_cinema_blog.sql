ALTER TABLE cinema_articles ADD COLUMN source_url VARCHAR(2048);

INSERT INTO cinema_articles (id, category, title, summary, body, cover_url, source_url, published_at, created_at, updated_at)
VALUES
    ('8c98a673-4fa6-4b5c-9759-de37767fb32a', 'BLOG',
     'Suất chiếu sớm là gì và cần xem gì trước khi đặt vé?',
     'Cách nhận biết sneakshow và ba thông tin nên kiểm tra để chọn được suất phù hợp.',
     $blog$Nếu lịch chiếu có một suất trước ngày khởi chiếu, đó có thể là sneakshow. Nhà phát hành mở một số suất để khán giả xem phim sớm và có thêm phản hồi trước đợt công chiếu. Số suất và giờ chiếu do từng rạp công bố.

Khi đặt vé, hãy kiểm tra ngày và giờ, phiên bản phụ đề hoặc lồng tiếng, rồi xem giá và điều kiện áp dụng ưu đãi ngay tại suất đã chọn. Các suất mở sớm có thể có điều kiện khác ngày thường. Nếu đi cùng trẻ em, kiểm tra thêm nhãn phân loại độ tuổi trước khi mua.

Xem sớm giúp bạn tự thưởng thức những bất ngờ trong phim trước khi đọc bình luận. Khi chia sẻ cảm nhận, hãy báo trước nếu phần nhận xét có tình tiết quan trọng để người chưa xem tự quyết định có đọc tiếp hay không.$blog$,
     '/editorial/suat-chieu-som.webp', 'https://www.galaxycine.vn/movie-blog/nhung-dieu-can-biet-ve-sneakshow/',
     statement_timestamp(), statement_timestamp(), statement_timestamp()),
    ('0051c884-43cc-4323-90b7-b8be26392cb6', 'BLOG',
     'Phim lịch sử Việt kể quá khứ bằng hình ảnh như thế nào?',
     'Từ Hộ Linh Tráng Sĩ đến Công Lý Của Đức Vua, một góc nhìn về cách điện ảnh đưa người xem đến gần lịch sử.',
     $blog$Hộ Linh Tráng Sĩ gợi người xem tìm hiểu thời Đinh và Tiền Lê. Dự án Công Lý Của Đức Vua của đạo diễn Lương Đình Dũng tiếp cận một thời kỳ khác, với vụ án Lệ Chi Viên và câu chuyện minh oan cho Nguyễn Trãi. Hai đề tài cho thấy phạm vi kể chuyện của phim lịch sử Việt rộng đến đâu.

Một cách xem thú vị là để ý những chi tiết nhỏ. Cách nhân vật xưng hô, lối đi qua cổng thành hay vị trí của họ trong một gian phòng đều có thể gợi ra trật tự xã hội mà không cần một lời thuyết minh. Ánh sáng và âm thanh cũng quyết định khán giả cảm thấy gần gũi hay xa cách với một giai đoạn.

Nếu một cảnh khiến bạn tò mò, hãy ghi lại tên nhân vật hoặc địa danh rồi đọc thêm tư liệu sau buổi chiếu. Khi đặt phim cạnh tư liệu, bạn có thể nhận ra cảnh nào tái hiện một sự kiện, cảnh nào diễn giải khoảng trống mà sử liệu để lại.$blog$,
     '/editorial/phim-lich-su-viet.webp', 'https://www.galaxycine.vn/movie-blog/dien-anh-viet-day-manh-dong-phim-lich-su/',
     statement_timestamp() - INTERVAL '1 minute', statement_timestamp(), statement_timestamp()),
    ('cc41d2c0-e378-4720-90d3-d21ab153834f', 'BLOG',
     'Dune từ trang sách lên màn ảnh rộng',
     'Nhìn lại cách các bản chuyển thể chọn nhịp kể cho thế giới sa mạc của Frank Herbert.',
     $blog$Cuốn tiểu thuyết Dune của Frank Herbert đưa người đọc vào một thế giới lớn với nhiều phe phái, tập tục và xung đột. David Lynch đưa câu chuyện lên màn ảnh rộng năm 1984. Đến lượt Denis Villeneuve, phần truyện đầu được trải qua hai phim, tạo thêm thời gian để khán giả làm quen với Arrakis và những người sống trên hành tinh này.

Hãy thử chú ý cách phim giới thiệu sa mạc. Trong sách, người đọc có thể dừng lại để hiểu một thuật ngữ hoặc lời giải thích. Trên màn ảnh, một khung hình rộng và một khoảng lặng đủ dài có thể cho ta cảm nhận độ mênh mông và hiểm trở trước khi nhân vật nói đến chúng.

Khi xem lại hai phần đầu, hãy theo dõi những lần nhân vật chọn ở lại, di chuyển hoặc thay đổi kế hoạch vì địa hình. Những quyết định nhỏ ấy giúp thấy rõ vì sao Arrakis có vai trò trong diễn biến câu chuyện, từ cách sinh tồn đến việc giành quyền kiểm soát tài nguyên.$blog$,
     '/editorial/dune-tu-trang-sach.webp', 'https://www.galaxycine.vn/movie-blog/tu-hanh-trinh-chong-gai-den-tuong-dai-man-anh-cua-dune-3/',
     statement_timestamp() - INTERVAL '2 minutes', statement_timestamp(), statement_timestamp());
