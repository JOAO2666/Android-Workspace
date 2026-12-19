package com.androidworkspace.ui.setup

import com.androidworkspace.service.EngineType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Unit tests for SetupStage ordering and multi-engine onboarding resolution.
 */
class SetupStageTest {

    private fun baseState(
        setupCompleted: Boolean = false,
        useAlpineEnvironment: Boolean = true,
        alpineInstalled: Boolean = false,
        selectedEngine: EngineType = EngineType.AGY,
        agyaInstalled: Boolean = false,
        openCodeInstalled: Boolean = false,
        codexInstalled: Boolean = false,
        hasAgyaAuth: Boolean = false,
        hasOpenCodeAuth: Boolean = false,
        hasCodexAuth: Boolean = false,
        authStepSatisfied: Boolean = false
    ) = SetupDiskState(
        setupCompleted = setupCompleted,
        useAlpineEnvironment = useAlpineEnvironment,
        alpineInstalled = alpineInstalled,
        selectedEngine = selectedEngine,
        agyaInstalled = agyaInstalled,
        openCodeInstalled = openCodeInstalled,
        codexInstalled = codexInstalled,
        hasAgyaAuth = hasAgyaAuth,
        hasOpenCodeAuth = hasOpenCodeAuth,
        hasCodexAuth = hasCodexAuth,
        authStepSatisfied = authStepSatisfied
    )

    @Test
    fun testSetupStageValuesAndSequence() {
        val stages = SetupStage.values()
        assertEquals(5, stages.size)
        assertEquals(SetupStage.ALPINE_SETUP, stages[0])
        assertEquals(SetupStage.ENGINE_SELECT, stages[1])
        assertEquals(SetupStage.AUTH_LOGIN, stages[2])
        assertEquals(SetupStage.BATTERY_OPTIMIZATION, stages[3])
        assertEquals(SetupStage.COMPLETED, stages[4])
    }

    @Test
    fun testBatteryOptimizationStageIsStepFour() {
        assertEquals(4, SetupStage.BATTERY_OPTIMIZATION.ordinal + 1)
        assertEquals(0, SetupStage.ALPINE_SETUP.ordinal)
        assertEquals(1, SetupStage.ENGINE_SELECT.ordinal)
        assertEquals(2, SetupStage.AUTH_LOGIN.ordinal)
        assertEquals(3, SetupStage.BATTERY_OPTIMIZATION.ordinal)
        assertEquals(4, SetupStage.COMPLETED.ordinal)
    }

    @Test
    fun testFreshInstallStartsWithMicroLinuxStep() {
        val stage = SetupViewModel.resolveStage(baseState())
        assertEquals(SetupStage.ALPINE_SETUP, stage)
    }

    @Test
    fun testMicroLinuxIsRequiredEvenIfHostOnlyOrEnginePreinstalled() {
        assertEquals(
            SetupStage.ALPINE_SETUP,
            SetupViewModel.resolveStage(
                baseState(
                    alpineInstalled = false,
                    useAlpineEnvironment = false,
                    agyaInstalled = true
                )
            )
        )
    }

    @Test
    fun testAfterMicroLinuxInstalledMovesToEngineSelect() {
        val stage = SetupViewModel.resolveStage(baseState(alpineInstalled = true))
        assertEquals(SetupStage.ENGINE_SELECT, stage)
    }

    @Test
    fun testCodexSelectedAndInstalledMovesToAuthThenBatteryAndCompleted() {
        val authStage = SetupViewModel.resolveStage(
            baseState(
                alpineInstalled = true,
                selectedEngine = EngineType.CODEX,
                codexInstalled = true
            )
        )
        assertEquals(SetupStage.AUTH_LOGIN, authStage)

        val batteryStage = SetupViewModel.resolveStage(
            baseState(
                alpineInstalled = true,
                selectedEngine = EngineType.CODEX,
                codexInstalled = true,
                hasCodexAuth = true
            )
        )
        assertEquals(SetupStage.BATTERY_OPTIMIZATION, batteryStage)

        val completedStage = SetupViewModel.resolveStage(
            baseState(
                setupCompleted = true,
                alpineInstalled = true,
                selectedEngine = EngineType.CODEX,
                codexInstalled = true,
                hasCodexAuth = true
            )
        )
        assertEquals(SetupStage.COMPLETED, completedStage)
    }

    @Test
    fun testOpenCodeFreeModeSatisfiedAdvancesToBattery() {
        val stage = SetupViewModel.resolveStage(
            baseState(
                alpineInstalled = true,
                selectedEngine = EngineType.OPENCODE,
                openCodeInstalled = true,
                hasOpenCodeAuth = false,
                authStepSatisfied = true
            )
        )
        assertEquals(SetupStage.BATTERY_OPTIMIZATION, stage)
    }

    @Test
    fun testExistingUpgradeMissingEngineRoutesToEngineSelect() {
        val stage = SetupViewModel.resolveStage(
            baseState(
                setupCompleted = true,
                alpineInstalled = true,
                selectedEngine = EngineType.AGY,
                agyaInstalled = false,
                openCodeInstalled = false,
                codexInstalled = false
            )
        )
        assertEquals(SetupStage.ENGINE_SELECT, stage)
    }

    @Test
    fun testFallbackInstalledEnginePrefersInstalledAlternative() {
        assertEquals(
            EngineType.CODEX,
            SetupViewModel.resolveFallbackInstalledEngine(
                baseState(selectedEngine = EngineType.AGY, codexInstalled = true)
            )
        )
        assertEquals(
            EngineType.OPENCODE,
            SetupViewModel.resolveFallbackInstalledEngine(
                baseState(selectedEngine = EngineType.AGY, openCodeInstalled = true)
            )
        )
        assertNull(
            SetupViewModel.resolveFallbackInstalledEngine(baseState())
        )
    }
}
