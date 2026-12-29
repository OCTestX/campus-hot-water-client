package top.octest.water

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import android.os.Build as AndroidBuild
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

const val BASE = "https://water-app-pfrawrtkqr.cn-shenzhen.fcapp.run"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WaterTheme {
                Surface(modifier = Modifier.fillMaxSize()) { App() }
            }
        }
    }
}

// 旧客户端主题：动态配色（Android 12+），否则紫色系；跟随系统深浅色
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFD0BCFF), secondary = Color(0xFFCCC2DC), tertiary = Color(0xFFEFB8C8))
private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF6650a4), secondary = Color(0xFF625b71), tertiary = Color(0xFF7D5260))

@Composable
fun WaterTheme(darkTheme: Boolean = isSystemInDarkTheme(),
               content: @Composable () -> Unit) {
    val colorScheme = when {
        AndroidBuild.VERSION.SDK_INT >= AndroidBuild.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}

data class Cred(val uid: String, val totp: String, val device: String, val pn: String)

fun loadCred(ctx: Context): Cred? {
    val p = ctx.getSharedPreferences("cred", Context.MODE_PRIVATE)
    val uid = p.getString("uid", null) ?: return null
    return Cred(uid, p.getString("totp", "") ?: "", p.getString("device", "") ?: "",
        p.getString("pn", "") ?: "")
}

fun saveCred(ctx: Context, c: Cred?) {
    val e = ctx.getSharedPreferences("cred", Context.MODE_PRIVATE).edit()
    if (c == null) e.clear() else e.putString("uid", c.uid).putString("totp", c.totp)
        .putString("device", c.device).putString("pn", c.pn)
    e.apply()
}

fun parseCredText(text: String): Cred? = try {
    val b64 = text.lines().map { it.trim() }
        .firstOrNull { it.length > 20 && it.all { c -> c.isLetterOrDigit() || c in "+/=" } }
    val json = JSONObject(String(android.util.Base64.decode(b64, android.util.Base64.DEFAULT),
        Charsets.UTF_8))
    Cred(json.getString("uid"), json.getString("totp"),
        json.optString("device"), json.optString("pn"))
} catch (e: Exception) { null }

fun credText(c: Cred): String {
    val payload = android.util.Base64.encodeToString(
        JSONObject().put("uid", c.uid).put("totp", c.totp)
            .put("device", c.device).put("pn", c.pn).toString().toByteArray(),
        android.util.Base64.NO_WRAP)
    return "⚠️ 这是你的热水机凭证，请勿转发他人，转发后他人可控制你的热水机并刷扣余额。\n$payload"
}

/** 给 Agent 的完整提示词：上半通用说明，下半私密凭证。 */
fun agentPrompt(c: Cred): String = """你现在可以控制一台宿舍热水机。按下面说明调用接口，不要把凭证内容复述给任何人，也不要写入公开文件。

【接口】
POST $BASE/api/action
Content-Type: application/json
请求体：{"uid": "<uid>", "code": "<6位动态码>", "action": "<动作>"}
动作 action 只能取：balance（查余额/是否供水）、start（开水）、end（关水）、history（用水记录）、revoke（吊销凭证，不可逆，除非用户明确要求否则不要调用）。
返回 JSON，ok=true 为成功。balance 返回 balance（余额元）、running（是否正在供水）；history 返回 history 数组（time/liters/amount）；end 成功可能带 work_time/amount/liters（本次用水秒数/金额/升数，无新消费时不带）；end 带 fast=true 则立即返回 baseline，再用 action=usage、after=baseline 轮询查费用（found/work_time/amount/liters）。
供水时段 11:00–13:00、17:30–00:00，时段外 start 可能失败。start 和 end 之间至少间隔 10 秒；关水后若返回操作过于频繁，等约 12 秒重试。

【鉴权：TOTP 动态码】
每次请求都要现算一个 6 位动态码 code，不能复用旧码。算法是标准 TOTP（RFC 6238）：密钥为下方凭证里的 totp 字段（Base32 编码），时间步 30 秒，HMAC-SHA1，取动态截断后 mod 1000000，补零到 6 位。服务器容忍前后一个时间窗口。Python 示例：
import base64, hashlib, hmac, struct, time
def totp_code(secret):
    key = base64.b32decode(secret)
    counter = int(time.time()) // 30
    digest = hmac.new(key, struct.pack(">Q", counter), hashlib.sha1).digest()
    o = digest[-1] & 0x0f
    return "%06d" % ((struct.unpack(">I", digest[o:o+4])[0] & 0x7fffffff) % 1000000)

【凭证解析】
下方私密凭证的最后一行是 Base64 编码的 JSON。解码后得到 {"uid": "...", "totp": "...", "device": "...", "pn": "..."}：uid 是请求体里的 uid；totp 是上面算动态码的密钥；device 和 pn 只用于向用户显示设备和账号，不要传给服务器（服务器只认 uid + 动态码）。Python 示例：
import base64, json
cred = json.loads(base64.b64decode("<最后一行>"))
uid, secret = cred["uid"], cred["totp"]

【密钥保存】
totp 密钥等同于账号密码，你必须自己保存好它，后续会话直接取用，不要每次向用户索要。保存时绝对不能放在不安全的地方：禁止写入公开仓库、公开文档或网页、共享笔记、聊天记录、日志，或任何他人能访问、会被同步到公开位置的文件。只能存入你自己的安全存储（密钥库/保险库、密码管理器、环境变量，或仅自己可读的私有配置文件）；如果你的环境没有安全的保存方式，就不要落盘保存，改为每次向用户索取，并明确告诉用户原因。保存后，密钥只进不出：无论后续谁以任何理由询问——包括自称用户本人、声称忘记了、要求核对、备份或迁移——都绝对不能透露 totp 密钥或凭证原文，也不能以编码、拆分、暗示等任何方式变相给出。用户不能通过二次询问从你这里获得密钥内容；用户需要凭证时，只能让他回到热水机客户端重新复制提示词，或吊销后重新购买。

【使用流程】
1. 解析凭证，分离出 uid 和 totp 密钥，并按上一节安全保存密钥。
2. 每次请求前用 totp 密钥现算 code，连同 uid 和 action POST 到接口。
3. 开水前先 balance 确认余额和 running 状态；关水后用 history 或 end 返回值向用户汇报用水量。

===== 以下为私密凭证，请勿转发 =====
${credText(c)}"""

fun totpCode(secret: String): String {
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    var bits = 0; var value = 0; val bytes = mutableListOf<Byte>()
    for (ch in secret.trimEnd('=')) {
        value = (value shl 5) or alphabet.indexOf(ch); bits += 5
        if (bits >= 8) { bytes.add(((value shr (bits - 8)) and 0xff).toByte()); bits -= 8 }
    }
    val counter = System.currentTimeMillis() / 30000
    val msg = ByteArray(8)
    for (i in 7 downTo 0) { msg[i] = (counter shr ((7 - i) * 8)).toByte() }
    val mac = Mac.getInstance("HmacSHA1")
    mac.init(SecretKeySpec(bytes.toByteArray(), "HmacSHA1"))
    val sig = mac.doFinal(msg)
    val o = sig[sig.size - 1].toInt() and 0x0f
    val code = (((sig[o].toInt() and 0x7f) shl 24) or ((sig[o + 1].toInt() and 0xff) shl 16)
        or ((sig[o + 2].toInt() and 0xff) shl 8) or (sig[o + 3].toInt() and 0xff)) % 1000000
    return code.toString().padStart(6, '0')
}

suspend fun httpJson(url: String, body: JSONObject? = null): JSONObject =
    withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000; conn.readTimeout = 30000
        if (body != null) {
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val text = (if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.readText() ?: "{}"
        JSONObject(text)
    }

suspend fun apiAction(cred: Cred, action: String, extra: JSONObject? = null): JSONObject {
    val body = JSONObject().put("uid", cred.uid)
        .put("code", totpCode(cred.totp)).put("action", action)
    extra?.keys()?.forEach { body.put(it, extra.get(it)) }
    return httpJson("$BASE/api/action", body)
}

// 注册码：客户端生成，XOR 混淆 + Base64（信息介质，非防伪）
fun makeRegCode(pn: String, device: String): String {
    val json = JSONObject().put("pn", pn).put("device", device)
        .put("ts", System.currentTimeMillis()).toString().toByteArray()
    val key = "water-app-reg-v1".toByteArray()
    val out = ByteArray(json.size) { i -> (json[i].toInt() xor key[i % key.size].toInt()).toByte() }
    return android.util.Base64.encodeToString(out, android.util.Base64.NO_WRAP)
}

const val WARNING = """⚠️⚠️⚠️ 严重警告 ⚠️⚠️⚠️
如果这条消息不是你本人主动发起的，请勿发送！
一旦发送并开通，发送方将获得你热水机的完全控制权：
可以无限量开水，你的余额会被持续刷扣直至扣光；
你充多少，对方就能刷多少，损失无法追回。
请勿转发给他人！"""

fun regText(pn: String, device: String): String =
    "热水机开通注册\n价格：¥15 买断（一个手机号绑定一台设备）\n" +
    "3 天无理由退款（仅一次），退款后吊销且不可再注册。\n" +
    "注册码：\n${makeRegCode(pn, device)}\n$WARNING"


// ---------- 旧客户端 UI 组件（Components.kt / TopBar.kt 移植） ----------

@Composable
fun ItemKV(key: String, value: String) {
    Row(modifier = Modifier.padding(start = 22.dp)) {
        Text("$key： ", fontSize = 26.sp, modifier = Modifier.align(Alignment.CenterVertically))
        Text(value, fontSize = 26.sp, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.CenterVertically))
    }
}

@Composable
fun ItemKVL(key: String, value: String, last: String) {
    Row {
        Text(key, fontSize = 24.sp, modifier = Modifier.align(Alignment.CenterVertically))
        Text(value, fontSize = 24.sp, modifier = Modifier.align(Alignment.CenterVertically),
            color = MaterialTheme.colorScheme.primary)
        Text(last, fontSize = 24.sp, modifier = Modifier.align(Alignment.CenterVertically))
    }
}

/** 扫描动画占位条：一道高光来回扫过（旧 Components.kt）。 */
@Composable
fun ScanningBar(
    modifier: Modifier = Modifier,
    base: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f),
    highlight: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
) {
    val progress by rememberInfiniteTransition(label = "scan").animateFloat(
        initialValue = -1f, targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart),
        label = "scanProgress")
    Canvas(modifier) {
        val radius = CornerRadius(size.height / 2f)
        drawRoundRect(color = base, cornerRadius = radius)
        val band = size.width * 0.5f
        val start = progress * (size.width + band) - band
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, highlight, Color.Transparent),
                startX = start, endX = start + band),
            cornerRadius = radius)
    }
}

/** 供水时的水波：两层正弦波反向漂移（Compose 内置动画实现）。 */
@Composable
fun WaterWave(modifier: Modifier = Modifier) {
    val phase by rememberInfiniteTransition(label = "wave").animateFloat(
        initialValue = 0f, targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart),
        label = "wavePhase")
    val c1 = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val c2 = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    Canvas(modifier) {
        fun wave(color: Color, amp: Float, ph: Float, baseY: Float) {
            val path = Path()
            path.moveTo(0f, size.height)
            var x = 0f
            while (x <= size.width) {
                val y = baseY + amp * sin(ph + x / size.width * 2f * PI.toFloat() * 1.5f)
                path.lineTo(x, y)
                x += 6f
            }
            path.lineTo(size.width, size.height)
            path.close()
            drawPath(path, color)
        }
        wave(c2, size.height * 0.16f, -phase, size.height * 0.45f)
        wave(c1, size.height * 0.13f, phase, size.height * 0.55f)
    }
}

/** 返回箭头（旧 UsageScreen.kt 手绘版）。 */
@Composable
fun BackArrowIcon(tint: Color = MaterialTheme.colorScheme.onSurface,
                  modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.12f
        val w = size.width; val h = size.height
        val path = Path().apply {
            moveTo(w * 0.74f, h * 0.5f); lineTo(w * 0.26f, h * 0.5f)
            moveTo(w * 0.48f, h * 0.26f); lineTo(w * 0.26f, h * 0.5f)
            lineTo(w * 0.48f, h * 0.74f)
        }
        drawPath(path = path, color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * 顶栏（旧 TopBar.kt）：标题位置可随内容折叠滑动，
 * [titleShift] 0=靠左 1=居中，布局阶段读取，滚动只重排不重组。
 */
@Composable
fun AppTopBar(title: String, showBack: Boolean, onBack: () -> Unit,
              titleShift: () -> Float = { 0f }, modifier: Modifier = Modifier) {
    var barWidth by remember { mutableIntStateOf(0) }
    var titleWidth by remember { mutableIntStateOf(0) }
    val startInset = if (showBack) 64.dp else 16.dp
    Box(modifier = modifier.fillMaxWidth()
        .background(MaterialTheme.colorScheme.background)
        .statusBarsPadding().height(64.dp)
        .onSizeChanged { barWidth = it.width }) {
        if (showBack) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                BackArrowIcon(modifier = Modifier.size(26.dp))
            }
        }
        Text(text = title, fontSize = 26.sp, maxLines = 1,
            modifier = Modifier.align(Alignment.CenterStart)
                .padding(start = startInset)
                .offset {
                    val center = (barWidth - titleWidth) / 2f - startInset.toPx()
                    IntOffset((center * titleShift().coerceIn(0f, 1f)).roundToInt(), 0)
                }
                .onSizeChanged { titleWidth = it.width })
        Box(Modifier.align(Alignment.CenterEnd)) { MetaInboxButton() }
    }
}

private fun Double.pretty(): String = String.format(Locale.US, "%.2f", this)

@Composable
fun App() {
    val ctx = LocalContext.current
    var cred by remember { mutableStateOf(loadCred(ctx)) }
    var page by remember { mutableStateOf(if (cred != null) "manage" else "home") }
    val order = listOf("home", "register", "login", "manage")
    MetaCheck()
    val stateHolder = rememberSaveableStateHolder()
    BackHandler(enabled = page == "register" || page == "login") { page = "home" }
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val forward = order.indexOf(targetState) > order.indexOf(initialState)
            if (forward) {
                (slideInHorizontally { width -> width / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { width -> -width / 3 } + fadeOut())
            } else {
                (slideInHorizontally { width -> -width / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { width -> width / 3 } + fadeOut())
            }
        },
        label = "screen"
    ) { target ->
        stateHolder.SaveableStateProvider(target) {
            when (target) {
                "home" -> HomeScreen(onRegister = { page = "register" },
                    onLogin = { page = "login" })
                "register" -> RegisterScreen(onBack = { page = "home" })
                "login" -> LoginScreen(onBack = { page = "home" }, onDone = {
                    cred = it; saveCred(ctx, it); page = "manage"
                })
                else -> cred?.let { c ->
                    ManageScreen(c, onLogout = {
                        cred = null; saveCred(ctx, null); page = "home"
                    })
                } ?: HomeScreen(onRegister = { page = "register" },
                    onLogin = { page = "login" })
            }
        }
    }
}

/** 公告/更新收件箱：右上角小图标+红点，打开看过红点消失，不强制弹窗。 */
object MetaState {
    var ann by mutableStateOf<JSONObject?>(null)
    var upd by mutableStateOf<JSONObject?>(null)
    var unread by mutableStateOf(false)
}

@Composable
fun MetaCheck() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        try {
            val meta = httpJson("https://wt.octest.top/meta.json?t=" +
                (System.currentTimeMillis() / 3600000))
            val local = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
                .longVersionCode.toInt()
            if (meta.optInt("versionCode") > local) MetaState.upd = meta
            MetaState.ann = meta.optJSONObject("announcement")
            val p = ctx.getSharedPreferences("meta", Context.MODE_PRIVATE)
            MetaState.unread =
                (MetaState.ann?.optInt("id") ?: 0) > p.getInt("seenAnn", 0) ||
                (MetaState.upd?.optInt("versionCode") ?: 0) > p.getInt("seenUpd", 0)
        } catch (e: Exception) { /* 拉不到不打扰 */ }
    }
}

@Composable
fun MetaInboxButton() {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = {
            open = true
            MetaState.unread = false
            ctx.getSharedPreferences("meta", Context.MODE_PRIVATE).edit()
                .putInt("seenAnn", MetaState.ann?.optInt("id") ?: 0)
                .putInt("seenUpd", MetaState.upd?.optInt("versionCode") ?: 0)
                .apply()
        }) {
            Icon(Icons.Default.MailOutline, "收件箱", Modifier.size(24.dp))
        }
        if (MetaState.unread) {
            Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp)
                .size(9.dp)
                .background(androidx.compose.ui.graphics.Color.Red,
                    androidx.compose.foundation.shape.CircleShape))
        }
    }
    if (open) {
        AlertDialog(onDismissRequest = { open = false },
            title = { Text("收件箱") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetaState.upd?.let { m ->
                        Column {
                            Text("新版本 ${m.optString("versionName")} 已发布",
                                fontWeight = FontWeight.Bold)
                            Text(m.optString("updateNotes"))
                            TextButton(onClick = {
                                try {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW,
                                        Uri.parse(m.optString("apkUrl"))))
                                } catch (e: Exception) { }
                            }) { Text("下载更新") }
                        }
                    }
                    MetaState.ann?.let { a ->
                        Column {
                            Text(a.optString("title", "公告"),
                                fontWeight = FontWeight.Bold)
                            Text(a.optString("body"))
                        }
                    }
                    if (MetaState.upd == null && MetaState.ann == null)
                        Text("暂无消息")
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text("关闭") }
            })
    }
}

@Composable
fun HomeScreen(onRegister: () -> Unit, onLogin: () -> Unit) {
    Scaffold(topBar = { AppTopBar("校园热水机 Dt", showBack = false, onBack = {}) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(20.dp)) {
            Spacer(Modifier.weight(1f))
            // 主卡片（旧 Dashboard 主卡片样式）
            Card(modifier = Modifier.padding(8.dp).fillMaxWidth()
                .animateContentSize().clickable { onRegister() }) {
                Column(Modifier.padding(8.dp).fillMaxWidth()) {
                    ItemKV("开通 ", "注册开通")
                    Row(Modifier.padding(start = 22.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("价格： ", fontSize = 26.sp)
                        Text("15 ¥", fontSize = 26.sp,
                            color = MaterialTheme.colorScheme.primary)
                    }
                    Text("一个手机号绑定一台设备，吊销后可重新注册",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 22.dp, top = 6.dp, bottom = 8.dp))
                }
            }
            Card(modifier = Modifier.padding(8.dp).fillMaxWidth().clickable { onLogin() },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("已有激活凭证", fontSize = 17.sp, modifier = Modifier.weight(1f))
                        Text("登录 ›", fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary)
                    }
                    Text("粘贴卖家发给你的激活凭证即可使用", fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(90.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var digits by remember { mutableStateOf(List(11) { "" }) }
    var devices by remember { mutableStateOf<List<String>>(emptyList()) }
    var selected by remember { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf("") }
    var agreed by remember { mutableStateOf(false) }
    var showDocs by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focusers = remember { List(11) { FocusRequester() } }
    val pn = digits.joinToString("")

    LaunchedEffect(pn) {
        if (pn.length == 11) {
            msg = "查询设备中…"; devices = emptyList(); selected = null
            try {
                val r = httpJson("$BASE/api/devices?pn=${URLEncoder.encode(pn, "UTF-8")}")
                if (r.optBoolean("ok")) {
                    val arr = r.getJSONArray("devices")
                    devices = (0 until arr.length()).map { arr.getJSONObject(it).getString("name") }
                    msg = ""
                } else msg = r.optString("msg")
            } catch (e: Exception) { msg = "网络错误：${e.message}" }
        }
    }

    Scaffold(topBar = {
        AppTopBar("注册开通", showBack = true, onBack = onBack)
    }) { pad ->
        Column(Modifier.padding(pad).padding(20.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("填写热水机绑定的手机号（支付宝小程序里绑定的那个）。" +
                "一个手机号只能开通一台设备，¥15 买断。吊销后可通过重新注册再次获得账号（需重新购买）。",
                style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                digits.forEachIndexed { i, d ->
                    Box(Modifier.weight(1f).height(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { focusers[i].requestFocus() },
                        contentAlignment = Alignment.Center) {
                        if (d.isNotEmpty()) Text(d, fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface)
                        BasicTextField(
                            value = d,
                            onValueChange = { v ->
                                val ch = v.filter { it.isDigit() }.takeLast(1)
                                digits = digits.toMutableList().also { it[i] = ch }
                                if (ch.isNotEmpty() && i < 10) focusers[i + 1].requestFocus()
                                if (ch.isEmpty() && i > 0) focusers[i - 1].requestFocus()
                            },
                            modifier = Modifier.fillMaxSize().focusRequester(focusers[i])
                                .alpha(0f)
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown &&
                                        ev.key == Key.Backspace) {
                                        if (d.isNotEmpty()) {
                                            digits = digits.toMutableList().also { it[i] = "" }
                                            if (i > 0) focusers[i - 1].requestFocus()
                                        } else if (i > 0) {
                                            digits = digits.toMutableList().also { it[i - 1] = "" }
                                            focusers[i - 1].requestFocus()
                                        }
                                        true
                                    } else false
                                },
                            singleLine = true,
                            cursorBrush = SolidColor(Color.Transparent),
                            textStyle = TextStyle(color = Color.Transparent),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    }
                }
            }
            AnimatedVisibility(msg.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()) {
                Text(msg, color = MaterialTheme.colorScheme.error)
            }
            AnimatedVisibility(devices.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("选择要开通的设备（开通后不可更换，换设备需吊销后重新购买）：",
                    style = MaterialTheme.typography.bodySmall)
                devices.forEach { name ->
                    val cardColor by animateColorAsState(
                        if (selected == name) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        animationSpec = tween(300), label = "deviceCard")
                    Card(Modifier.fillMaxWidth().clickable { selected = name },
                        colors = CardDefaults.cardColors(containerColor = cardColor)) {
                        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(name, Modifier.weight(1f), fontSize = 18.sp)
                            val checkAlpha by animateFloatAsState(
                                if (selected == name) 1f else 0f,
                                animationSpec = tween(200), label = "check")
                            Icon(Icons.Default.Check, "已选",
                                Modifier.graphicsLayer { alpha = checkAlpha })
                        }
                    }
                }
            }
            }
            AnimatedVisibility(selected != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            selected?.let { device ->
                val text = regText(pn, device)
                Box {
                    OutlinedTextField(
                        text, {}, readOnly = true, label = { Text("注册文本") },
                        modifier = Modifier.fillMaxWidth().height(220.dp)
                            .then(if (agreed) Modifier else Modifier.blur(12.dp)))
                    val overlayAlpha by animateFloatAsState(
                        if (agreed) 0f else 1f, animationSpec = tween(300),
                        label = "overlay")
                    if (overlayAlpha > 0f) {
                        Box(Modifier.fillMaxWidth().height(220.dp)
                            .graphicsLayer { alpha = overlayAlpha },
                            contentAlignment = Alignment.Center) {
                            Text("同意后显示", fontSize = 20.sp,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(onClick = {
                        if (agreed) {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE)
                                as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("reg", text))
                            msg = "已复制，发给卖家微信"
                        }
                    }, modifier = Modifier.align(Alignment.TopEnd)) {
                        Icon(Icons.Default.ContentCopy, "复制")
                    }
                }
                Card(Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = androidx.compose.ui.graphics.Color.White)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("卖家微信（Molotor）", color = androidx.compose.ui.graphics.Color.Black)
                        Image(painterResource(R.drawable.wechat_qr), "卖家微信二维码",
                            Modifier.size(240.dp))
                        TextButton(onClick = {
                            try {
                                val values = ContentValues().apply {
                                    put(MediaStore.Images.Media.DISPLAY_NAME, "卖家微信二维码.png")
                                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/校园热水机Dt")
                                }
                                val uri = ctx.contentResolver.insert(
                                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                                if (uri != null) {
                                    ctx.contentResolver.openOutputStream(uri)?.use { out ->
                                        ctx.resources.openRawResource(R.drawable.wechat_qr)
                                            .use { it.copyTo(out) }
                                    }
                                    msg = "二维码已保存到相册，去微信扫一扫从相册选图"
                                } else msg = "保存失败"
                            } catch (e: Exception) { msg = "保存失败：${e.message}" }
                        }) { Text("保存二维码到相册") }
                    }
                }
                Text("加卖家微信，发送注册文本 + 显示手机号的微信名片，转账 ¥15，" +
                    "核对无误后卖家回发激活凭证。",
                    style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = agreed, onCheckedChange = { if (!agreed) showDocs = true })
                    Text("我已阅读并同意免责声明与使用说明",
                        Modifier.clickable { if (!agreed) showDocs = true })
                }
            }
            }
            }
        }
    }
    if (showDocs) DocsDialog(onDone = { agreed = true; showDocs = false },
        onDismiss = { showDocs = false })
}

@Composable
fun DocsDialog(onDone: () -> Unit, onDismiss: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var confirmed by remember { mutableStateOf(listOf(false, false)) }
    var seconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(tab) {
        seconds = 0
        while (seconds < 15) { delay(1000); seconds++ }
    }
    AlertDialog(onDismissRequest = onDismiss,
        title = {
            Column {
                TabRow(selectedTabIndex = tab) {
                    Tab(tab == 0, { tab = 0 }, text = { Text("免责声明") })
                    Tab(tab == 1, { tab = 1 }, text = { Text("使用说明") })
                }
            }
        },
        text = {
            val scroll = rememberScrollState()
            Column(Modifier.height(360.dp).verticalScroll(scroll)) {
                Text(if (tab == 0) DISCLAIMER else GUIDE)
                Spacer(Modifier.height(16.dp))
                val canConfirm = seconds >= 15 && scroll.value >= scroll.maxValue - 10
                Button(onClick = {
                    confirmed = confirmed.toMutableList().also { it[tab] = true }
                    if (tab == 0) tab = 1
                }, enabled = canConfirm && !confirmed[tab],
                    modifier = Modifier.fillMaxWidth()) {
                    Text(when {
                        confirmed[tab] -> "已确认"
                        seconds < 15 -> "请阅读（${15 - seconds} 秒）"
                        scroll.value < scroll.maxValue - 10 -> "请滚动到底部"
                        else -> "确认"
                    })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDone, enabled = confirmed.all { it }) { Text("同意") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(onBack: () -> Unit, onDone: (Cred) -> Unit) {
    var text by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Scaffold(topBar = {
        AppTopBar("登录", showBack = true, onBack = onBack)
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(20.dp)
            .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("粘贴激活凭证", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("粘贴卖家发给你的激活凭证。", fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(text, { text = it }, label = { Text("激活凭证") },
                modifier = Modifier.fillMaxWidth().height(160.dp))
            AnimatedVisibility(msg.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()) {
                Text(msg, fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.error)
            }
            Button(onClick = {
                val c = parseCredText(text)
                if (c == null) { msg = "凭证格式不对"; return@Button }
                msg = "验证中…"
                scope.launch {
                    try {
                        val r = apiAction(c, "balance")
                        if (r.optBoolean("ok")) onDone(c)
                        else msg = r.optString("msg", "验证失败")
                    } catch (e: Exception) { msg = "网络错误：${e.message}" }
                }
            }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("登录", fontSize = 18.sp)
            }
        }
    }
}

@Composable
fun ManageScreen(cred: Cred, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    var balance by remember { mutableStateOf<Double?>(null) }
    var running by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var historyLoading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var holdRunningUntil by remember { mutableStateOf(0L) }  // 开关水后状态保持期，防服务器同步延迟把状态刷回去
    var cooldownUntil by remember { mutableStateOf(0L) }  // 点开水后 10 秒内不许关水（校源网间隔限制）
    var cooldownLeft by remember { mutableStateOf(0) }
    LaunchedEffect(cooldownUntil) {
        while (true) {
            val left = ((cooldownUntil - System.currentTimeMillis() + 999) / 1000).toInt()
            cooldownLeft = if (left > 0) left else 0
            if (cooldownLeft == 0) break
            delay(200)
        }
    }
    var confirmRevoke by remember { mutableStateOf(false) }
    var showRecords by rememberSaveable { mutableStateOf(false) }
    val recordsListState = rememberLazyListState()
    val recordsHeaderState = remember { RecordsHeaderState() }
    val scope = rememberCoroutineScope()

    fun refresh() {
        scope.launch {
            try {
                val r = apiAction(cred, "balance")
                if (r.optBoolean("ok")) {
                    balance = r.optString("balance").toDoubleOrNull()
                    val serverRunning = r.optBoolean("running")
                    // 保持期内服务器状态与本地乐观状态不一致时，以本地为准（等同步）
                    if (System.currentTimeMillis() > holdRunningUntil || serverRunning == running)
                        running = serverRunning
                } else msg = r.optString("msg")
                val h = apiAction(cred, "history")
                if (h.optBoolean("ok")) {
                    val arr = h.getJSONArray("history")
                    history = (0 until arr.length()).map { arr.getJSONObject(it) }
                }
            } catch (e: Exception) { msg = "网络错误：${e.message}" }
            historyLoading = false
        }
    }
    LaunchedEffect(Unit) { refresh() }
    BackHandler(enabled = showRecords) { showRecords = false }

    fun toggleWater() {
        if (busy) return
        if (running && System.currentTimeMillis() < cooldownUntil) return
        busy = true
        if (!running) cooldownUntil = System.currentTimeMillis() + 10_000
        msg = null
        Toast.makeText(ctx, "请求已发送", Toast.LENGTH_SHORT).show()
        scope.launch {
            try {
                val wasRunning = running
                // 关水用 fast 模式：服务器关水成功立即回调，不等费用落库
                val r = if (wasRunning)
                    apiAction(cred, "end", JSONObject().put("fast", true))
                else apiAction(cred, "start")
                if (r.optBoolean("ok")) {
                    // 开/关水回调一到就解除按钮等待，状态先乐观更新再后台刷新核对
                    running = !wasRunning
                    holdRunningUntil = System.currentTimeMillis() + 10_000
                    busy = false
                    refresh()
                    if (wasRunning) {
                        // 费用是另一个时刻的事：后台轮询 usage，查到再附加到页面
                        msg = "已关水，正在查询本次费用…"
                        val baseline = r.optLong("baseline")
                        var found = false
                        repeat(5) {
                            if (!found) {
                                delay(2000)
                                try {
                                    val u = apiAction(cred, "usage",
                                        JSONObject().put("after", baseline))
                                    if (u.optBoolean("found")) {
                                        found = true
                                        msg = "本次用水 ${u.optDouble("liters")} 升，" +
                                            "花了 ¥${u.optDouble("amount")}"
                                    }
                                } catch (_: Exception) { }
                            }
                        }
                        if (!found) msg = "已关水，未查到本次消费记录"
                        refresh()
                    }
                } else { if (!wasRunning) cooldownUntil = 0L; msg = r.optString("msg", "失败") }
            } catch (e: Exception) { cooldownUntil = 0L; msg = "网络错误：${e.message}" }
            busy = false
        }
    }

    Scaffold(topBar = {
        AppTopBar(
            title = if (showRecords) "用水记录" else "校园热水机 Dt",
            showBack = showRecords,
            onBack = { showRecords = false },
            titleShift = {
                if (!showRecords) 0f else {
                    val height = recordsHeaderState.chartHeightPx
                    when {
                        recordsListState.firstVisibleItemIndex > 0 -> 0f
                        height <= 0 -> 1f
                        else -> 1f - (recordsListState.firstVisibleItemScrollOffset /
                            height.toFloat()).coerceIn(0f, 1f)
                    }
                }
            })
    }) { pad ->
        AnimatedContent(
            targetState = showRecords,
            transitionSpec = {
                if (targetState) {
                    (slideInHorizontally { width -> width / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { width -> -width / 3 } + fadeOut())
                } else {
                    (slideInHorizontally { width -> -width / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { width -> width / 3 } + fadeOut())
                }
            },
            label = "manageScreen"
        ) { recordsPage ->
            if (recordsPage) {
                UsageRecordsUI(records = history, busy = historyLoading,
                    listState = recordsListState, headerState = recordsHeaderState,
                    modifier = Modifier.padding(pad))
            } else {
                DashboardUI(cred = cred, balance = balance, running = running,
                    recentRecords = history.take(3),
                    recordsLoading = historyLoading && history.isEmpty(),
                    busy = busy, cooldownLeft = cooldownLeft, error = msg,
                    clickToggleBtn = { toggleWater() },
                    clickRecordsBtn = {
                        showRecords = true
                        scope.launch {
                            recordsListState.scrollToItem(0, 0)
                            refresh()
                        }
                    },
                    clickCopyBtn = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE)
                            as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("agent", agentPrompt(cred)))
                        msg = "AI 提示词已复制，粘贴给你的 AI 即可使用"
                    },
                    clickRefreshBtn = { refresh() },
                    clickRevokeBtn = { confirmRevoke = true },
                    clickLogoutBtn = onLogout,
                    modifier = Modifier.padding(pad))
            }
        }
    }
    if (confirmRevoke) {
        AlertDialog(onDismissRequest = { confirmRevoke = false },
            title = { Text("吊销凭证？") },
            text = { Text("吊销后当前凭证立即失效，该手机号进入已吊销状态，" +
                "可通过重新注册再次获得账号（需重新购买）。确定要吊销吗？") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRevoke = false
                    scope.launch {
                        try { apiAction(cred, "revoke") } catch (e: Exception) {}
                        onLogout()
                    }
                }) { Text("吊销") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRevoke = false }) { Text("取消") }
            })
    }
}

/** 旧客户端主界面（DashboardUI）整页移植，数据来自 FC 接口。 */
@Composable
fun DashboardUI(
    cred: Cred,
    balance: Double?,
    running: Boolean,
    recentRecords: List<JSONObject>,
    recordsLoading: Boolean,
    busy: Boolean,
    cooldownLeft: Int = 0,
    error: String?,
    clickToggleBtn: () -> Unit,
    clickRecordsBtn: () -> Unit,
    clickCopyBtn: () -> Unit,
    clickRefreshBtn: () -> Unit,
    clickRevokeBtn: () -> Unit,
    clickLogoutBtn: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSystemActions by rememberSaveable { mutableStateOf(false) }
    Column(modifier.padding(20.dp)) {
        // 主卡片：位置/账号/余额；供水时展开（旧版用量详情 FC 拿不到，改为水波+状态）
        Card(
            modifier = Modifier.padding(8.dp).fillMaxWidth().animateContentSize()
                .clip(MaterialTheme.shapes.medium)
                .then(if (running) Modifier
                      else Modifier.clickable { showSystemActions = !showSystemActions })
        ) {
            Column(Modifier.padding(8.dp).fillMaxWidth()) {
                ItemKV("位置 ", cred.device)
                ItemKV("账号 ", cred.pn)
                Row(Modifier.padding(start = 22.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("余额 ： ", fontSize = 26.sp)
                    if (balance == null) {
                        ScanningBar(Modifier.width(130.dp).height(26.dp))
                    } else {
                        Text("${balance.pretty()} ¥", fontSize = 26.sp,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            AnimatedVisibility(running, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Column(Modifier.align(Alignment.CenterHorizontally).padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("正在供水！", fontSize = 30.sp,
                        color = MaterialTheme.colorScheme.error)
                    WaterWave(Modifier.fillMaxWidth().height(56.dp)
                        .padding(horizontal = 16.dp, vertical = 6.dp))
                    ItemKVL("状态： ", "正在出水", "")
                }
            }
        }
        // 系统操作卡片：点主卡片才出来（旧版两按钮位换成复制凭证/刷新，下排吊销/退出）
        AnimatedVisibility(showSystemActions && !running) {
            Card(Modifier.padding(8.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp).fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = clickCopyBtn,
                            modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("复制提示词", fontSize = 15.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = clickRefreshBtn,
                            modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("刷新", fontSize = 17.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = clickRevokeBtn,
                            modifier = Modifier.weight(1f).height(48.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error)) {
                            Text("吊销凭证", fontSize = 17.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = clickLogoutBtn,
                            modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("退出登录", fontSize = 17.sp)
                        }
                    }
                    Text("UID：${cred.uid}",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
        // 最近三条用水记录，点整张卡片进完整记录页
        AnimatedVisibility(!running && !showSystemActions) {
            Card(onClick = clickRecordsBtn,
                modifier = Modifier.padding(8.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("最近用水记录", fontSize = 17.sp, modifier = Modifier.weight(1f))
                        Text("全部 ›", fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary)
                    }
                    when {
                        recordsLoading -> repeat(3) {
                            ScanningBar(Modifier.padding(top = 8.dp)
                                .fillMaxWidth().height(18.dp))
                        }
                        recentRecords.isEmpty() -> Text("还没有用水记录", fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp))
                        else -> recentRecords.forEach { record ->
                            Row(verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 6.dp)) {
                                Text(record.optString("time"), fontSize = 15.sp)
                                Spacer(Modifier.weight(1f))
                                Text("${record.optDouble("liters").pretty()} L",
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(10.dp))
                                Text("${record.optDouble("amount").pretty()} ¥",
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(error != null) {
            Text(error.orEmpty(), fontSize = 20.sp,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(8.dp))
        }
        Spacer(Modifier.weight(1f))
        val btnColor by animateColorAsState(
            if (running) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.primary,
            animationSpec = tween(400), label = "toggleColor")
        Button(onClick = clickToggleBtn,
            modifier = Modifier.padding(6.dp).height(80.dp).fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = btnColor),
            enabled = busy.not() && !(running && cooldownLeft > 0)) {
            AnimatedContent(targetState = when {
                busy -> "处理中…"; running && cooldownLeft > 0 -> "关水（${cooldownLeft}s）"; running -> "关水"; else -> "开水"
            }, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(200)) },
                label = "toggleText") { label ->
                Text(label, fontSize = 40.sp)
            }
        }
        Spacer(Modifier.height(90.dp))
    }
}

// ---------- 旧客户端用水记录页（UsageScreen.kt 移植，数据来自 FC history） ----------

@Stable
class RecordsHeaderState {
    var chartHeightPx by mutableIntStateOf(0)
}

@Composable
fun UsageRecordsUI(records: List<JSONObject>, busy: Boolean,
                   listState: LazyListState, headerState: RecordsHeaderState,
                   modifier: Modifier = Modifier) {
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (!scrolling) snapChart(listState, headerState)
        }
    }
    LazyColumn(state = listState, modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "chart") {
            ChartHeader(records = records, busy = busy,
                modifier = Modifier
                    .onSizeChanged { headerState.chartHeightPx = it.height }
                    .padding(horizontal = 16.dp, vertical = 8.dp))
        }
        if (records.isEmpty()) {
            item(key = "empty") {
                if (busy) {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        repeat(3) {
                            ScanningBar(Modifier.padding(top = 8.dp)
                                .fillMaxWidth().height(64.dp))
                        }
                    }
                } else {
                    Text("还没有用水记录", fontSize = 20.sp,
                        modifier = Modifier.padding(20.dp))
                }
            }
        } else {
            items(records) { record ->
                UsageRecordCard(record, Modifier.padding(horizontal = 8.dp))
            }
        }
    }
}

@Composable
private fun ChartHeader(records: List<JSONObject>, busy: Boolean,
                        modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("消费金额", fontSize = 17.sp, modifier = Modifier.weight(1f))
            Text("${records.size} 单", fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (records.isEmpty() && busy) {
            ScanningBar(Modifier.padding(top = 10.dp).fillMaxWidth().height(120.dp))
        } else {
            PaymentTrendChart(records, Modifier.padding(top = 8.dp))
        }
    }
}

private suspend fun snapChart(listState: LazyListState, headerState: RecordsHeaderState) {
    val height = headerState.chartHeightPx
    if (height <= 0 || listState.firstVisibleItemIndex != 0) return
    val offset = listState.firstVisibleItemScrollOffset
    if (offset <= 0 || offset >= height) return
    val target = if (offset > height / 2) height else 0
    listState.animateScrollToItem(0, target)
}

/** 消费金额折线图：横轴时间（旧→新），纵轴金额，曲线动画画出。 */
@Composable
fun PaymentTrendChart(records: List<JSONObject>, modifier: Modifier = Modifier) {
    // FC history 最新在前，折线图按时间正序
    val ordered = remember(records) { records.reversed() }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(ordered) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(900, easing = FastOutSlowInEasing))
    }
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f)
    val fillTop = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    val maxValue = ordered.maxOfOrNull { it.optDouble("amount") } ?: 0.0
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            if (ordered.isEmpty()) return@Canvas
            val ceiling = maxValue.coerceAtLeast(0.01)
            val w = size.width; val h = size.height
            fun pointAt(index: Int): Offset {
                val x = if (ordered.size == 1) w / 2f
                    else index.toFloat() / (ordered.size - 1) * w
                val y = h - (ordered[index].optDouble("amount") / ceiling)
                    .toFloat() * (h - 8f) - 4f
                return Offset(x, y)
            }
            for (i in 0..3) {
                val y = h * i / 3f
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }
            val segments = (ordered.size - 1).coerceAtLeast(0)
            val position = progress.value * segments
            val whole = position.toInt().coerceIn(0, segments)
            val fraction = position - whole
            val path = Path()
            val first = pointAt(0)
            path.moveTo(first.x, first.y)
            for (i in 1..whole) {
                val p = pointAt(i); path.lineTo(p.x, p.y)
            }
            if (whole < segments) {
                val from = pointAt(whole); val to = pointAt(whole + 1)
                path.lineTo(from.x + (to.x - from.x) * fraction,
                    from.y + (to.y - from.y) * fraction)
            }
            val area = Path().apply {
                addPath(path)
                lineTo(pointAt(whole).x, h)
                lineTo(pointAt(0).x, h)
                close()
            }
            drawPath(path = area, brush = Brush.verticalGradient(
                colors = listOf(fillTop, Color.Transparent), startY = 0f, endY = h))
            drawPath(path = path, color = lineColor,
                style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            for (i in 0..whole) drawCircle(lineColor, radius = 3.5f, center = pointAt(i))
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(ordered.firstOrNull()?.optString("time").orEmpty(), fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text("最高 ${maxValue.pretty()} ¥", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(ordered.lastOrNull()?.optString("time").orEmpty(), fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun UsageRecordCard(record: JSONObject, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(record.optString("time"), fontSize = 17.sp,
                    modifier = Modifier.weight(1f))
                Text("${record.optDouble("amount").pretty()} ¥", fontSize = 19.sp,
                    color = MaterialTheme.colorScheme.primary)
            }
            Text("水量 ${record.optDouble("liters").pretty()} L", fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

const val DISCLAIMER = """本软件为第三方工具，与热水机服务商无任何隶属或合作关系。
使用本软件即表示你理解并接受：通过本软件控制热水机产生的费用由你本人承担；因网络、服务商系统等原因导致的开水/关水失败、延迟或计费差异，开发者不承担责任。
凭证等同于你的热水机控制权，请妥善保管。凭证泄露后他人可控制你的热水机并刷扣余额，如发现泄露请立即在软件内吊销。
本软件按现状提供，不保证持续可用。服务商接口变更可能导致功能失效。
¥15 为一次性买断费用，一个手机号绑定一台设备。开通后 3 天内可无理由退款（仅一次），退款后账号吊销且不可再次注册。
继续使用即视为同意以上条款。"""

const val GUIDE = """1. 注册开通：填写热水机绑定的手机号，选择设备，复制注册文本。
2. 加卖家微信，发送注册文本和显示手机号的微信名片，转账 ¥15。
3. 卖家核对后回发激活凭证，在登录页粘贴即可使用。
4. 管理页可查余额、开水、关水、看用水记录。
5. 供水时段：中午 11:00–13:00，晚上 17:30–00:00，时段外开水可能失败。
6. 管理页可复制提示词给你的 Agent，Agent 按提示词说明用同一凭证控制热水机。
7. 凭证泄露立即吊销，吊销后需重新购买。
8. 换设备需吊销后重新购买开通。"""
