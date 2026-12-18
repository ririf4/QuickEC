package net.ririfa.quickec

import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import org.bukkit.command.CommandSender

class QuickEC : QuickECPlugin() {
    override fun onEnable() {
        super.onEnable()
        for (command in QuickECCommand.entries) {
            registerCommand(command.label, command.description, object : BasicCommand {
                override fun canUse(sender: CommandSender): Boolean = canUseCommand(command, sender)

                override fun execute(source: CommandSourceStack, args: Array<out String>) {
                    executeCommand(command, source.sender, args)
                }

                override fun suggest(source: CommandSourceStack, args: Array<out String>): Collection<String> =
                    suggestCommand(command, args)
            })
        }
    }
}
