package name.modid.client

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.MinecraftClient
import net.minecraft.screen.slot.SlotActionType
import net.minecraft.text.Text
import net.minecraft.network.listener.ClientPacketListener

object WardrobeHandler {
    private var pendingSlot: Int? = null
    private var pendingOpenTime: Long = 0L
    private var pendingDeadline: Long = 0L

    // simple send queue (based on SkyHanni behaviour)
    private var lastMessageSentMillis: Long = 0L
    private val sendQueue: java.util.Queue<String> = java.util.LinkedList()
    private const val messageDelayMs = 300L

    // post-click close scheduling
    private var pendingCloseTime: Long = 0L
    private const val clickCloseDelayMs: Long = 1000L

    fun init() {
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            try { onTick(client) } catch (_: Throwable) { pendingSlot = null }
        }
    }

    private fun canSendInstantly(): Boolean = sendQueue.isEmpty() && System.currentTimeMillis() - lastMessageSentMillis > messageDelayMs

    private fun sendMessageToServer(message: String) {
        val client = MinecraftClient.getInstance()
        if (canSendInstantly()) {
            try {
                client.networkHandler?.dispatchMessage(message)
                lastMessageSentMillis = System.currentTimeMillis()
                return
            } catch (_: Throwable) {
                // fall through to enqueue
            }
        }
        sendQueue.add(message)
    }

    // Copied behaviour from SkyHanni: dispatchMessage prefers command/chat APIs and falls back to packet
    private fun ClientPacketListener.dispatchMessage(message: String) {
        val client = MinecraftClient.getInstance()
        if (message.startsWith("/")) client.player?.networkHandler?.sendChatCommand(message.drop(1))

        try {
            val m = this.javaClass.methods.firstOrNull { it.name == "sendChatMessage" && it.parameterTypes.size == 1 && it.parameterTypes[0] == String::class.java }
            if (m != null) { m.invoke(this, message); return }
        } catch (_: Throwable) { }

    }

    /**
     * Request a wardrobe swap: sends /wardrobe via the client's network handler,
     * waits openDelayMs before attempting a client-side click, and times out after 3000ms.
     */
    fun requestSwap(slot: Int, openDelayMs: Long = 1200L) {
        val client = MinecraftClient.getInstance()
        val now = System.currentTimeMillis()
        // Use local send queue to avoid spamming chat — mimic SkyHanni's approach
        sendMessageToServer("/wardrobe")
        pendingSlot = slot
        pendingOpenTime = now + openDelayMs
        pendingDeadline = now + 3000L
        say(client, "Opened /wardrobe (best-effort). Will try client-side click after ${openDelayMs}ms.")
    }

    private fun onTick(client: MinecraftClient) {
        // process send queue first (respect message delay)
        try {
            if (sendQueue.isNotEmpty() && System.currentTimeMillis() - lastMessageSentMillis > messageDelayMs) {
                val next = sendQueue.poll()
                next?.let {
                    client.networkHandler?.dispatchMessage(it)
                    lastMessageSentMillis = System.currentTimeMillis()
                }
            }
        } catch (_: Throwable) { /* ignore */ }

        // handle scheduled GUI close
        try {
            if (pendingCloseTime > 0L && System.currentTimeMillis() >= pendingCloseTime) {
                try { client.player?.closeHandledScreen() } catch (_: Throwable) { }
                pendingCloseTime = 0L
            }
        } catch (_: Throwable) { pendingCloseTime = 0L }

        val slot = pendingSlot ?: return
        val now = System.currentTimeMillis()
        if (now > pendingDeadline) { pendingSlot = null; return }
        if (now < pendingOpenTime) return
        if (client.currentScreen == null) return
        if (tryClickWardrobeGuiSlot(client, slot)) pendingSlot = null
    }

    private fun tryClickWardrobeGuiSlot(client: MinecraftClient, wardrobeSlotIndex: Int): Boolean {
        val player = client.player ?: return false
        val handler = player.currentScreenHandler ?: return false

        // yarn mapping: handler.syncId is available
        val syncId = handler.syncId

        // Wardrobe slots 1..9 typically map to container slots 36..44
        val guiSlot = 36 + (wardrobeSlotIndex - 1)

        val im = client.interactionManager ?: return false
        return try {
            im.clickSlot(syncId, guiSlot, 0, SlotActionType.PICKUP, player)
            // schedule closing the screen after a short delay to allow server processing
            pendingCloseTime = System.currentTimeMillis() + clickCloseDelayMs
            say(client, "Client-side wardrobe click performed; will close GUI in ${clickCloseDelayMs}ms (slot $wardrobeSlotIndex -> guiSlot $guiSlot)")
            true
        } catch (_: Throwable) {
            // If native approach fails, close the GUI immediately and report failure
            try { client.player?.closeHandledScreen() } catch (_: Throwable) { }
            say(client, "Client-side wardrobe click failed; closed GUI.")
            false
        }
    }


    private fun say(client: MinecraftClient, msg: String) {
        try { if (client.player != null) client.inGameHud.chatHud.addMessage(Text.of("[Carrie] $msg")); println("[Carrie] $msg") } catch (_: Throwable) { println("[Carrie] $msg") }
    }
}
