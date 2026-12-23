package com.nbp.cobblemon_smartphone.client.smartwatch

import com.mojang.blaze3d.vertex.PoseStack
import com.nbp.cobblemon_smartphone.item.SmartwatchItem
import net.minecraft.client.Minecraft
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.resources.PlayerSkin
import net.minecraft.client.resources.model.ModelResourceLocation
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import org.joml.Matrix4f

/**
 * How the 3D model of the watch sits on the arm of the player model.
 *
 * Watch space follows the 3D model: +X is the crown, +Y is 12 o'clock and +Z comes out of the screen.
 * Arm space is the one of the arm part: +Y goes down to the hand, the outer side of the arm is on +X
 * (left) or -X (right) and the front of the body on -Z. Both are measured in blocks.
 */
class SmartwatchFit(private val arm: HumanoidArm, slim: Boolean) {
    private val side = side(arm)

    /** Slim arms are 3 pixels thick instead of 4, along the axis that comes out of the screen. */
    private val depthScale = if (slim) WATCH_SCALE * 0.75f else WATCH_SCALE

    /** The arm box spans -1..3 (left) or -3..1 (right) around the shoulder; slim ones lose the outer pixel. */
    private val center = side * ((if (slim) 3f else 4f) / 2f - 1f) * PIXEL

    /** Distance from the middle of the wrist to the watch screen. */
    val screenDepth: Float = SCREEN_DEPTH * depthScale

    fun watchFromArm(): Matrix4f = armAxes().translate(-center, -WRIST_Y, 0f)

    fun armFromWatch(): Matrix4f = Matrix4f().translation(center, WRIST_Y, 0f).mul(armAxes().transpose())

    /** Draws the watch at the origin of watch space. */
    fun drawWatch(watch: ItemStack, poseStack: PoseStack, buffer: MultiBufferSource, light: Int) {
        val minecraft = Minecraft.getInstance()
        poseStack.pushPose()
        poseStack.scale(WATCH_SCALE, WATCH_SCALE, depthScale)
        val model = minecraft.modelManager.getModel(ModelResourceLocation(SmartwatchItem.HAND_MODEL, "inventory"))
        minecraft.itemRenderer.render(
            watch, ItemDisplayContext.NONE, false, poseStack, buffer, light, OverlayTexture.NO_OVERLAY, model
        )
        poseStack.popPose()
    }

    /** Columns: where the X, Y and Z axes of the arm point to on the watch. */
    private fun armAxes() = Matrix4f(
        0f, 0f, side, 0f,
        side, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f
    )

    companion object {
        const val PIXEL = 1f / 16f

        /** Two units of the watch model are one player pixel. */
        private const val WATCH_SCALE = 0.5f
        private const val SCREEN_DEPTH = (13.25f - 8f) / 16f

        /** Middle of the wrist, measured from the shoulder. */
        const val WRIST_PIXELS = 7.25f
        private const val WRIST_Y = WRIST_PIXELS * PIXEL

        /** 1 for the left arm and -1 for the right one. */
        fun side(arm: HumanoidArm): Float = if (arm == HumanoidArm.LEFT) 1f else -1f

        fun of(player: AbstractClientPlayer): SmartwatchFit =
            SmartwatchFit(SmartwatchWearers.watchArm(player), player.skin.model() == PlayerSkin.Model.SLIM)
    }
}
