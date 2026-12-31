# LumaCue · نسخهٔ آزمایشی ۰٫۱

کنترل یک نور از طریق بلوتوث گوشی اندرویدی. این نسخه مستقل از سازنده است. برای اولین آزمایش از یک **PavoTube II 6C با پروفایل BLE UART** استفاده کن. نام مدل به‌تنهایی سازگاری فریمور را تضمین نمی‌کند.

## اولین تست

۱. روی گوشی با اندروید ۸ به بالا برنامه را باز کن. «امتحان با چراغ مجازی» برای تمرین است. هیچ ارتباط رادیویی در این حالت برقرار نمی‌شود.

۲. بیرون از زمان ضبط، چراغ را روشن و برای نمونه روی ۲۰٪ بگذار. در حالت شارژِ خاموش ممکن است بلوتوث دیده شود ولی پاسخی نیاید. برنامه‌های متصل مثل NANLINK را قطع کن. برای این تست نیازی به بازنشانی کارخانه‌ای یا آپدیت اجباری نیست.

۳. «جست‌وجوی نور» را بزن. در اندروید ۱۲ به بعد مجوز دستگاه‌های نزدیک و در ۸ تا ۱۱ مجوز مکان و روشن بودن سرویس مکان برای جست‌وجو لازم است. فهرست اولیه احتمالی است. «نمایش همه» دستگاه‌هایی با نام ناشناخته را هم نشان می‌دهد. نام، شدت سیگنال و انتهای نشانی برای تشخیص دستگاه روی گوشی دیده می‌شوند.

۴. چراغ خودت را انتخاب کن. «اتصال 6C» ابتدا به دنبال سرویس و کانال‌های مشخص می‌گردد و فقط مقدار شدت را می‌پرسد. تا پاسخ معتبر نیاید، دکمهٔ اعمال فعال نمی‌شود. اگر دستگاه دیگری داری، «فقط بررسی» مشخصات سرویس‌ها را بدون ارسال فرمان کنترلی گزارش می‌کند. در نسخهٔ فعلی Mesh و مدل FS-300B و بقیهٔ خانواده‌ها در حالت کنترل پشتیبانی نمی‌شوند.

۵. عدد «پاسخ چراغ» را با نمایشگر خود نور مقایسه کن. برای نمونه اگر نور ۲۰٪ بود، هدف را با دکمهٔ مثبت به ۲۵٪ برسان. «فوری» را انتخاب کن و «اعمال» را بزن. با حرکت اسلایدر به‌تنهایی چیزی ارسال نمی‌شود. اپ بعد از ارسال مقدار را دوباره می‌خواند. این پاسخ مقدار تنظیم‌شدهٔ چراغ است، نه اندازه‌گیری لوکس یا تأیید خروجی نوری.

۶. برای برگشت به ۲۰٪، زمان ۲، ۵ یا ۱۰ ثانیه را انتخاب کن و «فید به» را بزن. زمان تقریبی است. فید در گوشی و با گام‌های صحیح اجرا می‌شود. در تغییر خیلی کوچک، پله‌ها محسوس‌اند. «توقف فید» فرمان‌های بعدی را لغو می‌کند. یک فرمان از قبل ارسال‌شده ممکن است تکمیل شود. برنامه را روی صفحه نگه دار. رفتن به پس‌زمینه یا قطع ارتباط فید را متوقف می‌کند و نور به مقدار قبلی برنمی‌گردد.

۷. برای آزمایش دمای رنگ، ابتدا حالت CCT را روی چراغ انتخاب و بعد در برنامه «دمای رنگ» را بزن. دامنهٔ هدف ۲۷۰۰ تا ۷۵۰۰ کلوین با گام ۵۰ است. برنامه خودش حالت چراغ را تغییر نمی‌دهد. اگر پاسخ این بخش نیامد، به «شدت نور» برگرد.

## عیب‌یابی و حریم خصوصی

- اگر مقدار روی چراغ دستی عوض شد، «خواندن دوباره» را بزن. پایش دائمی انجام نمی‌شود.
- اگر پاسخی نرسد، فقط درخواست خواندن تکرار می‌شود. نوشتن خودکار تکرار نمی‌شود. قبل از تلاش دوباره وضعیت واقعی را روی خود چراغ ببین.
- در صورت ناسازگاری، «گزارش اتصال» و سپس «کپی گزارش» را بزن. گزارش را همراه مدل، نسخهٔ فریمور و نتیجهٔ مشاهده‌شده نگه دار. در صورت تمایل به اشتراک، خودت آن را مرور و ارسال کن. این نسخه گزارش را جایی نمی‌فرستد.
- گزارش در حافظهٔ موقت است و با شروع جست‌وجوی بعدی یا تمرین پاک می‌شود. شامل نسخهٔ اندروید، شناسه و ویژگی سرویس‌ها، وضعیت ارتباط و مقادیر کنترلی است. نام و نشانی بلوتوث در گزارش نوشته نمی‌شوند. برنامه مجوز اینترنت، مخاطبان، دوربین یا فایل نمی‌گیرد.
- گروه‌بندی، زمان‌بندی چند نور، تغییر حالت HSI، افکت و اتصال به دوربین در این نسخه پیاده نشده‌اند.

## Build

Open the folder containing settings.gradle in Android Studio. Use JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. The official wrapper downloads Gradle on first build. There are no external app runtime dependencies. Java source, minSdk 26, targetSdk 35.

```sh
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows use gradlew.bat. A locally generated debug key differs from the key used for the supplied standalone test APK. If Android reports a signature mismatch, keep any needed diagnostic report and uninstall that test version before installing your own build. No signing key is included.

## Local logic tests

Run `sh tests/run.sh` with a JDK. The tests run without Android SDK, an emulator or Bluetooth. They verify the public short-frame vectors, noisy and fragmented notifications, parameter bounds, stale replies, GATT vs fixture acknowledgements, failures, retries, confirmation reads, paced fades, stop and teardown.

## Structure

- Pavo.java defines only short frames for brightness and CCT. Notifications must pass framing, checksum, parameter, sequence, and range validation.
- UartLink.java checks the exact service, TX, RX and CCCD and serializes setup. Inspection mode stops after service discovery. It never writes a setting.
- ControlSession.java contains a per-fixture state machine on one event loop, independent of the Android framework. It re-reads the initial dimmer for fades, spaces updates by at least 155 ms after transport ACK and checks the final setting. It does not provide hard realtime synchronization.
- MainActivity.java owns runtime permissions, a 15-second foreground scan, diagnostics, and one transport per session. The in-app simulator is local and does not access the Bluetooth adapter.
- Console.java, Ui.java and Artwork.java implement the Persian user interface. See NOTICE.md for attribution.

## Build and test notes

A second build path is provided for Linux or macOS with Bash, zip, a JDK and the SDK components above installed. Set ANDROID_HOME to the SDK root and run `bash scripts/build-local.sh`. This offline route uses aapt2, the Java compiler, D8, zipalign and apksigner. Output goes to build/LumaCue.apk. It creates a local test key in the ignored build directory. Use a separate production signing workflow before distribution.

The second suite in tests/run.sh uses small Java test doubles from tests/fakes, outside the app source set. It covers API branching, descriptors, notification setup, callbacks and refusal to write in inspection mode or when the UART service is incomplete. It does not emulate RF behavior or replace testing with a physical fixture.
