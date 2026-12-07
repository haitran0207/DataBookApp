---
name: databook-plan-sync
description: >-
  Sử dụng kỹ năng này khi cần kiểm toán hoặc đồng bộ tài liệu thiết kế của DataBookApp với
  DataDocuments/FSD-TSD/DataBookApp/ (book-story-TSD.md và các phân hệ),
  cũng như tài liệu nội bộ (READER_SYSTEM.md, TECHNICAL_GUIDE.md, PROJECT_INDEX.md).
---

# DataBookApp Implementation Plan & Documentation Sync Runbook

> **Dual-OS Root:** `Ubuntu: /home/haitran0207/Private/SourceCode/` | `macOS: /Users/macos/private/SourceCode/`

Khi thêm hoặc chỉnh sửa tính năng trong `DataBookApp`, thực hiện quy trình đồng bộ 4 bước sau:

1. **Kiểm tra Thay đổi Tầng Presentation & UI (`presentation/`, `ui/`):**
   - Nếu thêm/sửa `ReaderState`, `ReaderEvent`, `ReaderEffect` hoặc các thành phần trong `ui/reader/`, cập nhật [READER_SYSTEM.md](file:///home/haitran0207/Private/SourceCode/DataBookApp/READER_SYSTEM.md) và [book/Book.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/FSD-TSD/DataBookApp/book/Book.md) (hoặc `{Module}/{Module}.md` tương ứng trong `DataDocuments/FSD-TSD/DataBookApp/`).
2. **Kiểm tra Thay đổi Tầng Cloud Sync (`data/remote/DataEngineerApiClient.kt`, `presentation/connect/`):**
   - Nếu thêm endpoint mới hoặc thay đổi DTO trong `RemoteModels.kt`, cập nhật [Connect.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/FSD-TSD/DataBookApp/Connect/Connect.md), [Login.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/FSD-TSD/DataBookApp/login/Login.md) và [book-story-TSD.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/FSD-TSD/DataBookApp/book-story-TSD.md).
3. **Kiểm tra Thay đổi Tầng Room Database & Parser (`data/local/room/`, `data/parser/`):**
   - Nếu nâng version `BookDatabase` hoặc thêm định dạng sách mới, cập nhật [TECHNICAL_GUIDE.md](file:///home/haitran0207/Private/SourceCode/DataBookApp/TECHNICAL_GUIDE.md), [PROJECT_INDEX.md](file:///home/haitran0207/Private/SourceCode/DataBookApp/PROJECT_INDEX.md), [Parser.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/FSD-TSD/DataBookApp/Parser/Parser.md) và [book-story-TSD.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/FSD-TSD/DataBookApp/book-story-TSD.md).
4. **Đồng bộ Ma trận Kiểm thử Tự động (`AutomationTest/BookManageSystems`):**
   - Bổ sung kịch bản kiểm thử mới và cập nhật báo cáo [BookManageTestResults.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems/BookManageTestResults.md).

