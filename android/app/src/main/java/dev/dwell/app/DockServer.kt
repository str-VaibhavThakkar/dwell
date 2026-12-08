package dev.dwell.app

import android.content.Context
import fi.iki.elonen.NanoHTTPD
import org.json.JSONArray
import org.json.JSONObject

class DockServer(private val ctx: Context, private val store: Store) : NanoHTTPD(PORT) {
    companion object {
        const val PORT = 8000
        private const val MAX_BODY = 64 * 1024L
    }

    @Volatile private var pcStats: JSONObject? = null
    @Volatile private var pcSeen = 0L

    private fun json(o: Any, status: Response.Status = Response.Status.OK): Response {
        val res = newFixedLengthResponse(status, "application/json", o.toString())
        res.addHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0")
        res.addHeader("Pragma", "no-cache")
        res.addHeader("Expires", "0")
        return res
    }
    private fun err(code: Response.Status, msg: String) = json(JSONObject().put("error", msg), code)

    private fun authed(s: IHTTPSession): Boolean {
        if (isLocal(s)) return true
        val t = s.headers["x-token"] ?: s.parameters["token"]?.firstOrNull()
        return Security.tokenMatches(t, store.token)
    }

    private fun isLocal(s: IHTTPSession): Boolean {
        val ip = s.remoteIpAddress ?: ""
        return ip == "127.0.0.1" || ip == "::1" || ip.endsWith(":127.0.0.1")
    }

    private fun body(s: IHTTPSession): JSONObject {
        val len = s.headers["content-length"]?.toLongOrNull() ?: 0L
        if (len > MAX_BODY) throw IllegalArgumentException("body too large")
        val m = HashMap<String, String>(); s.parseBody(m)
        return m["postData"]?.takeIf { it.isNotBlank() }?.let { JSONObject(it) } ?: JSONObject()
    }

    private fun asset(path: String): Response {
        val clean = path.trim('/').ifEmpty { "dock" }.let { if (!it.contains('.')) "$it/index.html" else it }
        if (clean.contains("..")) return err(Response.Status.FORBIDDEN, "no")
        val mime = when (clean.substringAfterLast('.')) {
            "html" -> "text/html"; "js" -> "application/javascript"; "css" -> "text/css"
            "svg" -> "image/svg+xml"; "png" -> "image/png"; "jpg", "jpeg" -> "image/jpeg"
            "woff2" -> "font/woff2"; "mp3" -> "audio/mpeg"
            "ogg" -> "audio/ogg"; "wav" -> "audio/wav"; else -> "application/octet-stream"
        }
        val res = try { newChunkedResponse(Response.Status.OK, mime, ctx.assets.open("web/$clean")) }
        catch (e: Exception) { err(Response.Status.NOT_FOUND, "not found") }
        if (clean.endsWith(".html") || clean.endsWith(".js") || clean.endsWith(".css")) {
            res.addHeader("Cache-Control", "no-cache, must-revalidate")
        }
        return res
    }

    override fun serve(s: IHTTPSession): Response = try { route(s) }
    catch (e: org.json.JSONException) { err(Response.Status.BAD_REQUEST, "invalid json") }
    catch (e: IllegalArgumentException) { err(Response.Status.BAD_REQUEST, e.message ?: "bad request") }
    catch (e: Exception) {
        AppLogger.w("DockServer", "Unhandled error on ${s.uri}: ${e.message}")
        err(Response.Status.INTERNAL_ERROR, "internal error")
    }

    private fun route(s: IHTTPSession): Response {
        val uri = s.uri; val post = s.method == Method.POST

        // Public unauthenticated LAN discovery endpoint
        if (uri == "/discover" || uri == "/api/discover") {
            return json(JSONObject()
                .put("device", DeviceProfile.MODEL)
                .put("codename", DeviceProfile.CODENAME)
                .put("manufacturer", DeviceProfile.MANUFACTURER)
                .put("ip", getLocalIpAddress())
                .put("port", PORT)
                // Token only for on-device callers (the dock WebView). LAN clients must be given it out-of-band.
                .put("token", if (isLocal(s)) store.token else JSONObject.NULL)
                .put("version", "2.0.0-headless"))
        }

        if (!uri.startsWith("/api/")) return asset(uri)   // static UI is public; it holds no data
        if (!Security.isAllowedHost(s.headers["host"])) return err(Response.Status.FORBIDDEN, "bad host")
        if (!authed(s)) return err(Response.Status.UNAUTHORIZED, "bad token")

        return when {
            uri == "/api/state" -> json(JSONObject()
                .put("device", DeviceProfile.MODEL)
                .put("codename", DeviceProfile.CODENAME)
                .put("manufacturer", DeviceProfile.MANUFACTURER)
                .put("battery", Battery.snapshot())
                .put("tasks", store.tasks())
                .put("timer", store.timer())
                .put("alarms", store.alarms())
                .put("isAlarmRinging", AlarmEngine.isRinging)
                .put("ringingAlarm", AlarmEngine.currentRingingAlarm ?: JSONObject.NULL)
                .put("solar", AlarmEngine.getSolarSummary(ctx))
                .put("settings", store.settings())
                .put("proximityAvailable", DockService.instance?.proximityEngine?.isAvailable ?: false)
                .put("pc", if (System.currentTimeMillis() - pcSeen < 6000) pcStats else JSONObject.NULL)
                .put("token", if (isLocal(s)) store.token else JSONObject.NULL)
                .put("pairUrl", if (isLocal(s)) "http://${getLocalIpAddress()}:$PORT/control/?token=${store.token}" else JSONObject.NULL)
                .put("mirrorActive", MainActivity.isMirrorActive)
                .put("now", System.currentTimeMillis()))

            uri == "/api/pc" && post -> {
                val b = body(s)
                // Keep only small scalar fields so a client can't bloat /api/state.
                val clean = JSONObject()
                for (k in listOf("host", "cpu", "ram", "cpu_temp", "net_down", "net_up", "window")) {
                    val v = b.opt(k)
                    when (v) {
                        is Number, is Boolean -> clean.put(k, v)
                        is String -> clean.put(k, v.take(200))
                    }
                }
                pcStats = clean; pcSeen = System.currentTimeMillis()
                json(JSONObject().put("ok", true))
            }

            uri == "/api/tasks" && post -> {
                val text = body(s).optString("text").trim()
                if (text.isEmpty() || text.length > 500) return err(Response.Status.BAD_REQUEST, "text must be 1-500 chars")
                store.addTask(text)
                json(store.tasks())
            }
            uri.startsWith("/api/tasks/") && post -> {
                val id = uri.removePrefix("/api/tasks/")
                val b = body(s)
                val delete = b.optBoolean("delete", false)
                val done = if (b.has("done")) b.getBoolean("done") else null
                store.patchTask(id, done, delete)
                json(store.tasks())
            }

            uri == "/api/timer" && post -> {
                val b = body(s); val now = System.currentTimeMillis()
                val t = when (b.optString("action")) {
                    "start" -> JSONObject().put("running", true).put("label", b.optString("label", "Focus").take(80))
                        .put("endsAt", now + b.optInt("minutes", 25).coerceIn(1, 24 * 60) * 60_000L)
                    else -> JSONObject().put("running", false)
                }
                store.setTimer(t); json(t)
            }

            uri == "/api/alarms" && post -> {
                val ab = body(s)
                Security.alarmError(ab)?.let { return err(Response.Status.BAD_REQUEST, it) }
                val al = store.addAlarm(ab)
                MainActivity.instance?.reloadWebAlarms()
                json(al)
            }

            uri == "/api/alarms/test" && post -> {
                val sound = body(s).optString("sound", "homecoming.mp3")
                if (!Security.isValidSoundName(sound)) return err(Response.Status.BAD_REQUEST, "invalid sound name")
                AlarmAudioPlayer.play(ctx, sound)
                json(JSONObject().put("playing", true).put("sound", sound))
            }

            (uri == "/api/alarms/stop" || uri == "/api/alarms/dismiss") && post -> {
                AlarmEngine.dismissAlarm(ctx)
                MainActivity.instance?.reloadWebAlarms()
                json(JSONObject().put("ok", true).put("playing", false).put("isRinging", false))
            }

            uri == "/api/alarms/sounds" -> json(JSONObject()
                .put("sounds", JSONArray(AlarmAudioPlayer.getAvailableSounds(ctx))))

            uri.startsWith("/api/alarms/") && post -> {
                val id = uri.removePrefix("/api/alarms/")
                val b = body(s)
                if (b.optBoolean("delete", false)) {
                    val ok = store.deleteAlarm(id)
                    MainActivity.instance?.reloadWebAlarms()
                    json(JSONObject().put("deleted", ok).put("id", id))
                } else {
                    Security.alarmError(b)?.let { return err(Response.Status.BAD_REQUEST, it) }
                    val updated = store.patchAlarm(id, b)
                    MainActivity.instance?.reloadWebAlarms()
                    if (updated != null) json(updated) else err(Response.Status.NOT_FOUND, "alarm not found")
                }
            }

            uri == "/api/settings" && post -> {
                val b = body(s)
                store.updateSettings(b)
                if (b.has("proximityGestures")) {
                    DockService.instance?.proximityEngine?.setEnabled(store.proximityGestures)
                }
                try {
                    Screen.setTimeout(store.timeoutSec)
                    HourlyWake.schedule(ctx)
                } catch (e: Exception) {
                    AppLogger.w("DockServer", "Failed applying screen timeout/hourly wake: ${e.message}")
                }
                MainActivity.instance?.reloadWebSettings()
                json(store.settings())
            }

            uri == "/api/screen/status" -> json(Screen.status(ctx).put("battery_temp", Battery.snapshot().opt("temp_c")))
            uri == "/api/screen/wake" && post -> json(JSONObject().put("wakefulness", Screen.wake()))
            uri == "/api/screen/sleep" && post -> json(JSONObject().put("wakefulness", Screen.sleep()))
            uri == "/api/calibration/enter" && post -> {
                MainActivity.instance?.runOnUiThread { MainActivity.instance?.onEnterCalibrationMode() }
                json(JSONObject().put("ok", true).put("calibration", true))
            }
            uri == "/api/calibration/exit" && post -> {
                MainActivity.instance?.runOnUiThread { MainActivity.instance?.calibrationController?.exitAndSave() }
                json(JSONObject().put("ok", true))
            }
            uri == "/api/screen/proximity" && post -> {
                val b = body(s)
                val enabled = if (b.has("enabled")) b.getBoolean("enabled") else true
                store.proximityGestures = enabled
                DockService.instance?.proximityEngine?.setEnabled(enabled)
                json(JSONObject().put("ok", true).put("proximity_gestures", enabled))
            }
            uri == "/api/screen/timeout" && post -> {
                val sec = body(s).optInt("timeout_seconds", 60).coerceIn(15, 3600)
                store.timeoutSec = sec
                try { Screen.setTimeout(sec) } catch (_: Exception) {}
                json(Screen.status(ctx))
            }
            uri == "/api/screen/rotate" && post -> {
                val b = body(s)
                if (b.optBoolean("auto", false) || b.optBoolean("auto_rotate", false)) {
                    Screen.setAutoRotate(true)
                } else if (b.has("orientation")) {
                    Screen.setOrientation(b.getString("orientation"))
                }
                json(Screen.status(ctx))
            }

            uri == "/api/screen/snapshot" -> {
                if (MainActivity.isMirrorActive) {
                    val svg = """<svg xmlns="http://www.w3.org/2000/svg" width="720" height="340" viewBox="0 0 720 340"><rect width="720" height="340" fill="#000000"/><circle cx="360" cy="115" r="30" fill="#141A22" stroke="#CBB79F" stroke-width="2"/><text x="360" y="125" font-family="sans-serif" font-size="22" text-anchor="middle" fill="#CBB79F">📷</text><text x="360" y="180" font-family="monospace" font-size="14" fill="#CBB79F" font-weight="bold" text-anchor="middle" letter-spacing="2">CAMERA IS TURNED ON</text><text x="360" y="210" font-family="sans-serif" font-size="12" fill="#888888" text-anchor="middle">Mirror mode active · Live stream paused to conserve bandwidth</text></svg>""".trimIndent()
                    val res = newFixedLengthResponse(Response.Status.OK, "image/svg+xml", svg)
                    res.addHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0")
                    res.addHeader("Pragma", "no-cache")
                    return res
                }
                val tmpFile = java.io.File(ctx.cacheDir, "screen_snap.png")
                Root.sh("screencap -p ${tmpFile.absolutePath}", 4)
                if (tmpFile.exists() && tmpFile.length() > 0) {
                    try {
                        val bytes = tmpFile.readBytes()
                        val res = newFixedLengthResponse(Response.Status.OK, "image/png", java.io.ByteArrayInputStream(bytes), bytes.size.toLong())
                        res.addHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0")
                        res.addHeader("Pragma", "no-cache")
                        res.addHeader("Expires", "0")
                        res
                    } catch (e: Exception) {
                        err(Response.Status.INTERNAL_ERROR, "failed reading snapshot: ${e.message}")
                    }
                } else {
                    err(Response.Status.INTERNAL_ERROR, "failed to capture snapshot")
                }
            }

            uri == "/api/system/adb-auth" && post -> {
                val b = body(s)
                val key = b.optString("key", "").trim()
                if (key.isBlank()) return err(Response.Status.BAD_REQUEST, "key required")
                // Exactly one well-formed key line; otherwise a caller could append arbitrary lines.
                if (!Security.isValidAdbKey(key)) return err(Response.Status.BAD_REQUEST, "invalid adb public key")
                val tmpKey = java.io.File(ctx.cacheDir, "temp_adb.pub")
                tmpKey.writeText(key + "\n")
                Root.sh("cat ${tmpKey.absolutePath} >> /data/misc/adb/adb_keys")
                Root.sh("chown 1000:2000 /data/misc/adb/adb_keys")
                Root.sh("chmod 0640 /data/misc/adb/adb_keys")
                Root.sh("chcon u:object_r:adb_keys_file:s0 /data/misc/adb/adb_keys")
                tmpKey.delete()
                json(JSONObject().put("ok", true).put("message", "ADB key authorized"))
            }

            uri == "/api/system/time-sync" && post -> {
                val b = body(s)
                val clientTs = b.optLong("timestamp", 0L)
                if (clientTs >= TimeSyncEngine.MIN_VALID_TIMESTAMP_MS) {
                    val ok = TimeSyncEngine.setSystemTime(clientTs)
                    MainActivity.instance?.reloadWebTime()
                    json(JSONObject().put("ok", ok).put("now", System.currentTimeMillis()).put("source", "client"))
                } else {
                    TimeSyncEngine.syncNetworkTimeAsync { _, _ ->
                        MainActivity.instance?.reloadWebTime()
                    }
                    json(JSONObject().put("ok", true).put("message", "Network time sync triggered").put("now", System.currentTimeMillis()))
                }
            }

            uri == "/api/system/logs" -> {
                val limit = (s.parameters["limit"]?.firstOrNull()?.toIntOrNull() ?: 500).coerceIn(1, 2000)
                val format = s.parameters["format"]?.firstOrNull() ?: "json"
                if (format == "text") {
                    val res = newFixedLengthResponse(Response.Status.OK, "text/plain; charset=utf-8", AppLogger.getLogsAsText(limit))
                    res.addHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0")
                    res.addHeader("Pragma", "no-cache")
                    res
                } else {
                    val entries = AppLogger.getLogs(limit)
                    json(JSONObject()
                        .put("count", entries.size)
                        .put("logs", JSONArray(entries)))
                }
            }

            uri == "/api/system/logs/clear" && post -> {
                AppLogger.clear()
                json(JSONObject().put("ok", true).put("message", "Logs cleared"))
            }

            uri == "/api/system/launchers" -> {
                json(LauncherManager.getSummary(ctx))
            }

            uri == "/api/system/launchers/set-default" && post -> {
                val b = body(s)
                val pkg = b.optString("package", ctx.packageName)
                val act = b.optString("activity", MainActivity::class.java.name)
                if (!Security.isValidPackage(pkg) || !Security.isValidActivity(act))
                    return err(Response.Status.BAD_REQUEST, "invalid package/activity")
                val ok = LauncherManager.setAsDefault(pkg, act)
                LauncherManager.launchActivity(ctx, pkg, act)
                Screen.wake()
                json(JSONObject().put("ok", ok).put("package", pkg).put("activity", act))
            }

            uri == "/api/system/launchers/restore-stock" && post -> {
                val ok = LauncherManager.restoreStockLauncher(ctx)
                json(JSONObject().put("ok", ok).put("message", "Stock launcher restored"))
            }

            uri == "/api/system/launchers/open" && post -> {
                val b = body(s)
                val pkg = b.optString("package")
                val act = b.optString("activity")
                if (!Security.isValidPackage(pkg) || !Security.isValidActivity(act))
                    return err(Response.Status.BAD_REQUEST, "invalid package/activity")
                val ok = if (pkg.isNotBlank() && act.isNotBlank()) {
                    LauncherManager.launchActivity(ctx, pkg, act)
                } else false
                json(JSONObject().put("ok", ok))
            }

            uri == "/api/system/launchers/settings" && post -> {
                val ok = LauncherManager.openSystemHomeSettings(ctx)
                json(JSONObject().put("ok", ok))
            }

            else -> err(Response.Status.NOT_FOUND, "no route")
        }
    }

    private var nsdManager: android.net.nsd.NsdManager? = null
    private var registrationListener: android.net.nsd.NsdManager.RegistrationListener? = null

    fun registerMdns() {
        try {
            nsdManager = ctx.getSystemService(Context.NSD_SERVICE) as? android.net.nsd.NsdManager ?: return
            val serviceInfo = android.net.nsd.NsdServiceInfo().apply {
                serviceName = "Thing Dock (${DeviceProfile.MODEL})"
                serviceType = "_thingdock._tcp."
                port = PORT
                setAttribute("version", "2.0.0")
            }
            registrationListener = object : android.net.nsd.NsdManager.RegistrationListener {
                override fun onServiceRegistered(serviceInfo: android.net.nsd.NsdServiceInfo?) {
                    android.util.Log.i("DockServer", "mDNS registered: ${serviceInfo?.serviceName}")
                }
                override fun onRegistrationFailed(serviceInfo: android.net.nsd.NsdServiceInfo?, errorCode: Int) {
                    android.util.Log.w("DockServer", "mDNS registration failed: $errorCode")
                }
                override fun onServiceUnregistered(serviceInfo: android.net.nsd.NsdServiceInfo?) {}
                override fun onUnregistrationFailed(serviceInfo: android.net.nsd.NsdServiceInfo?, errorCode: Int) {}
            }
            nsdManager?.registerService(serviceInfo, android.net.nsd.NsdManager.PROTOCOL_DNS_SD, registrationListener)
        } catch (e: Exception) {
            android.util.Log.w("DockServer", "mDNS registration exception: ${e.message}")
        }
    }

    fun unregisterMdns() {
        try {
            registrationListener?.let { nsdManager?.unregisterService(it) }
        } catch (_: Exception) {}
        registrationListener = null
        nsdManager = null
    }

    fun getLocalIpAddress(): String {
        try {
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (iface.isLoopback || !iface.isUp) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr is java.net.Inet4Address) {
                        return addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
        } catch (_: Exception) {}
        return "127.0.0.1"
    }
}
