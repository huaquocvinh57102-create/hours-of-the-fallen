# Đưa game lên Google Play và App Store

| | Android | iOS |
|---|---|---|
| Mã nguồn | `native/android` (Java) | `app/` (Capacitor, bọc bản web) |
| ID | `com.huaquocvinh.hoursofthefallen` | `com.huaquocvinh.hoursofthefallen` |
| Phiên bản | 1.0.0 (versionCode 4) | 1.0.0 (số build do CI tự tăng) |
| Nội dung store | `store/play/` | `store/ios/` |

Repo này công khai: **không commit** khoá `.jks`, `.p8`, file JSON của Google, Key ID hay Issuer ID.

## Quyết trước khi nộp

1. **Phát hành ở Việt Nam.** Apple yêu cầu game phải có giấy phép mới được có mặt trên App Store Việt Nam, theo
   [thông báo của Apple](https://developer.apple.com/news/?id=06h4gf33). Nghị định 147/2024 áp dụng cho cả Google Play;
   game này có máy chủ và người chơi đấu với nhau nên có thể thuộc nhóm G1, và nghị định còn hạn chế game có hình lá bài. Cần hỏi
   người rành luật. Chưa có giấy phép thì bỏ chọn Việt Nam trong danh sách quốc gia.
2. **Tài khoản đứng tên.** Tên tài khoản hiện công khai trên store. Trên Play, tài khoản cá nhân mở sau 13/11/2023 phải cho
   [ít nhất 12 người thử liên tục 14 ngày](https://support.google.com/googleplay/android-developer/answer/14151465) rồi mới xin phát hành công khai được.
3. **Quyền thương mại của nhạc và giọng AI.** Nhạc làm bằng Suno, âm thanh, giọng và một số tranh bằng ElevenLabs
   (`public/assets/provenance.yaml`). Kiểm tra gói đã dùng lúc tạo có cho dùng thương mại không.

## Android

### Build

Cần JDK 17 trở lên, Android SDK 36, Node và Gradle 8.14.3. Bản nộp phải được ký, nên cần `native/android/keystore.properties`:

```properties
storeFile=D:/duong-dan/hotf-upload.jks
storePassword=...
keyAlias=hotf-upload
keyPassword=...
```

```bash
gradle -p native/android bundleRelease
# native/android/app/build/outputs/bundle/release/app-release.aab
```

Mỗi lần nộp phải tăng `versionCode` trong `native/android/app/build.gradle`.

### Lần đầu trên Play Console

1. Tạo app: tên `Hours of the Fallen`, loại **Game**, **Miễn phí**, ngôn ngữ mặc định tiếng Anh (Mỹ). Giữ Play App Signing bật.
2. Tải `app-release.aab` bằng tay lên **Internal testing**. Package name được ghi nhận từ lần tải này, sau đó API mới dùng được.
3. Users and permissions: mời email của service account, cấp quyền phát hành lên kênh thử và quyền sửa trang store cho riêng app này.
4. `node store/deploy.mjs play check`, rồi `node store/deploy.mjs play listing`.
5. Điền App content theo bảng dưới, chuyển sang Closed testing, rồi xin phát hành công khai.

| Mục | Trả lời |
|---|---|
| Privacy policy | `https://hours-of-the-fallen.onrender.com/privacy.html` |
| Ads · In-app purchases | Không · Không |
| App access | Dùng được hết, không cần đăng nhập |
| Category | Game › Card |
| Target audience | 13 tuổi trở lên, không chọn nhóm trẻ em |
| Content rating (IARC) | Game. Bạo lực giả tưởng nhẹ, có gươm, tranh không có máu. Chủ đề quỷ và ma thuật, có nhắc xác chết, mồ mả. Có nhắc tới rượu. Người chơi có tương tác (thấy biệt danh của nhau, không có chat, chỉ có 8 câu soạn sẵn). Không cờ bạc |
| Data safety | Có xử lý **tên** (biệt danh tự gõ, không bắt buộc) và **nước đi trong ván**, chỉ khi chơi online, chỉ trong bộ nhớ (ephemeral), để app hoạt động. Không chia sẻ. Có mã hoá khi truyền. Không có tài khoản |

Các lần sau: `node store/deploy.mjs play upload alpha` tạo bản **nháp**; mở Play Console xem lại rồi bấm phát hành.

## iOS

`.github/workflows/ios.yml` build và gửi lên TestFlight, không cần máy Mac.

1. App Store Connect › Apps › **+**: nền tảng iOS, tên `Hours of the Fallen`, ngôn ngữ chính tiếng Anh (Mỹ), bundle ID như trên,
   SKU `hours-of-the-fallen`. Chưa thấy bundle ID thì đăng ký ở developer.apple.com › Identifiers (không cần capability nào).
2. GitHub › Settings › Secrets and variables › Actions, thêm bốn secret: `APPLE_TEAM_ID`, `ASC_KEY_ID`, `ASC_ISSUER_ID`,
   `ASC_KEY_P8` (toàn bộ nội dung file `.p8`). Khoá cần quyền Admin để CI tự tạo chứng chỉ.
   Ai có quyền ghi vào repo đều dùng được khoá này, và khoá mở được **mọi** app của tài khoản Apple đó. Nếu khoá không thuộc
   chủ repo thì đừng thêm secret; build, ký và gửi TestFlight từ một máy Mac riêng thay cho bước 2 và 3.
3. Actions › **iOS app (TestFlight)** › Run workflow. Bản build hiện trong TestFlight sau khi Apple xử lý xong.
4. **Thử trên iPhone thật qua TestFlight**: ván hướng dẫn, một ván với máy, một ván online, tắt tiếng, khoá rồi mở máy.
5. `node store/deploy.mjs ios check`, rồi `node store/deploy.mjs ios listing`.
6. Kéo ảnh trong `store/ios/screenshots/` vào ô iPhone 6.9" và iPad 13", điền bảng dưới, chọn build, bấm **Submit for Review**.

| Mục | Trả lời |
|---|---|
| Category | Games › Card; phụ: Strategy |
| Giá | Miễn phí |
| App Privacy | **Data Not Collected** (biệt danh và nước đi chỉ ở trong bộ nhớ khi ván đang chạy). Nhớ bấm **Publish** |
| Age rating | Mức ít/nhẹ: bạo lực giả tưởng, kinh dị, rượu (Zagan biến máu thành rượu), vũ khí (gươm). Còn lại: không. Apple tính ra 12+ |
| Export compliance | Đã khai trong app: chỉ dùng mã hoá chuẩn (HTTPS) |
| Support URL | `https://alexandervandorthetoilet.itch.io/hours-of-the-fallen`. Trang này phải có cách liên hệ |
| App Review | `store/ios/review-notes.txt`, kèm tên, số điện thoại, email người liên hệ |

## Khoá API

`store/deploy.mjs` đọc file mà biến `HOTF_STORE_ENV` trỏ tới, mặc định `../secrets/store.env` (nằm ngoài repo):

```properties
PLAY_KEY=duong-dan/service-account.json
ASC_KEY=duong-dan/AuthKey_XXXX.p8
ASC_KEY_ID=...
ASC_ISSUER_ID=...
```

`node store/deploy.mjs lint` kiểm tra độ dài chữ và cỡ ảnh, không cần mạng.

## Ảnh

- `play/images/`: chụp từ điện thoại thật, cắt còn 720×1440. Ảnh bìa dựng từ `feature-graphic.html`.
- Ảnh có chữ `promo` trong tên: ảnh giới thiệu có tiêu đề, dựng từ `promo.html` với cảnh chụp trong game, xếp trước các ảnh khác trên store.
- `ios/screenshots/`: chụp gói web của app (`app/www`) trong Chromium ở cỡ iPhone 6.9" và iPad 13". Nên thay bằng ảnh chụp từ TestFlight.
