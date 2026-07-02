package name.modid.client

import com.mojang.brigadier.arguments.IntegerArgumentType
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument

object WardrobeCommand {
    fun init() {
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            dispatcher.register(
                literal("carriewardrobe").then(
                    argument("slot", IntegerArgumentType.integer(1)).executes { ctx ->
                        val slot = IntegerArgumentType.getInteger(ctx, "slot")
                        try { WardrobeHandler.requestSwap(slot) } catch (_: Throwable) { }
                        1
                    }
                )
            )
        }
    }
}
