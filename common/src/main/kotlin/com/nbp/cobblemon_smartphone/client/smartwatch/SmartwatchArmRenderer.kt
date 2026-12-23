package com.nbp.cobblemon_smartphone.client.smartwatch

import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.PoseStack
import com.nbp.cobblemon_smartphone.client.smartwatch.SmartwatchFit.Companion.PIXEL
import net.minecraft.client.Minecraft
import net.minecraft.client.model.PlayerModel
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeDeformation
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.player.LocalPlayer
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.player.PlayerRenderer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.resources.PlayerSkin
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.entity.player.PlayerModelPart
import org.joml.Matrix4f
import kotlin.math.abs

/**
 * Draws the first-person arm wearing the smartwatch, raised in front of the player.
 *
 * The pose is defined by the watch, in the axes of its 3D model: +X follows the crown, +Y is 12 o'clock
 * and +Z comes out of the screen. The arm is then placed so that its wrist runs through the watch.
 */
object SmartwatchArmRenderer {
    /** Position (blocks) and rotation (degrees) of the watch in front of the camera. */
    private data class Pose(val x: Float, val y: Float, val z: Float, val pitch: Float, val yaw: Float, val roll: Float) {
        fun lerp(to: Pose, t: Float) = Pose(
            x + (to.x - x) * t, y + (to.y - y) * t, z + (to.z - z) * t,
            pitch + (to.pitch - pitch) * t, yaw + (to.yaw - yaw) * t, roll + (to.roll - roll) * t
        )
    }

    /** Camera that saw the watch, kept so the hologram lines up with it. */
    class Frame(val projection: Matrix4f, val view: Matrix4f, val watch: Matrix4f, val screenDepth: Float)

    // Written for the left arm; mirrored for left-handed players, who wear the watch on the right one.
    private val RAISED = Pose(0.02f, -0.295f, -0.76f, -39f, 28f, 35f)
    private val LOWERED = Pose(-0.25f, -0.95f, -0.60f, 5f, 45f, 65f)

    private const val IDLE_ARM_ROLL = 0.1f

    /** Vertical field of view of the hand pass. */
    private const val HAND_FOV = 70.0

    private val wideModel by lazy { vanillaModel(slim = false) }
    private val slimModel by lazy { vanillaModel(slim = true) }

    private var frame: Frame? = null

    /** Camera that saw the watch in this frame, or null if the watch wasn't drawn. */
    fun takeFrame(): Frame? = frame.also { frame = null }

    /** Projection of the hand pass, the one the wheel is laid out for. */
    fun handProjection(): Matrix4f {
        val window = Minecraft.getInstance().window
        return Matrix4f().perspective(
            Math.toRadians(HAND_FOV).toFloat(), window.width.toFloat() / window.height, 0.05f, 128f
        )
    }

    /**
     * Third person: the watch was drawn on the player model, seen by the world camera. The wheel keeps
     * its size on the screen, so the watch is moved to where the hand camera would see it in the same place.
     */
    fun captureWorldFrame(watch: Matrix4f, screenDepth: Float) {
        if (!SmartwatchWheel.isVisible() || !Minecraft.getInstance().gameRenderer.mainCamera.isDetached) return
        val world = RenderSystem.getProjectionMatrix()
        // Shader packs also draw the player in the shadow map, which has no perspective
        if (abs(world.m33()) > 0.5f) return
        val hand = handProjection()
        val clip = Matrix4f(world).mul(RenderSystem.getModelViewMatrix()).mul(watch)
        val seen = Matrix4f(
            clip.m00() / hand.m00(), clip.m01() / hand.m11(), -clip.m03(), 0f,
            clip.m10() / hand.m00(), clip.m11() / hand.m11(), -clip.m13(), 0f,
            clip.m20() / hand.m00(), clip.m21() / hand.m11(), -clip.m23(), 0f,
            clip.m30() / hand.m00(), clip.m31() / hand.m11(), -clip.m33(), 1f
        )
        val behindCamera = seen.m32() > -0.1f
        if (!behindCamera) frame = Frame(hand, Matrix4f(), seen, screenDepth)
    }

    @JvmStatic
    fun render(poseStack: PoseStack, buffer: MultiBufferSource, player: LocalPlayer, light: Int) {
        if (!SmartwatchWheel.isVisible()) return
        val minecraft = Minecraft.getInstance()
        val renderer = minecraft.entityRenderDispatcher.getRenderer(player) as? PlayerRenderer ?: return
        val arm = SmartwatchWearers.watchArm(player)
        val slim = player.skin.model() == PlayerSkin.Model.SLIM
        val fit = SmartwatchFit(arm, slim)
        val watchPose = watchPose(arm, SmartwatchWheel.armProgress())

        frame = Frame(
            Matrix4f(RenderSystem.getProjectionMatrix()),
            Matrix4f(RenderSystem.getModelViewMatrix()).mul(poseStack.last().pose()),
            watchPose,
            fit.screenDepth
        )

        if (!player.isInvisible) {
            poseStack.pushPose()
            poseStack.mulPose(watchPose)
            if (isArmReplaced(renderer, arm)) {
                poseStack.mulPose(fit.watchFromArm())
                drawVanillaArm(poseStack, buffer, player, arm, slim, light)
            } else {
                poseStack.mulPose(watchFromHand(fit, arm, slim))
                if (arm == HumanoidArm.LEFT) {
                    renderer.renderLeftHand(poseStack, buffer, light, player)
                } else {
                    renderer.renderRightHand(poseStack, buffer, light, player)
                }
            }
            poseStack.popPose()
        }

        poseStack.pushPose()
        poseStack.mulPose(watchPose)
        fit.drawWatch(SmartwatchWheel.watch, poseStack, buffer, light)
        poseStack.popPose()
    }

    /** Resource packs with custom entity models can give the player arms that move by themselves, away from the watch. */
    private fun isArmReplaced(renderer: PlayerRenderer, arm: HumanoidArm): Boolean {
        val part = if (arm == HumanoidArm.LEFT) renderer.model.leftArm else renderer.model.rightArm
        return part.javaClass != ModelPart::class.java
    }

    /** Draws the arm of the vanilla player model, with the skin of the player, at the origin of arm space. */
    private fun drawVanillaArm(
        poseStack: PoseStack, buffer: MultiBufferSource, player: LocalPlayer, arm: HumanoidArm, slim: Boolean, light: Int
    ) {
        val model = if (slim) slimModel else wideModel
        val isLeft = arm == HumanoidArm.LEFT
        val skin = player.skin.texture()
        model.getChild(if (isLeft) "left_arm" else "right_arm").apply { loadPose(PartPose.ZERO) }
            .render(poseStack, buffer.getBuffer(RenderType.entitySolid(skin)), light, OverlayTexture.NO_OVERLAY)
        if (player.isModelPartShown(if (isLeft) PlayerModelPart.LEFT_SLEEVE else PlayerModelPart.RIGHT_SLEEVE)) {
            model.getChild(if (isLeft) "left_sleeve" else "right_sleeve").apply { loadPose(PartPose.ZERO) }
                .render(poseStack, buffer.getBuffer(RenderType.entityTranslucent(skin)), light, OverlayTexture.NO_OVERLAY)
        }
    }

    private fun vanillaModel(slim: Boolean): ModelPart =
        LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64).bakeRoot()

    /** Camera space from watch space, both in blocks. */
    private fun watchPose(arm: HumanoidArm, progress: Float): Matrix4f {
        val pose = LOWERED.lerp(RAISED, progress)
        val side = SmartwatchFit.side(arm)
        return Matrix4f()
            .translate(pose.x * side, pose.y, pose.z)
            .rotateX(Math.toRadians(pose.pitch.toDouble()).toFloat())
            .rotateY(Math.toRadians(pose.yaw.toDouble()).toFloat() * side)
            .rotateZ(Math.toRadians(pose.roll.toDouble()).toFloat() * side)
    }

    /** Watch space from the space the vanilla hand is drawn in, which has its own shoulder offset and idle roll. */
    private fun watchFromHand(fit: SmartwatchFit, arm: HumanoidArm, slim: Boolean): Matrix4f {
        val side = SmartwatchFit.side(arm)
        val shoulderY = (if (slim) 2.5f else 2f) * PIXEL
        return fit.watchFromArm()
            .rotateZ(IDLE_ARM_ROLL * side)
            .translate(-side * 5f * PIXEL, -shoulderY, 0f)
    }
}
