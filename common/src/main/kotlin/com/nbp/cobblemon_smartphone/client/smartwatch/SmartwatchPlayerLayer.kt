package com.nbp.cobblemon_smartphone.client.smartwatch

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.nbp.cobblemon_smartphone.client.smartwatch.HologramWheel.argb
import com.nbp.cobblemon_smartphone.client.smartwatch.HologramWheel.quad
import com.nbp.cobblemon_smartphone.client.smartwatch.SmartwatchFit.Companion.PIXEL
import com.nbp.cobblemon_smartphone.theme.SmartphoneAppIconRenderer.mixRgb
import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.client.model.PlayerModel
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.RenderLayerParent
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.HumanoidArm
import org.joml.Matrix4f
import org.joml.Vector3f
import kotlin.math.cos
import kotlin.math.sin

/**
 * The smartwatch on the arm of the player model, plus the hologram that others see while its owner uses
 * the wheel. For the owner, [SmartwatchHologramRenderer] projects the real wheel out of this same watch.
 */
class SmartwatchPlayerLayer(
    renderer: RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>
) : RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>(renderer) {

    override fun render(
        poseStack: PoseStack, buffer: MultiBufferSource, light: Int, player: AbstractClientPlayer,
        limbSwing: Float, limbSwingAmount: Float, partialTick: Float, ageInTicks: Float, netHeadYaw: Float, headPitch: Float
    ) {
        if (player.isInvisible) return
        val watch = SmartwatchWearers.watchOf(player) ?: return
        val fit = SmartwatchFit.of(player)
        val arm = if (SmartwatchWearers.watchArm(player) == HumanoidArm.LEFT) parentModel.leftArm else parentModel.rightArm
        val model = Matrix4f(poseStack.last().pose())

        poseStack.pushPose()
        arm.translateAndRotate(poseStack)
        poseStack.mulPose(fit.armFromWatch())
        fit.drawWatch(watch, poseStack, buffer, light)
        val watchSpace = Matrix4f(poseStack.last().pose())
        poseStack.popPose()

        if (SmartwatchWearers.isLocal(player)) {
            SmartwatchArmRenderer.captureWorldFrame(watchSpace, fit.screenDepth)
        } else {
            SmartwatchWearers.remote(player)?.let { drawHologram(it, player, model, watchSpace, fit.screenDepth, buffer) }
        }
    }

    private fun drawHologram(
        wearer: SmartwatchWearers.RemoteWearer, player: AbstractClientPlayer, model: Matrix4f, watch: Matrix4f, screenDepth: Float,
        buffer: MultiBufferSource
    ) {
        val strength = WheelTimeline.hologram(wearer.progress)
        val hologram = wearer.hologram ?: return
        if (strength <= 0f || Minecraft.getInstance().entityRenderDispatcher.distanceToSqr(player) > MAX_DISTANCE_SQR) return

        val time = Util.getMillis() / 1000f
        val glow = mixRgb(hologram.color, WHITE, 0.3f)
        val palette = HologramPalette(hologram.color, glow, body = mixRgb(hologram.color, 0x000000, 0.8f), accent = glow)
        wearer.highlight.update(hologram.sector.takeIf { wearer.isOpen })

        // The wheel grows out of the watch into its place, as in first person
        val growth = WheelTimeline.easeOut(strength)
        val center = model.transformPosition(SmartwatchPose.wheelCenter(parentModel.head).mul(PIXEL))
        val position = watch.transformPosition(Vector3f(0f, 0f, screenDepth)).lerp(center, growth)
        val wheel = Matrix4f(model)
            .rotate(SmartwatchPose.headRotation(parentModel.head))
            .rotateX(TILT)
            .scale(UNIT * (0.1f + 0.9f * growth))
            .scale(-1f, 1f, 1f) // The model has +X to the left of the player
            .setTranslation(position)
        // The outlines and the apps are layered over the glass: keep them on the side that is being looked at
        val seenFromBehind = wheel.transformDirection(Vector3f(0f, 0f, 1f)).dot(position) > 0f
        if (seenFromBehind) wheel.scale(1f, 1f, -1f)

        val out = GlowingVertices(buffer.getBuffer(RenderType.entityTranslucentEmissive(WHITE_TEXTURE)))
        HologramWheel.beam(out, watch, screenDepth, wheel, glow, strength * HologramWheel.flicker(time))
        HologramWheel.panels(out, wheel, palette, wearer.highlight, strength, opacity = 0.6f)
        HologramWheel.lines(out, wheel, palette, wearer.highlight, strength, time)
        // Blank apps: what is on the wheel is only for whoever wears the watch
        for (index in 0 until WheelPages.SECTORS) {
            val lit = wearer.highlight[index]
            val angle = index * HologramWheel.SECTOR_ANGLE
            val radius = HologramWheel.ICON_RING + lit * HologramWheel.POP
            val x = sin(angle) * radius
            val y = -cos(angle) * radius
            val color = argb(mixRgb(glow, WHITE, 0.4f + 0.6f * lit), (0.6f + 0.4f * lit) * HologramWheel.reveal(index, strength))
            out.quad(wheel, x - APP_SIZE, y - APP_SIZE, x + APP_SIZE, y + APP_SIZE, 1f, color)
        }
    }

    /** Completes colored vertices with what the entity format needs to draw them at full brightness. */
    private class GlowingVertices(private val out: VertexConsumer) : VertexConsumer {
        override fun addVertex(x: Float, y: Float, z: Float): VertexConsumer = apply { out.addVertex(x, y, z) }

        override fun setColor(red: Int, green: Int, blue: Int, alpha: Int): VertexConsumer = apply {
            out.setColor(red, green, blue, alpha)
                .setUv(0.5f, 0.5f)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0f, 1f, 0f)
        }

        override fun setUv(u: Float, v: Float): VertexConsumer = this
        override fun setUv1(u: Int, v: Int): VertexConsumer = this
        override fun setUv2(u: Int, v: Int): VertexConsumer = this
        override fun setNormal(x: Float, y: Float, z: Float): VertexConsumer = this
    }

    private companion object {
        val WHITE_TEXTURE: ResourceLocation = ResourceLocation.withDefaultNamespace("textures/misc/white.png")
        const val WHITE = 0xFFFFFF
        const val MAX_DISTANCE_SQR = 48.0 * 48.0

        /** Same apparent size as the wheel in first person. */
        const val UNIT = 0.0036f
        const val APP_SIZE = 7f
        val TILT = Math.toRadians(8.0).toFloat()
    }
}
