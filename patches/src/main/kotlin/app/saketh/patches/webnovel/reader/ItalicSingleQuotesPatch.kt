package app.saketh.patches.webnovel.reader

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.findFreeRegister
import app.morphe.patcher.util.smali.ExternalLabel
import app.saketh.patches.shared.Constants.COMPATIBILITY_WEBNOVEL
import app.saketh.patches.webnovel.controls.patchControlsRuntime
import app.saketh.patches.webnovel.controls.registerFeature
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val HOOKS = "Lapp/saketh/extension/reader/SingleQuoteStyle;"
private const val LINE_ITEM = "Lcom/qidian/QDReader/readerengine/entity/qd/d;"
private const val WTEXT_VIEW = "Lcom/yuewen/webnovel/wengine/view/WTextView;"

/** Builds a reader paragraph WTextView for page-flip, spread, and vertical scroll modes. */
private object ReaderParagraphViewFingerprint : Fingerprint(
    returnType = "V",
    strings = listOf("generateTextView: type=", "getPaintChapter(...)", "getPaintContent(...)"),
)

/** Builds a paragraph TextView in tap-to-reveal (Galatea) reading mode. */
private object GalateaParagraphViewFingerprint : Fingerprint(
    definingClass = "Lcom/yuewen/webnovel/wengine/flip/WGalateaFlipView;",
    returnType = "Landroid/widget/TextView;",
    parameters = listOf("Landroid/text/SpannableString;", "Z"),
)

@Suppress("unused")
val italicSingleQuotesPatch = patch(
    name = "Italicize single quotes",
    description = "Renders single-quoted phrases ('example' and \u2018example\u2019) in reader chapter text as italic " +
        "without showing the single quote marks. Adds a toggle in Patch controls > Reader.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_WEBNOVEL)
    dependsOn(patchControlsRuntime)

    execute {
        registerFeature("italic_single_quotes")

        // 1. Standard reader modes (page-flip, two-page spread, vertical scroll, continuous scroll).
        ReaderParagraphViewFingerprint.method.apply {
            val instructions = implementation!!.instructions
            val setText = instructions.withIndex().single { (_, instruction) ->
                val call = (instruction as? ReferenceInstruction)?.reference as? MethodReference
                call?.name == "setText" &&
                    call.parameterTypes.map(CharSequence::toString) == listOf("Ljava/lang/CharSequence;") &&
                    call.definingClass in setOf(WTEXT_VIEW, "Landroid/widget/TextView;")
            }
            val paintChapterIndex = instructions.indexOfFirst { instruction ->
                ((instruction as? ReferenceInstruction)?.reference as? StringReference)?.string == "getPaintChapter(...)"
            }
            check(paintChapterIndex > setText.index) { "Expected getPaintChapter after setText" }

            // The boolean getter on LINE_ITEM immediately preceding getPaintChapter identifies chapter titles.
            val isTitle = instructions.subList(0, paintChapterIndex).lastNotNullOf { instruction ->
                val call = (instruction as? ReferenceInstruction)?.reference as? MethodReference
                call?.takeIf {
                    instruction.opcode == Opcode.INVOKE_VIRTUAL &&
                        it.definingClass == LINE_ITEM &&
                        it.parameterTypes.isEmpty() &&
                        it.returnType == "Z"
                }
            }

            val textRegister = when (val call = setText.value) {
                is FiveRegisterInstruction -> call.registerD
                is RegisterRangeInstruction -> call.startRegister + 1
                else -> error("Unexpected setText instruction format: ${call.opcode}")
            }
            val flagRegister = findFreeRegister(setText.index, textRegister)
            check(flagRegister < 256) { "No register available for title check" }

            val original = setText.value
            val existingLabels = original.location.labels.toList()
            addInstructionsWithLabels(
                setText.index,
                """
                    invoke-virtual/range { p1 .. p1 }, $LINE_ITEM->${isTitle.name}()Z
                    move-result v$flagRegister
                    if-nez v$flagRegister, :skip_quotes
                    invoke-static/range { v$textRegister .. v$textRegister }, $HOOKS->apply(Landroid/text/Spannable;)V
                """,
                ExternalLabel("skip_quotes", original),
            )
            val first = implementation!!.instructions[setText.index].location
            existingLabels.forEach { label ->
                original.location.labels.remove(label)
                first.labels.add(label)
            }
        }

        // 2. Tap-to-reveal (Galatea) reading mode.
        GalateaParagraphViewFingerprint.method.apply {
            val original = implementation!!.instructions[0]
            addInstructionsWithLabels(
                0,
                """
                    if-nez p2, :skip_quotes
                    invoke-static/range { p1 .. p1 }, $HOOKS->apply(Landroid/text/Spannable;)V
                """,
                ExternalLabel("skip_quotes", original),
            )
        }
    }
}

private inline fun <T, R : Any> List<T>.lastNotNullOf(transform: (T) -> R?): R {
    for (i in lastIndex downTo 0) {
        transform(this[i])?.let { return it }
    }
    error("No matching element found")
}
