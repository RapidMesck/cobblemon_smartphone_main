package com.nbp.cobblemon_smartphone.gps

import net.minecraft.core.BlockPos
import net.minecraft.core.QuartPos
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.biome.BiomeSource
import net.minecraft.world.level.biome.Climate
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.RandomState

/**
 * Background spiral search for the nearest instance of a biome: rings of chunk centers expanding
 * outward from the origin, sampling the biome noise directly through the chunk generator's
 * [net.minecraft.world.level.biome.BiomeSource.getNoiseBiome] (the same lookup vanilla uses to
 * resolve a column's biome while generating a chunk) rather than loading or generating any chunk.
 *
 * Samples realistic surface and cave Y bands (never `maxBuildHeight - 16`, which in worldgen mods
 * like Tectonic sits at Y=600+ in empty sky) and validates surface hits against the column's actual
 * terrain height (`ChunkGenerator#getBaseHeight`) so 3D sky-only noise matches aren't reported as
 * false positives and the returned Y points to the actual ground.
 */
class GpsBiomeSearchTask(
    private val level: ServerLevel,
    private val origin: BlockPos,
    private val targetKey: ResourceKey<Biome>,
    private val maxRadius: Int,
    private val onFound: (BlockPos) -> Unit,
    private val onFinished: (Boolean) -> Unit,
    private val onProgress: ((currentRing: Int, maxRing: Int) -> Unit)? = null
) : Thread("cobblemon-smartphone-gps-search") {

    @Volatile private var active = true

    init {
        isDaemon = true
        priority = Thread.NORM_PRIORITY
    }

    fun cancel() {
        active = false
    }

    override fun run() {
        if (!SearchConcurrencyLimiter.tryAcquire()) {
            onFinished(false)
            return
        }
        try {
            runSearch()
        } finally {
            SearchConcurrencyLimiter.release()
        }
    }

    private fun runSearch() {
        val maxRing = ((maxRadius.coerceAtLeast(16) + 15) / 16)
        val chunkX0 = origin.x shr 4
        val chunkZ0 = origin.z shr 4

        val generator = level.chunkSource.generator
        val randomState = level.chunkSource.randomState()
        val sampler = randomState.sampler()
        val biomeSource = generator.biomeSource
        val hasCeiling = level.dimensionType().hasCeiling()
        val ySamples = buildYSamples(hasCeiling)

        if (sampleChunk(chunkX0, chunkZ0, ySamples, generator, randomState, sampler, biomeSource, hasCeiling)) return

        for (ring in 1..maxRing) {
            if (!active) return
            onProgress?.invoke(ring, maxRing)

            var x = -ring
            var z = -ring
            while (x < ring) {
                if (sampleChunk(chunkX0 + x, chunkZ0 + z, ySamples, generator, randomState, sampler, biomeSource, hasCeiling)) return
                x++
            }
            while (z < ring) {
                if (sampleChunk(chunkX0 + x, chunkZ0 + z, ySamples, generator, randomState, sampler, biomeSource, hasCeiling)) return
                z++
            }
            while (x > -ring) {
                if (sampleChunk(chunkX0 + x, chunkZ0 + z, ySamples, generator, randomState, sampler, biomeSource, hasCeiling)) return
                x--
            }
            while (z > -ring) {
                if (sampleChunk(chunkX0 + x, chunkZ0 + z, ySamples, generator, randomState, sampler, biomeSource, hasCeiling)) return
                z--
            }
        }

        if (active) onFinished(false)
    }

    private fun buildYSamples(hasCeiling: Boolean): IntArray {
        val minY = level.minBuildHeight
        val maxY = level.maxBuildHeight
        val safeMin = (minY + 8).coerceAtMost(maxY - 1)
        val safeMax = (maxY - 8).coerceAtLeast(safeMin)
        val sea = level.seaLevel

        val raw = if (hasCeiling) {
            // Ceiling dimensions (e.g. Nether): stay inside the playable cavity below the roof.
            val roof = (minY + level.dimensionType().logicalHeight() - 8).coerceIn(safeMin, safeMax)
            intArrayOf(
                sea,
                sea + 32,
                sea + 64,
                roof - 16
            ).map { it.coerceIn(safeMin, roof) }
        } else {
            // Open-sky dimensions: prioritize realistic terrain altitudes (sea level through tall
            // mountains, capped well below Tectonic's Y=600+ sky limit), then check underground
            // bands for cave biomes. In dimensions where seaLevel sits at minBuildHeight (e.g. The
            // End), anchor around minY + 64 so island altitude is sampled first instead of the void.
            val baseSurface = if (sea <= minY + 16) minY + 64 else sea
            val maxSurfaceY = minOf(maxY - 16, baseSurface + 200).coerceIn(safeMin, safeMax)
            intArrayOf(
                baseSurface,
                baseSurface + 48,
                baseSurface + 112,
                maxSurfaceY,
                0,
                minY + 16
            ).map { it.coerceIn(safeMin, safeMax) }
        }
        return raw.distinct().toIntArray()
    }

    /** Returns true when the search should stop (found or cancelled). */
    private fun sampleChunk(
        chunkX: Int,
        chunkZ: Int,
        ySamples: IntArray,
        generator: ChunkGenerator,
        randomState: RandomState,
        sampler: Climate.Sampler,
        biomeSource: BiomeSource,
        hasCeiling: Boolean
    ): Boolean {
        if (!active) return true
        val px = (chunkX shl 4) + 8
        val pz = (chunkZ shl 4) + 8
        val quartX = QuartPos.fromBlock(px)
        val quartZ = QuartPos.fromBlock(pz)

        var surfaceYComputed = false
        var cachedSurfaceY: Int? = null

        for (y in ySamples) {
            if (!active) return true
            try {
                val quartY = QuartPos.fromBlock(y)
                if (!biomeSource.getNoiseBiome(quartX, quartY, quartZ, sampler).`is`(targetKey)) {
                    continue
                }

                if (hasCeiling) {
                    onFound(BlockPos(px, y, pz))
                    return true
                }

                if (!surfaceYComputed) {
                    surfaceYComputed = true
                    cachedSurfaceY = runCatching {
                        generator.getBaseHeight(px, pz, Heightmap.Types.WORLD_SURFACE_WG, level, randomState)
                    }.getOrNull()
                }

                val surfaceY = cachedSurfaceY
                if (surfaceY == null || surfaceY <= level.minBuildHeight + 1) {
                    // Fallback for custom/void generators (e.g. End void between islands).
                    onFound(BlockPos(px, y, pz))
                    return true
                }

                val surfaceMatches = biomeSource
                    .getNoiseBiome(quartX, QuartPos.fromBlock(surfaceY), quartZ, sampler)
                    .`is`(targetKey)

                if (surfaceMatches) {
                    // Always report the actual ground height when the biome is present on the surface.
                    onFound(BlockPos(px, surfaceY, pz))
                    return true
                }

                if (y < surfaceY - 8) {
                    // Genuine underground / cave biome match below the terrain surface.
                    onFound(BlockPos(px, y, pz))
                    return true
                }
                // Otherwise `y` was above the terrain surface and the actual ground has a different
                // biome (3D sky-noise false positive); keep searching.
            } catch (_: Exception) {
                return true
            }
        }
        return false
    }
}
