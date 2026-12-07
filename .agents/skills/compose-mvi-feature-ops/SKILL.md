---
name: compose-mvi-feature-ops
description: >-
  Runbook để phát triển và mở rộng tính năng trên DataBookApp theo chuẩn Clean Architecture
  + Unidirectional Data Flow (MVI: Screen, Model, State, Event, Effect) + Jetpack Compose
  Material 3 (Material You) + Room Database Migration.
---

# Jetpack Compose MVI & Clean Architecture Feature Runbook (`DataBookApp`)

Sử dụng kỹ năng này khi thêm màn hình mới, cập nhật luồng đọc sách (`reader/`), quản lý thư viện (`library/`), hoặc bổ sung bảng/cột trong Room Database (`BookDatabase`) của `DataBookApp` (`/home/haitran0207/Private/SourceCode/DataBookApp`).

---

## 1. Quy Trình 5 Bước Phát Triển Tính Năng Theo Clean Architecture + MVI

### Bước 1: Định nghĩa Domain Model & Repository Interface (`domain/`)
1. Tạo hoặc cập nhật `data class` bất biến (`val`) gắn `@Immutable` trong `domain/model/{feature}/`.
2. Khai báo hàm giao tiếp dữ liệu (suspend hoặc `Flow<T>`) trong `domain/repository/{Feature}Repository.kt`.
3. Tạo UseCase đơn nhiệm trong `domain/use_case/{feature}/`:
   ```kotlin
   class UpdateBookProgress @Inject constructor(
       private val repository: BookRepository
   ) {
       suspend operator fun invoke(bookId: Int, progress: Float) {
           repository.updateProgress(bookId, progress)
       }
   }
   ```

### Bước 2: Triển khai Tầng Data (`data/local/`, `data/mapper/`, `data/repository/`)
1. **Room Database (`data/local/room/`):**
   - Nếu thêm cột hoặc bảng trong `BookDatabase`, cập nhật Entity và DAO.
   - Tăng `version` trong `@Database(..., version = NextVersion)` và khai báo `AutoMigration` hoặc `Migration` trong `DatabaseModule`.
   - Đảm bảo Gradle export file JSON schema mới vào `app/schemas/ua.acclorite.book_story.data.local.room.BookDatabase/{NextVersion}.json`.
2. **Mapper (`data/mapper/`):** Viết hàm chuyển đổi 2 chiều `toDomain()` và `toEntity()` thuần hàm.
3. **Repository Implementation (`data/repository/`):** Cài đặt interface từ `domain/repository/` và đăng ký binding trong `data/di/`.

### Bước 3: Thiết kế Trạng thái & Sự kiện MVI (`presentation/{feature}/`)
Mỗi tính năng trong `presentation/{feature}/` luôn gồm bộ 5 file chuẩn:
1. **`{Feature}State.kt`:** `@Immutable data class` chứa toàn bộ dữ liệu hiển thị (với giá trị mặc định rõ ràng).
2. **`{Feature}Event.kt`:** `sealed class` đại diện cho mọi hành động của người dùng (`OnLoad`, `OnSearch`, `OnClickItem`, `OnDismissDialog`).
3. **`{Feature}Effect.kt`:** `sealed class` cho các hiệu ứng 1 lần (`OnShowSnackbar`, `OnNavigateToReader`).
4. **`{Feature}Model.kt`:** `@HiltViewModel` xử lý `onEvent(event: {Feature}Event)` trên `viewModelScope` và cập nhật `_state.update { it.copy(...) }`.
5. **`{Feature}Screen.kt`:** Thu thập `val state = viewModel.state.collectAsStateWithLifecycle()`, truyền xuống tầng `ui/{feature}/`, và gắn KDoc `@SpecDoc DataDocuments/FSD-TSD/DataBookApp/{Module}/{Module}.md`.

### Bước 4: Xây dựng Stateless Composables Chuẩn Material You (`ui/{feature}/`)
1. Chia nhỏ giao diện thành các file riêng biệt trong `ui/{feature}/`:
   - `{Feature}Scaffold.kt`, `{Feature}TopBar.kt`, `{Feature}Content.kt`, `{Feature}Item.kt`, `{Feature}Dialog.kt`.
2. Sử dụng bảng màu động Material 3 (`MaterialTheme.colorScheme.primary`, `surfaceContainer`, `onSurface`, `secondaryContainer`) và `MaterialTheme.typography` để tương thích hoàn hảo với cả Light Mode, Dark Mode, Pure Dark (AMOLED) và các Color Presets của trình đọc sách.

### Bước 5: Static Check, Biên dịch & Unit Test
```bash
# Dual-OS: Ubuntu /home/haitran0207/Private/SourceCode/DataBookApp | macOS /Users/macos/private/SourceCode/DataBookApp
bash .agents/scripts/verify_agent_rules.sh
./gradlew compileDebugKotlin testDebugUnitTest
```

