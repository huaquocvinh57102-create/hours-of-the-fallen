# Hours of the Fallen — Giờ Của Kẻ Sa Ngã (bản trực tuyến)

**Chơi ngay / Play now:** [itch.io](https://alexandervandorthetoilet.itch.io/hours-of-the-fallen) · [hours-of-the-fallen.onrender.com](https://hours-of-the-fallen.onrender.com)

Máy chủ này vừa phát trang game, vừa làm trọng tài cho các trận đấu qua mạng.
Bài trên tay đối thủ được giữ kín trên máy chủ, người chơi không xem trộm được.

## Đưa game lên mạng (miễn phí, khoảng 10 phút)

Cần hai tài khoản miễn phí: **GitHub** (nơi cất mã) và **Render** (nơi chạy máy chủ).
Không cần thẻ ngân hàng.

### Bước 1 — Cất mã lên GitHub
1. Vào https://github.com, đăng ký tài khoản (nếu chưa có).
2. Bấm dấu **+** góc trên phải → **New repository**.
   Đặt tên, ví dụ `hours-of-the-fallen`. Chọn **Public** hoặc **Private** đều được. Bấm **Create repository**.
3. Trong trang kho vừa tạo, bấm **uploading an existing file**.
4. Giải nén tệp zip ra máy, mở thư mục `hours-of-the-fallen-online`,
   chọn **toàn bộ những gì bên trong** (thư mục `public`, các tệp `server.js`, `engine.js`,
   `package.json`, `package-lock.json`, `render.yaml`, `README.md`, `.gitignore`)
   rồi kéo thả vào trang GitHub. Lưu ý: kéo *nội dung bên trong*, không kéo cả thư mục ngoài cùng.
5. Đợi tải xong, bấm **Commit changes**.

### Bước 2 — Chạy máy chủ trên Render
1. Vào https://render.com, bấm **Get Started** và đăng nhập bằng tài khoản GitHub.
2. Bấm **New +** → **Blueprint**.
3. Cho Render quyền đọc kho `hours-of-the-fallen` rồi chọn kho đó.
4. Render tự đọc tệp `render.yaml` (gói **Free**). Bấm **Apply** / **Deploy Blueprint**.
5. Đợi 2–4 phút. Khi trạng thái thành **Live**, mở dịch vụ, bấm vào đường link dạng
   `https://hours-of-the-fallen-xxxx.onrender.com`. Đó là địa chỉ game.

(Cách khác nếu không dùng Blueprint: **New +** → **Web Service** → chọn kho →
Runtime **Node**, Build Command `npm install`, Start Command `npm start`, Instance Type **Free**.)

### Bước 3 — Chơi với bạn
- Mở link game → **Chơi trực tuyến (O)** → nhập tên.
- **Tạo phòng**: game cho một mã 6 chữ và một đường link mời. Gửi link cho bạn, bạn mở là vào thẳng phòng.
- **Ghép nhanh**: ai bấm cùng lúc sẽ được ghép với nhau.
- Nút **Đấu với máy** vẫn chơi được như cũ, không cần mạng.

## Điều cần biết về gói miễn phí
- Không ai vào trong 15 phút thì máy chủ **ngủ**. Lần mở sau phải chờ khoảng **1 phút** để nó thức;
  game hiện "Đang kết nối máy chủ…" và tự vào khi xong.
- Trong lúc đang đấu, máy chủ không ngủ.
- Khi máy chủ khởi động lại (ngủ dậy hoặc cập nhật), các trận đang dở sẽ mất.
- Muốn máy chủ thức suốt: nâng gói trên Render (khoảng 7 USD/tháng) hoặc dùng Fly.io / VPS.

## Luật trận trực tuyến
- Hai bên **lên kế hoạch cùng lúc**, bấm **Sẵn sàng**; khi cả hai sẵn sàng thì cùng lật bài.
- Mỗi lượt có **90 giây**. Hết giờ, những gì đã đặt sẽ được tự lật.
- Rớt mạng: game tự nối lại. Vắng quá **2 phút** thì xử thua.
- Có nút **Đầu hàng** và **Biểu cảm** (8 câu có sẵn, không có khung chat).
- Hết trận, hai bên cùng bấm **Đấu lại** để chơi tiếp.

## Cập nhật game sau này
Sửa tệp trong GitHub (hoặc tải đè tệp mới lên kho) → Render tự cập nhật sau vài phút.

## Chạy thử trên máy mình
Cần Node.js 18 trở lên:
```
npm install
npm start
```
Rồi mở http://localhost:8080 ở hai cửa sổ trình duyệt.

Biến môi trường tùy chọn: `PORT`, `TURN_SECS` (giây mỗi lượt, mặc định 90),
`AWAY_SECS` (giây chờ người rớt mạng, mặc định 120), `DEBUG=1` (in nhật ký).
