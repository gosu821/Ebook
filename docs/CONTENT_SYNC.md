# Đồng bộ giữa chat Claude và app

Hai repo:

- `gosu821/Ebook` (public): code app và `content/` (bài học, ghi chú Babypips, thuật ngữ).
  App tải nội dung mới từ `main` mà không cần cài lại.
- `gosu821/ebook-progress` (private): `progress.json` – tiến độ, câu trả lời quiz, chữ đánh dấu.
  App đọc/ghi qua GitHub token; chat đọc/ghi bằng `tools/progress_tool.py`.

## Đầu mỗi buổi chat (Claude làm)

1. Gắn repo `gosu821/ebook-progress` (add_repo) và `gosu821/Ebook` nếu chưa có, clone/pull.
2. `python3 tools/progress_tool.py ../ebook-progress/progress.json show` để xem bài đã xong,
   câu trả lời quiz, mốc, rồi dựa vào đó tiếp tục bài kế tiếp (bài có chấm đỏ trong app).
3. Câu trả lời quiz mới trong app: chấm, sửa chỗ hiểu sai.

## Khi học xong trong chat

- Đánh dấu tiến độ: `progress_tool.py <file> done lesson:<id>` / `done task:<lesson>/<task>` /
  `set quiz:<lesson>/<quiz> "câu trả lời"`, commit và push `ebook-progress`.
- Bài hoặc ghi chú mới: thêm file JSON vào `content/lessons` hoặc `content/notes`
  (ghi chú Babypips có `"source": {"level": "<cấp>", "url": "<link bài gốc>"}`),
  thêm id vào `roadmap.json` nếu là bài lộ trình, chạy `tools/build_manifest.py` và
  `tools/validate_content.py`, rồi push `main`. App nhận ở lần cập nhật nội dung kế tiếp.

## Mentor AI (chưa làm – chờ có API key)

Đã chọn đồng bộ hai chiều qua `ebook-progress`: `mentor/notes.md` (chat → app, ngữ cảnh cho mentor)
và lịch sử hỏi mentor (app → chat).
