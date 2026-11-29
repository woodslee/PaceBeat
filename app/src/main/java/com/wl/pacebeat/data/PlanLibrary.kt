package com.wl.pacebeat.data

/** Saved plans and the plan currently shown on the home screen. */
data class PlanLibrary(
    val plans: List<WorkoutPlan>,
    val selectedPlanId: String = plans.first().id
) {
    init {
        require(plans.isNotEmpty())
        require(plans.map { it.id }.distinct().size == plans.size)
        require(plans.any { it.id == selectedPlanId })
    }

    val selectedPlan: WorkoutPlan get() = plans.first { it.id == selectedPlanId }

    fun create(plan: WorkoutPlan): PlanLibrary = PlanLibrary(plans + plan, plan.id)

    fun select(id: String): PlanLibrary =
        if (plans.any { it.id == id }) copy(selectedPlanId = id) else this

    fun rename(id: String, name: String): PlanLibrary {
        val trimmed = name.trim().take(24)
        if (trimmed.isBlank()) return this
        return copy(plans = plans.map { if (it.id == id) it.copy(name = trimmed) else it })
    }

    fun delete(id: String): PlanLibrary {
        val index = plans.indexOfFirst { it.id == id }
        if (index < 0) return this
        val remaining = plans.filterNot { it.id == id }
        if (remaining.isEmpty()) {
            return PlanLibrary(listOf(PlanPresets.build(PlanType.BLANK)))
        }
        val selectedId = if (selectedPlanId == id) {
            remaining[index.coerceAtMost(remaining.lastIndex)].id
        } else {
            selectedPlanId
        }
        return PlanLibrary(remaining, selectedId)
    }

    // Applying a template changes the selected plan's content, not its identity.
    fun updateSelected(plan: WorkoutPlan): PlanLibrary = copy(
        plans = plans.map { if (it.id == selectedPlanId) plan.copy(id = selectedPlanId) else it }
    )
}
