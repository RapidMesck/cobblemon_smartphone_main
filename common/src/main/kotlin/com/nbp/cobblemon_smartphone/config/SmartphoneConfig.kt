package com.nbp.cobblemon_smartphone.config

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonParser
import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import java.io.File
import java.io.FileReader
import java.io.FileWriter

class SmartphoneConfig {
    val ignoreUpgrades: List<String> = emptyList()
    val cooldowns = Cooldowns()
    val features = Features()
    val pokeInfo = PokeInfo()
    val gps = Gps()
    val structureCompass = StructureCompass()
    val social = Social()
    val calendar = CalendarConfig()
    val energy = EnergyConfig()
    val rotom = RotomConfig()

    class Cooldowns {
        val healButton: Int = 60  // 1 minuto em segundos
        val pcButton: Int = 5     // 5 segundos
        val cloudButton: Int = 5  // 5 segundos
        val waystoneButton: Int = 5 // 5 segundos
        val tomsStorageButton: Int = 3 // 3 segundos
        val refinedStorageButton: Int = 3 // 3 segundos
        val ae2Button: Int = 3 // 3 segundos
        val pokedexButton: Int = 1 // 1 segundo
        val socialPost: Int = 30  // 30 segundos entre posts
        val socialMessage: Int = 1 // 1 segundo entre mensagens privadas
        val socialComment: Int = 5 // 5 segundos entre comentários
    }

    /**
     * [maxPosts] bounds the world save: the feed is a ring buffer and the oldest post is evicted
     * once the cap is passed. It also pairs with [Cooldowns.socialPost] — without a cooldown a
     * spammer could evict the whole server's history. Use 0 for unlimited.
     */
    class Social {
        val maxPosts: Int = 1000
        val maxPostLength: Int = 280
        val feedPageSize: Int = 20
        val maxMessagesPerThread: Int = 500
        val maxMessageLength: Int = 280
        val messagePageSize: Int = 30
        val threadPageSize: Int = 30
        val callRingTimeoutSeconds: Int = 30
        /** Default Simple Voice Chat group type for smartphone calls: "normal", "open", or "isolated". */
        val callGroupType: String = "normal"
        val maxCommentsPerPost: Int = 100
        val maxCommentLength: Int = 200
        val enableRemoteBattle: Boolean = true
        val enableRemoteTrade: Boolean = true
        val allowCustomDisplayNames: Boolean = true
    }

    class Gps {
        val maxSearchRadius: Int = 10000
    }

    /** Same lookup /locate structure uses, stepped across server ticks to avoid watchdog stalls.
     *  [searchRadiusChunks] is the max placement-grid ring radius; [skipKnownStructures] mirrors
     *  the "skip known structures" argument — leave it false so a re-search after the world has
     *  been explored still finds the nearest instance; [maxSearchTimeSeconds] caps wall-clock time
     *  per search before returning not-found. */
    class StructureCompass {
        val searchRadiusChunks: Int = 100
        val skipKnownStructures: Boolean = false
        val maxSearchTimeSeconds: Int = 14
    }

    class Features {
        val enableHeal: Boolean = true
        val enablePC: Boolean = true
        val enableCloud: Boolean = true
        val enablePokenav: Boolean = true
        val enableFishingnav: Boolean = true
        val enableCobbleDollars: Boolean = true
        val enableWaystone: Boolean = true
        val enableXaeroWorldMap: Boolean = true
        val enableTomsStorage: Boolean = true
        val enableRefinedStorage: Boolean = true
        val enableAE2: Boolean = true
        val enableRctTrainerCard: Boolean = true
        val enablePokedex: Boolean = true
        val enablePokeInfo: Boolean = true
        val enableGps: Boolean = true
        val enableStructureCompass: Boolean = true
        val enableScanner: Boolean = true
        val enableCrafting: Boolean = true
        val enableQuickActions: Boolean = true
        val enableSmartwatch: Boolean = true
        val enableSocial: Boolean = true
        val enableCalls: Boolean = true
        val enableRotom: Boolean = true
        val enableCalculator: Boolean = true
        val enableNotes: Boolean = true
        val enableCalendar: Boolean = true
        val enableTmCloud: Boolean = true
        val enableTmMachine: Boolean = true
        val enableAppStore: Boolean = true
    }

    class CalendarConfig {
        val maxPersonalEvents: Int = 50
        val maxServerEvents: Int = 100
        val reminderLeadMinutes: Int = 15
    }

    class PokeInfo {
        val showBaseStats: Boolean = true
        val showAbilities: Boolean = true
        val showEvolution: Boolean = true
        val showTraining: Boolean = true
        val showSpawning: Boolean = true
        val showBreeding: Boolean = true
        val showTypeDefenses: Boolean = true
        val showLevelMoves: Boolean = true
        val showLearnableMoves: Boolean = true
    }

    data class ActionCost(
        val action: String = "",
        val cost: Int = 0
    )

    class EnergyConfig {
        var enableEnergy: Boolean = false
        var baseCapacity: Int = 1000
        var maxReceive: Int = 100
        var defaultCost: Int = 0
        var costs: List<ActionCost> = listOf(
            ActionCost("cobblemon_smartphone:heal", 250),
            ActionCost("cobblemon_smartphone:cloud", 100),
            ActionCost("cobblemon_smartphone:pc", 50),
            ActionCost("cobblemon_smartphone:gps", 50),
            ActionCost("cobblemon_smartphone:structure_compass", 100)
        )

        // Passive Electric Pokémon Party Charging
        var enableElectricPokemonCharging: Boolean = true
        var electricPokemonChargeRate: Int = 10
        var electricPokemonChargeInterval: Int = 20
        var requireElectricPokemonConscious: Boolean = true
        var scaleRateWithElectricPokemonCount: Boolean = false
        var chargeAllSmartphones: Boolean = false

        fun getCost(actionId: String): Int {
            if (!enableEnergy) return 0
            val match = costs.firstOrNull {
                it.action.equals(actionId, ignoreCase = true) ||
                actionId.endsWith(":${it.action}", ignoreCase = true)
            }
            if (match != null) return match.cost
            return com.nbp.cobblemon_smartphone.api.DatapackActionLoader.getActionFeCost(actionId) ?: defaultCost
        }
    }

    class RotomConfig {
        /** Se o escaneamento automático passivo de Pokémon não registrados por perto está ativo */
        var enableAutoScanner: Boolean = true

        /** Se o jogador pode mirar/interagir com o Pokémon para focar e escanear com prioridade */
        var enableManualScanPriority: Boolean = true

        /** Se os Rotoms no ombro realizam coreografias e interações sociais em grupo quando jogadores se encontram */
        var enableSocialInteractions: Boolean = true

        /** Se os Rotoms ao interagirem socialmente podem compartilhar dados de Pokédex entre os jogadores */
        var enableSocialDataShare: Boolean = true

        /** Chance (0.0 a 1.0) dos Rotoms compartilharem um registro de Pokédex não descoberto durante uma sessão social (0.35 = 35%) */
        var socialDataShareChance: Double = 0.35

        /** Se o escaneamento manual permite escanear Pokémon que já foram registrados na Pokédex */
        var allowScanAlreadyRegistered: Boolean = true

        /** Se o escaneamento bem-sucedido registra o Pokémon automaticamente na Pokédex Cobblemon */
        var registerUnregisteredToDex: Boolean = true

        /** Se o jogador precisa ter linha de visão direta (sem blocos opacos no caminho) com o Pokémon */
        var requireLineOfSight: Boolean = true

        /** Se a porcentagem total de IVs deve ser revelada no holograma e na mensagem de conclusão */
        var revealIvPercentage: Boolean = true

        /** Se a nature do Pokémon deve ser revelada na mensagem de conclusão do scan */
        var revealNature: Boolean = true

        /** Raio máximo em blocos para detecção e escaneamento do Pokémon */
        var scanRadius: Double = 10.0

        /** Duração do escaneamento ativo em ticks (50 ticks = 2.5 segundos) */
        var scanDurationTicks: Int = 50

        /** Tempo de voo e aproximação do Rotom até o Pokémon em ticks (38 ticks = ~1.9 segundos) */
        var approachTicks: Int = 38

        /** Tempo de voo e retorno do Rotom de volta ao ombro do jogador em ticks (28 ticks = ~1.4 segundos) */
        var returnTicks: Int = 28

        /** Cooldown em segundos antes de poder escanear novamente a mesma entidade Pokémon */
        var rescanCooldownSeconds: Int = 90

        /** Idioma padrão dos textos e curiosidades do Rotom ("en" = Inglês, "pt" = Português). Padrão: "en" */
        var curiosityLanguage: String = "en"

        /** Se o Rotom Phone possui energia infinita / autoalimentação pelo Rotom elétrico (não precisando ser carregado) */
        var infiniteEnergy: Boolean = true

        /** Custo de energia (Forge/NeoForge/Fabric Energy) por escaneamento se o sistema de energia estiver ativo (0 = gratuito) */
        var scanEnergyCost: Int = 0

        /** Se o modo Rotom Drone (freecam fairplay) está habilitado */
        var enableDrone: Boolean = true

        /** Raio máximo em blocos que o Rotom Drone pode se afastar do jogador */
        var droneMaxRange: Double = 32.0

        /** Velocidade base de voo do Rotom Drone em blocos por tick */
        var droneSpeed: Double = 0.45

        /** Se o jogador pode tirar fotos aéreas (Social) enquanto pilota o Rotom Drone */
        var droneAllowPhoto: Boolean = true

        /** Se o Rotom Drone pode voar dentro de água ou lava */
        var droneAllowFluids: Boolean = false

        /** Lista de dimensões bloqueadas para o Rotom Drone (ex: ["minecraft:the_end"]) */
        var droneBlockedDimensions: List<String> = emptyList()

        /** Custo de energia (FE) por segundo enquanto voa com o Rotom Drone se o sistema de energia estiver ativo (0 = gratuito) */
        var droneEnergyPerSecond: Int = 0

        /** Raio ao quadrado pré-calculado para verificações rápidas de distância no servidor */
        val scanRadiusSqr: Double get() = scanRadius * scanRadius
    }

    companion object {
        private const val PATH = "config/${CobblemonSmartphone.ID}.json"
        private val GSON: Gson = GsonBuilder()
            .disableHtmlEscaping()
            .setPrettyPrinting()
            .create()

        fun load(): SmartphoneConfig {
            val configFile = File(PATH)
            configFile.parentFile.mkdirs()

            var config: SmartphoneConfig
            try {
                if (!configFile.exists()) {
                    configFile.createNewFile()
                }
                FileReader(configFile).use { fileReader ->
                    val element = JsonParser.parseReader(fileReader)
                    if (element != null && element.isJsonObject) {
                        migrateIgnoreUpgrades(element.asJsonObject)
                    }
                    config = GSON.fromJson(element, SmartphoneConfig::class.java) ?: SmartphoneConfig()
                }
            } catch (e: Exception) {
                CobblemonSmartphone.LOGGER.error(e.message, e)
                config = SmartphoneConfig()
            }

            config.save()
            return config
        }

        private fun migrateIgnoreUpgrades(json: com.google.gson.JsonObject) {
            val ignoreUpgrades = json.get("ignoreUpgrades") ?: return
            if (!ignoreUpgrades.isJsonPrimitive || !ignoreUpgrades.asJsonPrimitive.isBoolean) {
                return
            }

            json.add("ignoreUpgrades", JsonArray())
        }
    }

    fun save() {
        val configFile = File(PATH)
        try {
            val fileWriter = FileWriter(configFile)
            GSON.toJson(this, fileWriter)
            fileWriter.flush()
            fileWriter.close()
        } catch (e: Exception) {
            CobblemonSmartphone.LOGGER.error(e.message, e)
        }
    }
}
