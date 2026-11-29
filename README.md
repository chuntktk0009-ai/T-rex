# Dino Buddy – Thú Cưng Khủng Long 3D Nổi Trên Màn Hình

**Dino Buddy** là ứng dụng Android viết bằng **Kotlin + Jetpack Compose + Google Filament (glTF 2.0 / GLB) + Android WindowManager + Jetpack DataStore**, cho phép nuôi một chú khủng long Chibi 3D hiển thị nổi trên màn hình chính và phía trên các ứng dụng khác (hoạt động hoàn toàn ngoại tuyến).

## Tính năng chính
- **Mô hình 3D Chibi GLB (`app/src/main/assets/dinosaur.glb`)** với 7 hoạt ảnh riêng biệt: `Idle`, `Walk`, `Jump`, `Happy`, `Eat`, `Sleep`, `Sad`.
- **Thú cưng nổi (`DinoOverlayService`)**:
  - Sử dụng `WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY` kích thước `160dp`, nền trong suốt bằng Filament `TextureView`.
  - **Chạm 1 lần**: Khủng long vui vẻ nhảy/vẫy tay và tăng độ vui vẻ.
  - **Chạm 2 lần**: Mở bảng tương tác nhanh (Cho ăn, Chơi, Ngủ/Dậy, Vuốt ve, Mở App, Ẩn, Tắt hẳn).
  - **Nhấn giữ & kéo**: Di chuyển khủng long đến mọi vị trí trên màn hình và tự động lưu tọa độ vào DataStore.
  - Tự động xử lý xoay màn hình và thu hồi quyền overlay.
- **Hệ thống chăm sóc thời gian thực (`CareEngine`)**:
  - 4 chỉ số (0–100): **Độ đói**, **Độ vui vẻ**, **Năng lượng**, **Sức khỏe**.
  - Lưu timestamp trong DataStore để tính toán biến đổi chỉ số theo thời gian thực ngay cả khi đóng app.
- **Tối ưu pin & hiệu năng**: Giới hạn 12–29 FPS tùy trạng thái (`Sleep` / `Idle` / `Active`), điều chỉnh độ phân giải động khi đứng yên và giải phóng toàn bộ tài nguyên Filament khi ẩn hoặc tắt dịch vụ.

## Cấu trúc dự án
- `app/src/main/assets/dinosaur.glb` – Mô hình khủng long 3D Chibi & 7 hoạt ảnh glTF 2.0.
- `app/src/main/java/com/example/data/` – `DinoState.kt`, `CareEngine.kt`, `DinoPreferencesRepository.kt` (DataStore).
- `app/src/main/java/com/example/renderer3d/` – `DinoGlbRenderer.kt` (Filament engine + transparency), `Dino3DCanvas.kt`.
- `app/src/main/java/com/example/overlay/` – `DinoOverlayService.kt`, `OverlayPermissionHelper.kt`.
- `app/src/main/java/com/example/sound/` – `DinoSoundPlayer.kt` (âm thanh PCM ngoại tuyến).
- `app/src/main/java/com/example/viewmodel/` – `DinoViewModel.kt`.
- `app/src/main/java/com/example/ui/` – Giao diện Jetpack Compose Material 3 (`HomeScreen.kt`, `CareComponents.kt`, theme & typography).

## Hướng dẫn mở dự án & biên dịch
1. Mở thư mục dự án bằng **Android Studio** (AGP 9.1+, JDK 17+, Android SDK 36).
2. Đồng bộ Gradle (`Sync Project with Gradle Files`).
3. Biên dịch APK debug bằng lệnh:
   ```bash
   gradle :app:assembleDebug
   ```
4. File APK cài đặt được tạo tại:
   ```text
   app/build/outputs/apk/debug/app-debug.apk
   ```
5. Chạy unit test & Robolectric test:
   ```bash
   gradle :app:testDebugUnitTest
   ```
