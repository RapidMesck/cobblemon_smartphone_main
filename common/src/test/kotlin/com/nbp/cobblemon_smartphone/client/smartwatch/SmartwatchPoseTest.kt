package com.nbp.cobblemon_smartphone.client.smartwatch

import net.minecraft.client.model.geom.ModelPart
import net.minecraft.world.entity.HumanoidArm
import org.joml.Quaternionf
import org.joml.Vector3f
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Model space, in pixels: +X to the left of the player, +Y down and -Z to the front. */
class SmartwatchPoseTest {
    private val eyes = Vector3f(0f, -4f, -4f)

    private fun part(x: Float = 0f, y: Float = 0f) = ModelPart(emptyList(), emptyMap()).apply { setPos(x, y, 0f) }

    private fun armPart(arm: HumanoidArm) = part(SmartwatchFit.side(arm) * 5f, 2f)

    private fun rotation(part: ModelPart) = Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot)

    private fun wrist(part: ModelPart): Vector3f =
        rotation(part).transform(Vector3f(0f, SmartwatchFit.WRIST_PIXELS, 0f)).add(part.x, part.y, part.z)

    /** Direction of the outer side of the arm, where the watch is. */
    private fun watchDirection(part: ModelPart, arm: HumanoidArm): Vector3f =
        rotation(part).transform(Vector3f(SmartwatchFit.side(arm), 0f, 0f))

    private fun raised(arm: HumanoidArm, head: ModelPart = part(), progress: Float = 1f) =
        armPart(arm).also { SmartwatchPose.raise(it, arm, head, progress) }

    @Test
    fun `raised arm brings the wrist to the front of the chest`() {
        for (arm in HumanoidArm.entries) {
            val wrist = wrist(raised(arm))
            assertTrue(wrist.z < -4f, "$arm wrist must be in front of the body: $wrist")
            assertTrue(wrist.x * SmartwatchFit.side(arm) in 0f..4f, "$arm wrist must come to the middle: $wrist")
            assertTrue(wrist.y in 0f..7f, "$arm wrist must be at chest height: $wrist")
        }
    }

    @Test
    fun `raised watch faces the eyes`() {
        for (arm in HumanoidArm.entries) {
            val part = raised(arm)
            val toEyes = Vector3f(eyes).sub(wrist(part)).normalize()
            assertTrue(watchDirection(part, arm).dot(toEyes) > 0.8f, "$arm watch must face the eyes")
        }
    }

    @Test
    fun `left and right arms mirror each other`() {
        val left = wrist(raised(HumanoidArm.LEFT))
        val right = wrist(raised(HumanoidArm.RIGHT))
        assertEquals(left.x, -right.x, 1e-3f)
        assertEquals(left.y, right.y, 1e-3f)
        assertEquals(left.z, right.z, 1e-3f)
    }

    @Test
    fun `no progress keeps the pose of the current animation`() {
        val part = armPart(HumanoidArm.LEFT)
        part.setRotation(0.6f, -0.3f, 0.2f)
        SmartwatchPose.raise(part, HumanoidArm.LEFT, part(), 0f)
        assertEquals(0.6f, part.xRot, 1e-4f)
        assertEquals(-0.3f, part.yRot, 1e-4f)
        assertEquals(0.2f, part.zRot, 1e-4f)
    }

    @Test
    fun `arm rises steadily`() {
        val heights = (0..10).map { wrist(raised(HumanoidArm.LEFT, progress = it / 10f)).y }
        heights.zipWithNext { before, after -> assertTrue(after < before, "The wrist must never go back down: $heights") }
    }

    @Test
    fun `gesture follows the head`() {
        val lookingDown = part().apply { xRot = 0.6f }
        val lookingUp = part().apply { xRot = -0.6f }
        assertTrue(wrist(raised(HumanoidArm.LEFT, lookingDown)).y > wrist(raised(HumanoidArm.LEFT, lookingUp)).y)
        assertTrue(SmartwatchPose.wheelCenter(lookingDown).y > SmartwatchPose.wheelCenter(lookingUp).y)

        val turnedLeft = part().apply { yRot = -0.5f }
        assertTrue(SmartwatchPose.wheelCenter(turnedLeft).x > 0f)
    }
}
