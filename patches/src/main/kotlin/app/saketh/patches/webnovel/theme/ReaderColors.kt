package app.saketh.patches.webnovel.theme

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.util.findFreeRegister
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.smali.ExternalLabel
import app.saketh.patches.webnovel.controls.hookAt
import app.saketh.patches.webnovel.controls.registerFeature
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val HOOKS = "Lapp/saketh/extension/theme/ThemeHooks;"
private const val PREFERENCES = "Lcom/qidian/QDReader/components/setting/QDReaderUserSetting;"

internal fun patchReaderColors() {
    registerFeature("reader_material_you")
    mutableClassDefBy(PREFERENCES).methods.single {
        it.name == "v" && it.parameterTypes.isEmpty() && it.returnType == "I"
    }.mapReturns("recordReaderMode")

    val paints = mutableClassDefBy("Lvr/a;")
    val roles = mapOf("j" to "readerBackground", "p" to "readerText", "i" to "readerText",
        "u" to "readerMuted", "s" to "readerMuted")
    paints.methods.single { it.name == "x0" && it.parameterTypes.isEmpty() }.apply {
        val calls = implementation!!.instructions.withIndex().filter {
            val call = (it.value as? ReferenceInstruction)?.reference as? MethodReference
            call?.definingClass == PREFERENCES && call.name in roles
        }
        check(calls.size == roles.size)
        // Transform renderer inputs, not preference getters: native preset-saving still sees original values.
        calls.reversed().forEach { call ->
            val name = ((call.value as ReferenceInstruction).reference as MethodReference).name
            mapResult(call.index, roles.getValue(name))
        }
    }
    mapOf("C0" to "readerBackground", "D0" to "readerText", "E0" to "readerMuted", "F0" to "readerMuted")
        .forEach { (name, hook) ->
            paints.methods.single { it.name == name && it.parameterTypes == listOf("I") }.addInstructions(0, """
                invoke-static/range { p1 .. p1 }, $HOOKS->$hook(I)I
                move-result p1
            """)
        }

    val backgrounds = mutableClassDefBy("Lf30/a\$a;")
    mapOf(
        "i" to "readerPageBackground(Landroid/widget/FrameLayout;)Z",
        "b" to "readerChromeBackground(Landroid/view/ViewGroup;Landroid/widget/ImageView;)Z",
    ).forEach { (name, hook) ->
        backgrounds.methods.single { it.name == name }.apply {
            val register = findFreeRegister(0)
            check(register < 256)
            val last = if (name == "i") "p1" else "p2"
            addInstructionsWithLabels(0, """
                invoke-static/range { p1 .. $last }, $HOOKS->$hook
                move-result v$register
                if-eqz v$register, :original
                return-void
            """, ExternalLabel("original", 0))
        }
    }

    mutableClassDefBy("Lcom/yuewen/webnovel/wengine/view/WQDHeaderView;").methods.single {
        it.name == "g" && it.parameterTypes.isEmpty()
    }.apply {
        val calls = implementation!!.instructions.withIndex().filter {
            val call = (it.value as? ReferenceInstruction)?.reference as? MethodReference
            call?.definingClass == "Lwp/d;" && call.name in setOf("m", "n")
        }
        check(calls.size == 2)
        calls.reversed().forEach { call ->
            val method = (call.value as ReferenceInstruction).reference as MethodReference
            val register = (call.value as FiveRegisterInstruction).registerC
            val hook = if (method.name == "m") "readerIcon(Landroid/widget/ImageView;)V" else "readerLabel(Landroid/widget/TextView;)V"
            hookAt(call.index + 1, "invoke-static/range { v$register .. v$register }, $HOOKS->$hook")
        }
    }
    mutableClassDefBy("Lcom/yuewen/webnovel/wengine/view/WTextView;").methods.single {
        it.name == "z" && it.parameterTypes == listOf("Landroid/text/SpannableString;")
    }.apply {
        val call = implementation!!.instructions.withIndex().single {
            val reference = (it.value as? ReferenceInstruction)?.reference as? MethodReference
            reference?.definingClass == "Lcom/qidian/QDReader/utils/i;" && reference.name == "d"
        }
        mapResult(call.index, "readerMuted")
    }
    mutableClassDefBy("Lcom/qidian/Int/reader/read/menu/WReaderMenuBottomRowView;").methods.single {
        it.name == "p" && it.parameterTypes == listOf("Z") && it.returnType == "I"
    }.mapReturns("readerSelectionId")
    mutableClassDefBy("Lcom/qidian/QDReader/readerengine/view/menu/MenuThemeView;").methods.single {
        it.name == "d" && it.parameterTypes == listOf("I")
    }.apply {
        val calls = implementation!!.instructions.withIndex().filter {
            val call = (it.value as? ReferenceInstruction)?.reference as? MethodReference
            call?.definingClass == "Lcom/qidian/QDReader/utils/u1;" && call.name == "A"
        }
        check(calls.size == 2)
        calls.reversed().forEach { call ->
            val register = (call.value as FiveRegisterInstruction).registerE
            hookAt(call.index, """
                invoke-static/range { v$register .. v$register }, $HOOKS->readerSelectionId(I)I
                move-result v$register
            """)
        }
    }

    val changes = mutableClassDefBy("Lapp/saketh/extension/controls/PatchControlsActivity;").methods.flatMap { method ->
        method.implementation?.instructions?.withIndex()?.filter {
            val call = (it.value as? ReferenceInstruction)?.reference as? MethodReference
            call?.name == "recreate" && call.parameterTypes.isEmpty()
        }?.map { method to it.index } ?: emptyList()
    }
    check(changes.size == 1)
    // Recreate is reached only after an appearance choice changes, never during early application setup.
    changes.forEach { (method, index) -> method.hookAt(index, "invoke-static {}, Lvr/a;->A0()V") }
}

private fun MutableMethod.mapReturns(hook: String) {
    implementation!!.instructions.withIndex().filter { it.value.opcode == Opcode.RETURN }
        .map { it.index to (it.value as OneRegisterInstruction).registerA }.reversed().forEach { (index, register) ->
            hookAt(index, """
                invoke-static/range { v$register .. v$register }, $HOOKS->$hook(I)I
                move-result v$register
            """)
        }
}

private fun MutableMethod.mapResult(call: Int, hook: String) {
    val result = implementation!!.instructions[call + 1]
    check(result.opcode == Opcode.MOVE_RESULT)
    val register = (result as OneRegisterInstruction).registerA
    hookAt(call + 2, """
        invoke-static/range { v$register .. v$register }, $HOOKS->$hook(I)I
        move-result v$register
    """)
}
