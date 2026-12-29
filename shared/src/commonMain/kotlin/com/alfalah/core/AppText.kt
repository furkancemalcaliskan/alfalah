package com.alfalah.core

fun appLanguage(choice: String, systemLanguage: String): String {
    val code = if (choice == "system") systemLanguage.substringBefore('-').substringBefore('_') else choice
    return if (code in setOf("tr", "ar")) code else "en"
}

class AppText(val language: String) {
    fun get(key: String): String = when (key) {
        "homeSubtitle" -> choose("Prayer Times and Qibla Compass", "Namaz Vakitleri ve Kıble Pusulası", "مواقيت الصلاة وبوصلة القبلة")
        "times" -> choose("Prayer times", "Namaz Vakitleri", "مواقيت الصلاة")
        "qibla" -> choose("Qibla", "Kıble", "القبلة")
        "settings" -> choose("Settings", "Ayarlar", "الإعدادات")
        "day" -> choose("Day", "Gün", "اليوم")
        "month" -> choose("Month", "Ay", "الشهر")
        "today" -> choose("Today", "Bugün", "اليوم")
        "returnToday" -> choose("Back to today", "Bugüne Dön", "العودة إلى اليوم")
        "previous" -> choose("Previous", "Önceki", "السابق")
        "next" -> choose("Next", "Sonraki", "التالي")
        "nextPrayer" -> choose("Next prayer", "Sıradaki namaz", "الصلاة التالية")
        "date" -> choose("Date", "Tarih", "التاريخ")
        "hijriDate" -> choose("Hijri", "Hicri", "هجري")
        "fajr" -> choose("Fajr", "İmsak", "الفجر")
        "sunrise" -> choose("Sunrise", "Güneş", "الشروق")
        "dhuhr" -> choose("Dhuhr", "Öğle", "الظهر")
        "asr" -> choose("Asr", "İkindi", "العصر")
        "maghrib" -> choose("Maghrib", "Akşam", "المغرب")
        "isha" -> choose("Isha", "Yatsı", "العشاء")
        "setupLanguage" -> choose("Choose the language you want to use in Al-Falah.", "Al-Falah’ı kullanmak istediğin dili seç.", "اختر اللغة التي تريد استخدامها في الفلاح.")
        "setupTheme" -> choose("Choose how Al-Falah looks.", "Al-Falah’ın görünümünü seç.", "اختر مظهر تطبيق الفلاح.")
        "setupLocation" -> choose("Set a location to see prayer times and find the Qibla.", "Namaz vakitlerini görmek ve kıbleyi bulmak için konumunu seç.", "حدد موقعك لعرض مواقيت الصلاة ومعرفة اتجاه القبلة.")
        "setupBack" -> choose("Back", "Geri", "رجوع")
        "setupNext" -> choose("Next", "İleri", "التالي")
        "setupStart" -> choose("Get started", "Başla", "ابدأ")
        "setupLater" -> choose("Set up later", "Sonra ayarla", "الإعداد لاحقًا")
        "fixCommonIssues" -> choose("Fix common issues", "Yaygın Sorunları Düzelt", "حل المشكلات الشائعة")
        "setupReliability" -> choose("Allow notifications and exact alarms so prayer alerts can arrive on time.", "Namaz bildirimlerinin vaktinde ulaşması için bildirimlere ve kesin alarmlara izin ver.", "اسمح بالإشعارات والمنبهات الدقيقة لتصل تنبيهات الصلاة في موعدها.")
        "allowAccess" -> choose("Grant", "İzin ver", "سماح")
        "accessGranted" -> choose("Granted", "İzin verildi", "مسموح")
        "batteryOptimization" -> choose("Battery optimization", "Pil Optimizasyonu", "تحسين البطارية")
        "batteryOptimizationHelp" -> choose("Review this setting if your phone delays alerts in the background.", "Cihazın arka plandaki bildirimleri geciktiriyorsa bu ayarı kontrol et.", "راجع هذا الإعداد إذا كان جهازك يؤخر التنبيهات في الخلفية.")
        "district" -> choose("District", "İlçe", "المنطقة")
        "noDistrict" -> choose("City only", "Yalnızca İl", "المدينة فقط")
        "retryLocation" -> choose("Try again", "Tekrar dene", "حاول مجددًا")
        "locationNameUnavailable" -> choose("The city name was unavailable.", "Şehir adı bulunamadı.", "تعذر تحديد اسم المدينة.")
        "notificationWidget" -> choose("Notification Center Widget", "Bildirim Merkezi Widget’ı", "أداة مركز الإشعارات")
        "notificationsOn" -> choose("On", "Açık", "مفعّلة")
        "notificationsOff" -> choose("Off", "Kapalı", "متوقفة")
        "country" -> choose("Country", "Ülke", "البلد")
        "city" -> choose("City", "Şehir", "المدينة")
        "scheduleAndMuezzin" -> choose("Schedule and Muezzin", "Program ve Müezzin", "الجدول والمؤذن")
        "muezzin" -> choose("Muezzin", "Müezzin", "المؤذن")
        "soundSystemDefault" -> choose("System default", "Sistem varsayılanı", "إعداد النظام")
        "soundChooseFile" -> choose("Choose an audio file", "Ses dosyası seç", "اختر ملفًا صوتيًا")
        "playSoundPreview" -> choose("Listen", "Dinle", "استمع")
        "stopSoundPreview" -> choose("Stop", "Durdur", "إيقاف")
        "soundUnavailable" -> choose("This sound could not be opened.", "Bu ses açılamadı.", "تعذر فتح هذا الصوت.")
        "currentPrayer" -> choose("Current Prayer", "Şimdiki Vakit", "الوقت الحالي")
        "timeRemaining" -> choose("Time remaining", "Kalan Süre", "الوقت المتبقي")
        "defaultSound" -> choose("Default prayer sound", "Varsayılan Vakit Sesi", "صوت الصلاة الافتراضي")
        "fajrSound" -> choose("Fajr sound", "İmsak Sesi", "صوت الفجر")
        "chooseSound" -> choose("Choose sound", "Ses seç", "اختر الصوت")
        "previewSound" -> choose("Preview", "Dinle", "استمع")
        "stopSound" -> choose("Stop", "Durdur", "إيقاف")
        "prayerSchedule" -> choose("Prayer schedule", "Namaz Programı", "جدول الصلاة")
        "prayerScheduleHelp" -> choose("Choose which prayer times send a notification or play a sound.", "Hangi vakitlerde bildirim ve ses istediğini seç.", "اختر المواقيت التي تريد إشعارًا أو صوتًا لها.")
        "notificationMode" -> choose("Notification", "Bildirim", "إشعار")
        "soundMode" -> choose("Sound", "Ses", "صوت")
        "silentAlerts" -> choose("Silent prayer reminders", "Sessiz namaz hatırlatmaları", "تذكيرات الصلاة الصامتة")
        "appSettings" -> choose("App settings", "Uygulama Ayarları", "إعدادات التطبيق")
        "prayerSettings" -> choose("Prayer settings", "Namaz Ayarları", "إعدادات الصلاة")
        "languageSearch" -> choose("Search languages", "Dil ara", "ابحث عن لغة")
        "clearSearch" -> choose("Clear search", "Aramayı temizle", "امسح البحث")
        "themeColors" -> choose("Theme colors", "Tema Renkleri", "ألوان المظهر")
        "themeDynamic" -> choose("Dynamic color", "Dinamik Renk", "اللون الديناميكي")
        "themeDynamicHelp" -> choose("Change the theme color to match the system colors", "Tema rengini sistem renklerine göre değiştirin", "غيّر لون السمة ليتوافق مع ألوان النظام")
        "themeDefault" -> choose("App default", "Uygulama Varsayılanı", "المظهر الافتراضي")
        "themeEmerald" -> choose("Emerald", "Zümrüt", "زمردي")
        "themeRed" -> choose("Red", "Kırmızı", "أحمر")
        "themePurple" -> choose("Purple", "Mor", "أرجواني")
        "themeViolet" -> choose("Violet", "Menekşe", "بنفسجي")
        "themeYellow" -> choose("Yellow", "Sarı", "أصفر")
        "themeMono" -> choose("Monochrome", "Tek Renk", "أحادي اللون")
        "themeMode" -> choose("Theme mode", "Tema Modu", "وضع المظهر")
        "themeSystemDescription" -> choose("Follow your device appearance.", "Cihazın görünümünü kullan.", "اتبع مظهر الجهاز.")
        "themeDarkDescription" -> choose("Use dark appearance.", "Koyu görünümü kullan.", "استخدم المظهر الداكن.")
        "language" -> choose("App language", "Uygulama Dili", "لغة التطبيق")
        "theme" -> choose("Theme", "Tema", "المظهر")
        "system" -> choose("System default", "Sistem varsayılanı", "إعداد النظام")
        "light" -> choose("Light", "Açık", "فاتح")
        "dark" -> choose("Dark", "Koyu", "داكن")
        "notifications" -> choose("Notifications", "Bildirimler", "الإشعارات")
        "notificationTest" -> choose("Send test notification", "Test bildirimi gönder", "أرسل إشعارًا تجريبيًا")
        "notificationTiming" -> choose("Notification timing", "Bildirim Zamanı", "توقيت الإشعار")
        "notificationRefreshTitle" -> choose("Renew prayer notifications", "Namaz Bildirimlerini Yenile", "جدّد إشعارات الصلاة")
        "notificationRefreshBody" -> choose("Open Al-Falah to schedule prayer notifications for the coming days.", "Önümüzdeki günlerin namaz bildirimlerini planlamak için Al-Falah’ı aç.", "افتح الفلاح لجدولة إشعارات الصلاة للأيام القادمة.")
        "prayerAlerts" -> choose("Prayer reminders", "Namaz vakti hatırlatmaları", "تذكيرات الصلاة")
        "alertLead" -> choose("Remind me", "Hatırlatma zamanı", "وقت التذكير")
        "onTime" -> choose("At prayer time", "Vaktinde", "عند دخول الوقت")
        "location" -> choose("Location", "Konum", "الموقع")
        "chooseLocation" -> choose("Set your location", "Konumunu seç", "حدد موقعك")
        "locationHelp" -> choose("Prayer times and Qibla use your location.", "Namaz vakitleri ve kıble konumuna göre hesaplanır.", "تُحسب مواقيت الصلاة والقبلة حسب موقعك.")
        "currentLocation" -> choose("Use current location", "Mevcut konumu kullan", "استخدم الموقع الحالي")
        "deviceLocation" -> choose("Current location", "Mevcut konum", "الموقع الحالي")
        "locationFailure" -> choose("Couldn't get a location. Try again or choose a city.", "Konum alınamadı. Tekrar dene veya bir şehir seç.", "تعذر تحديد الموقع. حاول مجددًا أو اختر مدينة.")
        "locating" -> choose("Getting location…", "Konum alınıyor…", "جارٍ تحديد الموقع…")
        "searchLocation" -> choose("Search locations", "Konum ara", "ابحث عن موقع")
        "noLocationMatch" -> choose("No matching locations", "Eşleşen konum yok", "لا توجد مواقع مطابقة")
        "iosSoundLimit" -> choose("Prayer alerts use up to the first 29 seconds of the selected file.", "Vakit bildirimleri, seçilen sesin ilk 29 saniyesine kadarını çalar.", "تشغّل تنبيهات الصلاة أول 29 ثانية على الأكثر من الملف المحدد.")
        "searchCity" -> choose("Search cities", "Şehir ara", "ابحث عن مدينة")
        "save" -> choose("Save", "Kaydet", "حفظ")
        "cities" -> choose("Cities", "Şehirler", "المدن")
        "noCity" -> choose("No matching cities", "Eşleşen şehir yok", "لا توجد مدن مطابقة")
        "calculation" -> choose("Calculation", "Hesaplama", "الحساب")
        "manualAdjustments" -> choose("Manual adjustment", "Manuel Düzeltme", "التعديل اليدوي")
        "manualAdjustmentsHelp" -> choose("Set an offset in minutes for each time to match your local timetable.", "Yerel namaz takvimine uymak için her vakti dakika olarak ileri veya geri al.", "قدّم أو أخّر كل وقت بالدقائق ليتوافق مع التقويم المحلي.")
        "resetAdjustments" -> choose("Reset adjustments", "Düzeltmeleri Sıfırla", "إعادة ضبط التعديلات")
        "decreaseAdjustment" -> choose("Subtract one minute", "Bir dakika azalt", "أنقص دقيقة")
        "increaseAdjustment" -> choose("Add one minute", "Bir dakika artır", "أضف دقيقة")
        "method" -> choose("Calculation method", "Hesaplama yöntemi", "طريقة الحساب")
        "turkey" -> choose("Turkey (Diyanet parameters)", "Türkiye (Diyanet parametreleri)", "تركيا (معايير ديانت)")
        "world" -> choose("Muslim World League", "Dünya Müslümanlar Birliği", "رابطة العالم الإسلامي")
        "egypt" -> choose("Egyptian General Authority", "Mısır Genel Araştırma Kurumu", "الهيئة المصرية العامة للمساحة")
        "makkah" -> choose("Umm al-Qura", "Ümmü’l-Kurâ", "أم القرى")
        "karachi" -> choose("Karachi", "Karaçi", "كراتشي")
        "northAmerica" -> choose("North America (ISNA)", "Kuzey Amerika (ISNA)", "أمريكا الشمالية (ISNA)")
        "calculationNote" -> choose("Times are calculated offline and may differ from your local timetable.", "Vakitler çevrimdışı hesaplanır ve yerel takvimden farklı olabilir.", "تُحسب المواقيت دون اتصال وقد تختلف عن التقويم المحلي.")
        "unavailable" -> choose("Prayer times could not be calculated for this date and location.", "Bu tarih ve konum için vakitler hesaplanamadı.", "تعذر حساب المواقيت لهذا التاريخ والموقع.")
        "widgets" -> choose("Widgets", "Widget’lar", "الأدوات المصغرة")
        "widgetDisplay" -> choose("Widget display", "Widget görünümü", "عرض الأداة المصغرة")
        "dailyTimes" -> choose("Daily times", "Günlük vakitler", "المواقيت اليومية")
        "about" -> choose("About Us", "Hakkımızda", "حول التطبيق")
        "appVersion" -> choose("App Version", "Uygulama Sürümü", "إصدار التطبيق")
        "versionCopied" -> choose("Version copied", "Sürüm kopyalandı", "تم نسخ الإصدار")
        "sourceCode" -> choose("Source Code", "Kaynak Kodu", "الشفرة المصدرية")
        "privacyPolicy" -> choose("Privacy Policy", "Gizlilik Politikası", "سياسة الخصوصية")
        "compass" -> choose("Compass", "Pusula", "البوصلة")
        "north" -> choose("N", "K", "ش")
        "east" -> choose("E", "D", "ق")
        "south" -> choose("S", "G", "ج")
        "west" -> choose("W", "B", "غ")
        "trueNorth" -> choose("Bearing from true north", "Gerçek kuzeye göre açı", "الزاوية من الشمال الحقيقي")
        "compassUnavailable" -> choose("Live compass is unavailable. The arrow shows the bearing from true north.", "Canlı pusula kullanılamıyor. Ok, gerçek kuzeye göre yönü gösterir.", "البوصلة المباشرة غير متاحة. يوضح السهم الاتجاه نسبةً إلى الشمال الحقيقي.")
        "compassGuide" -> choose("Hold your phone flat and turn toward the arrow.", "Telefonunu düz tut ve okun gösterdiği yöne dön.", "أمسك هاتفك بشكل أفقي واتجه نحو السهم.")
        "aligned" -> choose("Facing the Qibla", "Kıbleye dönüksün", "أنت باتجاه القبلة")
        "close" -> choose("Close", "Kapat", "إغلاق")
        "continue" -> choose("Continue", "Devam", "متابعة")
        "systemSettings" -> choose("Open system settings", "Sistem ayarlarını aç", "افتح إعدادات النظام")
        "locationPermission" -> choose("Allow device location to calculate local prayer times.", "Yerel namaz vakitlerini hesaplamak için konum izni ver.", "اسمح بالوصول إلى الموقع لحساب مواقيت الصلاة المحلية.")
        "notificationPermission" -> choose("Allow notifications to receive prayer reminders.", "Namaz vakti hatırlatmaları için bildirimlere izin ver.", "اسمح بالإشعارات لتلقي تذكيرات الصلاة.")
        "exactAlarms" -> choose("Allow precise reminders", "Zamanında bildirimlere izin ver", "اسمح بالتذكيرات الدقيقة")
        "exactAlarmNote" -> choose("Without this permission, reminders may arrive late.", "Bu izin olmadan hatırlatmalar gecikebilir.", "قد تتأخر التذكيرات دون هذا الإذن.")
        else -> key
    }

    fun adjustmentSummary(count: Int): String = choose(
        if (count == 1) "1 prayer time adjusted" else "$count prayer times adjusted",
        "$count vakit için düzeltme var",
        "تم تعديل $count من مواقيت الصلاة",
    )

    fun adjustmentMinutes(minutes: Int): String {
        val signed = when {
            minutes > 0 -> "+$minutes"
            minutes < 0 -> "−${-minutes}"
            else -> "0"
        }
        return choose("$signed min", "$signed dk", "$signed د")
    }

    fun unavailablePrayerDate(date: String): String = choose(
        "Prayer times for $date could not be calculated. Review the calculation method or check a local timetable.",
        "$date için namaz vakitleri hesaplanamadı. Hesaplama yöntemini kontrol et veya bulunduğun yerin namaz takvimine bak.",
        "تعذّر حساب مواقيت الصلاة ليوم $date. راجع طريقة الحساب أو تحقّق من التقويم المحلي.",
    )

    fun minutesBefore(minutes: Int): String = if (minutes == 0) get("onTime")
    else choose("$minutes min before", "$minutes dk önce", "قبل $minutes د")

    fun prayerNotificationBody(time: String?, offsetMinutes: Int): String? {
        if (offsetMinutes == 0) return time
        val minutes = kotlin.math.abs(offsetMinutes)
        val duration = if (minutes == 1) "1 minute" else "$minutes minutes"
        return if (offsetMinutes < 0) {
            choose("In $duration", "$minutes dakika sonra", "بعد $minutes دقيقة")
        } else {
            choose("$duration ago", "$minutes dakika önce", "قبل $minutes دقيقة")
        }
    }

    fun reminderTime(offsetMinutes: Int): String = if (offsetMinutes <= 0) minutesBefore(-offsetMinutes)
    else choose("$offsetMinutes min after", "$offsetMinutes dk sonra", "بعد $offsetMinutes د")

    fun hoursAndMinutes(hours: Long, minutes: Long): String =
        if (hours == 0L) choose("$minutes min", "$minutes dk", "$minutes د")
        else choose("$hours h $minutes min", "$hours sa $minutes dk", "$hours س $minutes د")

    fun choose(english: String, turkish: String, arabic: String): String = when (language) {
        "tr" -> turkish
        "ar" -> arabic
        else -> english
    }
}
