package com.fincip.nativeapp.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fincip.nativeapp.data.Signature
import com.fincip.nativeapp.data.Social
import com.fincip.nativeapp.data.SocialAuth
import com.fincip.nativeapp.data.SupabaseApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import com.fincip.nativeapp.data.objectOrEmpty
import com.fincip.nativeapp.data.string
import com.fincip.nativeapp.data.arrayOrEmpty
import com.fincip.nativeapp.data.objects
import com.fincip.nativeapp.data.double
import com.google.gson.JsonObject

data class SProfile(val id: String, val handle: String, val name: String, val seed: Long, val mode: String, val preset: Int, val frame: String, val level: Int)
data class SPost(val id: String, val userId: String, val body: String, val at: String)
data class Online(val s: SupabaseApi.Session, val token: String, val me: SProfile, val others: List<SProfile>, val following: Set<String>, val followers: Set<String>, val posts: List<SPost>, val postsN: Int)

private fun parseProfile(o: JsonObject): SProfile {
    val av = o.objectOrEmpty("avatar")
    return SProfile(o.string("user_id"), o.string("handle"), o.string("display_name"), av.double("seed").toLong(), av.string("mode", "seed"), av.double("preset").toInt(), av.string("frame", "none"), o.double("level").toInt().coerceAtLeast(1))
}

/** Silent sign-in, pushes my public card, then reads everything I'm allowed to see. */
suspend fun loadOnline(context: Context, me: com.fincip.nativeapp.ui.ProfileData, level: Int): Online {
    val s = SocialAuth.session(context)
    return withContext(Dispatchers.IO) {
        val api = SocialAuth.api()
        val avatar = JsonObject().apply { addProperty("mode", if (me.avatarMode == "photo") "seed" else me.avatarMode); addProperty("seed", me.seed); addProperty("preset", me.preset); addProperty("frame", me.frame) }
        val token = api.ensureSocial(s, me.handle.ifBlank { me.name }, me.name.ifBlank { "FinCip user" }, avatar, level, JsonObject())
        val profiles = api.socialProfiles(s).map { parseProfile(it) }
        val edges = api.followEdges(s)
        val following = edges.filter { it.string("follower") == s.userId }.map { it.string("followee") }.toSet()
        val followers = edges.filter { it.string("followee") == s.userId }.map { it.string("follower") }.toSet()
        val mine = profiles.firstOrNull { it.id == s.userId } ?: SProfile(s.userId, "", me.name, me.seed, "seed", 0, me.frame, level)
        Online(s, token, mine, profiles.filter { it.id != s.userId }, following, followers, api.posts(s).map { SPost(it.string("id"), it.string("user_id"), it.string("body"), it.string("created_at")) }, api.socialSummary(s).double("posts").toInt())
    }
}

fun startQrScan(context: Context, onResult: (String?) -> Unit) {
    runCatching {
        val opts = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder().setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE).build()
        com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(context, opts).startScan()
            .addOnSuccessListener { onResult(it.rawValue) }.addOnFailureListener { onResult(null) }
    }.onFailure { onResult(null) }
}

@Composable
fun SocialScreen(workspace: JsonObject, level: Int, onLocal: (JsonObject.() -> Unit) -> Unit) {
    val s = MaterialTheme.colorScheme
    val context = LocalContext.current
    val tap = rememberTap()
    val social = workspace.objectOrEmpty("social")
    val style = QrStyle.fromJson(if (social.has("qr") && social.get("qr").isJsonObject) social.getAsJsonObject("qr") else null)
    var msg by remember { mutableStateOf<String?>(null) }
    var manual by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var online by remember { mutableStateOf<Online?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf("") }
    val me = com.fincip.nativeapp.profileOf(workspace)
    val card = Social.Card(me.name.ifBlank { "FinCip user" }, me.handle, me.seed, if (me.avatarMode == "photo") "seed" else me.avatarMode, me.preset, me.frame, level)
    LaunchedEffect(reload, me.name, me.handle, me.seed, me.frame, me.preset, level) {
        if (!SocialAuth.configured) return@LaunchedEffect
        busy = true
        runCatching { loadOnline(context, me, level) }.onSuccess { online = it }.onFailure { msg = "Online friends unavailable right now (${it.message?.take(90)}). Saved friends still work." }
        busy = false
    }
    fun act(block: suspend () -> String?) { scope.launch { busy = true; val r = runCatching { block() }.getOrElse { it.message }; if (r != null) msg = r; busy = false; reload++ } }
    val payload = online?.let { Social.qrPayload(it.token) } ?: Social.cardPayload(card)
    val friends = social.arrayOrEmpty("friends").objects()

    fun add(raw: String?) {
        val tok = Social.parseQr(raw)
        if (tok != null) {
            val o = online
            if (o == null) { msg = "That's an online code and this phone isn't connected right now. Try again in a moment."; return }
            act { withContext(Dispatchers.IO) { SocialAuth.api().followByQr(o.s, tok) }.let { "Now following ${it.string("name").ifBlank { "them" }}. Ask them to scan yours so they can follow you back." } }
            return
        }
        val c = Social.parseCard(raw)
        if (c == null) { msg = "That isn't a FinCip QR."; return }
        if (c.id == card.id) { msg = "That's your own code."; return }
        if (friends.any { it.string("id") == c.id }) { msg = "${c.name} is already your friend."; return }
        onLocal {
            val so = getAsJsonObject("social") ?: JsonObject().also { add("social", it) }
            val arr = so.getAsJsonArray("friends") ?: com.google.gson.JsonArray().also { so.add("friends", it) }
            arr.add(JsonObject().apply {
                addProperty("id", c.id); addProperty("name", c.name); addProperty("handle", c.handle); addProperty("seed", c.seed); addProperty("mode", c.mode)
                addProperty("preset", c.preset); addProperty("frame", c.frame); addProperty("level", c.level); addProperty("added", System.currentTimeMillis())
            })
        }
        msg = "Added ${c.name}. Ask them to scan your code too."
    }
    fun remove(id: String) = onLocal {
        val so = getAsJsonObject("social") ?: return@onLocal
        val old = so.getAsJsonArray("friends") ?: return@onLocal
        val keep = com.google.gson.JsonArray(); old.forEach { if (it.asJsonObject.string("id") != id) keep.add(it) }
        so.add("friends", keep)
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 4.dp + LocalNavTop.current, bottom = 28.dp + LocalNavInset.current), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        msg?.let { Text(it, color = s.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }

        NeoCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                UserAvatar(me, size = 72.dp)
                Text(card.name, fontWeight = FontWeight.Black, fontSize = 20.sp, modifier = Modifier.padding(top = 6.dp))
                if (card.handle.isNotBlank()) Text("@" + card.handle, fontSize = 13.sp, color = s.onSurface.copy(alpha = .6f))
                Spacer(Modifier.height(12.dp))
                QrView(payload, style, 230.dp)
                Text(if (online != null) "Anyone who scans this follows you. Scan theirs to follow back." else "Let a friend scan this with FinCip", fontSize = 12.sp, color = s.onSurface.copy(alpha = .6f), modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QrPalettes.forEachIndexed { i, p ->
                    Box(Modifier.size(36.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(p.a, p.b))).border(if (i == style.palette) 3.dp else 1.dp, if (i == style.palette) s.primary else s.outline, CircleShape).clickable { tap(); onLocal { saveStyle(style.copy(palette = i)) } })
                }
                QrDots.forEach { dt -> Chip(dt.replaceFirstChar { it.uppercase() }, style.dots == dt) { tap(); onLocal { saveStyle(style.copy(dots = dt)) } } }
                Chip("Gradient", style.gradient) { tap(); onLocal { saveStyle(style.copy(gradient = !style.gradient)) } }
                Chip("Logo", style.badge) { tap(); onLocal { saveStyle(style.copy(badge = !style.badge)) } }
            }
            Spacer(Modifier.height(10.dp))
            if (online != null) { NeoOutlineButton("New code (old one stops working)", { act { withContext(Dispatchers.IO) { SocialAuth.api().rotateQr(online!!.s) }; "Your old code no longer works." } }, Modifier.fillMaxWidth()); Spacer(Modifier.height(8.dp)) }
            NeoOutlineButton("Save QR image", { msg = saveQrToGallery(context, payload, style) }, Modifier.fillMaxWidth())
        }

        NeoButton("Scan a friend's QR", Modifier.fillMaxWidth(), onClick = {
            startQrScan(context) { raw -> if (raw == null) msg = "Couldn't scan. You can paste a code below." else add(raw) }
        })
        NeoCard {
            PopField(value = manual, onValueChange = { manual = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Or paste a fincip://card/… code") })
            Spacer(Modifier.height(8.dp))
            NeoOutlineButton("Add with code", { add(manual); manual = "" }, Modifier.fillMaxWidth())
        }

        val d = online
        if (d != null) {
            NeoCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { Stat("Posts", d.postsN.toString()); Stat("Followers", d.followers.size.toString()); Stat("Following", d.following.size.toString()) }
                if (busy) Text("Syncing…", Modifier.padding(top = 8.dp), fontSize = 12.sp, color = s.onSurface.copy(alpha = .5f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Feed", "Followers", "Following").forEachIndexed { i, t -> Chip(t, tab == i) { tap(); tab = i } } }
            if (tab == 0) {
                NeoCard {
                    PopField(value = draft, onValueChange = { draft = it.take(500) }, modifier = Modifier.fillMaxWidth(), label = { Text("Share a win with people who follow you") })
                    Spacer(Modifier.height(8.dp))
                    NeoButton("Post", Modifier.fillMaxWidth(), onClick = { val b = draft; draft = ""; act { withContext(Dispatchers.IO) { SocialAuth.api().createPost(d.s, b) }; null } }, enabled = draft.isNotBlank())
                }
                if (d.posts.isEmpty()) Text("No posts yet. You see your own posts and posts from people you follow.", fontSize = 13.sp, color = s.onSurface.copy(alpha = .6f))
                d.posts.forEach { p ->
                    val who = if (p.userId == d.s.userId) d.me else d.others.firstOrNull { it.id == p.userId }
                    NeoCard {
                        Text((who?.name ?: "Someone") + (who?.handle?.takeIf { it.isNotBlank() }?.let { "  @$it" } ?: ""), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(p.body, Modifier.padding(top = 4.dp))
                        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(p.at.take(10), fontSize = 11.sp, color = s.onSurface.copy(alpha = .5f), modifier = Modifier.weight(1f))
                            if (p.userId == d.s.userId) Text("Delete", Modifier.clickable { act { withContext(Dispatchers.IO) { SocialAuth.api().deletePost(d.s, p.id) }; null } }, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = s.error)
                        }
                    }
                }
            } else {
                val ids = if (tab == 1) d.followers else d.following
                val list = d.others.filter { it.id in ids }
                if (list.isEmpty()) Text(if (tab == 1) "Nobody follows you yet. They follow you by scanning your QR." else "You're not following anyone yet. Scan a friend's QR.", fontSize = 13.sp, color = s.onSurface.copy(alpha = .6f))
                list.forEach { p ->
                    NeoCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            UserAvatar(ProfileData(p.name, p.handle, "", p.seed, p.mode, p.preset, 0L, p.frame, "none"), size = 48.dp)
                            Column(Modifier.weight(1f)) { Text(p.name, fontWeight = FontWeight.Bold); Text("@${p.handle} · Lv ${p.level}" + if (p.id in d.following && p.id in d.followers) " · friends" else "", fontSize = 12.sp, color = s.onSurface.copy(alpha = .6f)) }
                            if (p.id in d.following) Text("Unfollow", Modifier.clickable { act { withContext(Dispatchers.IO) { SocialAuth.api().unfollow(d.s, p.id) }; null } }, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = s.error)
                        }
                    }
                }
            }
        }

        Text("SAVED FRIENDS · ${friends.size}", fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp, color = s.onSurface.copy(alpha = .5f))
        if (friends.isEmpty()) Text("No friends yet. Scan someone's QR and they show up here.", fontSize = 13.sp, color = s.onSurface.copy(alpha = .6f))
        friends.forEach { f ->
            NeoCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    UserAvatar(ProfileData(f.string("name"), f.string("handle"), "", f.double("seed").toLong(), f.string("mode", "seed"), f.double("preset").toInt(), 0L, f.string("frame", "none"), "none"), size = 48.dp)
                    Column(Modifier.weight(1f)) {
                        Text(f.string("name"), fontWeight = FontWeight.Bold)
                        Text((if (f.string("handle").isNotBlank()) "@${f.string("handle")} · " else "") + "Lv ${f.double("level").toInt()}", fontSize = 12.sp, color = s.onSurface.copy(alpha = .6f))
                    }
                    Text("Remove", Modifier.clickable { remove(f.string("id")) }, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = s.error)
                }
            }
        }
        Text(if (online != null) "Followers, posts and your public card live on the FinCip server. Only people connected to you can see your profile. Saved friends stay on this phone." else "Saved friends stay on this phone. Nothing is uploaded.", fontSize = 11.sp, color = s.onSurface.copy(alpha = .45f))
    }
}

private fun JsonObject.saveStyle(st: QrStyle) { val so = getAsJsonObject("social") ?: JsonObject().also { add("social", it) }; so.add("qr", st.toJson()) }

@Composable private fun Stat(label: String, value: String) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(value, fontWeight = FontWeight.Black, fontSize = 24.sp); Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
}

@Composable private fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme
    Text(text, Modifier.clip(RoundedCornerShape(50)).background(if (on) s.primary else s.surfaceVariant).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp), color = if (on) s.onPrimary else s.onSurface, fontWeight = FontWeight.Bold, fontSize = 13.sp)
}

/** Friends count on the profile; tap to open Friends & QR. */
@Composable
fun SocialStatsRow(workspace: JsonObject, onClick: () -> Unit) {
    val n = workspace.objectOrEmpty("social").arrayOrEmpty("friends").size()
    NeoCard(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat("Friends", n.toString())
        }
        if (n == 0) Text("Tap to add friends with a QR code", Modifier.padding(top = 6.dp).fillMaxWidth(), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .55f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
