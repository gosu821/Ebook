# Trợ lý nổi (v0.5.0) – kế hoạch

**Goal:** Bong bóng mentor nổi trên TradingView: tự hướng dẫn từng bước theo bài đang học, gợi ý câu hỏi theo ngữ cảnh, quiz ôn, checklist + tính khối lượng, và vẽ vạch Entry/SL/TP từ số người dùng nhập.

**Architecture:** Logic thuần (Kotlin, unit test) tách khỏi phần Android:
- `guide/` – Guide model (content/guides/*.json, OTA như bài học), GuideEngine (guide của bài hiện tại, bước kế tiếp, tìm nút đích theo text).
- `trade/PositionPlanner` – ounce/lot theo rủi ro %, R:R, cảnh báo checklist. XAUUSD: 1 ounce đi 1 USD = 1 USD; 1 lot MT5 = 100 ounce.
- `overlay/PriceAxis` – đọc số trên trục giá (OCR ML Kit, trên máy) → hàm giá→y (hồi quy tuyến tính, loại điểm lệch).
- `assist/ScreenContext` – mã (XAUUSD), khung giờ, danh sách node chữ + vị trí từ AccessibilityService.
- Android: `TvAccessibilityService` (chỉ package TradingView, có quyền chụp màn hình API 30+), `BubbleService` (foreground, WindowManager overlay, Compose), lớp vẽ viền nút + vạch giá (không chạm được).

**Không làm:** dự đoán giá / tín hiệu mua bán; AI nhìn biểu đồ (chờ API key); nhật ký lệnh tự động.

## Global Constraints
- minSdk 26; chụp màn hình qua trợ năng cần API 30+ (dưới đó: vạch giá tắt, phần còn lại vẫn chạy).
- Trợ năng chỉ nghe `com.tradingview.tradingviewapp`.
- Mặc định vốn demo 1.000 USD, rủi ro 1%, R:R tối thiểu 1:1,5 (theo bài 2.5–2.6, 7.1).
- Guide lỗi/thiếu nút: vẫn hiện chữ hướng dẫn, chỉ không có viền.

## Review Focus
1. Không tìm thấy nút đích (TradingView đổi giao diện/ngôn ngữ) → chỉ hiện chữ, không crash.
2. OCR đọc nhầm số trên chart/nhãn của chính overlay → loại điểm ngoài cột phải và điểm lệch hồi quy; nhãn overlay đặt bên trái.
3. SL sai phía (mua mà SL trên giá vào) → báo lỗi, không tính khối lượng.
4. Khối lượng < 0.01 lot / 1 ounce tối thiểu → cảnh báo rủi ro vượt %.
5. Quyền bị tắt giữa chừng (overlay/trợ năng) → service tự dừng, Cài đặt hiện trạng thái.

## Tasks
1. Content guides + validator + parser (`ContentSet.guides`). Test: seed load, validator.
2. GuideEngine + ScreenContext parsing + Suggestions. Tests.
3. PositionPlanner. Tests.
4. PriceAxis fit. Tests.
5. Android: accessibility service, bubble service, overlays, settings section, deep link to Mentor with prefilled question. CI build.
6. Version 0.5.0, release notes, Release workflow.
