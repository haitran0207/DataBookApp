---
name: cloud-book-sync-ops
description: >-
  Runbook để tích hợp và mở rộng tính năng Đồng bộ Sách Đám mây (Cloud Sync) giữa DataBookApp
  (DataEngineerApiClient, ConnectModel, ConnectPreferences) và Backend DataEngineer (haitt-be-book,
  haitt-be-admin RBAC BOOKAPPCUS), cũng như xử lý giải mã tài liệu đa định dạng (EPUB, PDF, FB2, TXT, HTML, MD).
---

# Cloud Book Sync (`DataEngineerApiClient`) & Document Parser Runbook

Sử dụng kỹ năng này khi làm việc với tính năng kết nối máy chủ `DataEngineer` (`presentation/connect/`, `ui/connect/`, `data/remote/DataEngineerApiClient.kt`), tải sách EPUB ngoại tuyến, đồng bộ tiến độ đọc sách ($\ge 95\%$ auto-complete), hoặc nâng cấp bộ giải mã tài liệu trong `data/parser/`.

---

## 1. Kiến Trúc Tích Hợp Đám Mây (`DataBookApp` $\leftrightarrow$ `DataGateway` $\leftrightarrow$ `DataEngineer`)

Tham chiếu đặc tả gốc tại [book-story-TSD.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/FSD-TSD/DataBookApp/book-story-TSD.md), [Connect.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/FSD-TSD/DataBookApp/Connect/Connect.md), và [Parser.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/FSD-TSD/DataBookApp/Parser/Parser.md):

1. **Quản lý Phiên & Cấu hình Máy chủ ([ConnectPreferences.kt](file:///home/haitran0207/Private/SourceCode/DataBookApp/app/src/main/java/ua/acclorite/book_story/data/local/preferences/ConnectPreferences.kt)):**
   - Lưu trữ `serverUrl` (mặc định qua `DataGateway` port `9080` hoặc `DataEngineer` port `8082`/`8083`, hỗ trợ `/data-api`), JWT `authToken`, `userId`, `username`, `email`, và danh sách `roles` (yêu cầu quyền `BOOKAPPCUS` hoặc `ROLE_ADMIN`).
2. **Giao thức Gọi API ([DataEngineerApiClient.kt](file:///home/haitran0207/Private/SourceCode/DataBookApp/app/src/main/java/ua/acclorite/book_story/data/remote/DataEngineerApiClient.kt) & [RemoteModels.kt](file:///home/haitran0207/Private/SourceCode/DataBookApp/app/src/main/java/ua/acclorite/book_story/data/remote/model/RemoteModels.kt)):**
   - Tất cả các endpoint của `DataEngineer` bắt buộc gọi bằng phương thức **`POST`** với `Content-Type: application/json`:
     - `POST {baseUrl}/auth-api/login` $\rightarrow$ Trả về `AuthResponseDto<AuthenticationDto>` chứa JWT token.
     - `POST {baseUrl}/auth-api/register` $\rightarrow$ Đăng ký tài khoản độc giả mới (mặc định gán nhóm quyền đọc sách).
     - `POST {baseUrl}/book-management/get-all-books` $\rightarrow$ Nhận danh sách `List<RemoteBookDto>` kèm ảnh bìa Base64 và tiến độ đọc.
     - `POST {baseUrl}/book-management/download-book` $\rightarrow$ Tải luồng nhị phân (`ByteArray(8192)`) của tệp `.epub` về thư mục lưu trữ nội bộ của thiết bị Android, cập nhật phần trăm tải theo thời gian thực qua `onProgress: ((Float) -> Unit)?`.
3. **Quy trình Tải & Nhập Sách Tự động vào Room Database (`ConnectModel.kt`):**
   - Sau khi `downloadBook(...)` lưu tệp `.epub` thành công xuống bộ nhớ máy:
     1. Kích hoạt `FileParser` và `DocumentParser` (`data/parser/`) để trích xuất tiêu đề, tác giả, ảnh bìa và danh sách chương (`Chapter`).
     2. Lưu thực thể sách vào Room Database (`BookDatabase`) để độc giả đọc ngoại tuyến hoàn toàn trong màn hình `ReaderScreen`.

---

## 2. Quy Trình Bảo Trì & Nâng Cấp Bộ Giải Mã Đa Định Dạng (`data/parser/`)

`DataBookApp` hỗ trợ 7 định dạng sách điện tử (`.epub`, `.pdf`, `.fb2`, `.txt`, `.html`, `.htm`, `.md`):
1. **`data/parser/cover/`:** Trích xuất ảnh bìa sách thành `Bitmap` tối ưu bộ nhớ (tránh lỗi `OutOfMemoryError` với ảnh bìa độ phân giải cao).
2. **`data/parser/document/`:** Đọc cấu trúc tệp (dùng `JSoup` cho EPUB/HTML/FB2 và `PDFBox-Android` cho PDF) và chuyển đổi thành danh sách `ReaderText` (`Chapter`, `Text`, `Separator`, `Image`).
3. **An toàn Luồng & Hiệu năng:**
   - Luôn chạy toàn bộ quá trình giải mã trên `withContext(Dispatchers.IO)` hoặc `Dispatchers.Default`.
   - Kiểm tra `coroutineContext.ensureActive()` định kỳ khi lặp qua các chương sách lớn để hỗ trợ hủy tác vụ tức thì khi người dùng thoát màn hình.

