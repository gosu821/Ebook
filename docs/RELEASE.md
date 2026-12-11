# Phát hành bản có chữ ký (release)

Bản release được ký bằng một keystore riêng. App tự cập nhật (OTA) từ GitHub Releases của repo này,
nên mọi bản sau phải ký cùng keystore đó.

## Một lần duy nhất: thêm 2 secret

github.com/gosu821/Ebook → Settings → Secrets and variables → Actions → New repository secret

| Name | Giá trị |
|---|---|
| `KEYSTORE_PASSWORD` | mật khẩu keystore |
| `KEYSTORE_BASE64` | file `xau-ebook-release.jks` mã hóa base64, một dòng |

Keystore và mật khẩu **không bao giờ** nằm trong repo. Bản sao giữ ở nơi an toàn của chủ app.

## Mỗi lần ra bản mới

1. Tăng `versionCode` và `versionName` trong `app/build.gradle.kts`, sửa `docs/release-notes.md`.
2. Merge vào `main`. **Xong.** Workflow **Release** tự chạy khi `app/build.gradle.kts` trên `main`
   đổi, và chỉ phát hành nếu chưa có release `v<versionName>`. Sửa nội dung bài học (`content/`)
   không cần bản mới: app tự tải qua OTA nội dung.
3. Workflow chạy test, build APK đã ký, tạo GitHub Release `v<versionName>` kèm file `.apk`.
4. Trong app: Cài đặt → Cập nhật ứng dụng → Kiểm tra bản mới → Tải & cài.

Chạy tay vẫn được: Actions → **Release** → **Run workflow**, hoặc đẩy tag `v<versionName>`.
Nếu quên tăng `versionName`, workflow bỏ qua (không ghi đè bản đã phát hành).

## Lần đầu chuyển từ bản debug

Bản debug ký bằng khóa khác, nên phải **gỡ bản debug** rồi cài bản release một lần.
Tiến độ, quiz, chữ đánh dấu nằm trên GitHub (`ebook-progress`) nên không mất; chỉ cần dán lại
GitHub token và API key AI trong Cài đặt.
