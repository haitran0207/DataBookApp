---
description: Quy tắc kiến trúc Clean Architecture, Jetpack Compose (Material 3 / Material You), Unidirectional Data Flow (MVI), Room Database, Cloud Sync (DataEngineerApiClient) và đồng bộ Implementation Plans cho DataBookApp.
---

# DataBookApp (Book's Story) Architecture & Code Rules (`databookagent.md`)

**Technology Stack:**
- **Language & Build:** 100% Kotlin 2.2.0, Gradle 8.11.1 (Kotlin DSL), Min SDK 26 (Android 8.0), Target SDK 36
- **UI Toolkit:** Jetpack Compose, Material Design 3 (Material You dynamic color system)
- **Architecture:** Clean Architecture (`core`, `data`, `domain`, `presentation`, `ui`) + Unidirectional Data Flow (UDF / MVI)
- **Dependency Injection:** Dagger Hilt (`@HiltViewModel`, `@Singleton`, `@Inject`)
- **Local Storage:** Room Database (`BookDatabase` with exported schemas in `app/schemas/`), AndroidX DataStore Preferences (`ConnectPreferences`)
- **Concurrency & Streams:** Kotlin Coroutines (`Dispatchers.IO`, `Dispatchers.Default`), `Flow`, `StateFlow`, `SharedFlow`
- **Document Parsers:** PDFBox-Android (PDF), JSoup (EPUB/HTML), custom parsers for `.epub`, `.pdf`, `.fb2`, `.txt`, `.html`, `.htm`, `.md`
- **Cloud Integration (`DataEngineer`):** `DataEngineerApiClient` (`HttpURLConnection` + `kotlinx.serialization.json.Json`) connecting to `DataGateway` (`9080`) / `DataEngineer` (`8082`/`8083`) endpoints (`/data-api/auth-api/*`, `/data-api/book-management/*`, `/data-api/book-reading-progress/*`)

---

## 1. Liên Kết Tài Liệu Kiến Trúc & Kiểm Thử Tự Động (`DataDocuments` & Local Docs)

> **Quy chuẩn Đường dẫn Dual-OS:** Xác định OS đang chạy trước khi đọc/ghi (`Ubuntu: /home/haitran0207/Private/SourceCode/` | `macOS: /Users/macos/private/SourceCode/`).

Mọi thay đổi về tính năng, giao diện, luồng đồng bộ sách đám mây, Room schema hoặc bộ giải mã tài liệu trong `DataBookApp` đều phải đối chiếu và đồng bộ với:

1. **Tài liệu Thiết kế Trung tâm (`DataDocuments/FSD-TSD/DataBookApp/`):**
   - [book-story-TSD.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/FSD-TSD/DataBookApp/book-story-TSD.md): Đặc tả Kỹ thuật Tổng thể (TSD) của toàn bộ ứng dụng `DataBookApp`, luồng MVI, Room `BookDatabase` và tích hợp `DataGateway` / `DataEngineer`.
   - **FSD theo phân hệ (`DataDocuments/FSD-TSD/DataBookApp/{Module}/`):** `About/About.md`, `AppShell/AppShell.md`, `Browse/Browse.md`, `Connect/Connect.md`, `Crash/Crash.md`, `History/History.md`, `Library/Library.md`, `Licenses/Licenses.md`, `Parser/Parser.md`, `Setting/Setting.md`, `Start/Start.md`, `book/Book.md`, `login/Login.md`.
2. **Tài liệu Kỹ thuật Nội bộ (`DataBookApp/`):**
   - [PROJECT_INDEX.md](file:///home/haitran0207/Private/SourceCode/DataBookApp/PROJECT_INDEX.md), [TECHNICAL_GUIDE.md](file:///home/haitran0207/Private/SourceCode/DataBookApp/TECHNICAL_GUIDE.md), [READER_SYSTEM.md](file:///home/haitran0207/Private/SourceCode/DataBookApp/READER_SYSTEM.md), [BUILD_GUIDE.md](file:///home/haitran0207/Private/SourceCode/DataBookApp/BUILD_GUIDE.md).
3. **Bộ Kiểm thử Tự động Hóa (`DataDocuments/AutomationTest/BookManageSystems/`):**
   - `DataDocuments/AutomationTest/BookManageSystems/` ([run_book_manage_regression_test.sh](file:///home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems/run_book_manage_regression_test.sh), [BookManageTestResults.md](file:///home/haitran0207/Private/SourceCode/DataDocuments/AutomationTest/BookManageSystems/BookManageTestResults.md)).
4. **Truy Vết Tài Liệu (`@SpecDoc`) & Chốt Chặn QC (`techlead-qc-reviewer`):**
   - Các `*Screen.kt` mới/sửa trong `presentation/` và `DataEngineerApiClient.kt` gắn KDoc `@SpecDoc DataDocuments/FSD-TSD/DataBookApp/{Module}/{Module}.md` (và `@TestSuite DataDocuments/AutomationTest/BookManageSystems/BookManageTestResults.md` nếu có đồng bộ Cloud).
   - Trước khi hoàn tất thay đổi code, chạy `bash DataBookApp/.agents/scripts/verify_agent_rules.sh` và qua review của `techlead-qc-reviewer`.

---

## 2. Cấu Trúc Phân Tầng Clean Architecture (`ua.acclorite.book_story`)

```text
app/src/main/java/ua/acclorite/book_story/
├── core/                           # Tiện ích cốt lõi dùng chung toàn ứng dụng
│   ├── crash/                      # Xử lý và báo cáo crash
│   ├── data/, helpers/, language/  # Cấu trúc dữ liệu cơ sở, helper functions, đa ngôn ngữ
│   ├── log/                        # Hệ thống ghi log chuẩn (logI, logE, logW, logD)
│   └── ui/                         # Tiện ích UI dùng chung (UIText, Navigator, Base Composables)
│
├── data/                           # Tầng Dữ liệu (Local Room, DataStore, Parsers, Remote API)
│   ├── converter/                  # Room TypeConverters
│   ├── di/                         # Dagger Hilt Dependency Injection Modules
│   ├── local/
│   │   ├── data_store/             # DataStore Preferences
│   │   ├── preferences/            # ConnectPreferences (lưu BaseURL, JWT Token, User Profile)
│   │   └── room/                   # BookDatabase, Entities (BookEntity, HistoryEntity...), DAOs
│   ├── mapper/                     # Chuyển đổi 2 chiều giữa Entity/DTO <-> Domain Model
│   ├── parser/                     # Giải mã đa định dạng sách
│   │   ├── cover/                  # Trích xuất ảnh bìa
│   │   ├── document/               # Giải mã tài liệu (EPUB, PDF, FB2, TXT, HTML, MD)
│   │   └── text/                   # Phân tách đoạn văn, chương sách (ReaderText)
│   ├── remote/                     # Kết nối đám mây với Backend DataEngineer
│   │   ├── DataEngineerApiClient.kt # HTTP POST Client gọi /auth-api/* & /book-management/*
│   │   └── model/RemoteModels.kt   # DTOs (@Serializable LoginRequest, RemoteBookDto, v.v.)
│   └── repository/                 # Cài đặt cụ thể các Domain Repository Interfaces
│
├── domain/                         # Tầng Nghiệp vụ Thuần túy (Pure Kotlin - Không phụ thuộc Android UI)
│   ├── model/                      # Domain Models bất biến (@Immutable data class)
│   ├── reader/                     # Mô hình cấu trúc đọc sách (Checkpoint, ReaderText, Chapter)
│   ├── repository/                 # Interfaces định nghĩa hợp đồng truy xuất dữ liệu
│   └── use_case/                   # Các UseCase đơn nhiệm (Single-responsibility với operator fun invoke)
│       ├── book/, category/, color_preset/, file_system/, history/, permission/, settings/
│
├── presentation/                   # Tầng Quản lý Trạng thái Màn hình (MVI / UDF)
│   └── {feature}/                  # Ví dụ: reader/, library/, connect/, browse/, book_info/, settings/
│       ├── {Feature}Screen.kt      # Entry Composable kết nối StateFlow, Event và Effect
│       ├── {Feature}Model.kt       # @HiltViewModel quản lý MutableStateFlow & Channel<Effect>
│       ├── {Feature}State.kt       # @Immutable data class chứa toàn bộ trạng thái màn hình
│       ├── {Feature}Event.kt       # sealed class định nghĩa mọi tương tác của người dùng
│       └── {Feature}Effect.kt      # sealed class cho các sự kiện 1 lần (Toast, Navigate, Share)
│
└── ui/                             # Tầng Hiển thị Giao diện Jetpack Compose (Stateless Composables)
    ├── theme/                      # Material 3 Theme, Dynamic Color, Typography, Color Presets
    └── {feature}/                  # Các thành phần giao diện chia nhỏ (Scaffold, TopBar, Content, Drawer, Dialog)
```

---

## 3. Quy Tắc Lập Trình Bắt Buộc (Mandatory Coding Standards)

### 3.1. Bất Biến Mặc Định (Immutability by Default)
- **Data Models:** Luôn dùng `data class` với toàn bộ thuộc tính là `val` (tuyệt đối không dùng `var`).
- **Tối ưu Recomposition:** Gắn `@Immutable` hoặc `@Stable` lên các UI State class (`ReaderState`, `ConnectState`, `LibraryState`) để Jetpack Compose bỏ qua các lần vẽ lại dư thừa.
- **Cập nhật trạng thái:** Luôn dùng `.copy()` bên trong `_state.update { it.copy(...) }`.

### 3.2. Luồng Dữ Liệu Một Chiều (Unidirectional Data Flow - UDF / MVI)
- **UI Events:** Mọi thao tác của người dùng trên màn hình bắt buộc đóng gói thành `sealed class {Feature}Event`.
- **ViewModel State:** Không bao giờ phơi bày `MutableStateFlow` ra ngoài ViewModel:
  ```kotlin
  private val _state = MutableStateFlow(ConnectState())
  val state = _state.asStateFlow()
  ```
- **Stateless UI (`ui/{feature}/`):** Các Composable trong gói `ui/` không được inject ViewModel trực tiếp; chúng chỉ nhận dữ liệu qua tham số (`state`, `onEvent: ({Feature}Event) -> Unit`) để dễ kiểm thử và tái sử dụng.

### 3.3. Xử Lý Kết Quả Kiểu Hàm (Monadic Result Handling - `Result<T>`)
- Không ném Exception thô ra tầng Presentation. Mọi hàm giao tiếp mạng (`DataEngineerApiClient`) hoặc xử lý file/DB có rủi ro phải bọc trong `runCatching { ... }` và trả về `Result<T>`.
- Sử dụng `.fold(onSuccess = { ... }, onFailure = { ... })`, `.onSuccess { ... }`, `.onFailure { ... }` để xử lý kết quả.
- Sử dụng bộ hàm log chuẩn trong `ua.acclorite.book_story.core.log` (`logI`, `logE`, `logW`, `logD`) thay vì `println` hay `Log.d` trực tiếp.

### 3.4. Quy Tắc UseCase & Lập Trình Hàm (Functional Programming)
- Mỗi UseCase trong `domain/use_case/` chỉ đảm nhận **một nhiệm vụ duy nhất** và khai báo bằng ` suspend operator fun invoke(...)`.
- Ưu tiên các toán tử tập hợp hàm chuẩn của Kotlin (`.map()`, `.filter()`, `.flatMap()`, `.associateBy()`, `.takeIf()`) thay vì vòng lặp `for` mệnh lệnh và biến tạm `mutableList`.

### 3.5. Quy Tắc Tích Hợp Đám Mây Với `DataEngineer` (`data/remote/`)
- Mọi endpoint gọi sang `DataEngineer` (`haitt-be-book` / `haitt-be-admin`) đều sử dụng phương thức **`POST`** với `Content-Type: application/json` và đính kèm header `Authorization: Bearer <token>` (trừ login/register).
- Luôn thực thi mạng và ghi file EPUB (`downloadBook`) trên `withContext(Dispatchers.IO)` với buffer streaming (`ByteArray(8192)`) và callback cập nhật tiến độ `onProgress: ((Float) -> Unit)?` để không bao giờ gây đơ luồng giao diện chính (`Main Thread / ANR`).
- Khi thay đổi cấu trúc bảng trong Room (`BookDatabase`), bắt buộc tăng `version`, bổ sung `AutoMigration` hoặc `Migration(from, to)` và xuất file schema JSON tương ứng vào `app/schemas/ua.acclorite.book_story.data.local.room.BookDatabase/`.

