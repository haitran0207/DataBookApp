---
name: databook-plan-sync
description: >-
  Sử dụng kỹ năng này khi cần kiểm toán hoặc đồng bộ tài liệu thiết kế của DataBookApp với
  /home/haitran0207/Private/SourceCode/DataDocuments/ImplementationPlans/StudyManagement/BookManageSystems/BookManage.md,
  DataProjectTSD.md và các tài liệu nội bộ (READER_SYSTEM.md, TECHNICAL_GUIDE.md, PROJECT_INDEX.md).
---

# DataBookApp Implementation Plan & Documentation Sync Runbook

Khi thêm hoặc chỉnh sửa tính năng trong `DataBookApp` (`/home/haitran0207/Private/SourceCode/DataBookApp`), thực hiện quy trình đồng bộ 4 bước sau:

1. **Kiểm tra Thay đổi Tầng Presentation & UI (`presentation/`, `ui/`):**
   - Nếu thêm/sửa `ReaderState`, `ReaderEvent`, `ReaderEffect` hoặc các thành phần trong `ui/reader/`, cập nhật [READER_SYSTEM.md](file:///home/haitran0207/Private/SourceCode/DataBookApp/READER_SYSTEM.md) và mục **3.3 & 5.4** trong [BookManage.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/ImplementationPlans/StudyManagement/BookManageSystems/BookManage.md).
2. **Kiểm tra Thay đổi Tầng Cloud Sync (`data/remote/DataEngineerApiClient.kt`, `presentation/connect/`):**
   - Nếu thêm endpoint mới hoặc thay đổi DTO trong `RemoteModels.kt`, cập nhật mục **3.5.4, 4.4 & 5.5** trong [BookManage.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/ImplementationPlans/StudyManagement/BookManageSystems/BookManage.md).
3. **Kiểm tra Thay đổi Tầng Room Database & Parser (`data/local/room/`, `data/parser/`):**
   - Nếu nâng version `BookDatabase` hoặc thêm định dạng sách mới, cập nhật [TECHNICAL_GUIDE.md](file:///home/haitran0207/Private/SourceCode/DataBookApp/TECHNICAL_GUIDE.md), [PROJECT_INDEX.md](file:///home/haitran0207/Private/SourceCode/DataBookApp/PROJECT_INDEX.md) và mục **3.5** trong [DataProjectTSD.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/ImplementationPlans/0.%20CodeRule/DataProjectTSD.md).
4. **Đồng bộ Ma trận Kiểm thử Tự động (`AutomationTest/BookManageSystems`):**
   - Bổ sung kịch bản kiểm thử mới vào mục **6.10 (`TC-BOOK-MOBILE`)** của [BookManage.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/ImplementationPlans/StudyManagement/BookManageSystems/BookManage.md) và cập nhật báo cáo [BookManageTestResults.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems/BookManageTestResults.md).

