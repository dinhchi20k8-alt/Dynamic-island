# Dynamic Island for Android

Ứng dụng tái hiện đầy đủ trải nghiệm **Dynamic Island** của iPhone trên Android (Kotlin + Accessibility Overlay + Notification & Media Listener), tích hợp sẵn **GitHub Actions** để tự động đóng gói file `.apk` cài thẳng lên điện thoại mà không cần cài Android Studio.

## Tính năng chính
- **Hiệu ứng viên thuốc & Tách đảo (Split Island):** Tự co giãn mượt mà theo từng sự kiện; tự động tách thành 1 viên thuốc + 1 bong bóng tròn khi có 2 tác vụ chạy song song (ví dụ: vừa nghe nhạc vừa đếm ngược).
- **Điều khiển Nhạc (Live Media Player):** Tự nhận diện Spotify, YouTube, YouTube Music, Zing MP3... kèm ảnh bìa, nút Lùi / Phát-Tạm dừng / Qua bài.
- **Thông báo thông minh:** Hiển thị thông báo Zalo, Messenger, Telegram, SMS... ngay tại cụm camera trước; chạm để mở app, nhấn giữ để bung rộng, vuốt ngang để tắt.
- **Trạng thái hệ thống:** Hiển thị hiệu ứng cắm sạc pin, kết nối tai nghe Bluetooth, bật/tắt chế độ Im lặng/Rung, và cuộc gọi đến.
- **Chấm bảo mật Camera / Micro:** Hiện chấm xanh lá (Camera) và cam (Micro) theo thời gian thực khi có ứng dụng đang sử dụng quyền riêng tư.
- **Căn chỉnh vị trí nốt ruồi Camera:** Kéo thanh trượt trực tiếp trong app để khớp 100% với vị trí camera trước của mọi dòng máy Android.

## Cách build ra file `.apk` trên GitHub để tải về điện thoại
1. Tạo một repository mới trên GitHub (ví dụ: `dynamic-island-android`).
2. Giải nén file `DynamicIslandAndroid.zip` và tải toàn bộ thư mục/file bên trong lên repository vừa tạo (đảm bảo thư mục `.github/workflows/build_apk.yml` nằm ở thư mục gốc của repo).
3. Chuyển sang tab **Actions** trên GitHub -> chọn workflow **Build Android APK** -> chờ khoảng 2-3 phút cho quá trình build hoàn tất (hiện dấu tích xanh).
4. Bấm vào lần chạy vừa xong, kéo xuống mục **Artifacts** ở cuối trang và tải **DynamicIsland-Android-APK** về điện thoại Android, giải nén lấy file `app-debug.apk` và cài đặt.
