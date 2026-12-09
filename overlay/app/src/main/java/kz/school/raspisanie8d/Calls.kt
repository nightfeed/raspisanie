package kz.school.raspisanie8d

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import kotlin.coroutines.resume

/** Приёмник SDP: по умолчанию ничего не делает, переопределяем нужное. */
private open class SdpObs : SdpObserver {
    override fun onCreateSuccess(d: SessionDescription?) {}
    override fun onSetSuccess() {}
    override fun onCreateFailure(e: String?) {}
    override fun onSetFailure(e: String?) {}
}

/**
 * Голосовые звонки между телефонами класса (WebRTC).
 * Сервер только передаёт «записки» (SDP и ICE) — сам звук идёт напрямую между телефонами.
 *
 * state: "" — звонка нет · "out" — звоним · "in" — входящий · "connecting" — соединяем · "active" — разговор · "ended" — только что закончился.
 */
object Calls {
    var state by mutableStateOf("")
    var peerPid by mutableStateOf("")
    var peerNick by mutableStateOf("")
    var peerAva by mutableStateOf("")
    var muted by mutableStateOf(false)
    var speaker by mutableStateOf(false)
    var note by mutableStateOf("")
    var startedAt by mutableLongStateOf(0L)

    val busy: Boolean get() = state != "" && state != "ended"

    private var app: Context? = null
    private var callId = ""
    private var isCaller = false
    private var scope: CoroutineScope? = null
    private val ui = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var endToken = 0

    private var inited = false
    private var factory: PeerConnectionFactory? = null
    private var adm: JavaAudioDeviceModule? = null
    private var pc: PeerConnection? = null
    private var source: AudioSource? = null
    private var track: AudioTrack? = null
    private var remoteSet = false
    private val pendingRemote = ArrayList<IceCandidate>()
    private val pendingLocal = ArrayList<String>()
    private var remoteN = 0
    private var gotAnswer = false
    private var offerIn: String? = null
    private var connectAt = 0L
    private var lastId = ""

    private var tone: ToneGenerator? = null
    private var ring: Ringtone? = null
    private var savedMode = AudioManager.MODE_NORMAL
    private var savedSpeaker = false
    private var audioOn = false

    private var pendingMic: (() -> Unit)? = null

    /* ---------------- вход: позвонить / пришёл звонок ---------------- */

    /** Позвонить человеку. */
    @JvmStatic
    fun start(ctx: Context, pid: String, nick: String, ava: String) {
        if (pid.isEmpty()) return
        if (busy) { NativeHost.toast("Ты уже в звонке"); NativeHost.open(Ov.Call); return }
        withMic(ctx) {
            reset(ctx)
            isCaller = true; peerPid = pid; peerNick = nick; peerAva = ava
            state = "out"; note = "Звоним…"
            NativeHost.open(Ov.Call)
            CallService.start(ctx, nick)
            scope?.launch { guard { runCaller() } }
        }
    }

    /** Нам звонят (из пуша, из уведомления или из опроса). */
    @JvmStatic
    fun incoming(ctx: Context, id: String, pid: String, nick: String, ava: String) {
        if (id.isEmpty()) return
        Notifs.cancelCall(ctx)
        if (id == lastId || (callId == id && busy)) return
        if (busy) {
            // уже разговариваем — звонящему скажем «занято»
            val c = ctx.applicationContext
            ui.launch { api(c, "call/end", JSONObject().put("id", id).put("why", "busy")) }
            return
        }
        reset(ctx)
        isCaller = false; callId = id; peerPid = pid; peerNick = nick; peerAva = ava
        state = "in"; note = ""
        startRing(ctx)
        NativeHost.open(Ov.Call)
        scope?.launch { guard { pollLoop() } }
    }

    /** Ответить на входящий. */
    @JvmStatic
    fun accept(ctx: Context) {
        if (state != "in") return
        withMic(ctx) {
            if (state != "in") return@withMic
            stopRing()
            state = "connecting"; note = "Соединяем…"; connectAt = SystemClock.elapsedRealtime()
            CallService.start(ctx, peerNick)
            scope?.launch { guard { runCallee() } }
        }
    }

    /** Отклонить входящий или положить трубку. */
    @JvmStatic
    fun hangup() {
        if (!busy) return
        val c = app
        val id = callId
        if (c != null && id.isNotEmpty()) ui.launch { api(c, "call/end", JSONObject().put("id", id)) }
        val wasActive = state == "active"
        val dur = if (wasActive) SystemClock.elapsedRealtime() - startedAt else 0L
        finish(if (wasActive) "Звонок завершён · " + mmss(dur) else if (isCaller) "Звонок отменён" else "Отклонён")
    }

    fun toggleMute() { muted = !muted; try { track?.setEnabled(!muted) } catch (_: Throwable) {} }

    fun toggleSpeaker() {
        speaker = !speaker
        val a = app ?: return
        @Suppress("DEPRECATION")
        try { (a.getSystemService(Context.AUDIO_SERVICE) as AudioManager).isSpeakerphoneOn = speaker } catch (_: Throwable) {}
    }

    /** Ответ на запрос разрешения микрофона из MainActivity. */
    @JvmStatic
    fun onMic(ok: Boolean) {
        val p = pendingMic
        pendingMic = null
        if (ok) p?.invoke() else NativeHost.toast("Без микрофона звонить нельзя 🎤")
    }

    private fun withMic(ctx: Context, then: () -> Unit) {
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) { then(); return }
        val act = NativeHost.act
        if (act == null) { NativeHost.toast("Открой приложение и разреши микрофон"); return }
        pendingMic = then
        act.requestCallMic()
    }

    /* ---------------- звонящий и отвечающий ---------------- */

    private suspend fun runCaller() {
        val c = app ?: return
        val servers = loadIce(c)
        if (!buildPc(c, servers)) { fail("Не включился микрофон"); return }
        val offer = createSdp(true)
        if (offer == null || !setLocal(offer)) { fail("Не получилось начать звонок"); return }
        // запрос нельзя обрывать: если трубку положили, пока он шёл, звонок надо закрыть на сервере
        val r = withContext(NonCancellable) {
            val x = api(c, "call/start", JSONObject().put("pid", peerPid).put("sdp", offer.description))
            if (x.optBoolean("ok") && !busy) api(c, "call/end", JSONObject().put("id", x.optString("id")))
            x
        }
        if (!r.optBoolean("ok")) {
            val msg = if (r.optBoolean("busy")) "Занято" else r.optString("error", "Не получилось позвонить")
            if (state == "out") finish(msg)
            return
        }
        if (!busy) return
        callId = r.optString("id")
        for (s in pendingLocal) sendCand(s)
        pendingLocal.clear()
        if (!r.optBoolean("pushed")) note = "Звоним… (если приложение у него закрыто, он может не услышать)"
        startTone()
        pollLoop()
    }

    private suspend fun runCallee() {
        val c = app ?: return
        val offer = withTimeoutOrNull(10_000) { while (offerIn == null) delay(100); offerIn }
        if (offer == null) { fail("Звонок уже закончился"); return }
        val servers = loadIce(c)
        if (!buildPc(c, servers)) { fail("Не включился микрофон"); return }
        if (!setRemote(SessionDescription(SessionDescription.Type.OFFER, offer))) { fail("Не получилось ответить"); return }
        remoteSet = true
        drainRemote()
        val ans = createSdp(false)
        if (ans == null || !setLocal(ans)) { fail("Не получилось ответить"); return }
        val r = api(c, "call/answer", JSONObject().put("id", callId).put("sdp", ans.description))
        if (!r.optBoolean("ok")) { if (busy) finish(r.optString("error", "Звонок уже закончился")); return }
        for (s in pendingLocal) sendCand(s)
        pendingLocal.clear()
    }

    /** Опрос сервера: ответ, кандидаты и конец звонка. */
    private suspend fun pollLoop() {
        val c = app ?: return
        var bad = 0
        while (busy) {
            val q = "call/poll?id=$callId&n=$remoteN" + (if (isCaller && gotAnswer) "&a=1" else "") + (if (!isCaller && offerIn == null) "&o=1" else "")
            val r = api(c, q)
            if (!busy) return
            if (!r.optBoolean("ok")) {
                if (r.optString("st") == "end") { remoteEnded(r.optString("why")); return }
                bad++
                if (bad > 15) { fail("Нет связи с сервером"); return }
            } else {
                bad = 0
                if (r.optString("st") == "end") { remoteEnded(r.optString("why")); return }
                if (!isCaller && offerIn == null) { val o = r.optString("offer"); if (o.isNotEmpty()) offerIn = o }
                if (isCaller && !gotAnswer) {
                    val a = r.optString("answer")
                    if (a.isNotEmpty()) {
                        gotAnswer = true
                        stopTone()
                        state = "connecting"; note = "Соединяем…"; connectAt = SystemClock.elapsedRealtime()
                        if (!setRemote(SessionDescription(SessionDescription.Type.ANSWER, a))) { fail("Не получилось соединиться"); return }
                        remoteSet = true
                        drainRemote()
                    }
                }
                val cs = r.optJSONArray("cand")
                if (cs != null) for (i in 0 until cs.length()) {
                    try {
                        val j = JSONObject(cs.optString(i))
                        addRemote(IceCandidate(j.optString("m"), j.optInt("i"), j.optString("s")))
                    } catch (_: Exception) {}
                }
                remoteN = r.optInt("n", remoteN)
            }
            if (state == "connecting" && SystemClock.elapsedRealtime() - connectAt > 30_000) { fail("Не удалось соединиться"); return }
            delay(if (state == "active") 2000L else 900L)
        }
    }

    /* ---------------- WebRTC ---------------- */

    private suspend fun loadIce(c: Context): List<PeerConnection.IceServer> {
        val out = ArrayList<PeerConnection.IceServer>()
        val r = api(c, "call/ice")
        val a = r.optJSONArray("servers")
        if (a != null) for (i in 0 until a.length()) {
            val s = a.optJSONObject(i) ?: continue
            val u = s.opt("urls")
            val urls = ArrayList<String>()
            if (u is JSONArray) { for (k in 0 until u.length()) urls.add(u.optString(k)) } else if (u is String) urls.add(u)
            if (urls.isEmpty()) continue
            val b = PeerConnection.IceServer.builder(urls)
            if (s.has("username")) b.setUsername(s.optString("username"))
            if (s.has("credential")) b.setPassword(s.optString("credential"))
            out.add(b.createIceServer())
        }
        if (out.isEmpty()) out.add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())
        return out
    }

    private fun buildPc(c: Context, servers: List<PeerConnection.IceServer>): Boolean {
        return try {
            if (!inited) {
                PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(c).createInitializationOptions())
                inited = true
            }
            val m = JavaAudioDeviceModule.builder(c)
                .setUseHardwareAcousticEchoCanceler(true)
                .setUseHardwareNoiseSuppressor(true)
                .createAudioDeviceModule()
            adm = m
            val f = PeerConnectionFactory.builder().setAudioDeviceModule(m).createPeerConnectionFactory()
            factory = f
            val cfg = PeerConnection.RTCConfiguration(servers)
            cfg.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            cfg.continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            val p = f.createPeerConnection(cfg, observer) ?: return false
            pc = p
            val cons = MediaConstraints()
            for (k in listOf("googEchoCancellation", "googAutoGainControl", "googNoiseSuppression", "googHighpassFilter"))
                cons.optional.add(MediaConstraints.KeyValuePair(k, "true"))
            val src = f.createAudioSource(cons)
            source = src
            val t = f.createAudioTrack("a0", src)
            t.setEnabled(!muted)
            track = t
            p.addTrack(t, listOf("s0"))
            audioStart(c)
            true
        } catch (e: Throwable) {
            false
        }
    }

    private val observer = object : PeerConnection.Observer {
        override fun onSignalingChange(s: PeerConnection.SignalingState?) {}
        override fun onIceConnectionChange(s: PeerConnection.IceConnectionState?) { ui.launch { onIce(s) } }
        override fun onIceConnectionReceivingChange(b: Boolean) {}
        override fun onIceGatheringChange(s: PeerConnection.IceGatheringState?) {}
        override fun onIceCandidate(c: IceCandidate?) {
            if (c == null) return
            val j = JSONObject().put("m", c.sdpMid ?: "").put("i", c.sdpMLineIndex).put("s", c.sdp).toString()
            ui.launch { localCandidate(j) }
        }
        override fun onIceCandidatesRemoved(a: Array<out IceCandidate>?) {}
        override fun onAddStream(s: MediaStream?) {}
        override fun onRemoveStream(s: MediaStream?) {}
        override fun onDataChannel(d: DataChannel?) {}
        override fun onRenegotiationNeeded() {}
    }

    private fun onIce(s: PeerConnection.IceConnectionState?) {
        if (!busy) return
        when (s) {
            PeerConnection.IceConnectionState.CONNECTED, PeerConnection.IceConnectionState.COMPLETED -> {
                note = ""
                if (state != "active") { state = "active"; startedAt = SystemClock.elapsedRealtime(); stopTone(); stopRing() }
            }
            PeerConnection.IceConnectionState.DISCONNECTED -> if (state == "active") note = "Плохая связь…"
            PeerConnection.IceConnectionState.FAILED -> fail("Не удалось соединиться. Попробуй по Wi-Fi или позже")
            else -> {}
        }
    }

    private fun localCandidate(json: String) {
        if (callId.isEmpty() || (!isCaller && state == "in")) pendingLocal.add(json) else sendCand(json)
    }

    private fun sendCand(json: String) {
        val c = app ?: return
        val id = callId
        scope?.launch { api(c, "call/cand", JSONObject().put("id", id).put("c", json)) }
    }

    private fun addRemote(c: IceCandidate) {
        if (!remoteSet) { pendingRemote.add(c); return }
        try { pc?.addIceCandidate(c) } catch (_: Throwable) {}
    }

    private fun drainRemote() {
        for (c in pendingRemote) try { pc?.addIceCandidate(c) } catch (_: Throwable) {}
        pendingRemote.clear()
    }

    private suspend fun createSdp(offer: Boolean): SessionDescription? = suspendCancellableCoroutine { k ->
        val p = pc
        if (p == null) { k.resume(null); return@suspendCancellableCoroutine }
        val cons = MediaConstraints()
        cons.mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        cons.mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        val o = object : SdpObs() {
            override fun onCreateSuccess(d: SessionDescription?) { if (k.isActive) k.resume(d) }
            override fun onCreateFailure(e: String?) { if (k.isActive) k.resume(null) }
        }
        if (offer) p.createOffer(o, cons) else p.createAnswer(o, cons)
    }

    private suspend fun setLocal(d: SessionDescription): Boolean = suspendCancellableCoroutine { k ->
        val p = pc
        if (p == null) { k.resume(false); return@suspendCancellableCoroutine }
        p.setLocalDescription(object : SdpObs() {
            override fun onSetSuccess() { if (k.isActive) k.resume(true) }
            override fun onSetFailure(e: String?) { if (k.isActive) k.resume(false) }
        }, d)
    }

    private suspend fun setRemote(d: SessionDescription): Boolean = suspendCancellableCoroutine { k ->
        val p = pc
        if (p == null) { k.resume(false); return@suspendCancellableCoroutine }
        p.setRemoteDescription(object : SdpObs() {
            override fun onSetSuccess() { if (k.isActive) k.resume(true) }
            override fun onSetFailure(e: String?) { if (k.isActive) k.resume(false) }
        }, d)
    }

    /* ---------------- звук: режим «разговор», динамик, гудки ---------------- */

    private fun audioStart(c: Context) {
        try {
            val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            savedMode = am.mode
            @Suppress("DEPRECATION")
            savedSpeaker = am.isSpeakerphoneOn
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = speaker
            audioOn = true
        } catch (_: Throwable) {}
    }

    private fun audioStop(c: Context) {
        if (!audioOn) return
        audioOn = false
        try {
            val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = savedSpeaker
            am.mode = savedMode
        } catch (_: Throwable) {}
    }

    private fun startTone() {
        stopTone()
        try {
            val t = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70)
            t.startTone(ToneGenerator.TONE_SUP_RINGTONE)
            tone = t
        } catch (_: Throwable) {}
    }

    private fun stopTone() {
        try { tone?.stopTone(); tone?.release() } catch (_: Throwable) {}
        tone = null
    }

    @Suppress("DEPRECATION")
    private fun startRing(c: Context) {
        stopRing()
        try {
            val r = RingtoneManager.getRingtone(c, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
            if (Build.VERSION.SDK_INT >= 28) r.isLooping = true
            r.play()
            ring = r
        } catch (_: Throwable) {}
        try {
            val v = c.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 700), 0))
        } catch (_: Throwable) {}
    }

    private fun stopRing() {
        try { ring?.stop() } catch (_: Throwable) {}
        ring = null
        val c = app ?: return
        try { (c.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).cancel() } catch (_: Throwable) {}
    }

    /* ---------------- конец звонка ---------------- */

    private suspend fun guard(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            fail("Ошибка звонка")
        }
    }

    /** Звонок оборвался у нас — сообщаем серверу и закрываем. */
    private fun fail(msg: String) {
        if (!busy) return
        val c = app
        val id = callId
        if (c != null && id.isNotEmpty()) ui.launch { api(c, "call/end", JSONObject().put("id", id)) }
        finish(msg)
    }

    /** Закончил собеседник (или сервер). */
    private fun remoteEnded(why: String) {
        val wasActive = state == "active"
        val dur = if (wasActive) SystemClock.elapsedRealtime() - startedAt else 0L
        finish(
            when (why) {
                "missed" -> if (isCaller) "Не отвечает" else "Пропущенный звонок"
                "cancel" -> "Пропущенный звонок"
                "declined" -> "Звонок отклонён"
                "busy" -> "Занято"
                "lost" -> "Связь потеряна"
                else -> if (wasActive) "Звонок завершён · " + mmss(dur) else "Звонок завершён"
            }
        )
    }

    private fun finish(msg: String) {
        val c = app
        if (callId.isNotEmpty()) lastId = callId
        cleanup()
        state = "ended"; note = msg; muted = false; speaker = false
        if (c != null) { Notifs.cancelCall(c); CallService.stop(c) }
        val tok = ++endToken
        ui.launch {
            delay(1600)
            if (tok == endToken && state == "ended") {
                state = ""; note = ""
                NativeHost.close(Ov.Call)
            }
        }
    }

    private fun cleanup() {
        stopTone(); stopRing()
        scope?.cancel(); scope = null
        try { pc?.close() } catch (_: Throwable) {}
        try { pc?.dispose() } catch (_: Throwable) {}
        try { source?.dispose() } catch (_: Throwable) {}
        try { track?.dispose() } catch (_: Throwable) {}
        try { factory?.dispose() } catch (_: Throwable) {}
        try { adm?.release() } catch (_: Throwable) {}
        pc = null; source = null; track = null; factory = null; adm = null
        app?.let { audioStop(it) }
    }

    private fun reset(ctx: Context) {
        cleanup()
        app = ctx.applicationContext
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        callId = ""; isCaller = false; remoteSet = false; gotAnswer = false; remoteN = 0
        offerIn = null; connectAt = 0L
        pendingRemote.clear(); pendingLocal.clear()
        muted = false; speaker = false; note = ""; startedAt = 0L
        endToken++
    }
}
