# 寸法 — Đo kích thước bằng AR trên Android

Đo từ camera sau tới vật hoặc đo đoạn thẳng giữa hai điểm bằng ARCore. Mốc đo nằm tại camera, không phải cạnh dưới hay mặt trước điện thoại.

## Cài trên điện thoại

[Tải APK 2.0](https://github.com/huybuiviet/sunpo/releases/download/v2.0/Sunpo-2.0.apk) · [Xem các phiên bản](https://github.com/huybuiviet/sunpo/releases)

Bản APK 2.0 yêu cầu Android 8.0 trở lên, kiến trúc ARM 64-bit (arm64-v8a), OpenGL ES 3.0 trở lên và [thiết bị hỗ trợ ARCore](https://developers.google.com/ar/devices).

Để tự động ước tính kích thước trong ảnh chụp bằng AR, thiết bị cần hỗ trợ Depth API. Khi thiếu dữ liệu độ sâu, hãy chọn **Đặt mốc** và nhập độ dài một đoạn đã biết trong ảnh.

Đây là bản thử nghiệm ký bằng khóa debug. Mở tệp APK, làm theo hướng dẫn của Android và cấp quyền camera khi sử dụng ứng dụng. Số đo là ước tính.

## Mở dự án

1. Giải nén rồi mở thư mục dự án chứa settings.gradle.kts bằng Android Studio hỗ trợ Android Gradle Plugin 8.13.2.
2. Chọn Gradle JDK 17 hoặc 21, cài Android SDK Platform 35 và Build Tools 35.0.0 trong SDK Manager. Cho phép Gradle Sync tải các thư viện. Dự án dùng Gradle 8.13 và ARCore 1.48.0.
3. Cập nhật [Dịch vụ Google Play cho AR](https://play.google.com/store/apps/details?id=com.google.ar.core) trên điện thoại. Kết nối USB, bật gỡ lỗi USB và cho phép máy tính này khi điện thoại hỏi. Chọn thiết bị và bấm Run cho module app.
4. Trên Windows đã cấu hình SDK và JAVA_HOME, có thể dùng lệnh sau ở thư mục dự án để kiểm thử và biên dịch.

    .\gradlew.bat testDebugUnitTest assembleDebug

## Đo ảnh AI · Phiên bản 2.0 cho arm64-v8a

Mở **Đo ảnh AI**, chọn **AI · Chụp và đo** hoặc **AI · Chọn ảnh có sẵn**. Đặt vật chính gần giữa ảnh và để thấy toàn bộ vật. Chạm trực tiếp vào vật hoặc chọn tên trong danh sách ngang để đổi vật. Khung vàng là vùng đang đo. Khi dùng mốc thủ công, chỉ so sánh các vật cùng mặt phẳng với mốc. Đặt lại mốc nếu chuyển sang vật xa hơn.

Ứng dụng nhận diện cục bộ tối đa 10 đối tượng từ 80 nhóm COCO. Hai lượt phân tích ảnh gốc và ảnh lật được đối chiếu theo vị trí. Khi không khớp tên, ứng dụng ghi “Vật thể”. Phần trăm là điểm nhận diện của mô hình, không thể hiện độ chính xác của kích thước. OpenCV tìm thêm các vùng chữ nhật kể cả khi AI không phát hiện vật. Ứng dụng ưu tiên vật nằm trọn trong ảnh, gần tâm, ẩn các khung không được chọn và bỏ qua người nằm gọn trong khung tranh hoặc màn hình. Nếu vật quá sát mép ảnh, hãy lùi máy để tránh đo thiếu. Khung có thể bao gồm nền, đặc biệt với vật rỗng, cong hoặc bị che. Không dùng kết quả để suy ra chiều sâu vật hay thể tích.

Mô hình [EfficientDet Lite2 của TensorFlow](https://storage.googleapis.com/download.tensorflow.org/models/tflite/task_library/object_detection/android/lite-model_efficientdet_lite2_detection_metadata_1.tflite) có sẵn trong app/src/main/assets/objects.tflite. SHA-256 là 6fd32c84ab1eb0f7e7f3a7a20a20d7df1530daa8378728f7c79571096286bd52.

Đã chạy 11 kiểm thử Java và 7 kiểm thử trên điện thoại Android. Hai kiểm thử bố cục dùng ảnh màn hình riêng desk.png và wall.png trong thư mục kiểm thử tạm. Chúng tự bỏ qua khi không có ảnh. Để chạy lại kiểm thử nhiều vật, tải [ảnh mẫu Google](https://storage.googleapis.com/mediapipe-assets/cats_and_dogs.jpg) vào một thư mục riêng, giữ tên cats_and_dogs.jpg và chạy Gradle connectedDebugAndroidTest với -PvisionFixtures trỏ đến đường dẫn tuyệt đối của thư mục đó. Nếu thiếu ảnh, kiểm thử này được bỏ qua. Chưa đối chiếu kích thước thực tế với thước.


Chọn **Đo ảnh AI** ở trên giữa màn hình.

- **AI · Chụp và đo / Chụp người toàn thân** phân tích một khung hình khi chọn mục. Trước hết hãy lia chậm máy để ARCore nhận diện không gian, sau đó giữ yên, hướng thẳng vào đối tượng. Đặt vật giữa khung hình, chừa nền xung quanh. Chỉ nên có một người đứng thẳng, không che đầu và chân. Kết quả tự hiện theo cm nếu có đủ dữ liệu độ sâu.
- **AI · Chọn ảnh có sẵn / Chọn ảnh người** mở trình chọn tệp hệ thống. Ảnh thường thiếu dữ liệu độ sâu. Ứng dụng sẽ yêu cầu đặt mốc trước khi hiện cm. Nhấn **Đặt mốc**, chạm hai đầu đoạn chuẩn trên ảnh rồi nhập chiều dài thật theo cm. Đoạn chuẩn phải ở cùng khoảng cách với vật, trên mặt phẳng gần song song với màn hình. Ví dụ, dùng đoạn 20 cm trên thước đặt cạnh vật. Có thể đặt mốc khi ảnh chụp thiếu độ sâu.
- Kéo từng chấm vàng để chỉnh cạnh. Nhấn **Sửa khung** rồi chọn hai góc đối diện nếu ứng dụng nhận nhầm nền hoặc thiếu một phần đối tượng. Đổi giữa **Người** và **AI tự động** để phân tích lại. Nút **Đóng** quay về camera.

Đo ảnh không tự lưu ảnh vào thư viện. OpenCV dùng GrabCut để tách vật khỏi nền. ML Kit Selfie Segmentation tách người. PhotoScale dùng độ sâu trung vị trên vùng tách được và tiêu cự từ ma trận chiếu hoặc tỉ lệ mốc. Kích thước là ước tính khung bao ngang × cao theo góc nhìn, không phải phép đo 3D. Vật nghiêng, người ngồi, chân khuất hoặc nền rối dễ làm sai kết quả. Không suy ra chính xác chiều cao người từ ảnh thiếu mốc hoặc thiếu dữ liệu độ sâu.



Với khung chữ nhật, ứng dụng ước tính mặt phẳng từ độ sâu bên trong bốn góc rồi tính trung bình độ dài hai cạnh đối diện trong không gian. Nếu dữ liệu không nhất quán, hãy chụp lại hoặc đặt mốc. Với laptop đang mở và vật không phẳng, số đo khung bao theo ảnh không phải kích thước thân máy hay đường chéo màn hình. Mốc thủ công dùng một tỉ lệ chung, phù hợp nhất với ảnh chụp thẳng.

## Đo trực tiếp


1. Cho phép camera. Hướng máy về vật có họa tiết ở nơi đủ sáng, lia chậm sang hai bên cho đến khi tâm ngắm chuyển vàng.
2. **Khoảng cách** hiện khoảng cách từ camera sau tới vật. Nhấn **+** để giữ con số. Dấu ✓ cho biết số đã khóa, hình camera vẫn thay đổi. Nhấn **×** để tiếp tục đo. Nếu hiện “Mặt phẳng”, giá trị có thể thuộc mặt phẳng phía sau vật.
3. **Hai điểm** đo đoạn thẳng trong không gian. Ngắm điểm đầu, nhấn **+**, di chuyển tâm tới điểm cuối và nhấn **+** lần nữa. Nhấn **↶** để lùi một điểm hoặc **×** để bắt đầu lại. Đổi chế độ sẽ xóa các điểm.
4. Chạm **m** hoặc **cm** ở góc trên phải để đổi đơn vị. Nút tròn bên phải nút **+** chụp ảnh có số đo vào Pictures/DoXa trên Android 10 trở lên. Giữ máy yên khi chụp, nhất là khi đã khóa giá trị.
5. Để thử độ chính xác, đặt tấm bìa có họa tiết cách camera 0,5 m, 1 m và 2 m theo thước dây. Đo 3 lần ở mỗi vị trí. Với Hai điểm, thử hai đầu thước trên mặt bàn. Tránh kính, bề mặt phản chiếu và vùng thiếu sáng. Hiển thị đến cm không đảm bảo sai số chỉ 1 cm.

## Mã nguồn và kiểm thử

MainActivity.java quản lý camera, quyền, phiên ARCore, giao diện và chọn điểm. CameraFeed.java vẽ hình camera bằng OpenGL ES. Range.java tính khoảng cách Euclid và lọc trung vị tối đa 5 mẫu. RangeTest.java kiểm tra phép tính, nhiễu, thay đổi vật và mất dữ liệu.

Đã chạy thành công assembleDebug và testDebugUnitTest với JDK 17, Android SDK 35 và Gradle 8.13. Bản debug đã được thử trên một mẫu điện thoại Android. Chưa đối chiếu sai số với thước thật.

## Tham khảo

Đã khảo sát [ARCoreMeasure](https://github.com/hl3hl3/ARCoreMeasure) và [ReMeasure](https://github.com/Qu4X/ReMeasure). Phần ứng dụng được viết riêng bằng Java theo [ARCore hit tests](https://developers.google.com/ar/develop/java/hit-test/developer-guide). Gradle Wrapper lấy từ [Gradle 8.13](https://github.com/gradle/gradle/tree/v8.13.0) theo Apache 2.0, xem LICENSE-Gradle.txt. Thư viện ARCore tải qua Google Maven theo [điều khoản ARCore](https://developers.google.com/ar/develop/terms).

