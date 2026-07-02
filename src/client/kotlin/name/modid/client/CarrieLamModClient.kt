package name.modid.client

import net.fabricmc.api.ClientModInitializer

class CarrieLamModClient : ClientModInitializer {
    override fun onInitializeClient() {
        KatTracker.init()
        KatReminderLoop.init()
        WardrobeHandler.init()
        WardrobeCommand.init()
    }
}
