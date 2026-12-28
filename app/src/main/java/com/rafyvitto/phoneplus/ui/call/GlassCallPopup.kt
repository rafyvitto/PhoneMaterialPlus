package com.rafyvitto.phoneplus.ui.call

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.appContainer
import com.rafyvitto.phoneplus.data.AppSettings
import com.rafyvitto.phoneplus.telecom.CallInfo
import com.rafyvitto.phoneplus.telecom.CallManager
import com.rafyvitto.phoneplus.telecom.CallState
import com.rafyvitto.phoneplus.telecom.CoverScreenDisplay
import com.rafyvitto.phoneplus.ui.components.ContactAvatar
import com.rafyvitto.phoneplus.ui.theme.CallColors
import com.rafyvitto.phoneplus.ui.theme.DarkThemeOption
import com.rafyvitto.phoneplus.ui.theme.DesignSystem
import com.rafyvitto.phoneplus.ui.theme.GlassSpec
import com.rafyvitto.phoneplus.ui.theme.PhonePlusTheme
import com.rafyvitto.phoneplus.ui.theme.glassBorder
import com.rafyvitto.phoneplus.ui.theme.glassSheen
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.util.function.Consumer
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/**
 * Compact incoming-call pop-up drawn in the Material 3 Frosted / Liquid Glass design.
 *
 * Android draws CallStyle heads-up notifications itself, so an app can't theme them. On the glass
 * designs, when "Display over other apps" is allowed, this overlay window replaces the heads-up
 * (the notification stays quiet in the shade). On Android 12+ the window uses real cross-window
 * background blur, so the app underneath shows through frosted; elsewhere it falls back to a
 * more opaque tinted card with the same glass rims.
 *
 * Tap the card for the full call screen, swipe it up to hide it (the call keeps ringing and stays
 * in the notification shade), or use Decline / Answer.
 */
object GlassCallPopup {

    private val scope = MainScope()
    private var dialog: ComponentDialog? = null
    private var watcher: Job? = null
    private var blurListener: Consumer<Boolean>? = null

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** Opens the system "Display over other apps" screen for this app. */
    fun overlaySettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun overlaySettingsFallbackIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** True when the glass pop-up can replace Android's heads-up: glass design + overlay permission. */
    fun isAvailable(context: Context): Boolean =
        canDrawOverlays(context) && settingsNow(context).theme.designSystem.isGlass

    /** Shows the pop-up for the ringing call. Returns false (nothing shown) if it isn't possible. */
    fun showIfRinging(context: Context): Boolean {
        if (dialog != null) return true
        val call = ringingCall() ?: return false
        if (call.silenced) return false // spam screening keeps it quiet in the shade
        val app = context.applicationContext
        val settings = settingsNow(app)
        if (!canDrawOverlays(app) || !settings.theme.designSystem.isGlass) return false
        return runCatching { show(app, call.id, settings) }.isSuccess
    }

    fun dismiss() {
        watcher?.cancel()
        watcher = null
        val d = dialog ?: return
        dialog = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            blurListener?.let { l -> runCatching { d.context.getSystemService(WindowManager::class.java)?.removeCrossWindowBlurEnabledListener(l) } }
        }
        blurListener = null
        runCatching { d.dismiss() }
    }

    private fun ringingCall(): CallInfo? =
        CallManager.calls.value.firstOrNull { it.parentId == null && it.state == CallState.RINGING }

    /** Current settings; DataStore caches after the first read, so this is near-instant. */
    private fun settingsNow(context: Context): AppSettings = context.appContainer.settings.current.value ?: runBlocking {
        withTimeoutOrNull(400.milliseconds) { context.appContainer.settings.settings.first() }
    } ?: AppSettings()

    private fun show(app: Context, callId: String, settings: AppSettings) {
        val mode = settings.theme.designSystem
        val dark = when (settings.theme.darkTheme) {
            DarkThemeOption.DARK -> true
            DarkThemeOption.LIGHT -> false
            DarkThemeOption.SYSTEM ->
                (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
        val ctx = overlayContext(app)
        val density = ctx.resources.displayMetrics.density
        val wm = ctx.getSystemService(WindowManager::class.java)

        val d = ComponentDialog(ctx, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar)
        d.setCancelable(false)
        d.setCanceledOnTouchOutside(false)
        val window = requireNotNull(d.window)
        window.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        // Touches outside go to the app underneath, and the keyboard / back stay with it too.
        window.addFlags(
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        )
        window.setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        window.setWindowAnimations(android.R.style.Animation_Toast)
        window.setElevation(0f)

        // The window background is the glass fill; its rounded corners also shape the blur.
        val corner = GlassPopupMath.CORNER_DP * density
        val blurOn = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wm?.isCrossWindowBlurEnabled == true
        val fill = GradientDrawable().apply {
            cornerRadius = corner
            setColor(GlassPopupMath.fillArgb(mode, dark, blurOn))
        }
        window.setBackgroundDrawable(fill)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.setBackgroundBlurRadius((GlassPopupMath.blurRadiusDp(mode) * density).roundToInt())
            // Blur can switch off at runtime (battery saver, tunnelled video): keep the text readable.
            val listener = Consumer<Boolean> { enabled -> fill.setColor(GlassPopupMath.fillArgb(mode, dark, enabled)) }
            wm?.addCrossWindowBlurEnabledListener(ctx.mainExecutor, listener)
            blurListener = listener
        }

        val view = ComposeView(ctx).apply {
            setContent {
                PhonePlusTheme(options = settings.theme, forceDark = dark, translucentSurfaces = false) {
                    val calls by CallManager.calls.collectAsStateWithLifecycle()
                    val call = calls.firstOrNull { it.id == callId } ?: return@PhonePlusTheme
                    PopupCard(
                        call = call,
                        glass = GlassSpec(mode = mode, dark = dark),
                        onOpen = {
                            val opts = CoverScreenDisplay.launchOptionsBundle(app)
                            val openIntent = InCallActivity.intent(app)
                            if (opts != null) app.startActivity(openIntent, opts) else app.startActivity(openIntent)
                            dismiss()
                        },
                        onAnswer = {
                            val onCover = CoverScreenDisplay.isCoverScreenActive(app)
                            if (onCover) {
                                CallManager.answer(call.id, autoSpeaker = true)
                                val opts = CoverScreenDisplay.launchOptionsBundle(app)
                                val openIntent = InCallActivity.intent(app)
                                runCatching {
                                    if (opts != null) app.startActivity(openIntent, opts) else app.startActivity(openIntent)
                                }
                            } else {
                                app.startActivity(InCallActivity.intent(app, answerCallId = call.id))
                            }
                            dismiss()
                        },
                        onDecline = {
                            CallManager.reject(call.id)
                            dismiss()
                        },
                        onSwipeAway = ::dismiss,
                    )
                }
            }
        }
        d.setContentView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val screen = screenWidthAndTopInset(ctx, wm)
        val screenWidth = screen.first
        window.attributes = window.attributes.apply {
            y = screen.second + (8 * density).roundToInt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) fitInsetsTypes = 0
        }
        d.show()
        window.setLayout(
            min(screenWidth - (2 * 10 * density).roundToInt(), (560 * density).roundToInt()),
            WindowManager.LayoutParams.WRAP_CONTENT,
        )
        dialog = d

        // Goes away by itself once the call is answered, declined or ends anywhere.
        watcher = scope.launch {
            CallManager.calls.collect { list ->
                if (list.none { it.id == callId && it.state == CallState.RINGING }) dismiss()
            }
        }
    }

    /** A window context for overlays where the platform has one (Android 11+). */
    private fun overlayContext(app: Context): Context {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return app
        val display = CoverScreenDisplay.activeDisplay(app) ?: return app
        return app.createDisplayContext(display)
            .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
    }

    private fun screenWidthAndTopInset(ctx: Context, wm: WindowManager?): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
            val metrics = wm.currentWindowMetrics
            val top = metrics.windowInsets
                .getInsetsIgnoringVisibility(WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout())
                .top
            return metrics.bounds.width() to top
        }
        val res = ctx.resources
        @Suppress("DiscouragedApi", "InternalInsetResource")
        val id = res.getIdentifier("status_bar_height", "dimen", "android")
        return res.displayMetrics.widthPixels to (if (id > 0) res.getDimensionPixelSize(id) else 0)
    }
}

/** Pure numbers for the glass pop-up, JVM unit-testable. */
object GlassPopupMath {
    const val CORNER_DP = 28f

    /** Backdrop blur: Frosted is milky, Liquid Glass stays clearer. */
    fun blurRadiusDp(mode: DesignSystem): Float = if (mode == DesignSystem.LIQUID) 14f else 28f

    /**
     * Opacity of the glass fill. With real blur behind it the card can be very see-through; without
     * blur it has to carry the legibility on its own, so it gets much more opaque.
     */
    fun fillAlpha(mode: DesignSystem, dark: Boolean, blur: Boolean): Float = when (mode) {
        DesignSystem.LIQUID -> if (blur) (if (dark) 0.30f else 0.38f) else (if (dark) 0.84f else 0.88f)
        else -> if (blur) (if (dark) 0.58f else 0.64f) else (if (dark) 0.93f else 0.95f)
    }

    fun fillArgb(mode: DesignSystem, dark: Boolean, blur: Boolean): Int {
        val rgb = if (dark) 0x1C1C21 else 0xF7F7FA
        val a = (fillAlpha(mode, dark, blur) * 255).roundToInt().coerceIn(0, 255)
        return (a shl 24) or rgb
    }

    /** Swiping up this far (in dp) hides the pop-up. */
    const val SWIPE_AWAY_DP = 36f
}

@Composable
private fun PopupCard(
    call: CallInfo,
    glass: GlassSpec,
    onOpen: () -> Unit,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onSwipeAway: () -> Unit,
) {
    val shape = RoundedCornerShape(GlassPopupMath.CORNER_DP.dp)
    val cs = MaterialTheme.colorScheme
    val swipePx = with(LocalDensity.current) { GlassPopupMath.SWIPE_AWAY_DP.dp.toPx() }
    var drag by remember { mutableFloatStateOf(0f) }
    val subtitle = remember(call) {
        listOfNotNull(call.numberLabel, call.formattedNumber.takeIf { call.name != null })
            .joinToString(" ")
            .ifBlank { call.location.orEmpty() }
    }
    val border = glassBorder(glass)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .glassSheen(glass)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (drag <= -swipePx) onSwipeAway()
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                    onVerticalDrag = { change, dy ->
                        change.consume()
                        drag += dy
                    },
                )
            }
            .clickable(role = Role.Button, onClickLabel = "Open call screen", onClick = onOpen)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ContactAvatar(name = call.name, photoUri = call.photoUri, size = 52.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    listOfNotNull(call.screeningWarning ?: "Incoming call", call.accountLabel).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (call.screeningWarning != null) FontWeight.SemiBold else null,
                    color = if (call.screeningWarning != null) CallColors.Warning else cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    call.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            RingingBadge()
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PopupButton(Icons.Filled.CallEnd, "Decline", CallColors.HangUp, glass, onDecline)
            PopupButton(Icons.Filled.Call, "Answer", CallColors.Answer, glass, onAnswer)
        }
    }
}

/** Small green phone that wiggles while the call rings. */
@Composable
private fun RingingBadge() {
    val t = rememberInfiniteTransition(label = "ring")
    val wiggle by t.animateFloat(
        initialValue = -14f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(tween(260, easing = LinearEasing), RepeatMode.Reverse),
        label = "wiggle",
    )
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(CallColors.Answer.copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Call, contentDescription = null, tint = CallColors.Answer, modifier = Modifier.size(20.dp).rotate(wiggle))
    }
}

@Composable
private fun RowScope.PopupButton(icon: ImageVector, label: String, color: Color, glass: GlassSpec, onClick: () -> Unit) {
    // Coloured glass: tinted enough for a readable white label, with the design's glass rim.
    val alpha = if (glass.mode == DesignSystem.LIQUID) 0.80f else 0.88f
    val border = glassBorder(glass)
    Row(
        modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = alpha))
            .then(if (border != null) Modifier.border(border, CircleShape) else Modifier)
            .glassSheen(glass)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}
