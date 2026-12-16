# Làm việc cùng Codex

## Nối Codex với kho này (ngài làm một lần)
1. Mở **chatgpt.com/codex**, tạo một môi trường (environment): bấm **Connect to GitHub**, cấp quyền cho kho
   `hours-of-the-fallen`, chọn kho rồi bấm **Get started**.
2. Mở **chatgpt.com/codex/settings/code-review**, bật **Code review** cho kho này.
3. Từ đó, bình luận `@codex review` trong một pull request là Codex sẽ duyệt nó theo mục
   *Review guidelines* trong `AGENTS.md`.

## Đề bài mẫu để giao cho Codex

Dán nguyên một khối vào ô giao việc của Codex (chọn môi trường `hours-of-the-fallen`).

### 1. Duyệt một pull request
```
Đọc AGENTS.md trước. Duyệt pull request #<số> của kho hours-of-the-fallen theo mục "Review guidelines":
chạy node tests/engine-check.js và node tests/sim.js 30 1, đọc kỹ phần thay đổi, rồi trả lời ngay trong pull
request: liệt kê từng vấn đề (tệp, dòng, cách tái hiện), kết luận một dòng "OK to merge" hoặc "Needs changes".
Không sửa code trong pull request của người khác; nếu cần sửa thì đề xuất trong bình luận.
```

### 2. Ghép tranh thẻ (sau khi ngài đã vẽ tranh bằng ChatGPT)
```
Đọc AGENTS.md trước. Trong thư mục incoming-art/ có các ảnh tranh thẻ mới, tên tệp là id của lá bài
(ví dụ furfur.png). Với mỗi ảnh: cắt quanh chủ thể theo tỉ lệ 420x504, lưu thành public/assets/art/<id>.jpg
(JPEG chất lượng 85), thêm id vào ART_IDS trong public/index.html, thêm một mục vào
public/assets/provenance.yaml (origin: ai, tool: "ChatGPT image generation, on the owner's account", date,
ships: true). Xoá incoming-art/ khi xong. Chụp màn hình lá bài trên tay và khi mở xem lớn, cả máy tính
(1280x720) và điện thoại (?phone=1, 852x393). Mở pull request vào main theo mẫu, nhờ Claude duyệt.
```

### 3. Việc giao diện nhỏ
```
Đọc AGENTS.md trước. <mô tả việc giao diện>. Giữ nguyên luật chơi và chỉ số (vùng của Claude). Mọi chữ hiện
ra phải song ngữ tr('…', "…"). Chạy tests/monkey.py trên điện thoại và máy tính, kèm ảnh chụp trước/sau
trong pull request.
```
