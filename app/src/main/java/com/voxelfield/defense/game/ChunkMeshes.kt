package com.voxelfield.defense.game

import android.util.Log
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** Fixed topology; packed position+RGBA stream changes while normals stay on the GPU. */
class ChunkMeshes(private val root: Entity) {
    data class Upload(
        val group: Int, val capacity: Int, val words: IntArray,
    ) { var preparedMesh: MeshResource? = null }
    private class Store(ground: Boolean) {
        val wordStride = if (ground) 16 else 32
        var capacity = if (ground) Grid.W * Grid.D else 16384
        var words = IntArray(capacity * wordStride)
        var sizes = FloatArray(capacity)
        val slots = IntArray(if (ground) Grid.W * Grid.D else Grid.SIZE) { -1 }
        val free = IntBag()
        var nextSlot = 0
        var active = 0
        fun grow() {
            if (nextSlot <= capacity) return
            capacity = (nextSlot + 4095) / 4096 * 4096
            words = words.copyOf(capacity * wordStride)
            sizes = sizes.copyOf(capacity)
        }
    }
    // Logical dirty blocks remain in Field; rendering batches share capacity
    // across the board instead of drawing 91 mostly empty dynamic resources.
    private val stores = arrayOfNulls<Store>(2)
    private val changes = arrayOfNulls<IntBag>(2)
    private val meshes = arrayOfNulls<MeshResource>(2)
    private val entities = arrayOfNulls<Entity>(2)
    private val capacities = IntArray(2)
    private val visible = BooleanArray(2)
    private val pending = arrayOfNulls<Upload>(2)
    private val rejectedAttempts = IntArray(2)
    private val generations = IntArray(2)
    private val sceneId = java.lang.System.nanoTime()
    private val normalCache = HashMap<Int, FloatArray>()
    private val indexCache = HashMap<Int, IntArray>()
    private var warmed = false
    private val littleEndian = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN
    private val material = PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
        setBaseColor(Color4.WHITE); setRoughness(.88f); setMetallic(.04f); toGlobal()
    }
    var uploadedBytes = 0
        private set
    var uploadedBlocks = 0
        private set
    val submittedAll get() = pending.all { it == null }
    val renderedActive get() = stores.sumOf { it?.active ?: 0 }
    val renderedCapacity get() = stores.sumOf { it?.capacity ?: 0 }

    fun prepare(changed: IntBag, state: FloatArray, checkCancellation: () -> Unit): List<Upload> {
        changes.forEach { it?.clear() }
        for (i in 0 until changed.size) {
            val id = changed[i]
            val y = id / Grid.W % Grid.H
            val group = if (y == 0) 0 else 1
            val list = changes[group] ?: IntBag().also { changes[group] = it }
            list.add(id)
        }
        val uploads = ArrayList<Upload>()
        for (group in changes.indices) {
            val list = changes[group] ?: continue
            if (list.size == 0) continue
            val store = stores[group] ?: Store(group % 2 == 0).also { stores[group] = it }
            var dirty = false
            for (i in 0 until list.size) {
                val id = list[i]
                if (state[id * 4 + 3] > .02f) continue
                val local = localCell(id, group); val slot = store.slots[local]
                if (slot < 0) continue
                store.slots[local] = -1; store.active--; store.free.add(slot)
                store.sizes[slot] = 0f
                // Constant indices now describe zero-area triangles.
                store.words.fill(0, slot * store.wordStride, (slot + 1) * store.wordStride)
                dirty = true
            }
            for (i in 0 until list.size) {
                val id = list[i]; val k = id * 4; val rawSize = state[k + 3]
                if (rawSize <= .02f) continue
                val size = (rawSize * 4096).roundToInt() / 4096f
                val local = localCell(id, group)
                var slot = store.slots[local]
                if (slot < 0) {
                    slot = if (store.free.size > 0) store.free.pop() else store.nextSlot++
                    store.grow(); store.slots[local] = slot; store.active++
                }
                val r = (state[k] * 255).roundToInt().coerceIn(0, 255)
                val g = (state[k + 1] * 255).roundToInt().coerceIn(0, 255)
                val b = (state[k + 2] * 255).roundToInt().coerceIn(0, 255)
                val rgba = r or (g shl 8) or (b shl 16) or (255 shl 24)
                val color = if (littleEndian) rgba else Integer.reverseBytes(rgba)
                val move = store.sizes[slot] != size
                val paint = store.words[slot * store.wordStride + 3] != color
                if (move || paint) {
                    writeCell(store.words, slot, id, size, color, move, paint, group == 0)
                    store.sizes[slot] = size
                    dirty = true
                }
            }
            if (dirty) uploads.add(Upload(group, store.capacity, store.words))
        }
        if (!warmed) {
            if (stores[1] == null) {
                val store = Store(false); stores[1] = store
                uploads.add(Upload(1, store.capacity, store.words))
            }
            warmed = true
        }
        // A rejected update is retried with the newest complete group data.
        // Two consecutive rejections schedule resource rebuilding on the worker.
        for (group in pending.indices) if (rejectedAttempts[group] >= 2 && uploads.none { it.group == group }) {
            pending[group]?.let { uploads.add(Upload(group, it.capacity, it.words)) }
        }
        try {
            for (u in uploads) if (meshes[u.group] == null || capacities[u.group] != u.capacity || rejectedAttempts[u.group] >= 2) {
                checkCancellation()
                u.preparedMesh = create(u).apply { toGlobal() }
            }
            checkCancellation()
            return uploads
        } catch (e: Throwable) {
            uploads.forEach { it.preparedMesh?.close() }
            throw e
        }
    }

    fun submit(uploads: List<Upload>) {
        uploadedBytes = 0; uploadedBlocks = 0
        for (u in uploads) pending[u.group] = u
        for (group in pending.indices) {
            val u = pending[group] ?: continue
            val old = meshes[u.group]
            if (u.preparedMesh != null) {
                val next = checkNotNull(u.preparedMesh)
                val e = entities[u.group] ?: Entity().also {
                    it.setName("voxel-layer-${u.group}"); root.addChild(it); entities[u.group] = it
                }
                visible[group] = checkNotNull(stores[group]).active > 0
                e.components.set(ModelComponent(next, material).apply {
                    isVisible = visible[group]
                })
                meshes[u.group] = next; capacities[u.group] = u.capacity
                if (rejectedAttempts[group] > 0) Log.i("VoxelDefense", "MESH_RECOVER group=$group attempts=${rejectedAttempts[group]}")
                old?.close()
                uploadedBytes += u.words.size * 4
            } else {
                var called = false
                var byteCount = -1
                val accepted = checkNotNull(old).updateRawMeshVertexBuffer(0) { bytes ->
                    called = true; byteCount = bytes.remaining()
                    // The tested SDK supplies staging memory without reliably retaining
                    // unwritten data. Submit the complete changed group, once per frame.
                    bytes.asIntBuffer().put(u.words)
                    true
                }
                if (!accepted) {
                    rejectedAttempts[group]++
                    Log.w("VoxelDefense", "MESH_DEFER group=$group attempts=${rejectedAttempts[group]} capacity=${u.capacity} called=$called bytes=$byteCount wanted=${u.words.size * 4}")
                    continue
                }
                uploadedBytes += u.words.size * 4
            }
            uploadedBlocks++
            val nextVisible = checkNotNull(stores[group]).active > 0
            if (visible[group] != nextVisible) {
                entities[group]?.components?.get(ModelComponent::class.java)?.isVisible = nextVisible
                visible[group] = nextVisible
            }
            rejectedAttempts[group] = 0
            pending[group] = null
        }
    }

    private fun create(u: Upload): MeshResource {
        val ground = u.group == 0
        val vertices = if (ground) 4 else 8
        val indexCount = if (ground) 6 else 36
        val cacheKey = u.capacity * 2 + u.group
        val descriptor = RawMeshDescriptorBuilder().use { builder ->
            builder.streamLayout(RawMeshStreamLayout(bufferSlot = 0, stride = 16))
                .streamLayout(RawMeshStreamLayout(bufferSlot = 1, stride = 12))
                .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.POSITION, MeshVertexAttributeType.FLOAT3))
                .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.COLOR, MeshVertexAttributeType.UBYTE4, isNormalized = true, recordByteOffset = 12))
                .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.NORMAL, MeshVertexAttributeType.FLOAT3, streamLayoutIndex = 1))
                .vertexCount(u.capacity * vertices).indexCount(u.capacity * indexCount)
                .indexType(MeshIndexSizeType.UNSIGNED_INT).isDynamic(true)
                .boundingBox(BoundingBox(Vector3.ZERO, Vector3(Grid.W / 2f, Grid.H / 2f, Grid.D / 2f)))
                .addSubMesh(0, u.capacity * indexCount, 0, if (ground) "ground-surface" else "cubes").build()
        }
        fun buildNormals() =
            FloatArray(u.capacity * vertices * 3).also { data ->
                for (slot in 0 until u.capacity) for (v in 0 until vertices) {
                    val p = slot * vertices * 3 + v * 3
                    data[p] = if (ground) 0f else CORNERS[v * 3] * .57735026f
                    data[p + 1] = if (ground) 1f else CORNERS[v * 3 + 1] * .57735026f
                    data[p + 2] = if (ground) 0f else CORNERS[v * 3 + 2] * .57735026f
                }
            }
        val normals = normalCache.getOrPut(cacheKey, ::buildNormals)
        fun buildIndices() =
            IntArray(u.capacity * indexCount).also { data ->
                for (slot in 0 until u.capacity) for (f in 0 until if (ground) 1 else 6) {
                    val base = slot * vertices; val p = slot * indexCount + f * 6
                    val face = if (ground) TOP_FACE else FACES[f]
                    data[p] = base + face[0]; data[p + 1] = base + face[1]; data[p + 2] = base + face[2]
                    data[p + 3] = base + face[0]; data[p + 4] = base + face[2]; data[p + 5] = base + face[3]
                }
            }
        val indices = indexCache.getOrPut(cacheKey, ::buildIndices)
        return descriptor.use { desc ->
            RawMesh.create(desc).use { raw ->
                check(raw.populateVertexBuffer(0) { it.asIntBuffer().put(u.words); true })
                check(raw.populateVertexBuffer(1) { it.asFloatBuffer().put(normals); true })
                check(raw.populateIndicesBuffer { it.asIntBuffer().put(indices); true })
                MeshResource.createWithRawMesh(raw, "field-$sceneId-${u.group}-${generations[u.group]++}")
            }
        }
    }

    private fun localCell(id: Int, group: Int) =
        if (group == 0) id % Grid.W + id / (Grid.W * Grid.H) * Grid.W else id
    private fun writeCell(data: IntArray, slot: Int, id: Int, size: Float, color: Int, move: Boolean, paint: Boolean, ground: Boolean) {
        val cx = id % Grid.W - (Grid.W - 1) / 2f
        val cy = id / Grid.W % Grid.H - (Grid.H - 1) / 2f
        val cz = id / (Grid.W * Grid.H) - (Grid.D - 1) / 2f
        val half = size * .5f
        val count = if (ground) 4 else 8
        for (v in 0 until count) {
            val p = slot * count * 4 + v * 4
            val k = (if (ground) FACES[2][v] else v) * 3
            if (move) {
                // Ground is a contiguous height surface; density controls its
                // height while the cell footprint stays one grid square.
                val footprint = if (ground) .5f else half
                data[p] = (cx + CORNERS[k] * footprint).toRawBits()
                data[p + 1] = (cy + CORNERS[k + 1] * half).toRawBits()
                data[p + 2] = (cz + CORNERS[k + 2] * footprint).toRawBits()
            }
            if (paint) data[p + 3] = color
        }
    }
    fun close() { meshes.filterNotNull().forEach { it.close() }; material.close() }
    companion object {
        private val TOP_FACE = intArrayOf(0, 1, 2, 3)
        private val CORNERS = intArrayOf(
            -1,-1,-1, 1,-1,-1, -1,1,-1, 1,1,-1,
            -1,-1,1, 1,-1,1, -1,1,1, 1,1,1,
        )
        private val FACES = arrayOf(
            intArrayOf(1,3,7,5), intArrayOf(4,6,2,0),
            intArrayOf(2,6,7,3), intArrayOf(4,0,1,5),
            intArrayOf(4,5,7,6), intArrayOf(1,0,2,3),
        )
    }
}
