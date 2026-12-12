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

## Mentor AI: trí nhớ hai chiều (đã làm, bản 0.7.0)

Mentor trong app luôn thấy **Lộ trình** (bài nào xong ✓, bài đang học ▶) và danh sách **Ghi chú** Babypips,
cộng ghi chú Claude để lại. Hai file trong `ebook-progress`, mỗi file chỉ một bên ghi nên không đụng nhau:

| File | Ai ghi | Ai đọc | Nội dung |
|---|---|---|---|
| `mentor/notes.md` | chat Claude | mentor trong app | điểm yếu, điều cần nhắc, kế hoạch buổi tới (tối đa ~3000 ký tự) |
| `mentor/log.md` | app | chat Claude | các câu hỏi/đáp gần nhất với mentor, theo bài |

App đọc `notes.md` mỗi lần mở app và ghi `log.md` sau mỗi câu trả lời của mentor (chỉ khi nội dung đổi).

### Đầu buổi chat (Claude)
Đọc `mentor/log.md` xem bạn đã hỏi mentor gì, chỗ nào mentor trả lời sai thì sửa.

### Cuối buổi chat (Claude)
Ghi `mentor/notes.md` (ghi đè, ngắn gọn): bạn đang yếu phần nào, đã học tới đâu, điều mentor cần nhắc.
Không ghi tín hiệu mua bán. Commit và push `ebook-progress`.
