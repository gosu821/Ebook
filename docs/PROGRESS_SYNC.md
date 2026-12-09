# Đồng bộ tiến độ app ↔ chat

Tiến độ học nằm ở repo **riêng tư** `gosu821/ebook-progress`, file `progress.json` (định dạng: spec §7.8).
Không bao giờ chép dữ liệu tiến độ vào repo công khai `Ebook`.

## Trong app
Cài đặt → dán GitHub token (fine-grained, chỉ repo `ebook-progress`, quyền *Contents: Read and write*).
App tự đồng bộ khi mở, ~10 giây sau mỗi thay đổi, và khi bấm "Đồng bộ ngay".

## Trong chat (Claude làm)
Phiên chat phải có repo `gosu821/ebook-progress` (quyền ghi). Mỗi lần học trong chat:

```bash
cd /home/claude/ebook-progress && git pull --depth 1 origin main   # lấy bản mới nhất từ app
python3 /home/claude/ebook/tools/progress_tool.py progress.json show
python3 /home/claude/ebook/tools/progress_tool.py progress.json set quiz:bp-03/q1 "câu trả lời của học viên"
python3 /home/claude/ebook/tools/progress_tool.py progress.json done lesson:w1-l1.2
git commit -am "progress: <việc gì>" && git push origin main
```

Nếu `git push` bị từ chối vì app vừa ghi: `git pull --rebase` sẽ xung đột trên file JSON — thay vào đó tải
bản trên GitHub về file tạm, gộp bằng `progress_tool.merge(local, remote)`, ghi lại rồi push.

Key: `task:<lessonId>/<taskId>`, `quiz:<lessonId>/<quizId>`, `reveal:<lessonId>/<quizId>`,
`lesson:<lessonId>`, `milestone:<id>`, `pin`. Id bài xem trong `content/roadmap.json` và `content/notes/`.
