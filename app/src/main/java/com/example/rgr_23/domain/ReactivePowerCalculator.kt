package com.example.rgr_23.domain

import java.util.Locale
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Вхідні параметри для інженерного розрахунку компенсації реактивної потужності (КРП).
 */
data class CompensationCalcInput(
    val activePowerKw: Double,
    val initialCosPhi: Double,
    val targetCosPhi: Double,
    val lineVoltageV: Double = 400.0,
    val stepPowerKvar: Double = 25.0,
    val lineResistanceOhm: Double = 0.08
)

/**
 * Результат інженерного розрахунку установки компенсації реактивної потужності (УКРМ).
 */
data class CompensationCalcResult(
    val requiredKvar: Double,
    val recommendedSteps: Int,
    val installedKvar: Double,
    val tanPhiInitial: Double,
    val tanPhiTarget: Double,
    val currentBeforeA: Double,
    val currentAfterA: Double,
    val currentReductionA: Double,
    val currentReductionPct: Double,
    val powerLossSavingKw: Double,
    val isDstuCompliant: Boolean,
    val complianceNotes: List<String>
)

enum class NetworkStatus {
    OPTIMAL,
    WARNING,
    CRITICAL,
    OVERCOMPENSATED
}

/**
 * Інженерний калькулятор компенсації реактивної потужності та перевірки норм ДСТУ EN 50160:2014.
 */
object ReactivePowerCalculator {
    const val MIN_NORMATIVE_COS_PHI = 0.92
    const val OPTIMAL_COS_PHI = 0.95
    const val NOMINAL_VOLTAGE_V = 400.0
    const val VOLTAGE_TOLERANCE_PCT = 10.0
    const val MAX_THD_VOLTAGE_PCT = 8.0

    /**
     * Виконує розрахунок необхідної потужності батареї конденсаторів Qc,
     * кількості ступенів регулювання, зниження лінійного струму та втрат активної потужності.
     */
    fun calculate(input: CompensationCalcInput): Result<CompensationCalcResult> {
        if (input.activePowerKw <= 0.0) {
            return Result.failure(IllegalArgumentException("Активна потужність P має бути більшою за 0 кВт"))
        }
        if (input.initialCosPhi !in 0.30..0.99) {
            return Result.failure(IllegalArgumentException("Початковий cos φ₁ має бути в межах 0.30..0.99"))
        }
        if (input.targetCosPhi !in 0.80..1.00) {
            return Result.failure(IllegalArgumentException("Цільовий cos φ₂ має бути в межах 0.80..1.00"))
        }
        if (input.targetCosPhi <= input.initialCosPhi) {
            return Result.failure(IllegalArgumentException("Цільовий cos φ₂ має перевищувати початковий cos φ₁"))
        }
        if (input.lineVoltageV < 100.0 || input.lineVoltageV > 35000.0) {
            return Result.failure(IllegalArgumentException("Лінійна напруга U має бути в межах 100..35000 В"))
        }
        if (input.stepPowerKvar <= 0.0) {
            return Result.failure(IllegalArgumentException("Потужність ступеня УКРМ має бути більшою за 0 кВАр"))
        }
        if (input.lineResistanceOhm < 0.0) {
            return Result.failure(IllegalArgumentException("Активний опір лінії не може бути від'ємним"))
        }

        val tan1 = tan(acos(input.initialCosPhi))
        val tan2 = tan(acos(input.targetCosPhi))
        val qc = input.activePowerKw * (tan1 - tan2)
        val steps = ceil(qc / input.stepPowerKvar).toInt().coerceAtLeast(1)
        val installedKvar = steps * input.stepPowerKvar

        val sqrt3 = sqrt(3.0)
        val i1 = (input.activePowerKw * 1000.0) / (sqrt3 * input.lineVoltageV * input.initialCosPhi)
        val i2 = (input.activePowerKw * 1000.0) / (sqrt3 * input.lineVoltageV * input.targetCosPhi)
        val deltaI = (i1 - i2).coerceAtLeast(0.0)
        val deltaIPct = if (i1 > 0.0) (deltaI / i1) * 100.0 else 0.0
        val deltaPSaveKw = (3.0 * (i1 * i1 - i2 * i2) * input.lineResistanceOhm) / 1000.0

        val notes = mutableListOf<String>()
        var compliant = true

        if (input.targetCosPhi < MIN_NORMATIVE_COS_PHI) {
            compliant = false
            notes += "Цільовий cos φ₂ < 0.92: можливі штрафні нарахування ОСР за перетікання реактивної енергії."
        } else {
            notes += "Цільовий cos φ₂ відповідає нормативу (≥ 0.92, tg φ₂ ≤ 0.426)."
        }

        if (input.targetCosPhi > 0.99) {
            notes += "Увага: cos φ₂ > 0.99 підвищує ризик ємнісної перекомпенсації при спаді навантаження."
        }

        val uMin = NOMINAL_VOLTAGE_V * (1.0 - VOLTAGE_TOLERANCE_PCT / 100.0)
        val uMax = NOMINAL_VOLTAGE_V * (1.0 + VOLTAGE_TOLERANCE_PCT / 100.0)
        if (input.lineVoltageV in 200.0..600.0 && (input.lineVoltageV < uMin || input.lineVoltageV > uMax)) {
            compliant = false
            notes += "Напруга ${String.format(Locale.US, "%.1f", input.lineVoltageV)} В виходить за межі ±10% за ДСТУ EN 50160 (360..440 В)."
        } else {
            notes += "Рівень лінійної напруги в межах допустимого відхилення за ДСТУ EN 50160."
        }

        return Result.success(
            CompensationCalcResult(
                requiredKvar = qc,
                recommendedSteps = steps,
                installedKvar = installedKvar,
                tanPhiInitial = tan1,
                tanPhiTarget = tan2,
                currentBeforeA = i1,
                currentAfterA = i2,
                currentReductionA = deltaI,
                currentReductionPct = deltaIPct,
                powerLossSavingKw = deltaPSaveKw,
                isDstuCompliant = compliant,
                complianceNotes = notes
            )
        )
    }

    /**
     * Класифікує поточний стан електричного вузла КРП за телеметричними показниками.
     */
    fun evaluateNetworkStatus(
        powerFactor: Double,
        netReactiveKvar: Double,
        lineVoltageV: Double,
        thdVoltagePct: Double,
        minThresholdCosPhi: Double = MIN_NORMATIVE_COS_PHI
    ): NetworkStatus {
        val voltageDeviationPct = kotlin.math.abs(lineVoltageV - NOMINAL_VOLTAGE_V) / NOMINAL_VOLTAGE_V * 100.0
        if (netReactiveKvar < -15.0) {
            return NetworkStatus.OVERCOMPENSATED
        }
        if (powerFactor < minThresholdCosPhi - 0.05 || thdVoltagePct > MAX_THD_VOLTAGE_PCT || voltageDeviationPct > VOLTAGE_TOLERANCE_PCT) {
            return NetworkStatus.CRITICAL
        }
        if (powerFactor < minThresholdCosPhi || thdVoltagePct > 6.5 || voltageDeviationPct > 7.5) {
            return NetworkStatus.WARNING
        }
        return NetworkStatus.OPTIMAL
    }

    /**
     * Перевіряє телеметричний зріз на порушення норм якості електроенергії (ДСТУ EN 50160).
     */
    fun detectViolations(
        powerFactor: Double,
        netReactiveKvar: Double,
        lineVoltageV: Double,
        thdVoltagePct: Double,
        minThresholdCosPhi: Double = MIN_NORMATIVE_COS_PHI
    ): List<Pair<String, String>> {
        val violations = mutableListOf<Pair<String, String>>()
        if (powerFactor < minThresholdCosPhi) {
            violations += "LOW_COS_PHI" to "Низький cos φ = ${String.format(Locale.US, "%.3f", powerFactor)} (поріг ${String.format(Locale.US, "%.2f", minThresholdCosPhi)})"
        }
        if (netReactiveKvar < -15.0) {
            violations += "OVERCOMPENSATION" to "Ємнісна перекомпенсація: Qнетто = ${String.format(Locale.US, "%.1f", netReactiveKvar)} кВАр"
        }
        if (thdVoltagePct > MAX_THD_VOLTAGE_PCT) {
            violations += "HIGH_THD" to "Перевищення гармонік напруги: THD = ${String.format(Locale.US, "%.2f", thdVoltagePct)}% (норма ≤ 8%)"
        }
        val uMin = NOMINAL_VOLTAGE_V * 0.9
        val uMax = NOMINAL_VOLTAGE_V * 1.1
        if (lineVoltageV < uMin || lineVoltageV > uMax) {
            violations += "VOLTAGE_DEVIATION" to "Відхилення напруги за ДСТУ EN 50160: U = ${String.format(Locale.US, "%.1f", lineVoltageV)} В"
        }
        return violations
    }
}
