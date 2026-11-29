package com.wl.pacebeat

import com.wl.pacebeat.data.PlanLibrary
import com.wl.pacebeat.data.PlanPresets
import com.wl.pacebeat.data.PlanType
import com.wl.pacebeat.data.Segment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanLibraryTest {
    @Test
    fun renamingOnlyChangesTargetNameAndPreservesSelectionAndSoundConfiguration() {
        val first = PlanPresets.build(PlanType.EASY, "同名计划")
        val second = PlanPresets.build(PlanType.AEROBIC, "同名计划")
        val original = PlanLibrary(listOf(first, second), second.id)
        val renamed = original.rename(first.id, "  周末轻松跑  ")
        assertEquals(first.copy(name = "周末轻松跑"), renamed.plans.first())
        assertEquals(second, renamed.selectedPlan)
        assertEquals(original, original.rename(first.id, "  "))
        assertEquals(original, original.rename("missing", "新名称"))
        assertEquals(24, original.rename(first.id, "长".repeat(30)).plans.first().name.length)
    }

    @Test
    fun deletingSelectedPlanSelectsNextOrPreviousNeighbor() {
        val plans = listOf(PlanType.EASY, PlanType.AEROBIC, PlanType.INTERVALS)
            .map { PlanPresets.build(it) }
        for (index in plans.indices) {
            val deleted = PlanLibrary(plans, plans[index].id).delete(plans[index].id)
            assertEquals(plans.filterIndexed { i, _ -> i != index }, deleted.plans)
            val neighbor = if (index == plans.lastIndex) plans[index - 1] else plans[index + 1]
            assertEquals(neighbor, deleted.selectedPlan)
        }
    }

    @Test
    fun deletingUnselectedPlanPreservesCurrentPlanAndOtherContent() {
        val today = PlanPresets.build(PlanType.AEROBIC)
        val custom = PlanPresets.build(PlanType.INTERVALS)
        val deleted = PlanLibrary(listOf(today, custom), custom.id).delete(today.id)
        assertEquals(listOf(custom), deleted.plans)
        assertEquals(custom, deleted.selectedPlan)
    }

    @Test
    fun deletingLastPlanReplacesItWithFreshEmptyPlan() {
        val original = PlanPresets.build(PlanType.AEROBIC)
        val deleted = PlanLibrary(listOf(original)).delete(original.id)
        assertEquals(1, deleted.plans.size)
        assertNotEquals(original.id, deleted.selectedPlanId)
        assertEquals(PlanType.BLANK, deleted.selectedPlan.type)
        assertTrue(deleted.selectedPlan.segments.isEmpty())
    }

    @Test
    fun deletingOneOfTwoPlansWithSameNameOnlyRemovesTargetId() {
        val first = PlanPresets.build(PlanType.EASY, "我的训练")
        val second = PlanPresets.build(PlanType.EASY, "我的训练")
        val deleted = PlanLibrary(listOf(first, second)).delete(second.id)
        assertEquals(listOf(first), deleted.plans)
        assertEquals(first, deleted.selectedPlan)
    }

    @Test
    fun deletingUnknownPlanDoesNotChangeLibrary() {
        val library = PlanLibrary(listOf(PlanPresets.build(PlanType.EASY)))
        assertEquals(library, library.delete("missing"))
    }

    @Test
    fun creatingBlankOrTemplatePreservesOriginalAndSelectsNewPlan() {
        val original = PlanPresets.build(PlanType.AEROBIC)
        for (type in listOf(PlanType.BLANK, PlanType.INTERVALS)) {
            val created = PlanPresets.build(type)
            val library = PlanLibrary(listOf(original)).create(created)

            assertEquals(listOf(original, created), library.plans)
            assertEquals(created, library.selectedPlan)
            assertEquals(original, library.select(original.id).selectedPlan)
        }
    }

    @Test
    fun plansWithSameNameRemainIndependent() {
        val first = PlanPresets.build(PlanType.BLANK, "我的计划")
        val second = PlanPresets.build(PlanType.BLANK, "我的计划")
        val library = PlanLibrary(listOf(first)).create(second)
        val segment = Segment(name = "快跑", durationSec = 120, spm = 180)
        val updated = library.updateSelected(second.copy(segments = listOf(segment)))

        assertNotEquals(first.id, second.id)
        assertEquals(first, updated.plans.first())
        assertEquals(listOf(segment), updated.selectedPlan.segments)
        assertEquals(first, updated.select(first.id).selectedPlan)
    }

    @Test
    fun replacingSelectedPlanKeepsIdentityAndOtherPlans() {
        val today = PlanPresets.build(PlanType.AEROBIC)
        val custom = PlanPresets.build(PlanType.BLANK)
        val replacement = PlanPresets.build(PlanType.PYRAMID)
        val library = PlanLibrary(listOf(today)).create(custom).updateSelected(replacement)

        assertEquals(2, library.plans.size)
        assertEquals(today, library.plans.first())
        assertEquals(custom.id, library.selectedPlanId)
        assertEquals(replacement.copy(id = custom.id), library.selectedPlan)
    }

    @Test
    fun editingTodayAfterSwitchingBackLeavesNewPlanUntouched() {
        val today = PlanPresets.build(PlanType.AEROBIC)
        val custom = PlanPresets.build(PlanType.INTERVALS)
        val updatedToday = today.copy(segments = today.segments.reversed().dropLast(1))
        val library = PlanLibrary(listOf(today)).create(custom)
            .select(today.id).updateSelected(updatedToday)

        assertEquals(updatedToday, library.selectedPlan)
        assertEquals(custom, library.plans.last())
    }
}
