package jp.ac.memorymart2.ui

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import java.io.File
import jp.ac.memorymart2.R
import jp.ac.memorymart2.data.Voice
import jp.ac.memorymart2.ui.theme.*
import kotlinx.coroutines.delay

@Composable
private fun clock(ms: Int) = stringResource(R.string.clock,ms / 60000,ms / 1000 % 60)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerCard(source: String, duration: Int) {
    val context = LocalContext.current
    var player by remember(source) { mutableStateOf<ExoPlayer?>(null) }
    var position by remember(source) { mutableIntStateOf(0) }
    var playing by remember(source) { mutableStateOf(false) }
    var failed by remember(source) { mutableStateOf(false) }
    LifecycleResumeEffect(source) {
        onPauseOrDispose {
            player?.release()
            player = null
            playing = false
        }
    }
    LaunchedEffect(player) {
        val current = player ?: return@LaunchedEffect
        while (player === current) {
            if (current.playerError != null) {
                current.release()
                player = null
                playing = false
                failed = true
                break
            }
            if (current.playbackState == Player.STATE_ENDED) {
                playing = false
                current.seekTo(0)
                current.pause()
            }
            if (playing) position = current.currentPosition.toInt().coerceIn(0,duration)
            else if (current.currentPosition == 0L) position = 0
            delay(200)
        }
    }
    Row(Modifier.fillMaxWidth().background(Mist, ControlShape).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        FilledIconButton(onClick = {
            failed = false
            try {
                val current = player ?: ExoPlayer.Builder(context).build().also {
                    player = it
                    it.setMediaItem(MediaItem.fromUri(source))
                    it.prepare()
                    it.seekTo(position.toLong())
                }
                if (playing) current.pause() else current.play()
                playing = !playing
            } catch (_: Exception) {
                player?.release()
                player = null
                failed = true
                playing = false
            }
        }, modifier = Modifier.size(40.dp), shape = CircleShape) {
            val label = stringResource(if (playing) R.string.pause else R.string.play)
            Canvas(Modifier.size(20.dp).semantics { contentDescription = label }) {
                val u = size.width / 20
                if (playing) for (x in listOf(4,12)) drawRect(Paper, Offset(x*u,3*u), Size(4*u,14*u))
                else drawPath(Path().apply {
                    moveTo(5*u,2*u)
                    lineTo(17*u,10*u)
                    lineTo(5*u,18*u)
                    close()
                }, Paper)
            }
        }
        Slider(position.toFloat(),{ position = it.toInt(); player?.seekTo(position.toLong()) },
            Modifier.weight(1f).padding(horizontal = 8.dp),valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
            track = { SliderDefaults.Track(it, Modifier.height(3.dp)) })
        Text(clock(duration-position),Modifier.padding(6.dp),fontFamily = FontFamily.Monospace)
    }
    if (failed) Feedback(R.string.audio_error)
}

private class Recorder(private val context: Context, private val limit: Int) {
    private var device: MediaRecorder? = null
    private var start = 0L
    private var file: File? = null
    val elapsed get() = (SystemClock.elapsedRealtime()-start).coerceIn(0,limit*1000L).toInt()

    @Suppress("DEPRECATION")
    fun begin() {
        val dir = context.cacheDir.resolve("voice").apply { mkdirs() }
        file = File.createTempFile("memo",".m4a",dir)
        val mic = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        device = mic
        mic.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioChannels(1)
            setAudioEncodingBitRate(32000)
            setAudioSamplingRate(44100)
            setOutputFile(file!!.absolutePath)
            setMaxDuration(limit*1000)
            prepare()
            start()
        }
        start = SystemClock.elapsedRealtime()
    }

    fun finish(): Voice? {
        val mic = device ?: return null
        device = null
        val ms = elapsed
        try {
            runCatching { mic.stop() }.getOrElse {
                if (ms < limit*1000) return null
            }
            return file?.takeIf { ms >= 1000 && it.length() > 0 }?.let { Voice(it,ms) }
        } finally {
            runCatching { mic.release() }
        }
    }
}

@Composable
fun VoiceInput(limit: Int, voice: Voice?, recording: Boolean, update: (Voice?,Boolean) -> Unit) {
    val context = LocalContext.current
    val mic = remember { Recorder(context,limit) }
    var elapsed by remember { mutableIntStateOf(0) }
    var denied by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val latest by rememberUpdatedState(recording)
    fun stop() {
        val recorded = mic.finish()
        update(recorded,false)
        failed = recorded == null
    }
    fun begin() {
        denied = false
        failed = false
        try {
            mic.begin()
            voice?.file?.delete()
            elapsed = 0
            update(null,true)
        } catch (_: Exception) {
            mic.finish()
            failed = true
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) begin() else denied = true
    }
    LifecycleResumeEffect(mic) {
        onPauseOrDispose {
            if (latest) stop() else mic.finish()
        }
    }
    LaunchedEffect(recording) {
        if (recording) {
            while (mic.elapsed < limit*1000) {
                elapsed = mic.elapsed
                delay(60)
            }
            stop()
        }
    }
    Text(stringResource(R.string.voice_title,limit),fontWeight = FontWeight.Bold)
    if (voice != null) PlayerCard(Uri.fromFile(voice.file).toString(),voice.ms)
    Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (recording) {
            CircularProgressIndicator(progress = { elapsed/(limit*1000f) },color = PrimaryBright, strokeWidth = 3.dp)
            Text(clock(elapsed))
            SecondaryButton({ stop() }) { Text(stringResource(R.string.stop),color = Alert) }
        } else {
            Button(onClick = {
                if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                    begin() else permission.launch(Manifest.permission.RECORD_AUDIO)
            }, modifier = Modifier.size(56.dp), shape = CircleShape, contentPadding = PaddingValues(0.dp), elevation = null) {
                Text(stringResource(if (voice == null) R.string.record else R.string.again), style = TagStyle)
            }
            if (voice != null) SecondaryButton({ voice.file.delete(); update(null,false) }) {
                Text(stringResource(R.string.delete), color = Alert)
            }
        }
    }
    if (denied) {
        Text(stringResource(R.string.voice_perm))
        SecondaryButton({ context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"))) }) { Text(stringResource(R.string.settings)) }
    }
    if (failed) Feedback(R.string.record_error)
}
