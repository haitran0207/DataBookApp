---
name: mobile-book-automation-testing
description: >-
  Runbook để biên dịch, chạy kiểm thử tự động Android (Gradle Kotlin, JUnit, Room Migration)
  trên DataBookApp và thực thi bộ kiểm thử hồi quy liên nền tảng BookManageSystems trong
  /home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems.
---

# DataBookApp Build, Unit Testing & Cross-Platform Regression Runbook

Sử dụng kỹ năng này khi cần kiểm tra biên dịch Kotlin, chạy Unit Test trên `DataBookApp` (`/home/haitran0207/Private/SourceCode/DataBookApp`), hoặc thực thi bộ kiểm thử hồi quy 55 ca kiểm thử của hệ sinh thái đọc sách (`BookManageSystems`) tại `/home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems/`.

---

## 1. Kiểm Tra Biên Dịch & Unit Test Trên `DataBookApp` (Gradle)

Luôn chạy các lệnh kiểm tra Gradle từ thư mục gốc `DataBookApp` (Dual-OS: `Ubuntu: /home/haitran0207/Private/SourceCode/DataBookApp` | `macOS: /Users/macos/private/SourceCode/DataBookApp`):

```bash
bash .agents/scripts/verify_agent_rules.sh

# 1. Kiểm tra biên dịch mã nguồn Kotlin và tạo mã Hilt / Room KSP
./gradlew compileDebugKotlin

# 2. Chạy toàn bộ Unit Test cục bộ (tạo mới tại app/src/test/ nếu repo chưa có)
./gradlew testDebugUnitTest

# 3. Đóng gói bản APK Debug để kiểm thử trên thiết bị/máy ảo Android
./gradlew assembleDebug
```

---

## 2. Thực Thi Bộ Kiểm Thử Hồi Quy Liên Nền Tảng (`BookManageSystems`)

Mọi thay đổi liên quan đến luồng kết nối đám mây (`DataEngineerApiClient`), tải sách ngoại tuyến (`downloadBook`), đồng bộ tiến độ đọc CFI, hoặc phân quyền `BOOKAPPCUS` đều phải chạy bộ kiểm thử hồi quy tại `/home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems/`:

```bash
# Chạy toàn bộ 3 giai đoạn kiểm thử hồi quy (55 TDD Cases + REST API Smoke + E2E Screenshots)
bash /home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems/run_book_manage_regression_test.sh
```

### Các Nhóm Ca Kiểm Thử Liên Quan Trực Tiếp Đến `DataBookApp`
- **`TC-BOOK-MOBILE` ([TEST-com.vn.haitt.book.DatabookAppMobileSyncTest.xml](file:///home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems/JUnit/surefire-reports/TEST-com.vn.haitt.book.DatabookAppMobileSyncTest.xml)):** Kiểm thử đăng nhập từ `DataBookApp`, đồng bộ danh mục sách, tải file `.epub` qua luồng streaming và giải quyết xung đột tiến độ đọc đa thiết bị (Last-Write-Wins + Progress Monotonicity Guard).
- **`TC-BOOK-DOWN` ([TEST-com.vn.haitt.book.BookDownloadStreamTest.xml](file:///home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems/JUnit/surefire-reports/TEST-com.vn.haitt.book.BookDownloadStreamTest.xml)):** Kiểm thử tải luồng nhị phân `POST /book-management/download-book`.
- **`TC-BOOK-RBAC` ([TEST-com.vn.haitt.book.BookRbacAuthorizationTest.xml](file:///home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems/JUnit/surefire-reports/TEST-com.vn.haitt.book.BookRbacAuthorizationTest.xml)):** Kiểm thử phân quyền vai trò `BOOKAPPCUS`.

---

## 3. Đồng Bộ Báo Cáo Kết Quả Kiểm Thử

Sau khi thêm ca kiểm thử mới hoặc chạy lại regression suite, bắt buộc cập nhật:
1. File báo cáo kết quả chi tiết: [BookManageTestResults.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems/BookManageTestResults.md)
2. Log lần chạy gần nhất: [last_run_report_book_manage.txt](file:///home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems/last_run_report_book_manage.txt)
3. Báo cáo JUnit XML trong `AutomationTest/BookManageSystems/JUnit/surefire-reports/`.

