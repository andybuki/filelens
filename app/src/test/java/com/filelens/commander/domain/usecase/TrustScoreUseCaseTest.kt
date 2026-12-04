package com.filelens.commander.domain.usecase

import com.filelens.commander.domain.model.InspectorResult
import com.filelens.commander.domain.model.RiskItem
import com.filelens.commander.domain.model.RiskSeverity
import com.filelens.commander.domain.model.Risks
import com.filelens.commander.domain.model.TrustLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrustScoreUseCaseTest {

    private val useCase = TrustScoreUseCase()

    @Test fun noRisksIsTrusted() {
        val score = useCase.compute(InspectorResult(), null)
        assertEquals(100, score.numericScore)
        assertEquals(TrustLevel.TRUSTED, score.level)
    }

    @Test fun disguisedAppIsHighRiskEvenWithNothingElse() {
        val risks = listOf(Risks.disguisedExecutable("jpg", "Android app (APK)"))
        val score = useCase.compute(InspectorResult(risks = risks), null)
        assertEquals(TrustLevel.HIGH_RISK, score.level)
        assertTrue(score.numericScore <= TrustScoreUseCase.DISGUISE_SCORE_CAP)
    }

    @Test fun doubleExtensionAndHiddenCharactersAreHighRisk() {
        for (risk in listOf(Risks.doubleExtension("pdf", "apk"), Risks.hiddenNameCharacters())) {
            assertEquals(TrustLevel.HIGH_RISK, useCase.compute(InspectorResult(risks = listOf(risk)), null).level)
        }
    }

    @Test fun plainMismatchStaysAWarning() {
        val risks = listOf(Risks.extensionMismatch("txt", "ZIP"))
        val score = useCase.compute(InspectorResult(risks = risks), null)
        assertEquals(90, score.numericScore)
    }

    @Test fun oneOrdinaryDangerDoesNotHitTheCap() {
        val risk = RiskItem(severity = RiskSeverity.DANGER, title = "x", description = "y", id = "office-macros")
        assertEquals(75, useCase.compute(InspectorResult(risks = listOf(risk)), null).numericScore)
    }
}
