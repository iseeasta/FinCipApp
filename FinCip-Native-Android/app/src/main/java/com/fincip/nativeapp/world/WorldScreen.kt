package com.fincip.nativeapp.world

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import com.fincip.nativeapp.buildPetCtx
import com.fincip.nativeapp.data.string
import com.fincip.nativeapp.data.objectOrEmpty
import com.fincip.nativeapp.ui.PopChip
import com.google.gson.JsonObject
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val GROUND = 480f
private const val UNIT = .75f

/** Everything that changes per frame lives here as plain fields, so only the canvas redraws, not the whole screen. */
private class Sim(startRoom: String, startAct: Activity) {
    var room = startRoom; var act = startAct
    var x = startAct.anchorX; var facing = 1
    var mode = "do"; var left = 30f; var targetX = x; var toDoor = false
    var fadeDir = 0; var fade = 0f; var pendingRoom = startRoom
    var t = 0f; var blinkIn = 3f; var blinkT = 0f
    var react = ""; var reactLeft = 0f
    var lookId = "default"; var sparkle = 0f
    var speech = ""; var speechLeft = 0f
    var camX = startAct.anchorX; var zoom = 1f; var freeUntil = 0f
    var sc = 1f; var tx = 0f; var ty = 0f; var vw = 1f; var vh = 1f
    // Cosmetic pet-style meters. They are a simulation of her day, not your finances.
    var fed = .75f; var joy = .75f; var energy = .8f

    fun go(a: Activity, instant: Boolean) {
        act = a; react = ""; reactLeft = 0f
        if (a.room == room && !instant) { mode = "walk"; targetX = a.anchorX; toDoor = false }
        else if (instant) { pendingRoom = a.room; fadeDir = 1; toDoor = false; mode = "walk"; targetX = a.anchorX }
        else { mode = "walk"; targetX = Rooms.of(room).doorX; toDoor = true; pendingRoom = a.room }
    }

    fun say(s: String, sec: Float = 4.5f) { speech = s; speechLeft = sec }

    fun step(dt: Float, hour: Double, weather: String, outfit: String, month: Int, rng: Random) {
        t += dt
        blinkIn -= dt; if (blinkIn < 0f) { blinkT = .15f; blinkIn = 2f + rng.nextFloat() * 4f }
        if (blinkT > 0f) blinkT -= dt
        if (speechLeft > 0f) { speechLeft -= dt; if (speechLeft <= 0f) speech = "" }
        if (reactLeft > 0f) reactLeft -= dt
        if (fadeDir != 0) {
            fade += fadeDir * dt * 3.2f
            if (fadeDir > 0 && fade >= 1f) { fade = 1f; room = pendingRoom; x = Rooms.of(room).doorX + 40f; camX = x; fadeDir = -1; mode = "walk"; targetX = act.anchorX }
            else if (fadeDir < 0 && fade <= 0f) { fade = 0f; fadeDir = 0 }
        } else if (mode == "walk") {
            val d = targetX - x; val stepPx = 150f * dt
            if (abs(d) <= stepPx) {
                x = targetX
                if (toDoor) { toDoor = false; fadeDir = 1 } else { mode = "do"; left = Routine.durationSec(act, rng).toFloat(); facing = 1 }
            } else { x += if (d > 0) stepPx else -stepPx; facing = if (d > 0) 1 else -1 }
        } else {
            left -= dt
            if (left <= 0f) go(Routine.next(act.id, hour, weather, rng), false)
        }
        val want = if (outfit == "auto") Looks.autoFor(act.id, weather, room == "garden", hour, month, 0.0) else outfit
        if (want != lookId) { lookId = want; sparkle = 1.2f }
        if (sparkle > 0f) sparkle -= dt
        val eating = act.pose == "eat" || act.pose == "cook"; val playing = act.id in setOf("tv", "phone", "dance", "exercise", "garden", "readLiving", "relax", "yoga")
        fed = (fed - .004f * dt + (if (eating && mode == "do") .03f * dt else 0f)).coerceIn(0f, 1f)
        joy = (joy - .004f * dt + (if (playing && mode == "do") .03f * dt else 0f)).coerceIn(0f, 1f)
        energy = (energy - .003f * dt + (if (act.id == "sleep" && mode == "do") .04f * dt else if (act.id == "relax") .01f * dt else 0f) - (if (act.id == "exercise") .006f * dt else 0f)).coerceIn(0f, 1f)
        if (t > freeUntil) camX += (x - camX) * min(1f, dt * 3f)
    }

    fun pose(): Pose = when {
        reactLeft > 0f -> Poses.at(react, t, false)
        mode == "walk" && fadeDir == 0 -> Poses.at("", t, true)
        else -> Poses.at(act.pose, t, false)
    }
}

private val generic = listOf("Hi! I'm FinKip.", "Hehe, that tickles!", "Tiny steps still count. Even tiny savings.", "I'm just vibing in here.", "Want to see my other outfits?", "Today feels like a good day to check the budget.")

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun WorldScreen(workspace: JsonObject, onSave: (JsonObject.() -> Unit) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved = remember { workspace.objectOrEmpty("world") }
    var outfit by remember { mutableStateOf(saved.string("outfit", "auto").let { id -> if (id == "auto" || Looks.all.any { it.id == id }) id else "auto" }) }
    var timeMode by remember { mutableStateOf(saved.string("time", "auto")) }
    var weatherMode by remember { mutableStateOf(saved.string("weather", "auto")) }
    var tab by remember { mutableStateOf("rooms") }
    val rng = remember { Random(System.nanoTime()) }
    val nowHour = { LocalTime.now().let { it.hour + it.minute / 60.0 } }
    fun hourOf(mode: String): Double = when (mode) { "morning" -> 8.0; "noon" -> 13.0; "evening" -> 19.0; "night" -> 23.5; else -> nowHour() }
    val sim = remember {
        val h = hourOf(timeMode); val w = if (weatherMode == "auto") Weather.auto(LocalDate.now(), h.toInt()) else weatherMode
        Sim("bedroom", Routine.next(null, h, w, rng)).also { it.room = it.act.room; it.x = it.act.anchorX; it.camX = it.x; it.left = Routine.durationSec(it.act, rng).toFloat(); it.lookId = if (outfit == "auto") Looks.autoFor(it.act.id, w, it.room == "garden", h, LocalDate.now().monthValue, 0.0) else outfit }
    }
    val frame = remember { mutableIntStateOf(0) }
    var uiRoom by remember { mutableStateOf(sim.room) }
    var uiAct by remember { mutableStateOf(sim.act.label) }
    var uiSpeech by remember { mutableStateOf("") }
    var uiClock by remember { mutableStateOf("") }
    var uiFed by remember { mutableFloatStateOf(sim.fed) }; var uiJoy by remember { mutableFloatStateOf(sim.joy) }; var uiEnergy by remember { mutableFloatStateOf(sim.energy) }
    var panel by remember { mutableStateOf<String?>(null) }
    val layer = rememberGraphicsLayer()

    fun hour() = hourOf(timeMode)
    fun weather() = if (weatherMode == "auto") Weather.auto(LocalDate.now(), hour().toInt()) else weatherMode
    fun persist() = onSave { addProperty("outfit", outfit); addProperty("time", timeMode); addProperty("weather", weatherMode) }

    LaunchedEffect(timeMode, weatherMode) { if (sim.t > 1f) sim.go(Routine.next(sim.act.id, hour(), weather(), rng), false) }
    LaunchedEffect(Unit) {
        var last = 0L; var clockT = 0f
        while (true) {
            androidx.compose.runtime.withFrameNanos { n ->
                if (last == 0L) last = n
                val dt = (n - last) / 1_000_000_000f
                if (dt >= .032f) {
                    last = n
                    sim.step(min(dt, .1f), hour(), weather(), outfit, LocalDate.now().monthValue, rng)
                    frame.intValue = frame.intValue + 1
                    if (uiRoom != sim.room) uiRoom = sim.room
                    if (uiAct != sim.act.label) uiAct = sim.act.label
                    if (uiSpeech != sim.speech) uiSpeech = sim.speech
                    if (abs(uiFed - sim.fed) > .01f) uiFed = sim.fed; if (abs(uiJoy - sim.joy) > .01f) uiJoy = sim.joy; if (abs(uiEnergy - sim.energy) > .01f) uiEnergy = sim.energy
                    clockT += dt
                    if (clockT > 5f || uiClock.isEmpty()) { clockT = 0f; val h = hour(); val w = weather(); uiClock = "%02d:%02d · %s".format(h.toInt(), ((h % 1.0) * 60).toInt(), when (w) { Weather.RAIN -> "rain"; Weather.SNOW -> "snow"; Weather.CLOUDY -> "cloudy"; else -> "clear" }) }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            Canvas(
                Modifier.fillMaxSize()
                    .drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            sim.zoom = (sim.zoom * zoom).coerceIn(1f, 2.6f)
                            sim.camX -= pan.x / sim.sc; sim.freeUntil = sim.t + 4f
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { sim.zoom = if (sim.zoom > 1.2f) 1f else 1.8f }) { p ->
                            val lx = (p.x - sim.tx) / sim.sc; val ly = (p.y - sim.ty) / sim.sc
                            if (abs(lx - sim.x) < 60f && ly in 220f..490f) {
                                if (sim.act.id == "sleep" && sim.mode == "do") sim.say("zzz… five more minutes…")
                                else {
                                    sim.react = Poses.reactions.random(rng); sim.reactLeft = 2.4f
                                    val fin = if (rng.nextInt(100) < 40) runCatching { com.fincip.nativeapp.data.PetBrain.lines(buildPetCtx(workspace, "FinKip", 0)) }.getOrNull().orEmpty() else emptyList()
                                    sim.say((if (fin.isNotEmpty()) fin else generic).random(rng))
                                }
                            } else RoomArt.props(sim.room).firstOrNull { it.hit(lx, ly) }?.let { pr ->
                                sim.say(pr.line)
                                if (pr.activity.isNotEmpty() && sim.act.id != "sleep" || pr.activity == "sleep") if (pr.activity.isNotEmpty()) sim.go(Activities.of(pr.activity), false)
                            }
                        }
                    }
            ) {
                frame.intValue
                val h = hour(); val w = weather()
                sim.vw = size.width; sim.vh = size.height
                // Never show less than ~470 world units across, so lying-down poses (sleep) are never cropped on tall phones.
                val lying = sim.act.id == "sleep" && sim.mode == "do"
                val base = minOf(size.height / RoomArt.H, size.width / 470f)
                val sc = base * sim.zoom
                val half = size.width / sc / 2f
                val cx = if (half * 2f >= Rooms.W) Rooms.W / 2f else if (lying) sim.x.coerceIn(half, Rooms.W - half) else sim.camX.coerceIn(half, Rooms.W - half)
                val halfH = size.height / sc / 2f
                val cy = if (halfH * 2f >= RoomArt.H) RoomArt.H / 2f else (330f).coerceIn(halfH, RoomArt.H - halfH)
                sim.sc = sc; sim.tx = size.width / 2f - cx * sc; sim.ty = size.height / 2f - cy * sc
                // backdrop for any band the room does not cover
                drawRect(Brush.verticalGradient(listOf(Color(0xFFFFD9E6), Color(0xFFFFEFD9), Color(0xFFE9C9A8))), Offset.Zero, size)
                withTransform({ translate(sim.tx, sim.ty); scale(sc, sc, Offset.Zero) }) {
                    with(RoomArt) { drawRoom(sim.room, h, w, sim.t) }
                    if (lying) drawPillow(sim.x - sim.facing * 111f, GROUND, sim.facing)
                    drawGirl(Looks.of(sim.lookId), sim.pose(), sim.x, GROUND, UNIT, sim.facing, sim.t, sim.blinkT > 0f)
                    if (lying) drawBlanket(sim.x, GROUND, sim.facing, sim.t)
                    if (sim.sparkle > 0f) for (i in 0 until 10) {
                        val f = 1.2f - sim.sparkle
                        val a = i * .63f + f * 2f
                        drawCircle(Color(0xFFFFE9A0).copy(alpha = (sim.sparkle / 1.2f).coerceIn(0f, 1f)), 4f + 3f * sin(f * 9f + i), Offset(sim.x + 70f * kotlin.math.cos(a), GROUND - 130f - f * 50f + 50f * sin(a)))
                    }
                    with(RoomArt) { drawRoomLight(sim.room, h, w) }
                }
                if (sim.fade > 0f) drawRect(Color(0xFFFFE3EC).copy(alpha = sim.fade), Offset.Zero, size)
            }
            val bottomInset = com.fincip.nativeapp.ui.LocalNavInset.current
            // ---- HUD: three meters, Talking-Tom style
            Row(Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Meter("🍔", uiFed, Color(0xFFFF9F43)); Meter("😊", uiJoy, Color(0xFFFF6B9D)); Meter("⚡", uiEnergy, Color(0xFF4DB8FF))
            }
            if (uiSpeech.isNotEmpty()) Box(Modifier.align(Alignment.TopCenter).padding(top = 64.dp, start = 76.dp, end = 76.dp).clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = .96f)).padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(uiSpeech, color = Color(0xFF3B2A33), fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            // ---- left: care actions
            Column(Modifier.align(Alignment.CenterStart).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                RoundBtn("🍔", "Feed", false) { sim.go(Activities.of("snack"), false); sim.fed = (sim.fed + .3f).coerceAtMost(1f); sim.say("Yum! Thank you!") }
                RoundBtn("🎮", "Play", false) { sim.go(Activities.of("dance"), false); sim.joy = (sim.joy + .3f).coerceAtMost(1f); sim.say("Wheee! Let's dance!") }
                RoundBtn("🛌", "Sleep", false) { sim.go(Activities.of("sleep"), false); sim.say("Okay… night night…") }
            }
            // ---- right: menus
            Column(Modifier.align(Alignment.CenterEnd).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("rooms" to "🏠", "outfit" to "👗", "do" to "🎯", "sky" to "🌤", "day" to "📋").forEach { (id, icon) -> RoundBtn(icon, "", panel == id) { panel = if (panel == id) null else id } }
                RoundBtn("📷", "", false) {
                    scope.launch {
                        runCatching {
                            val bmp: Bitmap = layer.toImageBitmap().asAndroidBitmap()
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) { Toast.makeText(ctx, "Screenshots need Android 10 or newer.", Toast.LENGTH_LONG).show(); return@runCatching }
                            val v = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, "FinKip-World-${System.currentTimeMillis()}.png"); put(MediaStore.Images.Media.MIME_TYPE, "image/png"); put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FinKip") }
                            val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: error("no uri")
                            ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            Toast.makeText(ctx, "Saved to Pictures/FinKip", Toast.LENGTH_SHORT).show()
                        }.onFailure { Toast.makeText(ctx, "Couldn't save the screenshot.", Toast.LENGTH_SHORT).show() }
                    }
                }
            }
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp + bottomInset).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .4f)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                Text("$uiClock · $uiAct", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        // ---- bottom sheet for rooms / outfit / activity / sky / her day
        if (panel != null) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .22f)).pointerInput(Unit) { detectTapGestures { panel = null } })
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(MaterialTheme.colorScheme.surface.copy(alpha = .97f)).pointerInput(Unit) { detectTapGestures { } }
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp + com.fincip.nativeapp.ui.LocalNavInset.current), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(44.dp).height(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = .15f)))
                Text(when (panel) { "rooms" -> "Rooms"; "outfit" -> "Outfit"; "do" -> "What should she do?"; "sky" -> "Sky"; else -> "Her day" }, fontWeight = FontWeight.Black, fontSize = 18.sp)
                when (panel) {
                    "rooms" -> androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Rooms.all.forEach { r -> PopChip("${r.emoji} ${r.title}", uiRoom == r.id, { if (r.id != sim.room) sim.go(Activities.defaultFor(r.id), true); panel = null }) }
                    }
                    "outfit" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PopChip("Auto", outfit == "auto", { outfit = "auto"; persist() })
                            Looks.all.forEach { l -> PopChip(l.label, outfit == l.id, { outfit = l.id; persist() }) }
                        }
                        Text(if (outfit == "auto") "Auto: she changes by activity and weather (pyjamas to sleep, sporty to exercise, a coat in the cold)." else "Fixed outfit. Switch to Auto to let her choose.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                    }
                    "do" -> androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Activities.all.forEach { a -> PopChip(a.label, uiAct == a.label, { sim.go(a, false); panel = null }) }
                    }
                    "sky" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("auto" to "Real time", "morning" to "Morning", "noon" to "Noon", "evening" to "Evening", "night" to "Night").forEach { (id, l) -> PopChip(l, timeMode == id, { timeMode = id; persist() }) }
                        }
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Weather.choices.forEach { (id, l) -> PopChip(l, weatherMode == id, { weatherMode = id; persist() }) }
                        }
                        Text("Real time follows your phone clock. Auto weather is a made-up daily pattern, not a real forecast.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                    }
                    else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Routine.outline.forEach { (t, d) -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Text(t, fontWeight = FontWeight.Black, fontSize = 13.sp, modifier = Modifier.padding(end = 4.dp)); Text(d, fontSize = 13.sp) } }
                        Text("Right now: $uiAct", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Meter(icon: String, value: Float, color: Color) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .9f)).padding(start = 8.dp, end = 10.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(icon, fontSize = 14.sp)
        Box(Modifier.width(44.dp).height(8.dp).clip(CircleShape).background(Color(0x1F000000))) { Box(Modifier.fillMaxHeight().width((44f * value.coerceIn(.04f, 1f)).dp).clip(CircleShape).background(if (value < .25f) Color(0xFFE5484D) else color)) }
    }
}

@Composable
private fun RoundBtn(icon: String, label: String, on: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(if (on) Color(0xFFFF6B9D) else Color.White.copy(alpha = .92f)).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Text(icon, fontSize = 24.sp) }
        if (label.isNotEmpty()) Text(label, fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.White, modifier = Modifier.padding(top = 2.dp))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPillow(x: Float, ground: Float, facing: Int) {
    val y = ground - 78f
    drawRoundRect(Color(0xFFFFFFFF), Offset(x - 48f, y - 16f), androidx.compose.ui.geometry.Size(96f, 44f), androidx.compose.ui.geometry.CornerRadius(22f, 22f))
    drawRoundRect(Color(0xFFF3D5E2), Offset(x - 48f, y - 16f), androidx.compose.ui.geometry.Size(96f, 44f), androidx.compose.ui.geometry.CornerRadius(22f, 22f), style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
    drawLine(Color(0xFFF3D5E2), Offset(x - 26f, y + 6f), Offset(x + 26f, y + 6f), strokeWidth = 2f)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBlanket(x: Float, ground: Float, facing: Int, t: Float) {
    // covers hip to feet; her feet point away from the pillow
    val len = 138f
    val x0 = if (facing >= 0) x - 6f else x - len + 6f
    val top = ground - 112f + 2f * sin(t * 1.2f)
    val h = 76f
    val body = androidx.compose.ui.geometry.CornerRadius(30f, 30f)
    drawRoundRect(Color(0xFF8FA8F0), Offset(x0, top), androidx.compose.ui.geometry.Size(len, h), body)
    drawRoundRect(Color(0xFFB4C6FF), Offset(x0, top), androidx.compose.ui.geometry.Size(len, 22f), body)
    for (i in 0 until 4) drawCircle(Color.White.copy(alpha = .7f), 4f, Offset(x0 + 22f + i * 31f, top + 46f + (i % 2) * 8f))
    drawRoundRect(Color(0x33000000), Offset(x0, top), androidx.compose.ui.geometry.Size(len, h), body, style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
}
