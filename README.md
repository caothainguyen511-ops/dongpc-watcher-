# DongPC Watcher

Theo dõi 4 cấu hình tại https://dongpc.net/play.

- Chọn riêng lẻ hoặc nhiều cấu hình.
- Theo dõi nền bằng Android Foreground Service.
- Báo khi cấu hình đã chọn có nút Thuê ngay.
- Không tự động thuê máy.
- Chu kỳ kiểm tra mặc định: 45 giây.

## Sử dụng
1. Cài APK debug từ GitHub Actions artifact.
2. Đăng nhập DongPC trong màn hình đăng nhập của ứng dụng.
3. Chọn cấu hình và bấm BẮT ĐẦU THEO DÕI NỀN.
4. Cho phép thông báo. Đặt pin ứng dụng thành Không hạn chế để tăng độ ổn định.

GitHub Actions tự build APK khi push lên nhánh main hoặc chạy thủ công.
