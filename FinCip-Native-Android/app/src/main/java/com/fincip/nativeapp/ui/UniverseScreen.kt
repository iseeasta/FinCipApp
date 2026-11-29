package com.fincip.nativeapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fincip.nativeapp.data.objectOrEmpty
import com.fincip.nativeapp.data.string
import com.fincip.nativeapp.data.Signature
import com.fincip.nativeapp.data.Social
import com.google.gson.JsonObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val TILT = 0.58f
private const val tilt = TILT

/** The user is the sun. Everyone they're connected to is a planet: more in common means a closer orbit. */
@Composable
fun UniverseScreen(workspace: JsonObject, cloud: JsonObject, level: Int, onOpenSocial: () -> Unit) {
    val signedIn = cloud.string("url").isNotBlank() && cloud.string("userId").isNotBlank() && cloud.string("accessToken").isNotBlank()
    val social = workspace.objectOrEmpty("social")
    val shareSig = !social.has("shareSignature") || social.get("shareSignature").asBoolean
    val mySig = remember(workspace, level) { Social.signature(workspace, level) }
    val myName = workspace.objectOrEmpty("profile").string("name").ifBlank { "You" }
    val state = produceState<Result<SocialData>?>(null, signedIn, shareSig) { value = if (signedIn) runCatching { loadSocial(cloud, workspace, level, shareSig) } else null }
    val real = state.value?.getOrNull()?.others ?: emptyList()
    val d = state.value?.getOrNull()
    // With nobody connected yet, show clearly-labelled sample planets so the view isn't an empty sky.
    val demo = real.isEmpty()
    val people = if (!demo) real else remember { listOf(
        SProfile("demo1", "aiko", "Aiko", 11, "seed", 0, 6, Signature(emptyMap(), emptySet(), 6)), SProfile("demo2", "ravi", "Ravi", 22, "seed", 0, 3, Signature(emptyMap(), emptySet(), 3)),
        SProfile("demo3", "mia", "Mia", 33, "seed", 0, 9, Signature(emptyMap(), emptySet(), 9)), SProfile("demo4", "kabir", "Kabir", 44, "seed", 0, 4, Signature(emptyMap(), emptySet(), 4)),
        SProfile("demo5", "sana", "Sana", 55, "seed", 0, 12, Signature(emptyMap(), emptySet(), 12))) }
    val demoSims = mapOf("demo1" to .86, "demo2" to .64, "demo3" to .47, "demo4" to .3, "demo5" to .16)
    val sims = remember(people, mySig, demo) { people.associate { it.id to (if (demo) demoSims[it.id] ?: .5 else Social.similarity(mySig, it.sig)) } }
    val orbits = remember(people, sims) { Social.orbits(people.map { it.id to (sims[it.id] ?: 0.0) }, 1.0, 3.2, 0.5) }
    var t by remember { mutableFloatStateOf(0f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var picked by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { var last = 0L; while (true) { androidx.compose.runtime.withFrameNanos { n -> if (n - last > 28_000_000) { t = n / 1e9f; last = n } } } }
    val stars = remember { (0 until 220).map { i -> Triple(((i * 7919) % 1000) / 1000f, ((i * 104729) % 1000) / 1000f, 0.4f + ((i * 31) % 10) / 10f) } }

    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(0.dp))) {
        var cw by remember { mutableFloatStateOf(1f) }; var ch by remember { mutableFloatStateOf(1f) }
        Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTransformGestures { _, p, z, _ -> zoom = (zoom * z).coerceIn(.55f, 3f); pan += p } }
            .pointerInput(orbits, zoom, pan) {
                detectTapGestures { tapAt ->
                    val c = Offset(cw / 2, ch / 2) + pan; val maxR = (orbits.maxOfOrNull { it.radius } ?: 1.0).toFloat(); val unit = min(cw, ch) * .44f / maxR * zoom
                    picked = orbits.minByOrNull { o -> val (x, y) = planetPos(o, t, unit); hypot(c.x + x - tapAt.x, c.y + y - tapAt.y) }?.takeIf { o -> val (x, y) = planetPos(o, t, unit); hypot(c.x + x - tapAt.x, c.y + y - tapAt.y) < 60f }?.id
                }
            }) {
            cw = size.width; ch = size.height
            drawSky(t, stars)
            val c = Offset(size.width / 2, size.height / 2) + pan
            val maxR = (orbits.maxOfOrNull { it.radius } ?: 1.0).toFloat(); val unit = min(size.width, size.height) * .44f / maxR * zoom
            if (orbits.isNotEmpty()) drawBelt(c, (maxR * 1.12f) * unit, t)
            orbits.forEach { o -> drawOval(Color.White.copy(alpha = .13f), Offset(c.x - o.radius.toFloat() * unit, c.y - o.radius.toFloat() * unit * TILT), Size(o.radius.toFloat() * unit * 2, o.radius.toFloat() * unit * 2 * TILT), style = Stroke(1.4f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 12f)))) }
            val ordered = orbits.sortedBy { planetPos(it, t, unit).second }
            val sunR = 58f * zoom.coerceIn(.7f, 1.5f)
            ordered.filter { planetPos(it, t, unit).second < 0 }.forEach { o -> drawPlanet(people.first { it.id == o.id }, o, c, planetPos(o, t, unit), t, zoom, picked == o.id, !demo && d?.followers?.contains(o.id) == true && d.following.contains(o.id), if (demo) .72f else 1f, tilt) }
            drawSun(c, sunR, t)
            ordered.filter { planetPos(it, t, unit).second >= 0 }.forEach { o -> drawPlanet(people.first { it.id == o.id }, o, c, planetPos(o, t, unit), t, zoom, picked == o.id, !demo && d?.followers?.contains(o.id) == true && d.following.contains(o.id), if (demo) .72f else 1f, tilt) }
            drawLabel(myName, c.x, c.y + sunR + 26f, Color(0xFFFFE9A8), 30f)
            if (zoom > .8f) ordered.forEach { o -> val (x, y) = planetPos(o, t, unit); val p = people.first { it.id == o.id }; drawLabel(p.name.substringBefore(' '), c.x + x, c.y + y + 34f * zoom.coerceIn(.8f, 1.6f), Color.White.copy(alpha = .9f), 24f) }
        }
        Column(Modifier.align(Alignment.TopStart).padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 12.dp + LocalNavTop.current)) {
            Text("My universe", color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
            Text(when { !signedIn -> "Connect Supabase to see your friends orbit"; state.value == null -> "Loading…"; state.value?.isFailure == true -> "Couldn't load friends"; demo -> "Sample planets (not real people). Scan a friend's QR to replace them." else -> "${people.size} planets · closer means more in common" }, color = Color.White.copy(alpha = .75f), fontSize = 12.sp)
        }
        val sel = people.firstOrNull { it.id == picked }
        if (sel != null) Column(Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 16.dp + LocalNavInset.current).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xE61B1140)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val sim = sims[sel.id] ?: 0.0
            Text("${sel.name}  @${sel.handle}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
            Text("Level ${sel.level} · ${(sim * 100).toInt()}% in common" + if (d?.following?.contains(sel.id) == true && d.followers.contains(sel.id)) " · friends" else "", color = Color(0xFFFFD9F0), fontSize = 13.sp)
            val common = Social.commonGround(mySig, sel.sig)
            Text(if (demo) "Sample planet so you can see how it works. Real friends appear after you scan their QR." else if (common.isEmpty()) (if (sel.sig.cats.isEmpty()) "They keep their signature private, so distance is a rough guess." else "Not much overlap yet.") else common.joinToString(" · "), color = Color.White.copy(alpha = .8f), fontSize = 12.sp)
        }
        if (demo && signedIn && state.value != null) Text("Add your first friend", Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp + LocalNavInset.current).clip(RoundedCornerShape(50)).background(Color(0xFF7C5CFF)).padding(horizontal = 20.dp, vertical = 12.dp).let { it }.then(Modifier.pointerInput(Unit) { detectTapGestures { onOpenSocial() } }), color = Color.White, fontWeight = FontWeight.Bold)
    }
}

private fun planetPos(o: Social.Orbit, t: Float, unit: Float): Pair<Float, Float> {
    val a = o.angle0.toFloat() + t * o.speed.toFloat()
    return (cos(a) * o.radius.toFloat() * unit) to (sin(a) * o.radius.toFloat() * unit * TILT)
}

private fun DrawScope.drawLabel(text: String, x: Float, y: Float, color: Color, px: Float) {
    drawContext.canvas.nativeCanvas.drawText(text, x, y, android.graphics.Paint().apply { this.color = color.toArgb(); textSize = px; textAlign = android.graphics.Paint.Align.CENTER; isAntiAlias = true; isFakeBoldText = true; setShadowLayer(6f, 0f, 2f, android.graphics.Color.argb(200, 20, 10, 60)) })
}

private fun DrawScope.drawBelt(c: Offset, r: Float, t: Float) {
    for (i in 0 until 90) {
        val a = i * 2 * PI.toFloat() / 90 + t * .02f; val jr = r * (1f + .025f * sin(i * 12.9898f))
        drawCircle(Color(0xFFD9C4F5).copy(alpha = .35f + .3f * ((i * 7) % 5) / 5f), 1.3f + (i % 4) * .6f, Offset(c.x + cos(a) * jr, c.y + sin(a) * jr * TILT))
    }
}

private fun DrawScope.drawSky(t: Float, stars: List<Triple<Float, Float, Float>>) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF0A0730), Color(0xFF231168), Color(0xFF4F2A9A), Color(0xFFC25BA8)), 0f, size.height))
    // milky way: a soft diagonal band of light
    rotate(-28f, Offset(size.width / 2, size.height / 2)) {
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x33B79CFF), Color(0x55FFC4F0), Color(0x33B79CFF), Color.Transparent), size.height * .32f, size.height * .68f), Offset(-size.width * .3f, size.height * .32f), Size(size.width * 1.6f, size.height * .36f))
    }
    listOf(Triple(.2f, .22f, Color(0xFF7C5CFF)), Triple(.84f, .58f, Color(0xFFFF6FB5)), Triple(.4f, .86f, Color(0xFF4DB8FF)), Triple(.9f, .12f, Color(0xFF9B6BFF))).forEach { (x, y, c) -> drawCircle(Brush.radialGradient(listOf(c.copy(alpha = .3f), Color.Transparent), Offset(size.width * x, size.height * y), size.minDimension * .6f), size.minDimension * .6f, Offset(size.width * x, size.height * y)) }
    // bokeh
    for (i in 0 until 10) { val x = ((i * 137) % 100) / 100f * size.width; val y = ((i * 71 + 13) % 100) / 100f * size.height; drawCircle(Color.White.copy(alpha = .05f + .03f * sin(t * .6f + i)), 20f + (i % 4) * 14f, Offset(x, y)) }
    stars.forEachIndexed { i, (x, y, b) ->
        val tw = .5f + .5f * sin(t * (1.2f + b) + i)
        val drift = (t * (2f + b * 3f)) % size.width
        val p = Offset(((x * size.width - drift) % size.width + size.width) % size.width, y * size.height); val r = (1.1f + b * 1.7f)
        if (i % 6 == 0) { val k = r * 3.6f * (.6f + .4f * tw); val col = Color(0xFFFFF3C4).copy(alpha = .85f * tw); drawLine(col, p - Offset(k, 0f), p + Offset(k, 0f), 1.6f); drawLine(col, p - Offset(0f, k), p + Offset(0f, k), 1.6f); drawCircle(col, r * .8f, p) }
        else drawCircle(Color.White.copy(alpha = .3f + .55f * tw), r, p)
    }
    // comet
    val ph = (t * .09f) % 1f
    if (ph < .18f) { val k = ph / .18f; val a = Offset(size.width * (1.05f - k * 1.2f), size.height * (.08f + k * .4f)); val tail = Offset(140f, -80f)
        drawLine(Brush.linearGradient(listOf(Color.White, Color(0x00FFFFFF)), a, a + tail), a, a + tail, 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawCircle(Color.White, 5.5f, a); drawCircle(Color(0x66FFF3C4), 12f, a) }
}

private fun DrawScope.drawSun(c: Offset, r: Float, t: Float) {
    val pulse = 1f + .04f * sin(t * 2f)
    drawCircle(Brush.radialGradient(listOf(Color(0x99FFB347), Color(0x33FF7AA8), Color.Transparent), c, r * 4.2f * pulse), r * 4.2f * pulse, c)
    for (k in 1..3) drawCircle(Color(0xFFFFD36B).copy(alpha = .16f / k), r * (1.5f + k * .45f) * pulse, c, style = Stroke(2f))
    rotate(t * 5f, c) { for (i in 0 until 16) { val a = i * 2 * PI.toFloat() / 16; val len = if (i % 2 == 0) r * 2.05f else r * 1.55f; val w = if (i % 2 == 0) .1f else .13f
        drawPath(Path().apply { moveTo(c.x + cos(a - w) * r * .9f, c.y + sin(a - w) * r * .9f); lineTo(c.x + cos(a) * len, c.y + sin(a) * len); lineTo(c.x + cos(a + w) * r * .9f, c.y + sin(a + w) * r * .9f); close() }, if (i % 2 == 0) Color(0xFFFFD36B) else Color(0xFFFFA94D)) } }
    rotate(-t * 3f, c) { for (i in 0 until 8) { val a = i * 2 * PI.toFloat() / 8 + .2f; drawCircle(Color(0xFFFFE9A8), r * .07f, Offset(c.x + cos(a) * r * 1.35f, c.y + sin(a) * r * 1.35f)) } }
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF9D6), Color(0xFFFFD052), Color(0xFFFF8F3D)), c - Offset(r * .25f, r * .3f), r * 1.45f), r, c)
    drawCircle(Color(0xFFE5742B), r, c, style = Stroke(4f))
    drawArc(Color.White.copy(alpha = .8f), 205f, 55f, false, c - Offset(r * .8f, r * .8f), Size(r * 1.6f, r * 1.6f), style = Stroke(5f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    drawCircle(Color.White.copy(alpha = .9f), r * .06f, c + Offset(-r * .5f, -r * .55f))
    val blink = (t % 4.5f) > 4.35f
    for (s in listOf(-1f, 1f)) {
        if (blink) drawLine(Color(0xFF7A2E12), Offset(c.x + s * r * .36f - r * .13f, c.y - r * .02f), Offset(c.x + s * r * .36f + r * .13f, c.y - r * .02f), 4f, androidx.compose.ui.graphics.StrokeCap.Round)
        else { drawOval(Color(0xFF3A1A0A), Offset(c.x + s * r * .36f - r * .1f, c.y - r * .2f), Size(r * .2f, r * .27f)); drawCircle(Color.White, r * .045f, Offset(c.x + s * r * .36f - r * .03f, c.y - r * .13f)) }
        drawOval(Color(0xFFFF7A8A).copy(alpha = .6f), Offset(c.x + s * r * .56f - r * .14f, c.y + r * .13f), Size(r * .28f, r * .16f))
    }
    drawArc(Color(0xFF7A2E12), 15f, 150f, false, Offset(c.x - r * .17f, c.y + r * .04f), Size(r * .34f, r * .28f), style = Stroke(4f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
}

private fun hueOf(id: String) = (id.hashCode().toLong() and 0x7fffffff).toInt() % 360

private fun DrawScope.drawPlanet(p: SProfile, o: Social.Orbit, c: Offset, pos: Pair<Float, Float>, t: Float, zoom: Float, selected: Boolean, mutual: Boolean, alpha: Float, tl: Float) {
    val h = hueOf(p.id); val r = (20f + min(p.level, 15) * 1.1f) * zoom.coerceIn(.7f, 1.7f)
    val ctr = Offset(c.x + pos.first, c.y + pos.second)
    val base = Color.hsv(h.toFloat(), .5f, .95f); val dark = Color.hsv(h.toFloat(), .75f, .55f); val light = Color.hsv(h.toFloat(), .2f, 1f)
    val ring = (h / 7) % 3 == 0
    // motion trail along the orbit
    val ang = (o.angle0 + t * o.speed).toFloat() * 180f / PI.toFloat(); val rad = hypot(pos.first, pos.second / tl)
    drawArc(Color.White.copy(alpha = .22f * alpha), ang - 55f, 55f, false, Offset(c.x - rad, c.y - rad * tl), Size(rad * 2, rad * 2 * tl), style = Stroke(3f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    drawCircle(Brush.radialGradient(listOf(base.copy(alpha = .35f * alpha), Color.Transparent), ctr, r * 2.4f), r * 2.4f, ctr)
    if (selected) { drawCircle(Color.White.copy(alpha = .35f), r * 1.9f, ctr, style = Stroke(3f)); drawCircle(Color.White.copy(alpha = .15f), r * 2.3f, ctr, style = Stroke(2f)) }
    if (ring) drawOval(light.copy(alpha = .85f * alpha), Offset(ctr.x - r * 1.9f, ctr.y - r * .5f), Size(r * 3.8f, r), style = Stroke(r * .17f))
    drawCircle(Brush.radialGradient(listOf(light.copy(alpha = alpha), base.copy(alpha = alpha), dark.copy(alpha = alpha)), ctr - Offset(r * .35f, r * .4f), r * 1.5f), r, ctr)
    val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(ctr - Offset(r, r), Size(r * 2, r * 2))) }
    clipPath(disc) {
        // surface bands and craters so each planet reads as its own world
        for (b in 0 until 3) drawRect(Color.White.copy(alpha = .13f * alpha), Offset(ctr.x - r, ctr.y - r * .55f + b * r * .5f), Size(r * 2, r * .14f))
        drawCircle(dark.copy(alpha = .22f * alpha), r * .2f, ctr + Offset(r * .45f, r * .42f)); drawCircle(dark.copy(alpha = .18f * alpha), r * .13f, ctr + Offset(-r * .5f, r * .55f))
        drawCircle(dark.copy(alpha = .5f * alpha), r * 1.0f, ctr + Offset(r * .55f, r * .5f).let { v -> val away = Offset(ctr.x - c.x, ctr.y - c.y); val l = hypot(away.x, away.y).coerceAtLeast(1f); Offset(away.x / l * r * .9f, away.y / l * r * .9f) }, style = Stroke(r * .5f))
    }
    drawArc(Color.White.copy(alpha = .75f * alpha), 200f, 50f, false, ctr - Offset(r * .72f, r * .72f), Size(r * 1.44f, r * 1.44f), style = Stroke(r * .12f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    drawCircle(Color(0xFF1A0F3D).copy(alpha = alpha), r, ctr, style = Stroke(2.4f))
    if (ring) drawArc(light.copy(alpha = .95f * alpha), 0f, 180f, false, Offset(ctr.x - r * 1.9f, ctr.y - r * .5f), Size(r * 3.8f, r), style = Stroke(r * .17f))
    val ey = ctr.y - r * .05f
    for (s in listOf(-1f, 1f)) { drawOval(Color(0xFF2A1A4D).copy(alpha = alpha), Offset(ctr.x + s * r * .32f - r * .08f, ey - r * .12f), Size(r * .16f, r * .22f)); drawCircle(Color.White.copy(alpha = alpha), r * .04f, Offset(ctr.x + s * r * .34f, ey - r * .06f)); drawOval(Color(0xFFFF8FB0).copy(alpha = .6f * alpha), Offset(ctr.x + s * r * .52f - r * .1f, ey + r * .14f), Size(r * .22f, r * .12f)) }
    drawArc(Color(0xFF2A1A4D).copy(alpha = alpha), 20f, 140f, false, Offset(ctr.x - r * .12f, ey + r * .08f), Size(r * .24f, r * .18f), style = Stroke(r * .05f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    if (p.level >= 8) { val a = t * 2.4f + o.angle0.toFloat(); drawCircle(Color(0xFFE9E4F5).copy(alpha = alpha), r * .22f, Offset(ctr.x + cos(a) * r * 1.7f, ctr.y + sin(a) * r * .85f)) }
    if (mutual) { val k = r * .42f; val hc = Offset(ctr.x + r * .95f, ctr.y - r * .95f); drawCircle(Color(0xFFFF5C8A), k * .5f, hc - Offset(k * .28f, 0f)); drawCircle(Color(0xFFFF5C8A), k * .5f, hc + Offset(k * .28f, 0f)); drawPath(Path().apply { moveTo(hc.x - k * .72f, hc.y + k * .1f); lineTo(hc.x, hc.y + k * .85f); lineTo(hc.x + k * .72f, hc.y + k * .1f); close() }, Color(0xFFFF5C8A)) }
}
