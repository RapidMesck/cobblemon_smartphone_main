package com.nbp.cobblemon_smartphone.client.smartwatch

import net.minecraft.client.model.geom.ModelPart
import net.minecraft.world.entity.HumanoidArm
import org.joml.Matrix3f
import org.joml.Quaternionf
import org.joml.Vector3f
import kotlin.math.asin
import kotlin.math.atan2

/**
 * Third-person version of the gesture: the arm comes up in front of the chest with the watch facing the
 * eyes, and the hologram opens in front of the face.
 *
 * It uses the space of the player model, in pixels: +X to the left of the player, +Y down and -Z to the
 * front. The targets follow the head, as the first-person arm follows the camera.
 */
object SmartwatchPose {
    /** Where the wrist points to, from the neck. Written for the left arm. */
    private val WRIST = Vector3f(0.5f, 3.5f, -7f)

    /** What the watch faces, from the neck. */
    private val EYES = Vector3f(0f, -6f, -5f)

    /** Center of the hologram, from the neck. */
    private val WHEEL = Vector3f(0f, -5f, -12f)

    /** A little of the current animation stays, so the raised arm still sways while walking. */
    private const val STEADINESS = 0.94f

    /** Set while a first-person hand is being drawn: it uses the same model, without the gesture. */
    @JvmStatic
    var isDrawingHand = false

    /** Moves [part] from its current pose to the raised one, by [progress] (0 to 1). */
    @JvmStatic
    fun raise(part: ModelPart, arm: HumanoidArm, head: ModelPart, progress: Float) {
        val side = SmartwatchFit.side(arm)
        val shoulder = Vector3f(part.x, part.y, part.z)
        val wrist = fromHead(head, Vector3f(WRIST.x * side, WRIST.y, WRIST.z))

        // Axes of the raised arm: Y runs along it and the outer side, where the watch is, faces the eyes
        val along = Vector3f(wrist).sub(shoulder).normalize()
        val reached = Vector3f(along).mul(SmartwatchFit.WRIST_PIXELS).add(shoulder)
        val outward = fromHead(head, EYES).sub(reached)
        outward.sub(Vector3f(along).mul(outward.dot(along))).normalize().mul(side)
        val raised = Quaternionf().setFromNormalized(Matrix3f(outward, along, Vector3f(outward).cross(along)))

        val rotation = Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).slerp(raised, progress * STEADINESS)
        setRotation(part, Matrix3f().rotation(rotation))
    }

    /** Model parts turn around X, then Y, then Z. (JOML 1.10.5 gets this conversion wrong for quaternions.) */
    private fun setRotation(part: ModelPart, rotation: Matrix3f) {
        part.setRotation(
            atan2(rotation.m12, rotation.m22),
            asin(-rotation.m02.coerceIn(-1f, 1f)),
            atan2(rotation.m01, rotation.m00)
        )
    }

    /** Center of the hologram, in model pixels. */
    fun wheelCenter(head: ModelPart): Vector3f = fromHead(head, WHEEL)

    fun headRotation(head: ModelPart): Quaternionf = Quaternionf().rotationZYX(head.zRot, head.yRot, head.xRot)

    private fun fromHead(head: ModelPart, point: Vector3f): Vector3f =
        headRotation(head).transform(point, Vector3f()).add(head.x, head.y, head.z)
}
