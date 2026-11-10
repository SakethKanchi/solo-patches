package app.saketh.patches.webnovel.navigation

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.saketh.patches.shared.Constants.COMPATIBILITY_WEBNOVEL
import app.saketh.patches.webnovel.controls.hookAt
import app.saketh.patches.webnovel.controls.patchControlsRuntime
import app.saketh.patches.webnovel.controls.registerFeature
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod

private const val HOOKS = "Lapp/saketh/extension/navigation/NavigationHooks;"
private const val ACTIVITY = "Landroid/app/Activity;"
private const val VIEW = "Landroid/view/View;"
private const val PARAMS = "Landroidx/constraintlayout/widget/ConstraintLayout\$LayoutParams;"

@Suppress("unused")
val mainNavigationControlsPatch = patch(
    name = "Main navigation controls",
    description = "Adds persistent reorder and show/hide controls for the main bottom tabs. Keeps Library, Profile and native Writing availability intact.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_WEBNOVEL)
    dependsOn(patchControlsRuntime)

    execute {
        registerFeature("navigation_controls")
        val params = mutableClassDefBy(PARAMS)
        // 8.24.2 LayoutParams XML switch: startToEnd=s, startToStart=t, endToStart=u, endToEnd=v.
        // Keep start/end constraints (not left/right), existing weights, sizes and vertical anchors.
        listOf("s", "t", "u", "v").forEach { name ->
            check(params.fields.any { it.name == name && it.type == "I" })
        }
        val hooks = mutableClassDefBy(HOOKS)
        val declaration = hooks.methods.single {
            it.name == "link" && it.parameterTypes == listOf(VIEW, "I", "I") && it.returnType == "V"
        }
        check(AccessFlags.NATIVE.isSet(declaration.accessFlags))
        val link = MutableMethod(ImmutableMethod(
            HOOKS,
            declaration.name,
            declaration.parameters,
            "V",
            declaration.accessFlags and AccessFlags.NATIVE.value.inv(),
            declaration.annotations,
            declaration.hiddenApiRestrictions,
            MutableMethodImplementation(5),
        ))
        // This patch-time bridge needs neither bundled AndroidX nor runtime reflection/JNI.
        // https://developer.android.com/reference/androidx/constraintlayout/widget/ConstraintLayout.LayoutParams
        link.addInstructions(0, """
            invoke-virtual { p0 }, $VIEW->getLayoutParams()Landroid/view/ViewGroup${'$'}LayoutParams;
            move-result-object v0
            check-cast v0, $PARAMS
            const/4 v1, -0x1
            iput v1, v0, $PARAMS->s:I
            iput v1, v0, $PARAMS->t:I
            iput v1, v0, $PARAMS->u:I
            iput v1, v0, $PARAMS->v:I
            if-eqz p1, :start
            iput p1, v0, $PARAMS->s:I
            goto :end
            :start
            iput p1, v0, $PARAMS->t:I
            :end
            if-eqz p2, :parent_end
            iput p2, v0, $PARAMS->u:I
            goto :apply
            :parent_end
            iput p2, v0, $PARAMS->v:I
            :apply
            invoke-virtual { p0, v0 }, $VIEW->setLayoutParams(Landroid/view/ViewGroup${'$'}LayoutParams;)V
            return-void
        """)
        check(hooks.methods.remove(declaration))
        hooks.methods.add(link)

        val main = mutableClassDefBy("Lcom/qidian/Int/reader/MainActivity;")
        val availability = main.methods.single { it.name == "Y2" && it.parameterTypes.isEmpty() && it.returnType == "V" }
        availability.addInstructions(0, "invoke-static/range { p0 .. p0 }, $HOOKS->beforeNative($ACTIVITY)V")
        availability.implementation!!.instructions.withIndex().filter { it.value.opcode == Opcode.RETURN_VOID }
            .map { it.index }.reversed().forEach { index ->
                availability.hookAt(index, "invoke-static/range { p0 .. p0 }, $HOOKS->afterNative($ACTIVITY)V")
            }
        listOf("onResume" to emptyList<String>(), "X2" to listOf("I")).forEach { (name, arguments) ->
            val method = main.methods.single { it.name == name && it.parameterTypes == arguments && it.returnType == "V" }
            method.implementation!!.instructions.withIndex().filter { it.value.opcode == Opcode.RETURN_VOID }
                .map { it.index }.reversed().forEach { index ->
                    method.hookAt(index, "invoke-static/range { p0 .. p0 }, $HOOKS->resume($ACTIVITY)V")
                }
        }
    }
}
