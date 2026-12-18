# Cô gái quỷ khi được tự do · Bản Codex

Mở [demon-girl-codex.blend](demon-girl-codex.blend) trong Blender 4.3.2. Nhấn **Space** để xem cô ấy thở, nghiêng người và chớp mắt. Tệp mở ở chế độ Solid với màu đỉnh và viền mực. Để chỉnh tư thế, bật Overlays và hiện bộ xương `Freed` trong Outliner. Có thể tạm ẩn các vật thể có tên bắt đầu bằng `Ink ·` để sửa lưới bên trong.

[GLB](../../public/assets/character/demon-girl/demon-girl-codex.glb) · [Khuôn mặt](../../docs/review/demon-girl-3d-codex/face.png) · [Video xoay 360°](../../docs/review/demon-girl-3d-codex/turntable.mp4)

| Trước | Ba phần tư | Nghiêng | Sau |
| --- | --- | --- | --- |
| ![Trước](../../docs/review/demon-girl-3d-codex/front.png) | ![Ba phần tư](../../docs/review/demon-girl-3d-codex/three-quarter.png) | ![Nghiêng](../../docs/review/demon-girl-3d-codex/side.png) | ![Sau](../../docs/review/demon-girl-3d-codex/back.png) |

## Dựng lại

Chạy từ thư mục gốc của kho mã. Dùng Blender 4.3.2 có sẵn trình xuất glTF và Cycles. FFmpeg có libx264 dùng để ghép video. Các tập lệnh chạy cục bộ, không cần tải mô hình, dịch vụ hoặc tài khoản.

```sh
blender -b --factory-startup --python-exit-code 1 -P art-src/demon-girl-3d-codex/build.py
blender -b --factory-startup --python-exit-code 1 -P art-src/demon-girl-3d-codex/verify.py
blender -b --factory-startup --python-exit-code 1 -P art-src/demon-girl-3d-codex/render.py
```

- `build.py` ghi lại tệp Blender và GLB. Thêm `-- --draft work/draft` để chỉ dựng ảnh nháp vào thư mục riêng.
- `verify.py` mở lại cảnh, kiểm tra lưới và trọng số, đọc cấu trúc GLB rồi nhập GLB vào một cảnh mới để thử chuyển động, chớp mắt và hai đầu vòng lặp.
- `render.py` dựng ảnh từ tệp Blender đã lưu. Thêm `-- --stills-only` hoặc `-- --movie-only` để chọn một phần. Video dùng khung 1–144 ở 24 hình/giây. Khung 145 lặp lại tư thế đầu.

## Cách dựng và giới hạn

Bốn ảnh trong [ref](ref/) lấy từ `public/assets/character/demon-girl/` ở nhánh `art/demon-girl-2d`, bản `2c15e5fd0a0113c4f0ab824ad9258ef35c7ac5cc`. [Bản xoay 2D](ref/turnaround-freed.png) cho các mốc chiều cao. Hai ảnh đầu cho đường nét khuôn mặt. Mỗi điểm ảnh trên bản xoay tương ứng 1,75 mm. Nốt ruồi nằm ở phía +X của nhân vật, ngay dưới mắt trái.

| Tệp | Thành phần |
| --- | --- |
| `mesh.py` | Nối các vòng đỉnh, tạo màu theo từng mặt và lớp viền nở ra ngoài với hướng mặt đảo ngược. |
| `portrait.py` | Dựng đầu từ mặt cắt, uốn các nét mắt theo má và tạo khóa hình dạng `Blink`. |
| `hair.py` | Tạo các lọn tóc theo đường cong, hai sừng dài ngắn khác nhau và chìa khóa có hai lỗ xuyên. |
| `costume.py` | Dựng thân áo, tay phồng, chân váy xếp ly, vạch giờ, tay chân và giày. |
| `rig.py` | Gắn 21 xương, tự tính trọng số theo từng vùng và khoảng chuyển tiếp giữa các khớp, tạo chuyển động `Idle` dài 6 giây. |

GLB có 15.318 tam giác màu và 14.436 tam giác viền. Màu sáng tối được tô sẵn. Trình xem nên hỗ trợ `KHR_materials_unlit` và giữ chế độ vẽ một mặt của lớp viền. Toàn bộ màu nằm trên lưới, không có ảnh kết cấu.

Bản này phục vụ so sánh ở tư thế chữ A và chuyển động nhẹ. Tóc nhìn từ sau còn thành mảng, nét cằm và mũi giày còn góc cạnh hơn tranh. Mắt và nét mặt là các lớp lưới mỏng. Các ngón dùng chung xương bàn tay. Váy đi theo hông, chưa có mô phỏng vải hoặc va chạm để dùng cho động tác đi, ngồi hay chia bài.
