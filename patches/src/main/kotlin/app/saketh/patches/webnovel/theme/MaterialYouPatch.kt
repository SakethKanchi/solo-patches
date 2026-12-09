package app.saketh.patches.webnovel.theme

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.saketh.patches.shared.Constants.COMPATIBILITY_WEBNOVEL
import app.saketh.patches.webnovel.controls.hookAt
import app.saketh.patches.webnovel.controls.registerFeature
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val HOOKS = "Lapp/saketh/extension/theme/ThemeHooks;"

@Suppress("unused")
val materialYouPatch = patch(
    name = "Material You colors",
    description = "Adds wallpaper-based native app colors and a separate reader page/text palette on Android 12+. Preserves saved reader presets and layouts.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_WEBNOVEL)
    dependsOn(themeHooksPatch)

    execute {
        registerFeature("material_you")
        registerFeature("reader_material_you")
        val navigation = "Lcom/qidian/Int/reader/view/MainPageTabItemView;"
        val tabs = mutableClassDefBy(navigation)
        // setActive(Boolean) stores the tab's selected flag first.
        val selected = tabs.methods.single { method ->
            method.parameterTypes == listOf("Z") && method.returnType == "V" &&
                method.implementation?.instructions.orEmpty().any { it.isImageResourceCall() }
        }.implementation!!.instructions.first { it.opcode == Opcode.IPUT_BOOLEAN }
            .let { ((it as ReferenceInstruction).reference as FieldReference).name }
        // Tabs with a custom navigation skin take the classic path: skin-resolved icons, no indicator.
        val classic = tabs.methods.filter { method ->
            val instructions = method.implementation?.instructions.orEmpty()
            instructions.any { it.isImageResourceCall() } && instructions.any { it.isSkinIconCall() }
        }
        check(classic.size == 2) { "Expected selection and recolor tab icon updates, found ${classic.map { it.name }}" }
        classic.forEach { method ->
            method.apply {
                check(implementation!!.registerCount < 16)
                val call = implementation!!.instructions.withIndex().single { it.value.isImageResourceCall() }
                val registers = call.value as FiveRegisterInstruction
                // The stock resource ID is dead here. Keep the Glide branch's labels after this hook.
                addInstructions(call.index + 1, """
                    iget-boolean v${registers.registerD}, p0, $navigation->$selected:Z
                    invoke-static { v${registers.registerC}, v${registers.registerD} }, $HOOKS->navigationIcon(Landroid/widget/ImageView;Z)V
                """)
            }
        }
        // Stock tabs use the indicator style, whose fixed accent colors bypass the skin resolver.
        // It is the only void, parameterless tab method that colors both the label and the icon tint.
        tabs.methods.single { method ->
            val calls = method.implementation?.instructions.orEmpty()
                .mapNotNull { ((it as? ReferenceInstruction)?.reference as? MethodReference)?.name }
            method.parameterTypes.isEmpty() && method.returnType == "V" && "setTextColor" in calls &&
                "setImageTintList" in calls && "setBackground" in calls && "setImageResource" in calls
        }.apply {
            val instructions = implementation!!.instructions
            val binding = instructions.firstNotNullOf {
                ((it as? ReferenceInstruction)?.reference as? MethodReference)?.takeIf { call ->
                    call.definingClass == navigation && call.parameterTypes.isEmpty() && call.returnType.startsWith("L")
                }
            }
            val icon = instructions.firstNotNullOf {
                ((it as? ReferenceInstruction)?.reference as? FieldReference)?.takeIf { field ->
                    field.definingClass == binding.returnType && field.type == "Landroidx/appcompat/widget/AppCompatImageView;"
                }
            }
            instructions.withIndex().filter { it.value.opcode == Opcode.RETURN_VOID }.map { it.index }.reversed().forEach { index ->
                hookAt(index, """
                    invoke-direct { p0 }, $binding
                    move-result-object v0
                    iget-object v0, v0, $icon
                    invoke-static { p0, v0 }, $HOOKS->indicatorNavigation(Landroid/view/View;Landroid/widget/ImageView;)V
                """)
            }
        }
    }
}

private fun Instruction.isSkinIconCall(): Boolean {
    val reference = (this as? ReferenceInstruction)?.reference as? MethodReference
    return reference?.definingClass == "Lcom/qidian/QDReader/utils/i;" && reference.parameterTypes.map(CharSequence::toString) == listOf("I") &&
        reference.returnType == "I"
}

private fun Instruction.isImageResourceCall(): Boolean {
    val reference = (this as? ReferenceInstruction)?.reference as? MethodReference
    return reference?.definingClass == "Landroidx/appcompat/widget/AppCompatImageView;" &&
        reference.name == "setImageResource"
}
