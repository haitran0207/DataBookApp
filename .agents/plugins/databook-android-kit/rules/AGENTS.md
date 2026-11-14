# DataBookApp Plugin Rules

1. **Clean Architecture & Unidirectional Data Flow (MVI):**
   - Mọi tính năng mới trong `ua.acclorite.book_story` bắt buộc tách bạch 5 tầng (`core`, `data`, `domain`, `presentation`, `ui`).
   - Sử dụng `data class` bất biến (`val`, `@Immutable`) và cập nhật trạng thái qua `_state.update { it.copy(...) }`.
   - Xử lý lỗi bằng kiểu hàm `Result<T>` (`runCatching`, `.fold()`), không ném Exception thô ra UI.
2. **Quản trị Room Database Schema (`BookDatabase`):**
   - Mọi thay đổi Entity trong `data/local/room/` phải tăng `version`, khai báo `AutoMigration` / `Migration` và xuất file schema JSON vào `app/schemas/ua.acclorite.book_story.data.local.room.BookDatabase/`.
3. **Chuẩn Tích hợp Đám mây với `DataEngineer` (`DataEngineerApiClient`):**
   - Tất cả request gọi sang `DataEngineer` (`haitt-be-book`, `haitt-be-admin`) đều dùng phương thức `POST` trên `Dispatchers.IO` kèm JWT Bearer token (`ROLE_BOOKAPPCUS` / `ROLE_ADMIN`).
4. **Đồng bộ Implementation Plans & AutomationTest:**
   - Mọi thay đổi luồng đọc sách, giao diện MVI, Room DB hoặc Cloud Sync phải được đối chiếu và cập nhật tại `/home/haitran0207/Private/SourceCode/DataDocuments/ImplementationPlans/StudyManagement/BookManageSystems/BookManage.md`, các file tài liệu nội bộ (`READER_SYSTEM.md`, `TECHNICAL_GUIDE.md`) và `/home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems/`.

