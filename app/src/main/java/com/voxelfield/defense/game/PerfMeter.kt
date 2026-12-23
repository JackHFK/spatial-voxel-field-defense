package com.voxelfield.defense.game

/** SDK frame cadence and completed field updates are measured separately. */
class PerfMeter {
    data class Report(val frameHz: Float, val gameHz: Float, val frameP95: Float, val text: String)
    private val frames = FloatArray(2048)
    private val samples = FloatArray(2048)
    private val packs = FloatArray(2048)
    private val submits = FloatArray(2048)
    private val work = FloatArray(2048)
    private var frameCount = 0
    private var updateCount = 0
    private var start = 0L
    private var last = 0L
    private var phase = ""
    private var longFrames = 0
    var report = Report(0f, 0f, 0f, "")
        private set
    fun frame(active: Boolean, name: String): Report? {
        val now = java.lang.System.nanoTime()
        if (!active) { start = 0; last = 0; frameCount = 0; updateCount = 0; return null }
        if (start == 0L || phase != name) {
            start = now; last = now; frameCount = 0; updateCount = 0; longFrames = 0; phase = name
            return null
        }
        val dt = (now - last) / 1e6f; last = now
        if (frameCount < frames.size) frames[frameCount++] = dt
        if (dt > 50f) longFrames++
        val elapsed = (now - start) / 1e9f
        if (elapsed < 5f) return null
        val fps = frameCount / elapsed; val hz = updateCount / elapsed
        val p95 = percentile(frames, frameCount)
        report = Report(fps, hz, p95,
            "phase=$phase seconds=$elapsed frames=$frameCount updates=$updateCount frameHz=$fps gameHz=$hz frameP95Ms=$p95 longFrames=$longFrames sampleP95Ms=${percentile(samples, updateCount)} packP95Ms=${percentile(packs, updateCount)} submitP95Ms=${percentile(submits, updateCount)} workP95Ms=${percentile(work, updateCount)}")
        start = now; frameCount = 0; updateCount = 0; longFrames = 0
        return report
    }
    fun commit(sample: Float, pack: Float, submit: Float) {
        if (start == 0L || updateCount >= samples.size) return
        samples[updateCount] = sample; packs[updateCount] = pack; submits[updateCount] = submit
        work[updateCount] = sample + pack + submit
        updateCount++
    }
    private fun percentile(data: FloatArray, count: Int): Float {
        if (count == 0) return 0f
        val sorted = data.copyOf(count); sorted.sort()
        return sorted[(count * .95f).toInt().coerceAtMost(count - 1)]
    }
}
