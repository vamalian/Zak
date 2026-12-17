package com.example.avatar

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import org.json.JSONObject

data class GlbNodeMesh(
    val name: String,
    val translation: FloatArray,
    val positions: FloatArray,
    val normals: FloatArray,
    val indices: ShortArray,
    val baseColor: FloatArray,
    val emissiveColor: FloatArray
)

data class GlbModel(
    val nodes: List<GlbNodeMesh>,
    val isFallbackPlaceholder: Boolean = false
) {
    val totalTriangles: Int
        get() = nodes.sumOf { it.indices.size / 3 }
}

/**
 * Pure Kotlin glTF 2.0 Binary (.glb) parser.
 * Reads magic header, JSON chunk, and BIN bufferViews/accessors into GPU-ready arrays.
 */
object GlbParser {
    private const val GLTF_MAGIC = 0x46546C67 // "glTF"
    private const val CHUNK_JSON = 0x4E4F534A // "JSON"
    private const val CHUNK_BIN = 0x004E4942  // "BIN\0"

    fun parse(inputStream: InputStream): Result<GlbModel> = runCatching {
        val bytes = inputStream.use { it.readBytes() }
        parseBytes(bytes).getOrThrow()
    }

    fun parseBytes(bytes: ByteArray): Result<GlbModel> = runCatching {
        require(bytes.size >= 20) { "GLB file too small" }
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        val version = buf.int
        val totalLength = buf.int
        require(magic == GLTF_MAGIC) { "Invalid GLB magic header" }
        require(version == 2) { "Unsupported glTF version: $version" }
        require(totalLength <= bytes.size) { "Truncated GLB payload" }

        var jsonText: String? = null
        var binChunk: ByteArray? = null

        while (buf.position() + 8 <= totalLength) {
            val chunkLen = buf.int
            val chunkType = buf.int
            require(chunkLen >= 0 && buf.position() + chunkLen <= totalLength) { "Invalid GLB chunk length" }
            val chunkData = ByteArray(chunkLen)
            buf.get(chunkData)
            when (chunkType) {
                CHUNK_JSON -> jsonText = String(chunkData, Charsets.UTF_8)
                CHUNK_BIN -> binChunk = chunkData
            }
        }

        val root = JSONObject(requireNotNull(jsonText) { "Missing JSON chunk" })
        val bin = requireNotNull(binChunk) { "Missing BIN chunk" }
        val binBuf = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)

        val nodesJson = root.optJSONArray("nodes") ?: error("Missing nodes")
        val meshesJson = root.optJSONArray("meshes") ?: error("Missing meshes")
        val accessorsJson = root.optJSONArray("accessors") ?: error("Missing accessors")
        val bufferViewsJson = root.optJSONArray("bufferViews") ?: error("Missing bufferViews")
        val materialsJson = root.optJSONArray("materials")

        val parsedNodes = mutableListOf<GlbNodeMesh>()

        for (i in 0 until nodesJson.length()) {
            val nodeObj = nodesJson.getJSONObject(i)
            if (!nodeObj.has("mesh")) continue
            val nodeName = nodeObj.optString("name", "Node_$i")
            val meshIdx = nodeObj.getInt("mesh")
            val translationArr = nodeObj.optJSONArray("translation")
            val translation = if (translationArr != null && translationArr.length() == 3) {
                floatArrayOf(
                    translationArr.getDouble(0).toFloat(),
                    translationArr.getDouble(1).toFloat(),
                    translationArr.getDouble(2).toFloat()
                )
            } else {
                floatArrayOf(0f, 0f, 0f)
            }

            val meshObj = meshesJson.getJSONObject(meshIdx)
            val primitives = meshObj.getJSONArray("primitives")
            if (primitives.length() == 0) continue
            val prim = primitives.getJSONObject(0)
            val attrs = prim.getJSONObject("attributes")
            val posAccessorIdx = attrs.getInt("POSITION")
            val normAccessorIdx = attrs.optInt("NORMAL", -1)
            val idxAccessorIdx = prim.getInt("indices")
            val matIdx = prim.optInt("material", -1)

            val positions = readFloatVec3(binBuf, accessorsJson.getJSONObject(posAccessorIdx), bufferViewsJson)
            val normals = if (normAccessorIdx >= 0) {
                readFloatVec3(binBuf, accessorsJson.getJSONObject(normAccessorIdx), bufferViewsJson)
            } else {
                FloatArray(positions.size) { idx -> if (idx % 3 == 2) 1f else 0f }
            }
            val indices = readScalarIndices(binBuf, accessorsJson.getJSONObject(idxAccessorIdx), bufferViewsJson)

            var baseColor = floatArrayOf(0.15f, 0.72f, 1.0f, 0.9f)
            var emissiveColor = floatArrayOf(0.05f, 0.45f, 0.85f)
            if (materialsJson != null && matIdx in 0 until materialsJson.length()) {
                val mat = materialsJson.getJSONObject(matIdx)
                val pbr = mat.optJSONObject("pbrMetallicRoughness")
                val bc = pbr?.optJSONArray("baseColorFactor")
                if (bc != null && bc.length() == 4) {
                    baseColor = floatArrayOf(
                        bc.getDouble(0).toFloat(),
                        bc.getDouble(1).toFloat(),
                        bc.getDouble(2).toFloat(),
                        bc.getDouble(3).toFloat()
                    )
                }
                val em = mat.optJSONArray("emissiveFactor")
                if (em != null && em.length() == 3) {
                    emissiveColor = floatArrayOf(
                        em.getDouble(0).toFloat(),
                        em.getDouble(1).toFloat(),
                        em.getDouble(2).toFloat()
                    )
                }
            }

            parsedNodes.add(
                GlbNodeMesh(
                    name = nodeName,
                    translation = translation,
                    positions = positions,
                    normals = normals,
                    indices = indices,
                    baseColor = baseColor,
                    emissiveColor = emissiveColor
                )
            )
        }

        require(parsedNodes.isNotEmpty()) { "No renderable mesh nodes in GLB" }
        GlbModel(nodes = parsedNodes, isFallbackPlaceholder = false)
    }

    private fun readFloatVec3(
        binBuf: ByteBuffer,
        accessor: JSONObject,
        bufferViews: org.json.JSONArray
    ): FloatArray {
        val bvIdx = accessor.getInt("bufferView")
        val count = accessor.getInt("count")
        val accOffset = accessor.optInt("byteOffset", 0)
        val bv = bufferViews.getJSONObject(bvIdx)
        val bvOffset = bv.optInt("byteOffset", 0)
        val stride = bv.optInt("byteStride", 12).coerceAtLeast(12)
        val out = FloatArray(count * 3)
        val start = bvOffset + accOffset
        for (i in 0 until count) {
            val base = start + i * stride
            out[i * 3] = binBuf.getFloat(base)
            out[i * 3 + 1] = binBuf.getFloat(base + 4)
            out[i * 3 + 2] = binBuf.getFloat(base + 8)
        }
        return out
    }

    private fun readScalarIndices(
        binBuf: ByteBuffer,
        accessor: JSONObject,
        bufferViews: org.json.JSONArray
    ): ShortArray {
        val bvIdx = accessor.getInt("bufferView")
        val count = accessor.getInt("count")
        val compType = accessor.getInt("componentType")
        val accOffset = accessor.optInt("byteOffset", 0)
        val bv = bufferViews.getJSONObject(bvIdx)
        val bvOffset = bv.optInt("byteOffset", 0)
        val start = bvOffset + accOffset
        val out = ShortArray(count)
        when (compType) {
            5123 -> { // UNSIGNED_SHORT
                for (i in 0 until count) {
                    out[i] = binBuf.getShort(start + i * 2)
                }
            }
            5125 -> { // UNSIGNED_INT
                for (i in 0 until count) {
                    out[i] = binBuf.getInt(start + i * 4).toShort()
                }
            }
            5121 -> { // UNSIGNED_BYTE
                for (i in 0 until count) {
                    out[i] = (binBuf.get(start + i).toInt() and 0xFF).toShort()
                }
            }
            else -> error("Unsupported index componentType: $compType")
        }
        return out
    }
}

/**
 * Reusable fallback 3D procedural hologram builder if external GLB is missing or unavailable.
 */
object PlaceholderAvatarMeshBuilder {
    fun buildFallbackModel(): GlbModel {
        val head = buildSphereMesh(radius = 0.30f, rings = 14, segs = 20)
        val torso = buildSphereMesh(radius = 0.45f, rings = 12, segs = 20)
        return GlbModel(
            nodes = listOf(
                GlbNodeMesh(
                    name = "Head",
                    translation = floatArrayOf(0f, 0.32f, 0f),
                    positions = head.first,
                    normals = head.second,
                    indices = head.third,
                    baseColor = floatArrayOf(0.18f, 0.72f, 1.0f, 0.9f),
                    emissiveColor = floatArrayOf(0.05f, 0.45f, 0.85f)
                ),
                GlbNodeMesh(
                    name = "Torso",
                    translation = floatArrayOf(0f, -0.42f, 0f),
                    positions = torso.first,
                    normals = torso.second,
                    indices = torso.third,
                    baseColor = floatArrayOf(0.10f, 0.40f, 0.78f, 0.9f),
                    emissiveColor = floatArrayOf(0.02f, 0.25f, 0.50f)
                )
            ),
            isFallbackPlaceholder = true
        )
    }

    private fun buildSphereMesh(
        radius: Float,
        rings: Int,
        segs: Int
    ): Triple<FloatArray, FloatArray, ShortArray> {
        val pos = mutableListOf<Float>()
        val norm = mutableListOf<Float>()
        val idx = mutableListOf<Short>()
        for (r in 0..rings) {
            val phi = PI * r / rings
            val y = cos(phi).toFloat()
            val sinPhi = sin(phi).toFloat()
            for (s in 0 until segs) {
                val theta = 2.0 * PI * s / segs
                val x = (cos(theta) * sinPhi).toFloat()
                val z = (sin(theta) * sinPhi).toFloat()
                pos.add(x * radius)
                pos.add(y * radius)
                pos.add(z * radius)
                val len = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-5f)
                norm.add(x / len)
                norm.add(y / len)
                norm.add(z / len)
            }
        }
        for (r in 0 until rings) {
            for (s in 0 until segs) {
                val ns = (s + 1) % segs
                val a = (r * segs + s).toShort()
                val b = (r * segs + ns).toShort()
                val c = ((r + 1) * segs + s).toShort()
                val d = ((r + 1) * segs + ns).toShort()
                idx.addAll(listOf(a, c, b, b, c, d))
            }
        }
        return Triple(pos.toFloatArray(), norm.toFloatArray(), idx.toShortArray())
    }
}
