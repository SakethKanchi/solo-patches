package app.saketh.patches.webnovel.reader

import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.findFreeRegister
import app.saketh.patches.shared.Constants.COMPATIBILITY_WEBNOVEL
import app.saketh.patches.webnovel.controls.patchControlsRuntime
import app.saketh.patches.webnovel.controls.registerFeature
import app.saketh.patches.webnovel.controls.whenEnabled

private const val READER = "Lcom/qidian/Int/reader/wengine/NewWReaderActivity;"

@Suppress("unused")
val disableRewardTimerPatch = patch(
    name = "Disable reader reward timer",
    description = "Adds a switch to hide the reader's corner widget and stop its timer. Reading rewards from this timer stop while disabled.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_WEBNOVEL)
    dependsOn(patchControlsRuntime)

    execute {
        registerFeature("disable_reward_timer")
        val reader = mutableClassDefBy(READER)
        // Both native entry points construct the same controller; all other uses are null-safe.
        listOf("v2", "updateFarmingReward").forEach { name ->
            reader.methods.single { it.name == name && it.parameterTypes.isEmpty() && it.returnType == "V" }
                .whenEnabled("disableRewardTimer", "return-void")
        }
        val resume = reader.methods.single { it.name == "onResume" && it.parameterTypes.isEmpty() }
        val register = resume.findFreeRegister(0)
        // Dispose an already-open reader's ticker and Handler through its native teardown.
        // Continue the rest of onResume, including independent reading statistics.
        resume.whenEnabled("disableRewardTimer", """
            iget-object v$register, p0, $READER->I:Lmm/u;
            if-eqz v$register, :original
            invoke-virtual { v$register }, Lmm/u;->y()V
            const/4 v$register, 0x0
            iput-object v$register, p0, $READER->I:Lmm/u;
        """)
    }
}
