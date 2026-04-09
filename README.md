# MAD 2026 - Mobile App + OCR Receipt API

## 1) Tổng quan

Dự án gồm 2 phần:

- Android app (Kotlin): thư mục `app/`
- OCR Receipt API (Python FastAPI): thư mục `receipt-api/`

App vẫn chạy được nếu không bật API OCR, nhưng tính năng scan hóa đơn cần backend `receipt-api`.

## 2) Yêu cầu môi trường trên máy mới

### Android

- Windows/macOS/Linux
- Android Studio (bản mới)
- JDK 17
- Android SDK theo version dự án (Android Studio sẽ gợi ý tải thêm khi build)

### Backend OCR (để scan hóa đơn)

- Python 3.10+ (khuyến nghị 3.10/3.11)
- Internet để tải model (lần đầu)
- Nếu demo URL public: cài `cloudflared`

## 3) Clone và mở dự án

1. Clone repo
2. Mở folder gốc `MAD_2026` bằng Android Studio
3. Chờ Gradle sync xong

## 4) Cấu hình cần có trước khi chạy app

### 4.1 local.properties (SDK path)

File `local.properties` là file máy cục bộ. Nếu chưa có, Android Studio thường tự tạo.

Nội dung ví dụ trên Windows:

```properties
sdk.dir=C:\\Users\\<YOUR_USER>\\AppData\\Local\\Android\\Sdk
```

### 4.2 Firebase config cho app

Cần có file `app/google-services.json` đúng với package app.

Nếu đổi project Firebase, tải lại `google-services.json` và đặt vào `app/`.

### 4.3 Build variant

Dự án có variant `dev` và `production`.

Khi test local, nên chạy variant `devDebug`.

## 5) Chạy Android app

### Cách 1: Android Studio

1. Chọn device/emulator
2. Chọn variant `devDebug`
3. Bấm Run

### Cách 2: Command line

```powershell
./gradlew :app:assembleDevDebug
```

## 6) Chạy OCR backend trên máy mới

Vào thư mục `receipt-api`:

```powershell
cd receipt-api
```

### Cách nhanh nhất

Lần đầu:

```powershell
powershell -ExecutionPolicy Bypass -File .\prepare_models.ps1
```

Mỗi lần chạy API:

```powershell
powershell -ExecutionPolicy Bypass -File .\run_api.ps1
```

Mặc định API chạy local trên port 8000.

## 7) Nối app Android với backend OCR

Bạn cần set `RECEIPT_API_BASE_URL` trong BuildConfig theo môi trường.

Ví dụ local trong LAN:

`http://<IP_MAY_TINH_CHAY_API>:8000`

Lưu ý: trên Android emulator, localhost của máy host thường là `10.0.2.2`.

## 8) Chạy bằng URL public qua Cloudflare Tunnel (không cần deploy cloud)

Trong `receipt-api`:

```powershell
powershell -ExecutionPolicy Bypass -File .\deploy_demo_cloudflare.ps1
```

Script sẽ in URL dạng `https://...trycloudflare.com`.

Cập nhật base URL app Android bằng URL này để scan từ điện thoại thật.

Lưu ý:

- URL trycloudflare là tạm thời, mỗi lần chạy có thể đổi
- Tắt script là URL hết hiệu lực


## 9) Lỗi thường gặp và cách xử lý

### A) Build app lỗi Gradle/JDK

- Kiểm tra JDK 17
- Sync lại Gradle
- Android Studio sẽ gợi ý cài missing SDK components

### B) App scan báo lỗi kết nối

- Kiểm tra API đã chạy chưa (`receipt-api`)
- Kiểm tra base URL có đúng IP/URL Cloudflare
- Kiểm tra điện thoại và máy tính cùng mạng LAN (nếu chạy local)

### C) OCR trả kết quả phân loại sai

- Bổ sung dữ liệu train vào `receipt-api/data/*.csv`
- Train lại model
- Restart API và test lại endpoint debug

## 12) Lệnh nhanh tổng hợp

### Android build

```powershell
./gradlew :app:assembleDevDebug
```

### Backend setup + run

```powershell
cd receipt-api
powershell -ExecutionPolicy Bypass -File .\prepare_models.ps1
powershell -ExecutionPolicy Bypass -File .\run_api.ps1
```

### Tunnel public URL

```powershell
cd receipt-api
powershell -ExecutionPolicy Bypass -File .\deploy_demo_cloudflare.ps1
```
