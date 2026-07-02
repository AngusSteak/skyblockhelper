package name.modid.client

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.text.ClickEvent
import net.minecraft.text.HoverEvent
import net.minecraft.text.Text
import net.minecraft.util.Formatting

object KatReminderLoop {
    private var tickCounter = 0
    private var lastNotifiedTime = 0L
    private val notificationInterval = 5 * 60 * 1000 // 5 minutes

    fun init() {
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            val player = client.player ?: return@register
            tickCounter++

            if (tickCounter >= 100) { // Check every 5 seconds
                tickCounter = 0
                val status = KatTracker.getStatus() ?: return@register
                val now = System.currentTimeMillis()

                if (now >= status.expiryTime && (now - lastNotifiedTime) > notificationInterval) {

                    // Instantiate the inner Record types directly with their single constructor argument
                    val customClickEvent = ClickEvent.RunCommand("/warp hub")
                    val customHoverEvent = HoverEvent.ShowText(Text.literal("Click to warp to the Hub!"))

                    val commandComponent = Text.literal("(/warp hub)")
                        .formatted(Formatting.AQUA, Formatting.UNDERLINE)
                        .styled { style ->
                            style.withClickEvent(customClickEvent)
                                .withHoverEvent(customHoverEvent)
                        }

                    val notification = Text.literal("[KatReminder] ").formatted(Formatting.GOLD)
                        .append(Text.literal("Your ${status.petName} is ready to be collected! ").formatted(Formatting.GREEN))
                        .append(commandComponent)

                    player.sendMessage(notification, false)

                    lastNotifiedTime = now
                }
            }
        }
    }
}