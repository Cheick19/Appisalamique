package app.rafiq.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import app.rafiq.data.Quran
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import java.io.File
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.log10

/** [exact] : repères relevés et contrôlés à l'avance ; sinon calculés par le téléphone, donc approchés. */
class Timings(val verses: List<LongRange>, val exact: Boolean) {
    /** Verset récité à cet instant, 0 pendant l'ouverture. */
    fun verseAt(ms: Long) = verses.indexOfLast { it.first <= ms + 40 } + 1
}

/** Repères des versets dans les récitations téléchargées. L'analyse se fait une fois, puis reste sur le téléphone. */
class VerseTimings(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val running = mutableMapOf<String, Deferred<Timings?>>()
    private val folder get() = File(context.filesDir, "reperes")

    suspend fun of(quran: Quran, surah: Int, audio: AudioState.Ready): Timings? {
        quran.clips(surah)?.takeIf { audio.bundled }?.let { return Timings(it, exact = true) }
        val path = Uri.parse(audio.uri).path ?: return null
        val size = File(path).length()
        if (size == 0L) return null
        val key = "$surah-$size"
        // Quitter l'écran n'arrête pas l'analyse : elle servira au retour.
        val job = synchronized(running) {
            running.getOrPut(key) { scope.async { runCatching { read(key) ?: compute(quran, surah, path)?.also { write(surah, key, it) } }.onFailure { Log.w("VerseTimings", "Analyse impossible", it) }.getOrNull() } }
        }
        return job.await()
    }

    private fun read(key: String): Timings? = File(folder, key).takeIf { it.exists() }?.readLines()
        ?.map { line -> line.split(' ').let { it[0].toLong()..it[1].toLong() } }?.let { Timings(it, exact = false) }

    private fun write(surah: Int, key: String, timings: Timings) {
        folder.mkdirs()
        folder.listFiles { f -> f.name.startsWith("$surah-") }?.forEach { it.delete() }
        val draft = File(folder, "$key.tmp")
        draft.writeText(timings.verses.joinToString("\n") { "${it.first} ${it.last}" })
        draft.renameTo(File(folder, key))
    }

    private suspend fun compute(quran: Quran, surah: Int, path: String): Timings? {
        val verses = quran.verses(surah)
        val levels = levels(path)
        return VerseAligner.align(levels, verses.list, verses.basmala ?: quran.verses(1).list.first(), mayStart = verses.basmala == null)
            ?.let { Timings(it, exact = false) }
    }

    /** Volume de l'enregistrement, fenêtre par fenêtre. Le son est décodé au fil de l'eau, jamais gardé en entier. */
    private suspend fun levels(path: String): FloatArray {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(path)
            val index = (0 until extractor.trackCount).first {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")
            }
            extractor.selectTrack(index)
            val format = extractor.getTrackFormat(index)
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(format, null, null, 0)
            codec.start()
            val meter = LevelMeter()
            meter.format(format.getInteger(MediaFormat.KEY_SAMPLE_RATE), format.getInteger(MediaFormat.KEY_CHANNEL_COUNT))
            val info = MediaCodec.BufferInfo()
            var sent = false
            while (true) {
                coroutineContext.ensureActive()
                if (!sent) {
                    val slot = codec.dequeueInputBuffer(5_000)
                    if (slot >= 0) {
                        val read = extractor.readSampleData(codec.getInputBuffer(slot)!!, 0)
                        if (read < 0) {
                            codec.queueInputBuffer(slot, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sent = true
                        } else {
                            codec.queueInputBuffer(slot, 0, read, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val out = codec.dequeueOutputBuffer(info, 5_000)
                if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f = codec.outputFormat
                    check(!f.containsKey(MediaFormat.KEY_PCM_ENCODING) || f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_16BIT)
                    meter.format(f.getInteger(MediaFormat.KEY_SAMPLE_RATE), f.getInteger(MediaFormat.KEY_CHANNEL_COUNT))
                } else if (out >= 0) {
                    val buffer = codec.getOutputBuffer(out)!!.order(ByteOrder.nativeOrder())
                    buffer.position(info.offset).limit(info.offset + info.size)
                    val samples = ShortArray(info.size / 2).also { buffer.asShortBuffer().get(it) }
                    codec.releaseOutputBuffer(out, false)
                    meter.add(samples)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return meter.levels()
                }
            }
        } finally {
            runCatching { codec?.release() }
            extractor.release()
        }
    }
}

/** Mesure le volume du premier canal par fenêtres de [VerseAligner.WINDOW] ms. */
internal class LevelMeter {
    private var values = FloatArray(4096)
    private var size = 0
    private var channels = 1
    private var rate = 48_000
    private var sum = 0.0
    private var count = 0
    private var seen = 0L

    fun format(rate: Int, channels: Int) { this.rate = rate; this.channels = channels }

    fun add(samples: ShortArray) {
        for (i in samples.indices step channels) {
            sum += samples[i].toDouble() * samples[i]
            count++
            seen++
            // La limite est calculée depuis le début : aucun décalage ne s'accumule sur deux heures.
            if (seen >= (size + 1L) * rate * VerseAligner.WINDOW / 1000) {
                if (size == values.size) values = values.copyOf(size * 2)
                values[size++] = (10 * log10(sum / count / (32768.0 * 32768) + 1e-10)).toFloat()
                sum = 0.0
                count = 0
            }
        }
    }

    fun levels() = values.copyOf(size)
}
