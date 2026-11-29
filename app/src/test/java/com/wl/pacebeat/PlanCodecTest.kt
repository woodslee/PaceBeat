package com.wl.pacebeat

import com.wl.pacebeat.data.PlanCodec
import com.wl.pacebeat.data.PlanLibrary
import com.wl.pacebeat.data.PlanPresets
import com.wl.pacebeat.data.PlanType
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanCodecTest {
    @Test
    fun deletedPlansDoNotReturnAfterSavingAndReloading() {
        val first = PlanPresets.build(PlanType.EASY)
        val second = PlanPresets.build(PlanType.INTERVALS)
        val library = PlanLibrary(listOf(first, second)).delete(first.id)
        val restored = PlanCodec.decodeLibrary(PlanCodec.encodeLibrary(library))!!
        assertEquals(listOf(second), restored.plans)
        assertEquals(second, restored.selectedPlan)

        val empty = restored.delete(second.id)
        val restoredEmpty = PlanCodec.decodeLibrary(PlanCodec.encodeLibrary(empty))!!
        assertEquals(empty, restoredEmpty)
        assertTrue(restoredEmpty.plans.none { it.id == first.id || it.id == second.id })
    }

    @Test
    fun savedLibraryRestoresEveryPlanAndSelection() {
        val today = PlanPresets.build(PlanType.AEROBIC)
        val blank = PlanPresets.build(PlanType.BLANK, "周末 LSD")
        val intervals = PlanPresets.build(PlanType.INTERVALS)
        val library = PlanLibrary(listOf(today)).create(blank).create(intervals).select(blank.id)

        assertEquals(library, PlanCodec.decodeLibrary(PlanCodec.encodeLibrary(library)))
    }

    @Test
    fun oldSinglePlanCanBeMigratedWithoutLosingSegments() {
        val legacy = """{"name":"原有训练","type":"EASY","segments":[
            {"id":"warmup","name":"热身","duration":120,"spm":155},
            {"id":"run","name":"自定义跑","duration":600,"spm":172}]}"""
        val plan = PlanCodec.decode(legacy)!!
        assertTrue(plan.id.isNotBlank())
        assertEquals("原有训练", plan.name)
        assertEquals(listOf("warmup", "run"), plan.segments.map { it.id })
        assertEquals(listOf(120, 600), plan.segments.map { it.durationSec })
        assertEquals(listOf(155, 172), plan.segments.map { it.spm })

        val migrated = PlanLibrary(listOf(plan)).create(PlanPresets.build(PlanType.BLANK))
        assertEquals(migrated, PlanCodec.decodeLibrary(PlanCodec.encodeLibrary(migrated)))
        assertEquals(plan, migrated.plans.first())
    }

    @Test
    fun playbackCodecPreservesPlanIdentityAndContent() {
        val plan = PlanPresets.build(PlanType.PROGRESSIVE)
        assertEquals(plan, PlanCodec.decode(PlanCodec.encode(plan)))
    }

    @Test
    fun staleSelectionFallsBackToFirstSavedPlan() {
        val plan = PlanPresets.build(PlanType.EASY)
        val json = JSONObject(PlanCodec.encodeLibrary(PlanLibrary(listOf(plan))))
            .put("selectedPlanId", "missing")
        assertEquals(plan, PlanCodec.decodeLibrary(json.toString())?.selectedPlan)
    }

    @Test
    fun invalidLibraryCanFallBackToLegacyOrDefaultPlan() {
        listOf(null, "", "invalid", "{}", """{"plans":[]}""").forEach {
            assertNull(PlanCodec.decodeLibrary(it))
        }
        assertNotNull(PlanCodec.decodeLibrary(PlanCodec.encodeLibrary(
            PlanLibrary(listOf(PlanPresets.build(PlanType.BLANK)))
        )))
    }
}
