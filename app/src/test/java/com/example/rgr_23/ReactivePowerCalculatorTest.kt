package com.example.rgr_23

import com.example.rgr_23.domain.CompensationCalcInput
import com.example.rgr_23.domain.NetworkStatus
import com.example.rgr_23.domain.ReactivePowerCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactivePowerCalculatorTest {

    @Test
    fun calculate_standardIndustrialLoad_returnsAccurateQcStepsAndSavings() {
        val input = CompensationCalcInput(
            activePowerKw = 240.0,
            initialCosPhi = 0.78,
            targetCosPhi = 0.96,
            lineVoltageV = 400.0,
            stepPowerKvar = 25.0,
            lineResistanceOhm = 0.08
        )
        val result = ReactivePowerCalculator.calculate(input).getOrThrow()

        // tan(acos(0.78)) ≈ 0.8023, tan(acos(0.96)) ≈ 0.2917 -> Qc ≈ 240 * 0.5106 ≈ 122.54 кВАр
        assertEquals(122.54, result.requiredKvar, 0.5)
        assertEquals(5, result.recommendedSteps)
        assertEquals(125.0, result.installedKvar, 0.01)
        assertTrue(result.currentBeforeA > result.currentAfterA)
        assertTrue(result.currentReductionPct in 18.0..20.0)
        assertTrue(result.powerLossSavingKw > 10.0)
        assertTrue(result.isDstuCompliant)
    }

    @Test
    fun calculate_targetCosPhiLessThanInitial_returnsFailure() {
        val input = CompensationCalcInput(
            activePowerKw = 150.0,
            initialCosPhi = 0.94,
            targetCosPhi = 0.90
        )
        val res = ReactivePowerCalculator.calculate(input)
        assertTrue(res.isFailure)
    }

    @Test
    fun calculate_nonPositivePower_returnsFailure() {
        val input = CompensationCalcInput(
            activePowerKw = 0.0,
            initialCosPhi = 0.75,
            targetCosPhi = 0.95
        )
        assertTrue(ReactivePowerCalculator.calculate(input).isFailure)
    }

    @Test
    fun calculate_voltageOutsideDstuLimits_marksNonCompliant() {
        val input = CompensationCalcInput(
            activePowerKw = 180.0,
            initialCosPhi = 0.80,
            targetCosPhi = 0.95,
            lineVoltageV = 345.0
        )
        val result = ReactivePowerCalculator.calculate(input).getOrThrow()
        assertFalse(result.isDstuCompliant)
        assertTrue(result.complianceNotes.any { it.contains("ДСТУ EN 50160") && it.contains("345.0") })
    }

    @Test
    fun evaluateNetworkStatus_classifiesOptimalWarningCriticalAndOvercompensated() {
        assertEquals(
            NetworkStatus.OPTIMAL,
            ReactivePowerCalculator.evaluateNetworkStatus(0.96, 45.0, 400.0, 3.0)
        )
        assertEquals(
            NetworkStatus.WARNING,
            ReactivePowerCalculator.evaluateNetworkStatus(0.90, 95.0, 398.0, 3.5)
        )
        assertEquals(
            NetworkStatus.CRITICAL,
            ReactivePowerCalculator.evaluateNetworkStatus(0.81, 160.0, 395.0, 4.0)
        )
        assertEquals(
            NetworkStatus.OVERCOMPENSATED,
            ReactivePowerCalculator.evaluateNetworkStatus(0.97, -30.0, 405.0, 3.0)
        )
    }

    @Test
    fun detectViolations_reportsAllSimultaneousBreaches() {
        val violations = ReactivePowerCalculator.detectViolations(
            powerFactor = 0.84,
            netReactiveKvar = -22.0,
            lineVoltageV = 448.0,
            thdVoltagePct = 9.4,
            minThresholdCosPhi = 0.92
        )
        val categories = violations.map { it.first }.toSet()
        assertTrue("LOW_COS_PHI" in categories)
        assertTrue("OVERCOMPENSATION" in categories)
        assertTrue("HIGH_THD" in categories)
        assertTrue("VOLTAGE_DEVIATION" in categories)
    }
}
