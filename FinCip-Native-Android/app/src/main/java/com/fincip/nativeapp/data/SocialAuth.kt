package com.fincip.nativeapp.data

import android.content.Context
import com.fincip.nativeapp.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Silent sign-in for the social features. The first time, the app creates an anonymous Supabase account on its own
 * and keeps the tokens in private storage, so people never type a URL, key or password.
 * Limit: an anonymous account lives on this install. Uninstalling or clearing data starts a new social identity.
 */
object SocialAuth {
    private fun prefs(c: Context) = c.getSharedPreferences("fincip_social_auth", Context.MODE_PRIVATE)
    val configured get() = BuildConfig.SOCIAL_URL.startsWith("https://") && BuildConfig.SOCIAL_ANON_KEY.isNotBlank()
    fun api() = SupabaseApi(BuildConfig.SOCIAL_URL, BuildConfig.SOCIAL_ANON_KEY)

    /** A usable session, or throws with a readable reason. Tokens are refreshed when stale (JWT lasts about an hour). */
    suspend fun session(c: Context): SupabaseApi.Session = withContext(Dispatchers.IO) {
        check(configured) { "Online friends aren't set up in this build." }
        val p = prefs(c)
        val api = api()
        val id = p.getString("id", null); val acc = p.getString("acc", null); val ref = p.getString("ref", null)
        val at = p.getLong("at", 0L)
        if (id != null && acc != null && System.currentTimeMillis() - at < 40 * 60_000L) return@withContext SupabaseApi.Session(id, acc, ref)
        val s = when {
            ref != null -> try { api.refresh(ref) } catch (e: IllegalStateException) {
                // the server answered and said the token is dead: only then start a new identity. Network errors just fail.
                if ((e.message ?: "").contains("(4")) api.signUpAnonymous() else throw e
            }
            else -> api.signUpAnonymous()
        }
        p.edit().putString("id", s.userId).putString("acc", s.accessToken).putString("ref", s.refreshToken).putLong("at", System.currentTimeMillis()).apply()
        s
    }
}
