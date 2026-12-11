package com.nbp.cobblemon_smartphone.structure

import net.minecraft.core.BlockPos
import net.minecraft.core.SectionPos
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.StructureManager
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState
import net.minecraft.world.level.chunk.status.ChunkStatus
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.structure.Structure
import net.minecraft.world.level.levelgen.structure.StructureCheckResult
import net.minecraft.world.level.levelgen.structure.StructureStart
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement

/**
 * Time-sliced, server-thread structure search replicating vanilla's
 * `ChunkGenerator#findNearestMapStructure` across multiple server ticks.
 *
 * Running `findNearestMapStructure` synchronously in one tick stalls the server thread on disk I/O
 * (`StructureCheck#tryLoadFromStorage`) and `STRUCTURE_STARTS` generation when a structure is rare
 * or absent, which trips the Server Watchdog. Stepping a bounded budget per tick keeps all
 * `ServerChunkCache` / `StructureManager` access safely on the server thread without blocking TPS.
 */
class StructureSearchTask(
    private val level: ServerLevel,
    private val origin: BlockPos,
    private val targetKey: ResourceKey<Structure>,
    searchRadiusChunks: Int,
    private val skipKnownStructures: Boolean,
    maxSearchTimeMs: Long = DEFAULT_MAX_SEARCH_TIME_MS,
    private val onFound: (BlockPos) -> Unit,
    private val onFinished: (Boolean) -> Unit
) {
    private val maxRing: Int = searchRadiusChunks.coerceAtLeast(0)
    private val timeoutNanos: Long = System.nanoTime() + maxSearchTimeMs.coerceAtLeast(1_000L) * 1_000_000L

    var isDone: Boolean = false
        private set

    private var initialized = false
    private lateinit var structure: Structure
    private lateinit var generatorState: ChunkGeneratorStructureState

    // Phase 1: concentric rings (e.g. Strongholds), pre-sorted closest-first.
    private var concentricCandidates: List<Pair<ChunkPos, ConcentricRingsStructurePlacement>> = emptyList()
    private var concentricIndex = 0
    private var concentricDone = false

    // Phase 2: random-spread rings expanding outward from the origin grid cell.
    private var spreadCursors: List<SpreadCursor> = emptyList()
    private var currentRing = 0
    private var currentCursorIndex = 0
    private var foundInCurrentRing = false

    private var bestPos: BlockPos? = null
    private var bestChunkPos: ChunkPos? = null
    private var bestHasResolvedY: Boolean = false
    private var bestDistSqr: Double = Double.MAX_VALUE

    private class SpreadCursor(
        val placement: RandomSpreadStructurePlacement,
        val seed: Long,
        val spacing: Int,
        val originChunkX: Int,
        val originChunkZ: Int
    ) {
        private var ring = -1
        private var dx = 0
        private var dz = 0
        private var exhausted = true

        fun resetForRing(r: Int) {
            ring = r
            dx = -r
            dz = -r
            exhausted = false
        }

        fun nextChunk(): ChunkPos? {
            if (exhausted) return null
            val cx = originChunkX + spacing * dx
            val cz = originChunkZ + spacing * dz
            advance()
            return placement.getPotentialStructureChunk(seed, cx, cz)
        }

        private fun advance() {
            if (ring == 0) {
                exhausted = true
                return
            }
            val onVerticalEdge = (dx == -ring || dx == ring)
            if (onVerticalEdge) {
                dz++
                if (dz > ring) {
                    dx++
                    if (dx > ring) {
                        exhausted = true
                    } else {
                        dz = -ring
                    }
                }
            } else {
                if (dz == -ring) {
                    dz = ring
                } else {
                    dx++
                    dz = -ring
                }
            }
        }
    }

    fun cancel() {
        isDone = true
    }

    /**
     * Advances the search on the server thread until [deadlineNanos] is reached, the task times
     * out, or the nearest structure is resolved. Always checks at least one candidate per call so
     * a busy tick cannot starve active searches.
     */
    fun step(deadlineNanos: Long) {
        if (isDone) return

        if (!initialized) {
            initialized = true
            try {
                if (!initialize()) return
            } catch (_: Exception) {
                finish(null)
                return
            }
        }

        var checkedAny = false
        var iterations = 0
        while (!isDone) {
            iterations++
            val now = System.nanoTime()
            if (now >= timeoutNanos) {
                finish(bestPos)
                return
            }
            if ((checkedAny || (iterations and 63) == 0) && now >= deadlineNanos) {
                return
            }

            if (!concentricDone) {
                if (concentricIndex < concentricCandidates.size) {
                    val (chunkPos, placement) = concentricCandidates[concentricIndex++]
                    checkedAny = true
                    if (checkCandidate(chunkPos, placement)) {
                        // Concentric candidates are pre-sorted closest-first, so the first valid
                        // match is the closest possible concentric hit.
                        concentricDone = true
                        if (spreadCursors.isEmpty()) {
                            finish(bestPos)
                            return
                        }
                    }
                } else {
                    concentricDone = true
                    if (spreadCursors.isEmpty()) {
                        finish(bestPos)
                        return
                    }
                }
                continue
            }

            if (currentRing > maxRing) {
                finish(bestPos)
                return
            }

            val cursor = spreadCursors[currentCursorIndex]
            val candidate = cursor.nextChunk()
            if (candidate == null) {
                currentCursorIndex++
                if (currentCursorIndex >= spreadCursors.size) {
                    if (foundInCurrentRing) {
                        finish(bestPos)
                        return
                    }
                    currentRing++
                    if (currentRing > maxRing) {
                        finish(bestPos)
                        return
                    }
                    prepareRing(currentRing)
                }
                continue
            }

            // Skip chunks that fail frequency reduction or exclusion-zone checks before touching disk.
            if (!cursor.placement.isStructureChunk(generatorState, candidate.x, candidate.z)) {
                continue
            }

            checkedAny = true
            if (checkCandidate(candidate, cursor.placement)) {
                foundInCurrentRing = true
            }
        }
    }

    private fun initialize(): Boolean {
        if (!level.structureManager().shouldGenerateStructures()) {
            finish(null)
            return false
        }

        val holder = level.registryAccess()
            .registryOrThrow(Registries.STRUCTURE)
            .getHolder(targetKey)
            .orElse(null)
        if (holder == null) {
            finish(null)
            return false
        }
        structure = holder.value()

        // Fast O(1) dimension compatibility check: if none of this dimension's possible biomes can
        // host the target structure, there is no need to scan any chunks or region files.
        val validBiomes = structure.biomes()
        if (validBiomes.size() > 0) {
            val possibleBiomes = level.chunkSource.generator.biomeSource.possibleBiomes()
            if (possibleBiomes.isNotEmpty() && possibleBiomes.none { validBiomes.contains(it) }) {
                finish(null)
                return false
            }
        }

        generatorState = level.chunkSource.generatorState
        val placements = generatorState.getPlacementsForStructure(holder)
        if (placements.isEmpty()) {
            finish(null)
            return false
        }

        val concentric = mutableListOf<Pair<ChunkPos, ConcentricRingsStructurePlacement>>()
        val spread = mutableListOf<SpreadCursor>()
        val originChunkX = SectionPos.blockToSectionCoord(origin.x)
        val originChunkZ = SectionPos.blockToSectionCoord(origin.z)
        val seed = generatorState.levelSeed

        for (placement in placements) {
            when (placement) {
                is ConcentricRingsStructurePlacement -> {
                    val positions = generatorState.getRingPositionsFor(placement) ?: continue
                    for (pos in positions) {
                        concentric.add(pos to placement)
                    }
                }
                is RandomSpreadStructurePlacement -> {
                    val spacing = placement.spacing().coerceAtLeast(1)
                    spread.add(
                        SpreadCursor(
                            placement = placement,
                            seed = seed,
                            spacing = spacing,
                            originChunkX = originChunkX,
                            originChunkZ = originChunkZ
                        )
                    )
                }
            }
        }

        if (concentric.isEmpty() && spread.isEmpty()) {
            finish(null)
            return false
        }

        if (concentric.isNotEmpty()) {
            concentric.sortBy { (chunkPos, placement) ->
                origin.distSqr(placement.getLocatePos(chunkPos))
            }
            concentricCandidates = concentric
        } else {
            concentricDone = true
        }

        spreadCursors = spread
        if (spreadCursors.isNotEmpty()) {
            prepareRing(0)
        }
        return true
    }

    private fun prepareRing(ring: Int) {
        currentCursorIndex = 0
        foundInCurrentRing = false
        for (cursor in spreadCursors) {
            cursor.resetForRing(ring)
        }
    }

    /** Returns true if a valid instance of [structure] was found at [chunkPos]. */
    private fun checkCandidate(chunkPos: ChunkPos, placement: StructurePlacement): Boolean {
        val structureManager = level.structureManager()
        var resolvedY = false
        var resolvedChunk = chunkPos
        val locatePos = try {
            when (structureManager.checkStructurePresence(chunkPos, structure, placement, skipKnownStructures)) {
                StructureCheckResult.START_PRESENT -> placement.getLocatePos(chunkPos)
                StructureCheckResult.START_NOT_PRESENT -> null
                StructureCheckResult.CHUNK_LOAD_NEEDED -> {
                    val chunk = level.getChunk(chunkPos.x, chunkPos.z, ChunkStatus.STRUCTURE_STARTS)
                    val start = structureManager.getStartForStructure(SectionPos.bottomOf(chunk), structure, chunk)
                    if (start != null && start.isValid && (!skipKnownStructures || tryAddReference(structureManager, start))) {
                        resolvedChunk = start.chunkPos
                        val base = placement.getLocatePos(start.chunkPos)
                        val boxY = runCatching { start.boundingBox.center.y }.getOrNull()
                        if (boxY != null) {
                            resolvedY = true
                            BlockPos(base.x, boxY, base.z)
                        } else {
                            base
                        }
                    } else {
                        null
                    }
                }
            }
        } catch (_: Exception) {
            null
        } ?: return false

        val dx = (locatePos.x - origin.x).toDouble()
        val dz = (locatePos.z - origin.z).toDouble()
        val distSqr = dx * dx + dz * dz
        if (distSqr < bestDistSqr) {
            bestDistSqr = distSqr
            bestPos = locatePos
            bestChunkPos = resolvedChunk
            bestHasResolvedY = resolvedY
        }
        return true
    }

    private fun tryAddReference(structureManager: StructureManager, start: StructureStart): Boolean {
        if (start.canBeReferenced()) {
            structureManager.addReference(start)
            return true
        }
        return false
    }

    private fun resolveStructureY(chunkPos: ChunkPos?, pos: BlockPos): BlockPos {
        if (chunkPos != null) {
            val fromStart = runCatching {
                val chunk = level.getChunk(chunkPos.x, chunkPos.z, ChunkStatus.STRUCTURE_STARTS)
                val start = level.structureManager().getStartForStructure(SectionPos.bottomOf(chunk), structure, chunk)
                if (start != null && start.isValid) start.boundingBox.center.y else null
            }.getOrNull()
            if (fromStart != null) {
                return BlockPos(pos.x, fromStart, pos.z)
            }
        }

        if (!level.dimensionType().hasCeiling()) {
            val surfaceY = runCatching {
                level.chunkSource.generator.getBaseHeight(
                    pos.x, pos.z, Heightmap.Types.WORLD_SURFACE_WG, level, level.chunkSource.randomState()
                )
            }.getOrNull()
            if (surfaceY != null && surfaceY > level.minBuildHeight + 1) {
                return BlockPos(pos.x, surfaceY, pos.z)
            }
        }

        return pos
    }

    private fun finish(pos: BlockPos?) {
        if (isDone) return
        isDone = true
        if (pos != null) {
            val finalPos = if (bestHasResolvedY) pos else resolveStructureY(bestChunkPos, pos)
            onFound(finalPos)
        } else {
            onFinished(false)
        }
    }

    companion object {
        const val DEFAULT_MAX_SEARCH_TIME_MS = 14_000L
    }
}
