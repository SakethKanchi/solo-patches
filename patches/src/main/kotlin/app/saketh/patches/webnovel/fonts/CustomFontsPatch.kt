package app.saketh.patches.webnovel.fonts

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.methodCall
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.saketh.patches.webnovel.controls.hookAt
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.findFreeRegister
import app.saketh.patches.shared.Constants.COMPATIBILITY_WEBNOVEL
import app.saketh.patches.webnovel.controls.patchControlsRuntime
import app.saketh.patches.webnovel.controls.registerFeature
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction

private const val HOOKS = "Lapp/saketh/extension/fonts/FontHooks;"
private const val TYPEFACE = "Landroid/graphics/Typeface;"
private const val CONTEXT = "Landroid/content/Context;"

@Suppress("unused")
val customFontsPatch = patch(
    name = "Custom fonts",
    description = "Adds separate private TTF/OTF imports for native app text and reader text in Settings > Patch controls.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_WEBNOVEL)
    dependsOn(patchControlsRuntime)

    execute {
        registerFeature("custom_fonts")
        // The reader's empty-selection fallback must not inherit the UI font.
        Fingerprint(
            definingClass = "Lvr/a;",
            name = "z0",
            returnType = "V",
            parameters = emptyList(),
            filters = listOf(methodCall(definingClass = "Lcom/qidian/QDReader/utils/q;", name = "o")),
        ).let { fallback ->
            val index = fallback.instructionMatches.single().index
            val register = fallback.method.getInstruction<FiveRegisterInstruction>(index).registerC
            fallback.method.replaceInstruction(index,
                "invoke-static { v$register }, $HOOKS->readerFallbackTypeface($CONTEXT)$TYPEFACE")
        }
        val fonts = mutableClassDefBy("Lcom/qidian/QDReader/utils/q;")
        val reader = fonts.methods.single { it.name == "k" && it.returnType == TYPEFACE }
        val ui = fonts.methods.filter { it.name in setOf("l", "m", "n", "o") && it.returnType == TYPEFACE }
        check(ui.size == 4)
        (ui + reader).forEach { method ->
            val target = if (method == reader) "readerTypeface" else "uiTypeface"
            method.implementation!!.instructions.withIndex().filter { it.value.opcode == Opcode.RETURN_OBJECT }
                .map { it.index to (it.value as OneRegisterInstruction).registerA }.reversed().forEach { (index, register) ->
                    method.hookAt(index, """
                        invoke-static/range { v$register .. v$register }, $HOOKS->$target($TYPEFACE)$TYPEFACE
                        move-result-object v$register
                    """)
                }
        }

        val helper = mutableClassDefBy("Landroidx/appcompat/widget/AppCompatTextHelper;")
        val viewField = helper.fields.single { it.type == "Landroid/widget/TextView;" }.name
        val signatures: Set<List<CharSequence>> = setOf(
            listOf("Landroid/util/AttributeSet;", "I"),
            listOf(CONTEXT, "I"),
        )
        val setters = helper.methods.filter { it.returnType == "V" && it.parameterTypes in signatures }
        check(setters.size == 2)
        setters.forEach { method ->
            val receiver = method.implementation!!.registerCount - method.parameterTypes.size - 1
            method.implementation!!.instructions.withIndex().filter { it.value.opcode == Opcode.RETURN_VOID }
                .map { it.index }.reversed().forEach { index ->
                    val register = method.findFreeRegister(index, receiver)
                    check(register < 16)
                    method.hookAt(index, """
                        move-object/from16 v$register, p0
                        iget-object v$register, v$register, ${helper.type}->$viewField:Landroid/widget/TextView;
                        invoke-static { v$register }, $HOOKS->apply(Landroid/view/View;)V
                    """)
                }
        }
        // Async resource callbacks must carry the selected face into their posted Runnable.
        helper.methods.single {
            it.returnType == "V" && it.parameterTypes == listOf("Ljava/lang/ref/WeakReference;", TYPEFACE)
        }.addInstructions(0, """
            invoke-static/range { p2 .. p2 }, $HOOKS->uiTypeface($TYPEFACE)$TYPEFACE
            move-result-object p2
        """)
        mutableClassDefBy("Lskin/support/app/SkinCompatDelegate;").methods.filter {
            it.name == "onCreateView" && it.returnType == "Landroid/view/View;"
        }.forEach { method ->
            method.implementation!!.instructions.withIndex().filter { it.value.opcode == Opcode.RETURN_OBJECT }
                .map { it.index to (it.value as OneRegisterInstruction).registerA }.reversed().forEach { (index, register) ->
                    method.hookAt(index, "invoke-static/range { v$register .. v$register }, $HOOKS->apply(Landroid/view/View;)V")
                }
        }
        val changes = mutableClassDefBy(HOOKS).methods.filter { it.name in setOf("importFont", "reset") }
        check(changes.size == 2)
        changes.forEach { method ->
            method.implementation!!.instructions.withIndex().filter { it.value.opcode == Opcode.RETURN_VOID }
                .map { it.index }.reversed().forEach { index ->
                    // Reuse the reader's own paint-cache invalidation before its next screen opens.
                    method.hookAt(index, "invoke-static {}, Lvr/a;->A0()V")
                }
        }
    }
}

