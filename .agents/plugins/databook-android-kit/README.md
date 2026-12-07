# DataBookApp Android Kit (`databook-android-kit`)

Plugin đóng gói trọn bộ quy tắc (Rules), kỹ năng phát triển Android Jetpack Compose MVI (Skills) và các trợ lý chuyên gia (Custom Agents) cho ứng dụng **DataBookApp** (`/home/haitran0207/Private/SourceCode/DataBookApp`).

## Các thành phần trong Plugin
1. **Rules (`rules/AGENTS.md`) & Static Script (`.agents/scripts/verify_agent_rules.sh`):** Quy tắc Clean Architecture + MVI, Material You, Room Migration, Cloud Sync (`DataEngineerApiClient`), `@SpecDoc` traceability, Dual-OS paths và kiểm tra tĩnh 0-token.
2. **Skills (`skills/`):** `databook-plan-sync`, `cloud-book-sync-ops`, `compose-mvi-feature-ops`, `mobile-book-automation-testing`.
3. **Custom Agents (`agents/`):**
   - `databook-architect.md`: Chuyên gia Kiến trúc Android Kotlin 2.2, Clean Architecture MVI, Room DB, Document Parsers & Cloud Sync.
   - `mobile-uiux-designer.md`: Chuyên gia Thiết kế Giao diện & Trải nghiệm Đọc sách Di động (Material You, Reader Typography & Color Presets).
   - `techlead-qc-reviewer.md`: Chuyên gia TechLead & Mobile QC Gatekeeper (Read-Only) kiểm toán `git diff` + `verify_agent_rules.sh` trước build.
   - `automation-tester.md`: Chuyên gia Kiểm thử Tự động hóa Gradle JUnit & Regression Suite `AutomationTest/BookManageSystems`.
   - `implementation-plan-auditor.md`: Chuyên gia Kiểm toán và Đồng bộ FSD-TSD (`DataDocuments/FSD-TSD/DataBookApp/`, `READER_SYSTEM.md`, `TECHNICAL_GUIDE.md`).

