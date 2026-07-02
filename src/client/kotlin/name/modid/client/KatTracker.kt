package name.modid.client

import com.google.gson.GsonBuilder
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.client.MinecraftClient
import net.minecraft.text.Text
import java.io.File
import java.time.Instant
import java.util.regex.Pattern

data class KatStatus(val petName: String, val expiryTime: Long)

object KatTracker {
    private val saveFile = File(MinecraftClient.getInstance().runDirectory, "config/katreminder/status.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private var currentStatus: KatStatus? = null
    private var pendingPetName: String? = null

    // Regex patterns (unchanged)
    private val startUpgradePattern = Pattern.compile("\\[NPC\\] Kat: I'll get your (.+) upgraded to .+ in no time!")
    private val startTimePattern = Pattern.compile("\\[NPC\\] Kat: Come back in (?:(\\d+)\\s*days?)?\\s*(?:(\\d+)\\s*hours?)?\\s*(?:(\\d+)\\s*minutes?)?\\s*(?:(\\d+)\\s*seconds?)? to pick it up!")
    private val checkProgressPattern = Pattern.compile("\\[NPC\\] Kat: I'm currently taking care of your (.+)!")
    private val checkTimePattern = Pattern.compile("\\[NPC\\] Kat: You can pick it up in (?:(\\d+)\\s*days?)?\\s*(?:(\\d+)\\s*hours?)?\\s*(?:(\\d+)\\s*minutes?)?\\s*(?:(\\d+)\\s*seconds?)?\\.")

    fun init() {
        load()

        // Register for GAME messages (NPCs, System, Commands)
        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            parseChat(message.string.replace(Regex("§."), "").trim())
        }

        // Optional: Register for CHAT messages if server routes NPC chat there
        ClientReceiveMessageEvents.CHAT.register { message, signedMessage, sender, params, timestamp ->
            parseChat(message.string.replace(Regex("§."), "").trim())
        }
    }

    fun getStatus(): KatStatus? = currentStatus

    private fun parseChat(text: String) {
        // Logic remains largely the same
        val startPet = startUpgradePattern.matcher(text)
        val checkPet = checkProgressPattern.matcher(text)

        if (startPet.find()) {
            pendingPetName = startPet.group(1)
            return
        }
        if (checkPet.find()) {
            pendingPetName = checkPet.group(1)
            return
        }

        if (pendingPetName != null) {
            val startTimer = startTimePattern.matcher(text)
            val checkTimer = checkTimePattern.matcher(text)
            val matcher = if (startTimer.find()) startTimer else if (checkTimer.find()) checkTimer else null

            if (matcher != null) {
                val days = matcher.group(1)?.toLongOrNull() ?: 0L
                val hours = matcher.group(2)?.toLongOrNull() ?: 0L
                val minutes = matcher.group(3)?.toLongOrNull() ?: 0L
                val seconds = matcher.group(4)?.toLongOrNull() ?: 0L

                val totalSec = (days * 86400) + (hours * 3600) + (minutes * 60) + seconds
                if (totalSec > 0) {
                    currentStatus = KatStatus(pendingPetName!!, System.currentTimeMillis() + (totalSec * 1000))
                    save()
                }
                pendingPetName = null
            }
        }
    }

    private fun save() {
        if (!saveFile.parentFile.exists()) saveFile.parentFile.mkdirs()
        saveFile.writeText(gson.toJson(currentStatus))
    }

    private fun load() {
        if (saveFile.exists()) {
            runCatching { currentStatus = gson.fromJson(saveFile.readText(), KatStatus::class.java) }
        }
    }
}