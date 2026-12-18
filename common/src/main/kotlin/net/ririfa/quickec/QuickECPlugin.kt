@file:Suppress("DuplicatedCode")

package net.ririfa.quickec

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import net.ririfa.langman.LangMan
import net.ririfa.langman.LangManBuilder
import net.ririfa.langman.LangManLoader
import net.ririfa.langman.TextFactory
import net.ririfa.langman.ext.yaml.YamlFileLoader
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.command.CommandSender
import org.bukkit.command.ConsoleCommandSender
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.permissions.PermissionDefault
import org.bukkit.plugin.java.JavaPlugin
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.yaml.snakeyaml.Yaml
import java.io.IOException
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.UUID

@Suppress("unused")
abstract class QuickECPlugin : JavaPlugin(), Listener {
    companion object {
        const val PLUGIN_ID = "quickec"

        private const val REQUIRE_ENDER_CHEST = "require-ender-chest"
        private const val PERMISSION = "permission"
        private const val RESET_DEFAULT = "default"
        private const val ADMIN_PERMISSION = "quickec.admin"
        private const val OPEN_SELF = "quickec.open.self"
        private const val OPEN_OTHERS = "quickec.open.others"
        private const val IGNORE_INVENTORY = "quickec.open.ignore_inventory"
        private const val OPEN_CLICK = "quickec.open.click"
        private val permissionNodes = listOf(OPEN_SELF, OPEN_OTHERS, IGNORE_INVENTORY, OPEN_CLICK, ADMIN_PERMISSION)
        private val permissionDefaults = PermissionDefault.entries.associateBy(::permissionDefaultName)

        private fun permissionDefaultName(value: PermissionDefault): String = value.name.lowercase().replace('_', '-')

        val logger: Logger = LoggerFactory.getLogger("QuickEC")
    }

    protected enum class QuickECCommand(val label: String, val description: String) {
        SELF("ec", "Open your ender chest"),
        OTHER("uec", "Open another player's ender chest"),
        ADMIN("quickec", "Manage QuickEC settings")
    }

    private val declaredPermissionDefaults = mutableMapOf<String, PermissionDefault>()

    lateinit var LM: LangMan<QuickECMSGProvider, Component>

    val langDir = dataFolder.resolve("lang")
    val availableLang = listOf("en", "ja", "zh", "ko", "de", "es", "fr", "it")

    override fun onLoad() {
        extractLangFiles()
        val loader = YamlFileLoader<QuickECMSGProvider, Component> { inputStream -> Yaml().load(inputStream) }
        val resourceRoot = "/assets/$PLUGIN_ID/lang"
        LM = LangManBuilder.new<QuickECMSGProvider, Component>()
            .fromClass(javaClass)
            .fromResource(resourceRoot)
            .toPath(langDir.toPath())
            .withMessageKey(QECT::class.java)
            .withType(loader)
            .registerTextFactory(componentFactory)
            .withLanguage(availableLang)
            .debug(true)
            .build()

        // Supply new keys from the JAR without replacing customized language files.
        val keys = LangManLoader.flattenMessageKeys<QuickECMSGProvider, Component>(QECT::class)
        for (language in availableLang) {
            val translations = LM.messages.getOrPut(language) { mutableMapOf() }
            javaClass.getResourceAsStream("$resourceRoot/$language.yml")?.use { resource ->
                loader.resolve(loader.parse(resource), keys).forEach { (key, text) ->
                    translations.putIfAbsent(key, text)
                }
            }
        }
    }

    override fun onEnable() {
        for (node in permissionNodes) {
            val permission = checkNotNull(server.pluginManager.getPermission(node)) { "Missing permission $node" }
            declaredPermissionDefaults[node] = permission.default
            val configured = config.getString("permission-defaults.$node") ?: continue
            val value = permissionDefaults[configured]
            if (value == null) {
                Companion.logger.warn("Ignoring invalid default '{}' for {}", configured, node)
            } else {
                permission.default = value
            }
        }
        server.pluginManager.registerEvents(this, this)
    }

    protected fun canUseCommand(command: QuickECCommand, sender: CommandSender): Boolean =
        command != QuickECCommand.ADMIN || sender is ConsoleCommandSender || sender.hasPermission(ADMIN_PERMISSION)

    protected fun executeCommand(command: QuickECCommand, sender: CommandSender, args: Array<out String>) {
        if (command == QuickECCommand.ADMIN) {
            if (!canUseCommand(command, sender)) {
                sendLocalized(sender, QECT.Main.Admin.NO_PERMISSION)
                return
            }
            when (args.firstOrNull()) {
                REQUIRE_ENDER_CHEST -> manageInventoryRequirement(sender, args)
                PERMISSION -> managePermission(sender, args)
                else -> sendLocalized(sender, QECT.Main.Admin.USAGE)
            }
            return
        }

        if (sender !is Player) {
            sendLocalized(sender, QECT.Main.Command.THIS_COMMAND_IS_ONLY_FOR_PLAYERS)
            return
        }

        if (command == QuickECCommand.SELF) openOwnChest(sender, args) else openOtherChest(sender, args)
    }

    protected fun suggestCommand(command: QuickECCommand, args: Array<out String>): List<String> {
        if (command == QuickECCommand.ADMIN) {
            return when {
                args.size <= 1 -> listOf(REQUIRE_ENDER_CHEST, PERMISSION)
                args.size == 2 && args[0] == REQUIRE_ENDER_CHEST -> listOf("on", "off")
                args.size == 2 && args[0] == PERMISSION -> permissionNodes
                args.size == 3 && args[0] == PERMISSION && args[1] in permissionNodes ->
                    permissionDefaults.keys + RESET_DEFAULT
                else -> emptyList()
            }.filter { it.startsWith(args.lastOrNull().orEmpty()) }
        }
        if (args.size > 1) return emptyList()

        return if (command == QuickECCommand.SELF) listOf("help") else Bukkit.getOnlinePlayers().map { it.name }
    }

    private fun manageInventoryRequirement(sender: CommandSender, args: Array<out String>) {
        val enabled = when (args.getOrNull(1)) {
            null -> config.getBoolean(REQUIRE_ENDER_CHEST, true)
            "on" -> true
            "off" -> false
            else -> null
        }
        if (enabled == null || args.size > 2) {
            sendLocalized(sender, QECT.Main.Admin.INVENTORY_USAGE)
            return
        }
        if (args.size == 2 && !trySaveSetting(sender, REQUIRE_ENDER_CHEST, enabled)) return
        sendLocalized(sender, QECT.Main.Admin.INVENTORY_STATUS, mapOf("value" to if (enabled) "on" else "off"))
    }

    private fun managePermission(sender: CommandSender, args: Array<out String>) {
        val node = args.getOrNull(1)
        if (node == null || node !in permissionNodes || args.size > 3) {
            sendLocalized(sender, QECT.Main.Admin.PERMISSION_USAGE)
            return
        }

        val manager = server.pluginManager
        val permission = checkNotNull(manager.getPermission(node)) { "Missing permission $node" }
        val input = args.getOrNull(2)
        if (input != null) {
            val value = if (input == RESET_DEFAULT) declaredPermissionDefaults[node] else permissionDefaults[input]
            if (value == null) {
                sendLocalized(sender, QECT.Main.Admin.INVALID_PERMISSION_VALUE)
                return
            }
            val override = input.takeUnless { it == RESET_DEFAULT }
            if (!trySaveSetting(sender, "permission-defaults.$node", override)) return

            val previous = permission.default
            permission.default = value
            for (op in listOf(false, true)) {
                // Bukkit may only refresh subscribers that gain a default permission.
                if (previous.getValue(op) && !value.getValue(op)) {
                    manager.getDefaultPermSubscriptions(op).forEach { it.recalculatePermissions() }
                }
            }
            if (node == ADMIN_PERMISSION) server.onlinePlayers.forEach { it.updateCommands() }
        }
        sendLocalized(
            sender,
            QECT.Main.Admin.PERMISSION_STATUS,
            mapOf("node" to node, "value" to permissionDefaultName(permission.default))
        )
    }

    private fun trySaveSetting(sender: CommandSender, key: String, value: Any?): Boolean = try {
        saveSetting(key, value)
        true
    } catch (e: IOException) {
        Companion.logger.error("Failed to save QuickEC settings", e)
        sendLocalized(sender, QECT.Main.Admin.SAVE_FAILED)
        false
    }

    private fun sendLocalized(sender: CommandSender, key: QECT, args: Map<String, String> = emptyMap()) {
        val message = if (sender is Player) sender.adapt().getMessage(key, args) else LM.getMessage(key, args, "en")
        sender.sendMessage(message)
    }

    private fun saveSetting(key: String, value: Any?) {
        val previous = config.get(key)
        val directory = Files.createDirectories(dataFolder.toPath())
        val temporary = Files.createTempFile(directory, "config-", ".yml")
        config.set(key, value)
        try {
            config.save(temporary.toFile())
            Files.move(temporary, directory.resolve("config.yml"), ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (e: IOException) {
            config.set(key, previous)
            try {
                Files.deleteIfExists(temporary)
            } catch (cleanup: IOException) {
                e.addSuppressed(cleanup)
            }
            throw e
        }
    }

    private fun openOwnChest(player: Player, args: Array<out String>) {
        if (args.firstOrNull() == "help") {
            sendHelp(player)
            return
        }
        if (config.getBoolean(REQUIRE_ENDER_CHEST, true) &&
            !player.hasPermission(IGNORE_INVENTORY) && !player.inventory.contains(Material.ENDER_CHEST)
        ) {
            player.sendMessage(player.adapt().getMessage(QECT.Main.Command.NO_ENDER_CHEST_IN_INVENTORY))
            return
        }
        if (!player.hasPermission(OPEN_SELF)) {
            player.sendMessage(player.adapt().getMessage(QECT.Main.Message.NO_PERMISSION, OPEN_SELF))
            return
        }
        player.openInventory(player.enderChest)
    }

    private val uuidPattern = Regex(
        "^[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}$"
    )

    private fun openOtherChest(player: Player, args: Array<out String>) {
        val targetName = args.firstOrNull()

        if (targetName == null || targetName == "help") {
            sendHelp(player)
            return
        }

        if (!player.hasPermission(OPEN_OTHERS)) {
            player.sendMessage(
                player.adapt().getMessage(
                    QECT.Main.Message.NO_PERMISSION,
                    OPEN_OTHERS
                )
            )
            return
        }

        if (targetName.isBlank()) {
            player.sendMessage(player.adapt().getMessage(QECT.Main.Command.NO_PLAYER_PROVIDED))
            return
        }

        val target = when {
            uuidPattern.matches(targetName) ->
                Bukkit.getPlayer(UUID.fromString(targetName))

            '-' in targetName -> {
                player.sendMessage(player.adapt().getMessage(QECT.Main.Message.INVALID_UUID))
                return
            }

            else -> Bukkit.getPlayerExact(targetName)
        }

        if (target == null) {
            player.sendMessage(player.adapt().getMessage(QECT.Main.Command.PLAYER_NOT_FOUND))
            return
        }

        player.openInventory(target.enderChest)
    }

    @EventHandler
    fun onPlayerInteract(event: PlayerInteractEvent) {
        val player = event.player

        // If you're sneaking, you can put the ender chest.
        if (Material.ENDER_CHEST in listOf(
                player.inventory.itemInMainHand.type,
                player.inventory.itemInOffHand.type
        ) && !player.isSneaking && event.action.isRightClick) {
            if (player.hasPermission(OPEN_CLICK)) {
                event.isCancelled = true
                player.openInventory(player.enderChest)
            }
        }
    }

    private fun sendHelp(player: Player) {
        val p = player.adapt()
        val headerComponent = p.getMessage(QECT.Main.Help.HELP_HEADER)
            .color(NamedTextColor.GOLD)
            .decorate(TextDecoration.BOLD)

        val hStartComponent = Component.text("=======").color(NamedTextColor.GOLD)
        val hEndComponent = Component.text("=======").color(NamedTextColor.GOLD)

        val commands = listOf(
            "ec" to QECT.Main.Help.EC_COMMAND,
            "uec" to QECT.Main.Help.UEC_COMMAND
        )

        player.sendMessage(hStartComponent.append(headerComponent).append(hEndComponent))

        commands.forEach { (command, key) ->
            player.sendMessage(
                if (key == QECT.Main.Help.UEC_COMMAND) {
                    Component.text("$command - ").append(p.getMessage(key, OPEN_OTHERS))
                        .color(NamedTextColor.GREEN)
                } else {
                    Component.text("$command - ").append(p.getMessage(key))
                        .color(NamedTextColor.GREEN)
                }
            )
        }

        player.sendMessage(p.getMessage(QECT.Main.Help.HELP_FOOTER).color(NamedTextColor.GOLD))
    }

    private fun extractLangFiles() {
        try {
            if (!Files.exists(langDir.toPath())) {
                Files.createDirectories(langDir.toPath())
            }

            val devSourceDir = Paths.get("build/resources/main/assets/quickec/lang")
            if (Files.exists(devSourceDir)) {
                copyLanguageFiles(devSourceDir, langDir.toPath())
                return
            }

            val langPath = "assets/quickec/lang/"
            val classLoader = this::class.java.classLoader
            val resourceUrl = classLoader.getResource(langPath)

            if (resourceUrl == null) {
                Companion.logger.error("Failed to find language directory in JAR: $langPath")
                return
            }

            val uri = resourceUrl.toURI()
            val fs = if (uri.scheme == "jar") FileSystems.newFileSystem(uri, emptyMap<String, Any>()) else null
            val langDirPath = Paths.get(uri)

            copyLanguageFiles(langDirPath, langDir.toPath())

            fs?.close()
        } catch (e: Exception) {
            Companion.logger.error("Failed to extract language files", e)
        }
    }

    private fun copyLanguageFiles(sourceDir: Path, targetDir: Path) {
        Files.walk(sourceDir).use { paths ->
            paths.filter { Files.isRegularFile(it) && it.toString().endsWith(".yml") }.forEach { resourceFile ->
                val targetFile = targetDir.resolve(resourceFile.fileName.toString())
                if (!Files.exists(targetFile)) {
                    Files.copy(resourceFile, targetFile)
                }
            }
        }
    }

    private val componentFactory = object : TextFactory<Component> {
        override val clazz: Class<Component>
            get() = Component::class.java

        override fun invoke(text: String): Component {
            return Component.text(text)
        }
    }
}
