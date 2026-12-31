package com.thakkir.shared

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.thakkir.shared.data.SebhaCounter
import kotlinx.datetime.*
import kotlin.time.Clock

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.*
import kotlin.time.Instant

internal fun methodName(ar: Boolean, method: String) = if (!ar) method.replace('_', ' ') else
    listOf("الهيئة المصرية", "رابطة العالم الإسلامي", "أم القرى", "دبي", "كراتشي", "أمريكا الشمالية")[methods.indexOf(method)]

@Composable
internal fun LocationPanel(ar: Boolean, current: Place, counter: SebhaCounter, close: () -> Unit) {
    var name by remember { mutableStateOf(current.name) }
    var lat by remember { mutableStateOf(current.latitude.toString()) }
    var lon by remember { mutableStateOf(current.longitude.toString()) }
    var zone by remember { mutableStateOf(current.zoneId) }
    var method by remember { mutableStateOf(current.method) }
    var error by remember { mutableStateOf(false) }
    fun save(place: Place) {
        counter.practice { it.copy(place = place) }
        close()
    }
    Sheet(ar.tr("Location", "الموقع"), ar, close) {
        BasicText(ar.tr("Choose a city or enter coordinates. No GPS required.",
            "اختر مدينة أو أدخل الإحداثيات دون استخدام نظام تحديد المواقع."), style = typeStyle(ar, 16, Muted))
        Options {
            cities.forEachIndexed { i, city ->
                Pill(ar.tr(city.name, city.arabic), "city$i", city == current) { save(city) }
            }
        }
        Field(ar, ar.tr("City", "المدينة"), "cityName", name) { name = it }
        Field(ar, ar.tr("Latitude (−65 to 65)", "خط العرض (من −٦٥ إلى ٦٥)"), "latitude", lat) { lat = it }
        Field(ar, ar.tr("Longitude (−180 to 180)", "خط الطول (من −١٨٠ إلى ١٨٠)"), "longitude", lon) { lon = it }
        Field(ar, ar.tr("Time zone", "المنطقة الزمنية") + " · Africa/Cairo", "zone", zone, 80) { zone = it }
        if (zone !in TimeZone.availableZoneIds) Options {
            TimeZone.availableZoneIds.filter { it.contains(zone.trim(), true) }.sorted().take(4).forEach {
                Pill(it, "tz$it", false) { zone = it }
            }
        }
        BasicText(ar.tr("Calculation method", "طريقة الحساب"), style = typeStyle(ar, 17, Ink, true))
        Options {
            methods.forEach { m -> Pill(methodName(ar, m), m, method == m) { method = m } }
        }
        if (error) BasicText(ar.tr("Check the name, coordinates and time zone. Polar areas are unsupported.",
            "تحقق من الاسم والإحداثيات والتوقيت. المناطق القطبية غير مدعومة."), style = typeStyle(ar, 16, Ink, true))
        Pill(ar.tr("Save location", "حفظ الموقع"), "savePlace", true) {
            val candidate = runCatching {
                Place(name.trim(), cities.find { it.name == name.trim() }?.arabic ?: name.trim(),
                    lat.trim().toDouble(), lon.trim().toDouble(), zone.trim(), method)
                    .also { prayerDay(Clock.System.now(), it) }
            }.getOrNull()
            if (candidate == null) error = true else save(candidate)
        }
    }
}

@Composable
internal fun Journal(ar: Boolean, p: Practice, counter: SebhaCounter, close: () -> Unit) {
    val today = currentDay(p.place)
    var offset by remember { mutableIntStateOf(0) }
    val date = today.minus(offset, DateTimeUnit.DAY)
    val marked = Prayer.entries.count { p["$date/$it/done"] != null }
    @Composable fun mark(title: String, id: String, group: String = "day") {
        val key = "$date/$group/$id"
        val active = p[key] != null
        Pill((if (active) "✓ " else "") + title, "$group/$id", active) {
            counter.practice { it.toggle(key) }
        }
    }
    Sheet(ar.tr("Prayer log", "سجل الصلاة"), ar, close) {
        BasicText("$date  ·  $marked / 5".digits(ar), style = typeStyle(ar, 22, Teal, true))
        BasicText(ar.tr("A new day begins at Fajr. Tap again to undo.", "يبدأ يوم جديد بالفجر. اضغط مجددًا للتراجع."),
            style = typeStyle(ar, 15, Muted))
        Options {
            Pill(ar.tr("Previous", "السابق"), "previousDay", false) { offset++ }
            if (offset > 0) {
                Pill(ar.tr("Next", "التالي"), "nextDay", false) { offset-- }
                Pill(ar.tr("Today", "اليوم"), "today", true) { offset = 0 }
            }
        }
        Prayer.entries.forEach { prayer ->
            val group = prayer.name
            val key = "$date/$group/"
            Panel {
                BasicText(ar.tr(prayer.english, prayer.arabic), style = typeStyle(ar, 21, Teal, true))
                Options {
                    mark(ar.tr("Fard", "الفرض"), "done", group)
                    mark(ar.tr("Sunnah", "السنة"), "sunnah", group)
                    mark(ar.tr("Adhkar", "الأذكار"), "adhkar", group)
                    mark(ar.tr("Makeup", "قضاء"), "makeup", group)
                }
                val places = mapOf("mosque" to ar.tr("Mosque", "المسجد"), "home" to ar.tr("Home", "البيت"),
                    "other" to ar.tr("Other", "أخرى"))
                Options {
                    places.forEach { (id, label) ->
                        Pill(label, "$group/$id", p[key + id] != null) {
                            counter.practice { old ->
                                val clean = places.keys.fold(old) { state, k -> state.put(key + k, null) }
                                if (old[key + id] != null) clean else clean.toggle(key + id)
                            }
                        }
                    }
                }
            }
        }
        Panel {
            BasicText(ar.tr("Other worship", "عبادات أخرى"), style = typeStyle(ar, 19, Teal, true))
            Options {
                mark(ar.tr("Duha", "الضحى"), "duha")
                mark(ar.tr("Witr", "الوتر"), "witr")
                mark(ar.tr("Night prayer", "قيام الليل"), "night")
                mark(ar.tr("Fasting", "الصيام"), "fast")
            }
        }
    }
}

@Composable
internal fun QiblaPanel(ar: Boolean, place: Place, device: Device, dismiss: () -> Unit) {
    val heading = device.heading
    DisposableEffect(Unit) {
        device.compass(true)
        onDispose { device.compass(false) }
    }
    val bearing = place.bearing
    val accent = Teal
    val line = LocalPalette.current.line
    Sheet(ar.tr("Qibla", "القبلة"), ar, dismiss) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(ar.tr(place.name, place.arabic), style = typeStyle(ar, 22, Ink, true))
            val degrees = (bearing * 10).roundToInt() / 10.0
            BasicText("$degrees°".digits(ar) + ar.tr(" from true north", " من الشمال الحقيقي"),
                Modifier.testTag("bearing"), style = typeStyle(ar, 20, Teal, true))
            Box(Modifier.padding(vertical = 16.dp).size(258.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2
                    drawCircle(line, r * .98f, style = Stroke(2.dp.toPx()))
                    rotate(-(heading ?: 0f)) {
                        repeat(72) { i ->
                            rotate(i * 5f) {
                                drawLine(if (i % 6 == 0) accent else line, Offset(r, r*.06f),
                                    Offset(r, if (i % 6 == 0) r*.17f else r*.11f), 2.dp.toPx())
                            }
                        }
                        drawCircle(Color(0xFFB58F4F), r*.045f, Offset(r, r*.11f))
                        rotate(bearing.toFloat()) {
                            drawPath(Path().apply {
                                moveTo(r, r*.22f)
                                lineTo(r*.81f, r*1.14f)
                                lineTo(r, r*1.03f)
                                lineTo(r*1.19f, r*1.14f)
                                this.close()
                            }, accent)
                            drawLine(accent, center, Offset(r, r*1.65f), 3.dp.toPx())
                        }
                    }
                    drawCircle(Color(0xFFB58F4F), r*.065f)
                }
            }
        }
        Panel {
            BasicText(if (heading == null) ar.tr("Manual alignment", "توجيه يدوي")
                else ar.tr("Live compass", "بوصلة مباشرة"), Modifier.testTag("compassMode"),
                style = typeStyle(ar, 19, Teal, true))
            BasicText(if (heading == null) ar.tr(
                "No reliable compass reading. Lay the phone flat and point its top toward true north using a map. The green arrow points to the Qibla.",
                "لا تتوفر قراءة موثوقة للبوصلة. ضع الهاتف أفقيًا ووجّه أعلاه نحو الشمال الحقيقي باستخدام خريطة. يشير السهم الأخضر إلى القبلة.")
                else ar.tr("Hold flat, away from metal. Turn until the green arrow points up. The gold dot marks north.",
                    "أمسك الهاتف أفقيًا بعيدًا عن المعادن ودر حتى يشير السهم للأعلى. النقطة الذهبية تشير إلى الشمال."),
                style = typeStyle(ar, 17))
        }
    }
}

@Composable
internal fun AlertPanel(ar: Boolean, device: Device, allowed: Boolean, settings: () -> Unit, place: Place, now: Instant, close: () -> Unit) {
    val player by rememberUpdatedState(device)
    DisposableEffect(Unit) {
        onDispose { if (player.playing) player.preview() }
    }
    val config = device.alerts
    val update = device.schedule
    Sheet(ar.tr("Prayer alerts", "تنبيهات الصلاة"), ar, close) {
        if (!allowed) Choice(ar, ar.tr("Allow notifications", "تفعيل الإشعارات"), "permission",
            ar.tr("Enable in Android settings first", "فعّلها من إعدادات أندرويد أولًا"), click = settings)
        if (!device.exact) Choice(ar, ar.tr("Allow precise alarms", "السماح بالمنبهات الدقيقة"), "exact",
            ar.tr("Android may delay alerts without this access.", "قد تتأخر التنبيهات دون هذا الإذن."), click = device.requestExact)
        if (device.failed) BasicText(ar.tr("Check location and alarm access.", "راجع الموقع وأذونات التنبيه."), style = typeStyle(ar, 16))
        Panel {
            val first = remember(now, place, config) { runCatching { plan(now, place, config).firstOrNull() }.getOrNull() }
            BasicText(if (first == null || !allowed) ar.tr("Alerts off", "التنبيهات متوقفة") else
                ar.tr("Next alert", "التنبيه التالي") + " · " + ar.tr(first.prayer.english, first.prayer.arabic) +
                    " " + PrayerTime(first.prayer, first.at, place.zone).time.digits(ar),
                style = typeStyle(ar, 19, Teal, true))
            Options {
                Prayer.entries.forEach { prayer ->
                    val on = prayer in config.enabled
                    Pill(ar.tr(prayer.english, prayer.arabic), "notify$prayer", on) {
                        if (!allowed && !on) settings() else update(config.copy(enabled =
                            if (on) config.enabled - prayer else config.enabled + prayer))
                    }
                }
                Pill(ar.tr("Mute all", "كتم الكل"), "muteAll", false) { update(config.copy(enabled = emptySet())) }
            }
        }
        Panel {
            BasicText(ar.tr("At prayer time", "عند دخول الوقت"), style = typeStyle(ar, 18, Ink, true))
            Options {
                Pill(ar.tr("Silent", "صامت"), "silent", !config.adhan) { update(config.copy(adhan = false)) }
                Pill(ar.tr("Adhan", "الأذان"), "adhan", config.adhan) { update(config.copy(adhan = true)) }
                Pill(if (device.playing) ar.tr("Stop", "إيقاف") else ar.tr("Preview", "استماع"), "play", false, device.preview)
            }
            BasicText(ar.tr("Android controls notification sound and duration. Recording by Aishatu98 · CC0",
                "يتحكم أندرويد بصوت الإشعار ومدته. تسجيل Aishatu98 · CC0"), style = typeStyle(ar, 14, Muted))
        }
        Panel {
            BasicText(ar.tr("Early reminder · minutes", "تذكير مبكر بالدقائق"), style = typeStyle(ar, 18, Ink, true))
            Options {
                listOf(0, 5, 10, 15).forEach { n ->
                    Pill(if (n == 0) ar.tr("Off", "إيقاف") else n.toString().digits(ar), "lead$n", config.lead == n) {
                        update(config.copy(lead = n))
                    }
                }
            }
            Pill(ar.tr("Iqamah · +15 min", "تذكير الإقامة بعد ١٥ دقيقة"), "iqamah", config.iqamah) {
                update(config.copy(iqamah = !config.iqamah))
            }
        }
    }
}
