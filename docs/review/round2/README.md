# Bản thử hiệu ứng lần hai

So sánh với bản thử đầu tiên (`225dc23`). Các ảnh cùng kích thước, cùng thời điểm và cùng dữ liệu minh họa. Dòng “Tìm đối thủ” dùng trạng thái chờ giả lập, không cần kết nối với người chơi khác.

[Xem video phòng thử](gallery.mp4) · [Danh sách thay đổi](#thay-đổi-hiệu-ứng)

Chạy `python3 -m http.server 8795 -d public` từ thư mục dự án. Trên máy chạy thử, mở `/?vfx=gallery&lang=vi`. Chạm giữa để phát lại, hai bên để chuyển cảnh. Có thể mở thẳng một cảnh bằng `&sample=smash`, `&sample=shield`, `&sample=queue`, `&sample=win` hoặc `&sample=lose`. Thêm `&phone=1` để xem giao diện điện thoại. Trong trận, `?vfx=old` vẫn dùng hình ảnh gốc trước cả hai lần sửa.

## Màn hình

- **Trang chủ** được trau chuốt bằng vòng khắc 12 dấu, khung lá bài và nét vàng ở mục đang chọn để dễ nhận ra trọng tâm.
- **Chờ đối thủ** dùng ấn xoay với hai điểm sáng đối diện để biết trò chơi vẫn đang tìm trận.
- **Thắng** được làm lại với vương miện, nhành nguyệt quế và pháo hoa vàng hai bên để giữ bảng kết quả dễ đọc.
- **Thua** được làm lại với ấn nứt, ánh đồng đỏ và chớp màu hổ phách để báo thất bại mà không dùng máu.
- **Hòa** dùng ấn nguyên vẹn màu bạc, cùng bố cục bảng kết quả. Vị trí nút giữ nguyên trên tất cả màn hình.

## Thay đổi hiệu ứng

### Thêm

- Vòng lấy đà ở lá tấn công giúp nhận ra bên ra đòn trước khi vệt sáng lao đi.
- Tia va đập từ khung máu vươn vào bàn để đòn đánh vẫn rõ khi mục tiêu sát mép.
- Vòng đỏ ở lá phản chủ chỉ rõ đòn đánh quay về người gọi.
- Mặt khiên trên vòng né giúp phân biệt đỡ đòn với mất máu.
- Mí mắt khép trên hàng bài cho biết phe nào đang tàng hình.
- Ổ khóa giữa hai dây xích làm rõ lá bị giữ.
- Vệt giấy rách tách đôi giúp phân biệt xé bài với lấy bài.
- Hình quạt lá bài đánh dấu lúc rút bài hoặc gọi tinh linh vào tay.
- Dấu gạch trên mắt phân biệt mù với nhìn trộm.
- Giọt đỏ trên khung máu phân biệt trả máu và vết thương với đòn đánh trực tiếp.
- Dấu gạch chéo ở nơi hiến tế hoặc bỏ bài giúp nhìn ra vị trí mất lá.
- Dấu gạch chéo trên ô tinh linh cho biết phép trục xuất hoặc cằn cỗi vừa tác động.
- Vành sáng ở ô tinh linh nhấn mạnh lúc hiện thân hoặc đổi chủ.
- Vương miện trên hàng bài giải thích khi Uy quyền chặn một phép.
- Vòng khắc theo vận tốc lá và góc lật giúp theo dõi đặt bài và triệu hồi.
- Vành khắc quanh ấn đã gắn giúp xác định lá được gọi trái giờ.
- Vòng chia giờ chuyển động cùng kim để báo lúc sang giờ.
- Chớp ở bốn góc khung máu làm rõ bên vừa bị đánh.
- Vết nứt sau chữ Gục ngã đánh dấu lúc máu về không.
- Tàn lửa ở nến giúp bàn đấu còn chuyển động giữa hai lượt.
- Hai điểm sáng quay quanh ấn ở phòng chờ cho biết trò chơi đang tìm đối thủ.
- Nhành nguyệt quế hai bên biểu tượng kết quả tạo khung cho tiêu đề.

### Bỏ và gộp

- Bỏ các câu hô ngẫu nhiên hai bên để người chơi tập trung vào kết quả và lựa chọn chơi tiếp.
- Bỏ máu chảy từ chữ thất bại để giữ phong cách tranh khắc không máu me.
- Gộp các hạt nổ của từng quả pháo thành một hoa văn tỏa tia để giảm nhiễu và số lần vẽ. Giữ nhịp phóng và âm thanh.

Các hiệu ứng còn lại được vẽ lại hoặc tăng độ rõ trên thời lượng có sẵn. Không đổi lịch xử lý đòn, luật, chỉ số, AI, màn giáng lâm hay lời thoại của Vua.

## Máy tính 1280×720

Cảnh | Trước | Sau
---|---|---
Trang chủ | ![Trang chủ before](desktop-before-title.jpg) | ![Trang chủ after](desktop-after-title.jpg)
Chờ đối thủ | ![Chờ đối thủ before](desktop-before-queue.jpg) | ![Chờ đối thủ after](desktop-after-queue.jpg)
Thắng | ![Thắng before](desktop-before-win.jpg) | ![Thắng after](desktop-after-win.jpg)
Thua | ![Thua before](desktop-before-lose.jpg) | ![Thua after](desktop-after-lose.jpg)
Đòn nặng | ![Đòn nặng before](desktop-before-strike.jpg) | ![Đòn nặng after](desktop-after-strike.jpg)
Khiên | ![Khiên before](desktop-before-shield.jpg) | ![Khiên after](desktop-after-shield.jpg)
Ấn Solomon | ![Ấn Solomon before](desktop-before-seal.jpg) | ![Ấn Solomon after](desktop-after-seal.jpg)
Lật bài | ![Lật bài before](desktop-before-reveal.jpg) | ![Lật bài after](desktop-after-reveal.jpg)

## Điện thoại 852×393

Cảnh | Trước | Sau
---|---|---
Trang chủ | ![Trang chủ before](phone-before-title.jpg) | ![Trang chủ after](phone-after-title.jpg)
Chờ đối thủ | ![Chờ đối thủ before](phone-before-queue.jpg) | ![Chờ đối thủ after](phone-after-queue.jpg)
Thắng | ![Thắng before](phone-before-win.jpg) | ![Thắng after](phone-after-win.jpg)
Thua | ![Thua before](phone-before-lose.jpg) | ![Thua after](phone-after-lose.jpg)
Đòn nặng | ![Đòn nặng before](phone-before-strike.jpg) | ![Đòn nặng after](phone-after-strike.jpg)
Khiên | ![Khiên before](phone-before-shield.jpg) | ![Khiên after](phone-after-shield.jpg)
Ấn Solomon | ![Ấn Solomon before](phone-before-seal.jpg) | ![Ấn Solomon after](phone-after-seal.jpg)
Lật bài | ![Lật bài before](phone-before-reveal.jpg) | ![Lật bài after](phone-after-reveal.jpg)
