package com.example.ergenekon.i18n

import androidx.compose.runtime.Immutable
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.ControlSide
import com.example.ergenekon.model.JoystickSizePreset
import com.example.ergenekon.model.TutorialStep

@Immutable
data class TutorialStepCopy(
    val title: String,
    val body: String,
)

@Immutable
data class OnboardingStrings(
    val language: AppLanguage,
    // Tutorial actions & header
    val tutorialBadge: String,
    val tutorialStepFormat: String,
    val tutorialContinue: String,
    val tutorialFinish: String,
    val tutorialSkip: String,
    val tutorialCloseCd: String,
    // Settings overlay
    val settingsTitle: String,
    val settingsSubtitle: String,
    val settingsButtonCd: String,
    val settingsButtonLabel: String,
    val settingsLanguageHeader: String,
    val settingsAudioHeader: String,
    val settingsControlsHeader: String,
    val settingsJoystickSizeLabel: String,
    val settingsJoystickOpacityLabel: String,
    val settingsJoystickSideLabel: String,
    val settingsSkillSideLabel: String,
    val settingsPreviewLabel: String,
    val settingsPreviewStackedNote: String,
    val settingsResetControls: String,
    val settingsResetDoneNotice: String,
    val settingsTutorialHeader: String,
    val settingsReplayTutorial: String,
    val sizeSmall: String,
    val sizeNormal: String,
    val sizeLarge: String,
    val sideLeft: String,
    val sideRight: String,
    val previewJoystickShort: String,
    val previewSkillShort: String,
    private val stepCopy: Map<TutorialStep, TutorialStepCopy>,
) {
    fun copyFor(step: TutorialStep): TutorialStepCopy =
        stepCopy.getValue(step)

    fun labelForSize(preset: JoystickSizePreset): String = when (preset) {
        JoystickSizePreset.SMALL -> sizeSmall
        JoystickSizePreset.NORMAL -> sizeNormal
        JoystickSizePreset.LARGE -> sizeLarge
    }

    fun labelForSide(side: ControlSide): String = when (side) {
        ControlSide.LEFT -> sideLeft
        ControlSide.RIGHT -> sideRight
    }

    companion object {
        private val TR = OnboardingStrings(
            language = AppLanguage.TR,
            tutorialBadge = "ATALAR ÖĞÜDÜ",
            tutorialStepFormat = "ADIM %d/%d",
            tutorialContinue = "DEVAM",
            tutorialFinish = "TAMAMLA",
            tutorialSkip = "GEÇ",
            tutorialCloseCd = "Eğitimi kapat",
            settingsTitle = "AYARLAR",
            settingsSubtitle = "Dil, ses, kontroller ve başlangıç rehberi",
            settingsButtonCd = "Ayarları aç",
            settingsButtonLabel = "AYARLAR",
            settingsLanguageHeader = "DİL",
            settingsAudioHeader = "SES",
            settingsControlsHeader = "KONTROL DÜZENİ",
            settingsJoystickSizeLabel = "Hareket kolu boyutu",
            settingsJoystickOpacityLabel = "Hareket kolu saydamlığı",
            settingsJoystickSideLabel = "Hareket kolu konumu",
            settingsSkillSideLabel = "Yetenek düğmesi konumu",
            settingsPreviewLabel = "ÖNİZLEME",
            settingsPreviewStackedNote = "Aynı tarafta üst üste yerleşir",
            settingsResetControls = "VARSAYILAN DÜZENİ GERİ YÜKLE",
            settingsResetDoneNotice = "Kontrol düzeni sıfırlandı",
            settingsTutorialHeader = "REHBER",
            settingsReplayTutorial = "EĞİTİMİ TEKRARLA",
            sizeSmall = "Küçük",
            sizeNormal = "Normal",
            sizeLarge = "Büyük",
            sideLeft = "Sol",
            sideRight = "Sağ",
            previewJoystickShort = "KOL",
            previewSkillShort = "YET",
            stepCopy = mapOf(
                TutorialStep.WELCOME to TutorialStepCopy(
                    title = "Ergenekon'a Hoş Geldin, Son Alp",
                    body = "Karanlık ormanlardan Erlik'in tahtına uzanan bu yolda ruhların direncinle sınanacak.",
                ),
                TutorialStep.MOVE_JOYSTICK to TutorialStepCopy(
                    title = "Hareket Et",
                    body = "İşaretli hareket kolunu sürükleyerek düşman kuşatmasından kaçın ve konum al.",
                ),
                TutorialStep.AUTO_ATTACK to TutorialStepCopy(
                    title = "Otomatik Saldırı",
                    body = "Silahların yakındaki düşmanlara kendiliğinden vurur; senin görevin doğru yöne ilerlemektir.",
                ),
                TutorialStep.XP_CRYSTALS to TutorialStepCopy(
                    title = "Ruh Kristalleri",
                    body = "Düşen turkuaz kristalleri toplayarak üstteki deneyim çubuğunu doldur ve seviye atla.",
                ),
                TutorialStep.LEVEL_UP_SELECTION to TutorialStepCopy(
                    title = "Seviye Yükseltmeleri",
                    body = "Seviye atladığında üç kadim lütuf belirir; savaş tarzına en uygun silah veya pasifi seç.",
                ),
                TutorialStep.CLASS_ABILITY to TutorialStepCopy(
                    title = "Sınıf Yeteneği",
                    body = "Hazır olduğunda işaretli yetenek düğmesine dokunarak sınıfının özel gücünü serbest bırak.",
                ),
                TutorialStep.BOSS_WARNINGS to TutorialStepCopy(
                    title = "Baş Düşman Uyarıları",
                    body = "Zemin işaretlerini ve boss faz uyarılarını takip et; altın parıltılı saldırılardan zamanında uzaklaş.",
                ),
                TutorialStep.CHESTS_EVOLUTIONS to TutorialStepCopy(
                    title = "Sandıklar ve Evrimler",
                    body = "Düşen sandıkları aç; uygun silah ve pasifi eşleştirerek efsanevi silah evrimlerinin kilidini aç.",
                ),
            ),
        )

        private val EN = OnboardingStrings(
            language = AppLanguage.EN,
            tutorialBadge = "ANCESTORS' GUIDE",
            tutorialStepFormat = "STEP %d/%d",
            tutorialContinue = "CONTINUE",
            tutorialFinish = "FINISH",
            tutorialSkip = "SKIP",
            tutorialCloseCd = "Close tutorial",
            settingsTitle = "SETTINGS",
            settingsSubtitle = "Language, audio, controls, and starter guide",
            settingsButtonCd = "Open settings",
            settingsButtonLabel = "SETTINGS",
            settingsLanguageHeader = "LANGUAGE",
            settingsAudioHeader = "AUDIO",
            settingsControlsHeader = "CONTROL LAYOUT",
            settingsJoystickSizeLabel = "Joystick size",
            settingsJoystickOpacityLabel = "Joystick opacity",
            settingsJoystickSideLabel = "Joystick position",
            settingsSkillSideLabel = "Skill button position",
            settingsPreviewLabel = "PREVIEW",
            settingsPreviewStackedNote = "Stacked vertically on the same side",
            settingsResetControls = "RESTORE DEFAULT CONTROLS",
            settingsResetDoneNotice = "Control layout reset",
            settingsTutorialHeader = "GUIDE",
            settingsReplayTutorial = "REPLAY TUTORIAL",
            sizeSmall = "Small",
            sizeNormal = "Normal",
            sizeLarge = "Large",
            sideLeft = "Left",
            sideRight = "Right",
            previewJoystickShort = "JOY",
            previewSkillShort = "SKL",
            stepCopy = mapOf(
                TutorialStep.WELCOME to TutorialStepCopy(
                    title = "Welcome to Ergenekon, Last Alp",
                    body = "Walk from the cursed forests to Erlik's throne and endure the rising darkness.",
                ),
                TutorialStep.MOVE_JOYSTICK to TutorialStepCopy(
                    title = "Move Around",
                    body = "Drag the highlighted joystick to dodge encirclements and control your positioning.",
                ),
                TutorialStep.AUTO_ATTACK to TutorialStepCopy(
                    title = "Automatic Attacks",
                    body = "Your weapons strike nearby foes automatically—focus on movement and survival.",
                ),
                TutorialStep.XP_CRYSTALS to TutorialStepCopy(
                    title = "XP Crystals",
                    body = "Gather fallen turquoise crystals to fill the top XP bar and gain levels.",
                ),
                TutorialStep.LEVEL_UP_SELECTION to TutorialStepCopy(
                    title = "Level-Up Choices",
                    body = "Each level offers three ancient upgrades—pick weapons or passives that fit your build.",
                ),
                TutorialStep.CLASS_ABILITY to TutorialStepCopy(
                    title = "Class Ability",
                    body = "Tap the highlighted ability button when ready to unleash your hero's signature skill.",
                ),
                TutorialStep.BOSS_WARNINGS to TutorialStepCopy(
                    title = "Boss Warnings",
                    body = "Watch floor telegraphs and boss phase alerts; step out of warning zones before impact.",
                ),
                TutorialStep.CHESTS_EVOLUTIONS to TutorialStepCopy(
                    title = "Chests & Evolutions",
                    body = "Open treasure chests and pair matching weapons with passives to forge legendary evolutions.",
                ),
            ),
        )

        fun forLanguage(language: AppLanguage): OnboardingStrings =
            if (language == AppLanguage.TR) TR else EN
    }
}
