package net.ririfa.quickec

import org.bukkit.command.Command
import org.bukkit.command.CommandSender

class QuickEC : QuickECPlugin() {
    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        val quickECCommand = QuickECCommand.entries.firstOrNull { it.label == command.name } ?: return false
        executeCommand(quickECCommand, sender, args)
        return true
    }

    override fun onTabComplete(
        sender: CommandSender,
        command: Command,
        alias: String,
        args: Array<out String>
    ): List<String> {
        val quickECCommand = QuickECCommand.entries.firstOrNull { it.label == command.name } ?: return emptyList()
        if (!canUseCommand(quickECCommand, sender)) return emptyList()
        return suggestCommand(quickECCommand, args)
    }
}
