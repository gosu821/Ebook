# Thiết kế: App học Trading Vàng (Ebook) – bản 1

Ngày: 2026-12-09 · Người dùng: Lê Thị Lương · Repo: `gosu821/Ebook` (công khai)

## 1. Mục đích và lý do

Người dùng đang tự học giao dịch vàng (XAU/USD) từ con số 0 theo lộ trình 10 tuần, với Claude làm mentor qua chat. Lộ trình và ghi chú bài Babypips hiện nằm trong một tài liệu Claude ("Lộ trình Tự học Trading Vàng – 10 tuần"). Người dùng muốn **tự học trên điện thoại Android** thay vì chỉ học qua chat: đọc bài, làm quiz, đánh dấu tiến độ, và hỏi mentor AI ngay trong app. Những gì học thêm trong chat với Claude phải **tự xuất hiện trong app** mà không cần cài lại APK.

Người dùng: một người, không phải lập trình viên, học mỗi tối 19h30–22h30, dùng điện thoại Android, đã quen tải APK từ GitHub Actions/Releases (dự án NaviMusic).

## 2. Mục tiêu

1. Đọc toàn bộ lộ trình 10 tuần và ghi chú Babypips, cập nhật đến bài hiện tại.
2. Mỗi bài hiển thị theo khung: giải thích đơn giản · tại sao · ví dụ với vàng · việc làm (checklist) · quiz tự kiểm tra (đáp án ẩn, bấm mới hiện).
3. Đánh dấu tiến độ: tích việc đã làm, ghi lại câu trả lời quiz của mình, đánh dấu bài đã xong, xem mốc của từng giai đoạn.
4. Nội dung mới (bài, ghi chú, thuật ngữ) tải về qua mạng khi mở app, không cần APK mới; học offline được.
5. Mentor AI:
   - Trong app, qua bất kỳ nhà cung cấp nào người dùng tự thêm key (Claude, Gemini, DeepSeek, OpenRouter…), có chọn model và công tắc "thinking".
   - Khi chưa có key: nút "Hỏi qua app Claude/Gemini" chia sẻ sẵn ngữ cảnh sang app chính thức (dùng gói Claude Pro hoặc Gemini công ty).
6. App tự báo khi có APK mới và cài bằng một lần bấm.
7. Giao diện phong cách Nothing theo ảnh mẫu "SYSTEM / NOTHING ICONPACK".

## 3. Không làm ở bản 1 (non-goals)

- Nhật ký lệnh giao dịch (trade journal) và thông báo theo giờ / nhắc giờ học. Sẽ thêm ở bản sau; cấu trúc code chừa chỗ (xem §9).
- Kết nối sàn giao dịch, lấy giá vàng thời gian thực, biểu đồ.
- iOS.
- Nhúng trang claude.ai / gemini.google.com vào WebView.

## 4. Điều cấm (anti-goals)

- **Không** đưa tín hiệu mua/bán hay lời khuyên đầu tư. Mentor chỉ giảng bài, chấm quiz, chấm kế hoạch lệnh theo đúng quy tắc của lộ trình. System prompt của mentor phải nói rõ điều này.
- **Không** ghi cứng bất kỳ key AI nào vào APK hay repo (repo công khai). Key chỉ do người dùng nhập trong Cài đặt, lưu mã hóa trên máy.
- **Không** để app mất nội dung khi offline hoặc khi tải nội dung lỗi: luôn còn bản đã lưu hoặc bản kèm trong APK.
- **Không** làm mất tiến độ của người dùng khi nội dung cập nhật (đổi chữ, thêm bài, sửa quiz).

## 5. Ràng buộc

- Android, Kotlin, Jetpack Compose. minSdk 26 (Android 8.0) trở lên.
- Build APK bằng GitHub Actions trên repo công khai `gosu821/Ebook`; phát hành qua GitHub Releases (APK ký bằng một keystore lưu trong GitHub Secrets, để bản sau cài đè được bản trước).
- Repo công khai. App đọc nội dung và Releases **không cần đăng nhập hay token GitHub**. Vì repo công khai, tuyệt đối không commit key, keystore hay dữ liệu cá nhân nào vào repo.
- Ngôn ngữ giao diện: tiếng Việt.
- Bash trong phiên làm việc của Claude không có mạng để cài gói; mọi thứ build/test chạy trên GitHub Actions.

## 6. Các hướng đã cân nhắc (Approaches)

| Hướng | Ưu | Nhược | Kết quả |
| --- | --- | --- | --- |
| **1. Android gốc (Kotlin + Compose)** | Vẽ giao diện chấm bi chính xác, mượt, chia sẻ sang app khác dễ, quen quy trình APK | Code thay đổi cần APK mới | **Chọn.** Nhược điểm được khắc phục bằng tải nội dung qua mạng (§7.3) và tự kiểm tra bản mới (§7.6) |
| 2. Web bọc Capacitor | Cập nhật giao diện không cần APK | Cảm giác kém "app thật", gọi API một số nhà cung cấp dễ bị chặn CORS | Bỏ |
| 3. Flutter | Chạy cả iOS | Người dùng chỉ dùng Android; nặng hơn | Bỏ |

Về AI, đã cân nhắc: chỉ Claude API (bỏ vì không có mức miễn phí lâu dài; người dùng có gói Pro, không có tín dụng API), chỉ Gemini (bỏ vì tài khoản công việc bị chặn AI Studio), nhúng claude.ai vào WebView (bỏ vì đăng nhập Google bị chặn trong WebView, dễ lỗi, không đưa được ngữ cảnh bài). **Chọn:** lớp "AI provider" chung cho mọi nhà cung cấp + nút chia sẻ sang app chính thức. Người dùng đề xuất hướng provider chung.

## 7. Thiết kế

### 7.1 Màn hình

Thanh điều hướng dưới cùng, 4 mục:

1. **HÔM NAY** – bài đang học, việc cần làm tối nay, tiến độ tuần (thanh chấm), nút "Hỏi mentor".
2. **LỘ TRÌNH** – danh sách tuần → bài. Mỗi bài có trạng thái: chưa học / đang học (chấm đỏ) / xong. Mở bài: 5 khối của khung bài, checklist tích được, ô nhập câu trả lời quiz, nút "Xem đáp án", nút "Hỏi mentor về bài này". Cuối mỗi giai đoạn: các mốc (milestone) để tích.
3. **GHI CHÚ** – ghi chú Babypips theo bài (cùng khung: ý chính, ví dụ, áp dụng cho vàng, tự kiểm tra) + **Bảng thuật ngữ** có ô tìm kiếm.
4. **MENTOR** – khung chat với AI. Trên cùng: chọn provider + model, công tắc THINKING. Mỗi cuộc chat tự gắn ngữ cảnh (xem §7.5). Nút "Mở trong app Claude/Gemini".

**CÀI ĐẶT** (biểu tượng góc trên): danh sách AI provider, nút "Cập nhật nội dung ngay", phiên bản nội dung và app, kiểm tra bản mới.

Lần mở đầu tiên: màn hình chào ngắn 2 bước (thêm AI key – có thể bỏ qua, bắt đầu học).

### 7.2 Giao diện Nothing (theo ảnh mẫu)

- Nền đen `#000000`, chữ trắng `#FFFFFF`, chữ phụ xám `#8A8A8A`. **Một** màu nhấn: đỏ Nothing `#D71921`, chỉ dùng cho trạng thái (bài đang học, quiz sai, lỗi). Không dùng màu khác.
- Tiêu đề lớn: font chấm bi, viết HOA (như "SYSTEM"). Dùng font mã nguồn mở **Doto** (Google Fonts, giấy phép OFL), kèm trong app.
- Nhãn phụ: chữ nhỏ viết hoa, giãn chữ rộng, font đơn cách (như "NOTHING ICONPACK"). Đề xuất Space Mono (OFL).
- Nội dung bài (tiếng Việt có dấu): một font sans dễ đọc hỗ trợ đầy đủ tiếng Việt (ví dụ Inter hoặc font hệ thống). Font chấm bi **không** dùng cho đoạn văn dài.
- Đường phân cách: dải chấm (dot-grid) như dải dưới tiêu đề ảnh mẫu.
- Biểu tượng: nét chấm bi, viền tròn chấm như ảnh mẫu, vẽ bằng Compose Canvas hoặc vector.
- Thẻ: viền mảnh trắng/xám, góc bo nhỏ, không đổ bóng.
- Thanh tiến độ: hàng chấm tròn, chấm đầy = xong.
- Chỉ có giao diện tối ở bản 1.

### 7.3 Nội dung và cập nhật qua mạng

**Nguồn sự thật:** thư mục `content/` trong repo. Claude cập nhật thư mục này (cùng lúc với tài liệu Claude) mỗi khi học thêm trong chat.

```
content/
  manifest.json          # contentVersion (số nguyên tăng dần), updatedAt, danh sách file + sha256
  roadmap.json           # giai đoạn, tuần, bài (id, tiêu đề, thứ tự), mốc
  lessons/<id>.json      # 1 file mỗi bài lộ trình
  notes/<id>.json        # 1 file mỗi bài ghi chú Babypips
  glossary.json          # thuật ngữ: term, meaning, source
  mentor/system_prompt.md
```

Khung một bài (`lessons/*.json`, `notes/*.json`): `id` (ổn định, không bao giờ đổi, ví dụ `w2-l2.5`), `title`, `blocks[]` (mỗi block: `type` ∈ {explain, why, example, apply_gold, tasks, table, formula, text}, nội dung Markdown), `tasks[]` (mỗi task có `id` ổn định), `quiz[]` (mỗi câu: `id` ổn định, `question`, `answer` Markdown). Chi tiết schema để người build định nghĩa, nhưng các `id` phải ổn định vì tiến độ gắn với id.

**Cách app cập nhật:**
1. APK kèm sẵn một bản `content/` (bản build lúc phát hành).
2. Khi mở app (và khi bấm "Cập nhật nội dung ngay"), nếu có mạng: tải `manifest.json` từ `https://raw.githubusercontent.com/gosu821/ebook/main/content/manifest.json` (không cần token). Nếu `contentVersion` lớn hơn bản đang có: tải các file đổi (so sha256), kiểm tra hợp lệ, rồi mới thay bản đang dùng (thay cả gói một lúc; lỗi giữa chừng thì giữ bản cũ).
3. Hiển thị "Có X bài mới" trên màn HÔM NAY.
4. Không có mạng / lỗi: dùng bản đã lưu, hoặc bản trong APK. Hiện lỗi nhẹ trong Cài đặt, không chặn việc học.

### 7.4 Tiến độ (lưu trên máy)

Lưu cục bộ (Room hoặc DataStore): task đã tích (theo task id), câu trả lời quiz người dùng gõ + đã mở đáp án chưa (theo quiz id), bài đã xong, mốc đã tích, bài đang học hiện tại. Khi nội dung cập nhật: id còn thì giữ tiến độ; id bị xóa thì bỏ qua, không lỗi. Nút "Xuất tiến độ" (chia sẻ dạng văn bản) để gửi cho Claude khi cần.

### 7.5 Mentor AI

**Provider:** người dùng thêm nhiều provider, mỗi cái: tên hiển thị, kiểu (`openai_compatible` hoặc `anthropic`), base URL, API key (mã hóa bằng Android Keystore / EncryptedSharedPreferences), danh sách model (gõ tay; nếu provider hỗ trợ thì có nút tải danh sách model). Có mẫu điền sẵn: Claude (Anthropic), Gemini (cổng OpenAI-compatible của Google), DeepSeek, OpenRouter.

**Thinking:** công tắc chung, mỗi kiểu provider tự chuyển:
- `anthropic`: bật extended thinking với ngân sách token mặc định.
- `openai_compatible`: gửi tham số mức suy luận nếu provider hỗ trợ; với DeepSeek thì đổi sang model suy luận (cấu hình theo provider: "model khi bật thinking").
Nếu provider không hỗ trợ: tắt công tắc và ghi chú lý do.

**Ngữ cảnh gửi kèm mỗi cuộc chat:** system prompt (`content/mentor/system_prompt.md`: vai trò mentor, quy tắc của lộ trình, cấm tín hiệu mua/bán, trả lời tiếng Việt ngắn gọn) + bài đang mở hoặc bài hiện tại + câu trả lời quiz của người dùng và đáp án + thuật ngữ liên quan. Giữ ngắn để tiết kiệm lượt dùng.

**Lịch sử chat:** lưu trên máy, mỗi bài một luồng; có nút xóa.

**Chia sẻ sang app chính thức:** nút "Hỏi qua app Claude/Gemini" soạn cùng ngữ cảnh trên thành văn bản và mở bảng chia sẻ Android (`ACTION_SEND`), người dùng chọn Claude hoặc Gemini. Không cần key nào.

**Lỗi:** sai key, hết hạn mức, mất mạng → báo rõ bằng tiếng Việt, gợi ý dùng nút chia sẻ.

### 7.6 Tự cập nhật APK

Khi mở app (tối đa 1 lần/ngày) và khi bấm trong Cài đặt: gọi Releases API công khai của repo (`/repos/gosu821/ebook/releases/latest`, không token; giới hạn 60 lượt/giờ là đủ), so `versionCode`/tag với bản đang cài. Có bản mới: hiện thẻ "Có bản cập nhật vX", bấm để tải APK và mở trình cài (quyền `REQUEST_INSTALL_PACKAGES`, FileProvider).

### 7.7 Quy trình đồng bộ từ chat Claude sang app

Mỗi khi học thêm trong chat (bài mới, ghi chú Babypips, sửa đáp án, thuật ngữ mới), Claude: (1) cập nhật tài liệu Claude như hiện nay, (2) cập nhật file tương ứng trong `content/`, tăng `contentVersion`, commit và push lên `main`. Lần mở app sau, nội dung mới tự về. Điều kiện: phiên chat đó có kết nối GitHub với repo này. Một script kiểm tra (`content/` hợp lệ theo schema, id không trùng, sha256 khớp manifest) chạy trong GitHub Actions ở mỗi lần push.

### 7.8 Đồng bộ tiến độ hai chiều (app ↔ chat)

Người dùng chọn hướng A (2026-12-09): tiến độ nằm trong repo **riêng tư** `gosu821/ebook-progress`, file `progress.json`.

- **Định dạng:** nhật ký từng mục, mỗi mục có giá trị và thời điểm sửa (ms), xóa thì để dấu xóa (tombstone) chứ không bỏ mục:
  `{"schema":1,"entries":{"<key>":{"v":"<giá trị>","t":<ms>,"d":<true nếu đã bỏ>}}}`.
  Key: `task:<lessonId>/<taskId>`, `quiz:<lessonId>/<quizId>` (v = câu trả lời), `reveal:<lessonId>/<quizId>`, `lesson:<lessonId>`, `milestone:<id>`, `pin` (v = lessonId). Mục dạng "đã làm" có v = "1".
- **Gộp:** từng key, bản có `t` lớn hơn thắng; bằng nhau thì bản trên GitHub thắng. Không bao giờ mất mục chỉ vì một bên chưa có.
- **App:** cần GitHub token *fine-grained* chỉ cho repo `ebook-progress`, quyền *Contents: Read and write*, dán trong Cài đặt (mã hóa trên máy). Đồng bộ khi mở app, sau khi có thay đổi (gom lại ~10 giây), và khi bấm "Đồng bộ ngay". Dùng GitHub Contents API: GET lấy file + sha, gộp, PUT kèm sha; bị từ chối vì file đã đổi (409/422) thì tải lại, gộp, thử lại 1 lần. Không mạng/không token: vẫn học bình thường, lưu trên máy, đồng bộ lần sau. Sai token: báo rõ trong Cài đặt.
- **Chat:** Claude đọc/ghi cùng file qua git bằng `tools/progress_tool.py` (cùng định dạng, cùng luật gộp), ví dụ ghi câu trả lời quiz người dùng nói trong chat, đánh dấu bài đã học. Quy trình ghi trong `docs/PROGRESS_SYNC.md`.
- Dữ liệu tiến độ không bao giờ nằm trong repo công khai `Ebook`.

## 8. Những gì người dùng đã quyết

- Mục đích: tự học trên app thay vì chỉ trong chat; nhật ký lệnh và thông báo theo giờ để sau.
- Giao diện theo ảnh mẫu Nothing.
- AI: lớp provider chung cho nhiều nhà cung cấp (Claude, Gemini, DeepSeek…), có chọn model và thinking; nút chia sẻ sang app Claude/Gemini khi chưa có key. Không nhúng claude.ai.
- Android gốc, APK build trên GitHub.
- Repo công khai; app đọc nội dung và kiểm tra bản mới không cần token GitHub (người dùng đổi ý từ token riêng sang công khai để dễ kết nối).
- Việc học trong chat Claude tự cập nhật lên app.
- Tiến độ đồng bộ hai chiều qua repo riêng tư `gosu821/ebook-progress` (hướng A), người dùng đã tạo repo.
- Nội dung bản đầu: cập nhật đến thời điểm hiện tại (lộ trình 10 tuần + ghi chú Babypips Preschool bài 1–7 + bảng thuật ngữ).

## 9. Các quyết định Claude tự chọn (người dùng kiểm tra lại)

- Tên app hiển thị **"XAU EBOOK"**, package `com.gosu821.ebook`.
- "Bài đang học" = bài đầu tiên chưa xong theo thứ tự lộ trình; người dùng có thể ghim bài khác.
- Font Doto có thể thiếu dấu tiếng Việt: chỉ dùng Doto cho nhãn không dấu (TRADING, XAU/USD, số, tuần); tiêu đề có dấu dùng Space Mono viết hoa.
- Ký APK: người build tạo keystore và lưu vào GitHub Secrets (repo công khai nên keystore không bao giờ được commit; nếu phiên không đặt được Secrets thì đưa người dùng hướng dẫn từng bước).
- Tải APK từ `browser_download_url` của asset trong Release công khai.
- Mentor mặc định trả lời tiếng Việt, ngắn, kết thúc bằng 1 câu hỏi kiểm tra.

## 10. Để người build quyết

- Cấu trúc module/package, thư viện HTTP (OkHttp/Ktor), JSON (kotlinx.serialization), Room hay DataStore.
- Chi tiết schema JSON, miễn giữ id ổn định và các loại block ở §7.3.
- Cách vẽ biểu tượng chấm bi; kích thước chữ cụ thể.
- Chừa chỗ cho tính năng sau: một mục điều hướng "NHẬT KÝ" ẩn, và một lớp lập lịch thông báo (WorkManager) chưa dùng — chỉ cần cấu trúc không cản trở việc thêm, không cần code sẵn.
- Test: unit test cho phân tích nội dung, so sánh phiên bản, giữ tiến độ khi id đổi, chuyển đổi request theo từng kiểu provider và công tắc thinking, soạn văn bản chia sẻ.
