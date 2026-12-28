package com.example.ergenekon.renderer

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.ergenekon.engine.classes.HeroClassId

/**
 * Grouped hero animation frames for a playable Alp class.
 */
data class HeroSpriteSet(
    val idle: ImageBitmap,
    val walkA: ImageBitmap,
    val walkB: ImageBitmap,
    val flash: ImageBitmap,
)

/**
 * Procedural pixel-art sprite atlas compiled once into crisp ImageBitmaps.
 * Drawn with FilterQuality.None for razor-sharp authentic 16-bit pixel art.
 */
class PixelSpriteAtlas {

    val alpIdle: ImageBitmap
    val alpWalkA: ImageBitmap
    val alpWalkB: ImageBitmap
    val alpFlash: ImageBitmap

    // Phase 13: Distinct 16x16 class sprites
    val archerIdle: ImageBitmap
    val archerWalkA: ImageBitmap
    val archerWalkB: ImageBitmap
    val archerFlash: ImageBitmap

    val shamanIdle: ImageBitmap
    val shamanWalkA: ImageBitmap
    val shamanWalkB: ImageBitmap
    val shamanFlash: ImageBitmap

    val berserkerIdle: ImageBitmap
    val berserkerWalkA: ImageBitmap
    val berserkerWalkB: ImageBitmap
    val berserkerFlash: ImageBitmap

    private val warriorSet: HeroSpriteSet
    private val archerSet: HeroSpriteSet
    private val shamanSet: HeroSpriteSet
    private val berserkerSet: HeroSpriteSet

    val karaburaA: ImageBitmap
    val karaburaB: ImageBitmap
    val alkarisiA: ImageBitmap
    val alkarisiB: ImageBitmap
    val gulyabaniA: ImageBitmap
    val gulyabaniB: ImageBitmap

    val demirKurtA: ImageBitmap
    val demirKurtB: ImageBitmap
    val demirKurtFlash: ImageBitmap

    // Phase 4: Region-specific enemies
    val rootStalkerA: ImageBitmap
    val rootStalkerB: ImageBitmap
    val frostHoundA: ImageBitmap
    val frostHoundB: ImageBitmap
    val steppeRaiderA: ImageBitmap
    val steppeRaiderB: ImageBitmap
    val shadowWraithA: ImageBitmap
    val shadowWraithB: ImageBitmap

    // Phase 4: Region 2–4 Bosses
    val buzulCadisiA: ImageBitmap
    val buzulCadisiB: ImageBitmap
    val kizilGulyabaniA: ImageBitmap
    val kizilGulyabaniB: ImageBitmap
    val erlikGolgesiA: ImageBitmap
    val erlikGolgesiB: ImageBitmap
    val bossWhiteFlash: ImageBitmap

    // Phase 9: Regions 5–8 enemies (12 new)
    val ashStalkerA: ImageBitmap
    val ashStalkerB: ImageBitmap
    val magmaBruteA: ImageBitmap
    val magmaBruteB: ImageBitmap
    val emberWraithA: ImageBitmap
    val emberWraithB: ImageBitmap
    val mireLurkerA: ImageBitmap
    val mireLurkerB: ImageBitmap
    val bogStalkerA: ImageBitmap
    val bogStalkerB: ImageBitmap
    val plagueWraithA: ImageBitmap
    val plagueWraithB: ImageBitmap
    val stormSentinelA: ImageBitmap
    val stormSentinelB: ImageBitmap
    val skyRaiderA: ImageBitmap
    val skyRaiderB: ImageBitmap
    val thunderSpiritA: ImageBitmap
    val thunderSpiritB: ImageBitmap
    val abyssGuardA: ImageBitmap
    val abyssGuardB: ImageBitmap
    val soulDevourerA: ImageBitmap
    val soulDevourerB: ImageBitmap
    val erliksChosenA: ImageBitmap
    val erliksChosenB: ImageBitmap

    // Phase 9: Regions 5–8 Bosses (4 new)
    val korEjderhasiA: ImageBitmap
    val korEjderhasiB: ImageBitmap
    val bataklikAnaA: ImageBitmap
    val bataklikAnaB: ImageBitmap
    val yildirimHaniA: ImageBitmap
    val yildirimHaniB: ImageBitmap
    val erlikHanA: ImageBitmap
    val erlikHanB: ImageBitmap

    val gemTurquoise: ImageBitmap
    val gemGold: ImageBitmap
    val gemRadiant: ImageBitmap

    val brazierA: ImageBitmap
    val brazierB: ImageBitmap
    val obelisk: ImageBitmap

    val gokBlade: ImageBitmap
    val tengriBlade: ImageBitmap
    val fireArrow: ImageBitmap
    val flameArrow: ImageBitmap
    val ironAxe: ImageBitmap
    val mountainAxe: ImageBitmap
    val treasureChest: ImageBitmap

    init {
        val alpPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF0A0F18.toInt(), // deep outline
            'H' to 0xFFD99B43.toInt(), // gold helmet highlight
            'B' to 0xFFA46B2A.toInt(), // hammered bronze
            'D' to 0xFF6B421A.toInt(), // dark bronze
            'C' to 0xFF9F1239.toInt(), // crimson cloak
            'R' to 0xFF5C0D24.toInt(), // deep cloak shadow
            'S' to 0xFFD4A373.toInt(), // warm skin
            'T' to 0xFF22D3EE.toInt(), // glowing turquoise
            'L' to 0xFF8EF4FF.toInt(), // bright blade edge
            'A' to 0xFF334155.toInt(), // dark slate boots/mail
        )

        val alpFrameA = arrayOf(
            "......CCC.......",
            ".....CKHHK......",
            "......KHHK......",
            ".....KBHHBK.....",
            "....KBBBBBBK....",
            "....KBKSSKBK....",
            "...RCKBTTBKCL...",
            "..RRCKBBBBKCTL..",
            "..RCKBDBDBKCTL..",
            ".RRCKBBHHBBKCT..",
            ".RCKBBBBBBBBKT..",
            ".RCKDDBBBBDKK...",
            "..RK.KAAKAAK....",
            ".....KAAKAAK....",
            ".....KBBK.KK....",
            ".....KKKK.......",
        )

        val alpFrameB = arrayOf(
            "......CCC.......",
            ".....CKHHK......",
            "......KHHK......",
            ".....KBHHBK.....",
            "....KBBBBBBK....",
            "....KBKSSKBK....",
            "..RRCKBTTBKCL...",
            ".RRC.KBBBBKCTL..",
            ".RC.KBDBDBKCTL..",
            "RRC.KBBHHBBKCT..",
            "RC..KBBBBBBKT...",
            ".R..KDDBBBDKK...",
            "....KAAKKAAK....",
            "....KAAK.KAAK...",
            "....KKKK..KBK...",
            "..........KKK...",
        )

        val alpFrameC = arrayOf(
            "......CCC.......",
            ".....CKHHK......",
            "......KHHK......",
            ".....KBHHBK.....",
            "....KBBBBBBK....",
            "....KBKSSKBK....",
            "...RCKBTTBKCL...",
            "..RRCKBBBBKCTL..",
            "..RCKBDBDBKCTL..",
            ".RRCKBBHHBBKCT..",
            ".RCKBBBBBBBBKT..",
            ".RCKDDBBBBDKK...",
            "...K.KAAKAAK....",
            "....KAAK.KAAK...",
            "....KBBK..KKK...",
            "....KKKK........",
        )

        alpIdle = buildBitmap(alpFrameA, alpPalette)
        alpWalkA = buildBitmap(alpFrameB, alpPalette)
        alpWalkB = buildBitmap(alpFrameC, alpPalette)
        alpFlash = buildSolidSilhouette(alpFrameA, 0xFFFFE4E6.toInt())

        // Phase 13: Archer (Okçu) — hooded emerald steppe ranger with composite bow & glowing jade tip
        val archerPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF07110E.toInt(),
            'G' to 0xFF10B981.toInt(), // bright emerald hood/cloak
            'E' to 0xFF065F46.toInt(), // deep forest shadow
            'L' to 0xFFB45309.toInt(), // leather tunic
            'T' to 0xFF78350F.toInt(), // dark leather strap/boots
            'S' to 0xFFD4A373.toInt(), // skin
            'W' to 0xFFD97706.toInt(), // composite bow wood
            'J' to 0xFF6EE7B7.toInt(), // glowing spirit fletching/arrow tip
            'Q' to 0xFFE2E8F0.toInt(), // feather / bowstring
        )
        val archerFrameA = arrayOf(
            ".....KGGGK......",
            "....KGEEEGK.....",
            "...KGGEEGGGK....",
            "...KGEKSSKGK....",
            "...KGGKSSKQK..W.",
            "..EKGGLLLGK..WK.",
            ".EEKGLTTLGKQ.WK.",
            ".EKGGLTTLGKQQJWK",
            "..EKGLLLLGK..WK.",
            "..EKGTTTTGK..WK.",
            "...KGGEEGGK...W.",
            "....KTTKTTK.....",
            "....KTTKTTK.....",
            "....KLLK.KK.....",
            "....KKKK........",
            "................",
        )
        val archerFrameB = arrayOf(
            ".....KGGGK......",
            "....KGEEEGK.....",
            "...KGGEEGGGK....",
            "...KGEKSSKGK....",
            "..EKGGKSSKQK..W.",
            ".EEKGGLLLGK..WK.",
            ".EKGGLTTLGKQ.WK.",
            "..EKGLTTLGKQQJWK",
            "..EKGLLLLGK..WK.",
            "...KGTTTTGK..WK.",
            "...KGGEEGGK...W.",
            "...KTTKKTTK.....",
            "...KTTK.KTTK....",
            "...KKKK..KLK....",
            ".........KKK....",
            "................",
        )
        val archerFrameC = arrayOf(
            ".....KGGGK......",
            "....KGEEEGK.....",
            "...KGGEEGGGK....",
            "...KGEKSSKGK....",
            "...KGGKSSKQK..W.",
            "..EKGGLLLGK..WK.",
            ".EEKGLTTLGKQ.WK.",
            ".EKGGLTTLGKQQJWK",
            "..EKGLLLLGK..WK.",
            "..EKGTTTTGK..WK.",
            "...KGGEEGGK...W.",
            "....KTTKTTK.....",
            "...KTTK.KTTK....",
            "...KLLK..KKK....",
            "...KKKK.........",
            "................",
        )
        archerIdle = buildBitmap(archerFrameA, archerPalette)
        archerWalkA = buildBitmap(archerFrameB, archerPalette)
        archerWalkB = buildBitmap(archerFrameC, archerPalette)
        archerFlash = buildSolidSilhouette(archerFrameA, 0xFFD1FAE5.toInt())

        // Phase 13: Shaman (Şaman / Kam) — antlered spirit caller with indigo/cyan robe & glowing staff
        val shamanPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF070A16.toInt(),
            'B' to 0xFFE2E8F0.toInt(), // stag bone antlers
            'P' to 0xFF312E81.toInt(), // deep indigo robe
            'V' to 0xFF6366F1.toInt(), // violet trim
            'C' to 0xFF22D3EE.toInt(), // spirit cyan glow
            'L' to 0xFFA5F3FC.toInt(), // spirit core
            'S' to 0xFFD4A373.toInt(), // warm skin
            'W' to 0xFF6B421A.toInt(), // staff wood
            'D' to 0xFF1E1B4B.toInt(), // deep hem
        )
        val shamanFrameA = arrayOf(
            "..B..KKKK..B..C.",
            "...BKBBBBKB..CLC",
            "...KVVPPVVKK..C.",
            "....KPKSSKPK..W.",
            "...KVPKCCKPK..W.",
            "...KPPPPPPPK.KW.",
            "..KVVPPCCPPVKKW.",
            "..KVPPPLLPPVK.W.",
            "..KPPPPCCPPPK.W.",
            "..KDPPPPPPPDK.W.",
            "..KDPVPPPPVDK.W.",
            "..KDDPPPPPPDK.W.",
            "..KDDDPPPDDDK.W.",
            "...KDDK.KDDK..K.",
            "...KKKK.KKKK....",
            "................",
        )
        val shamanFrameB = arrayOf(
            "..B..KKKK..B..C.",
            "...BKBBBBKB..CLC",
            "...KVVPPVVKK..C.",
            "....KPKSSKPK..W.",
            "...KVPKCCKPK..W.",
            "..KVPPPPPPPK.KW.",
            ".KVVPPCCPPVKK.W.",
            "..KVPPPLLPPVK.W.",
            "..KPPPPCCPPPK.W.",
            "..KDPPPPPPPDK.W.",
            ".KDDPVPPPPVDK.W.",
            ".KDDPPPPPDDDK.W.",
            "..KDDKPPKDDK..W.",
            "..KDDK...KDDK.K.",
            "..KKKK...KKKK...",
            "................",
        )
        val shamanFrameC = arrayOf(
            "..B..KKKK..B..C.",
            "...BKBBBBKB..CLC",
            "...KVVPPVVKK..C.",
            "....KPKSSKPK..W.",
            "...KVPKCCKPK..W.",
            "...KPPPPPPPK.KW.",
            "..KVVPPCCPPVKKW.",
            "..KVPPPLLPPVK.W.",
            "..KPPPPCCPPPK.W.",
            "..KDPPPPPPPDK.W.",
            "..KDPVPPPPVDK.W.",
            "..KDDPPPPPPDK.W.",
            "...KDDK.KDDK..W.",
            "..KDDK...KDDK.K.",
            "..KKKK...KKKK...",
            "................",
        )
        shamanIdle = buildBitmap(shamanFrameA, shamanPalette)
        shamanWalkA = buildBitmap(shamanFrameB, shamanPalette)
        shamanWalkB = buildBitmap(shamanFrameC, shamanPalette)
        shamanFlash = buildSolidSilhouette(shamanFrameA, 0xFFCFFAFE.toInt())

        // Phase 13: Berserker (Bozkır Savaşçısı) — wolf-pelt raider with crimson cape & twin axes
        val berserkerPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF0A0608.toInt(),
            'W' to 0xFF94A3B8.toInt(), // grey wolf pelt
            'F' to 0xFFCBD5E1.toInt(), // pelt highlight
            'C' to 0xFFDC2626.toInt(), // blood-crimson cape/warpaint
            'R' to 0xFF7F1D1D.toInt(), // deep crimson shadow
            'M' to 0xFF334155.toInt(), // iron mail
            'S' to 0xFFD4A373.toInt(), // skin
            'B' to 0xFFEF4444.toInt(), // glowing axe edge / eyes
            'A' to 0xFF64748B.toInt(), // steel axe head
            'D' to 0xFF451A03.toInt(), // axe handle
        )
        val berserkerFrameA = arrayOf(
            "...KWKKKKWK.....",
            "...KFFWWFFK.....",
            "...KWWFFWWK.....",
            "..KWWKSBSKWWK...",
            ".KAAKWWWWWWKKAA.",
            ".KBAKMMCCMMKKAB.",
            "..KD.KMMMMMK.DK.",
            ".RRC.KMCCMMK.R..",
            ".RC..KMMMMMK....",
            "RRC..KMMBMMK....",
            "RC...KDMMMMK....",
            ".R...KMMKMMK....",
            ".....KMMKMMK....",
            ".....KWWKWWK....",
            ".....KKKKKKK....",
            "................",
        )
        val berserkerFrameB = arrayOf(
            "...KWKKKKWK.....",
            "...KFFWWFFK.....",
            "...KWWFFWWK.....",
            "..KWWKSBSKWWK...",
            ".KAAKWWWWWWKKAA.",
            ".KBAKMMCCMMKKAB.",
            "..KD.KMMMMMK.DK.",
            "RRC..KMCCMMK.R..",
            "RC...KMMMMMK....",
            "RRC..KMMBMMK....",
            ".R...KDMMMMK....",
            "....KMMKKMMK....",
            "....KMMK.KMMK...",
            "....KKKK..KWK...",
            "..........KKK...",
            "................",
        )
        val berserkerFrameC = arrayOf(
            "...KWKKKKWK.....",
            "...KFFWWFFK.....",
            "...KWWFFWWK.....",
            "..KWWKSBSKWWK...",
            ".KAAKWWWWWWKKAA.",
            ".KBAKMMCCMMKKAB.",
            "..KD.KMMMMMK.DK.",
            ".RRC.KMCCMMK.R..",
            ".RC..KMMMMMK....",
            "RRC..KMMBMMK....",
            "RC...KDMMMMK....",
            "....KMMKMMK.....",
            "...KMMK.KMMK....",
            "...KWWK..KKK....",
            "...KKKK.........",
            "................",
        )
        berserkerIdle = buildBitmap(berserkerFrameA, berserkerPalette)
        berserkerWalkA = buildBitmap(berserkerFrameB, berserkerPalette)
        berserkerWalkB = buildBitmap(berserkerFrameC, berserkerPalette)
        berserkerFlash = buildSolidSilhouette(berserkerFrameA, 0xFFFEE2E2.toInt())

        warriorSet = HeroSpriteSet(alpIdle, alpWalkA, alpWalkB, alpFlash)
        archerSet = HeroSpriteSet(archerIdle, archerWalkA, archerWalkB, archerFlash)
        shamanSet = HeroSpriteSet(shamanIdle, shamanWalkA, shamanWalkB, shamanFlash)
        berserkerSet = HeroSpriteSet(berserkerIdle, berserkerWalkA, berserkerWalkB, berserkerFlash)

        // Karabura (Shadow Hound)
        val houndPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF05080F.toInt(),
            'D' to 0xFF172033.toInt(),
            'M' to 0xFF2B3952.toInt(),
            'E' to 0xFFFF2E63.toInt(), // crimson eyes
            'W' to 0xFFE2E8F0.toInt(), // fangs
        )
        val houndA = arrayOf(
            "..........KK..",
            "....K.K..KMK..",
            "...KMKK.KMMMK.",
            "..KMMMMKMMMEMK",
            ".KMMMMMDMMMMKK",
            "KMDMMMMMDMMWWK",
            "KDDMMMMDDMMKK.",
            ".KKDDDDDDDK...",
            ".KDK.KDDKDK...",
            "KDK..KDK.KDK..",
            "KK...KK..KK...",
        )
        val houndB = arrayOf(
            "..........KK..",
            "...K..K..KMK..",
            "..KMKK..KMMMK.",
            ".KMMMMKKMMMEMK",
            "KMMMMMMDMMMMKK",
            "KMDMMMMMDMMWWK",
            ".KKDDDDDDMMKK.",
            "..KDDDDDDDK...",
            "..KDK..KDK....",
            "...KDK..KDK...",
            "...KK...KK....",
        )
        karaburaA = buildBitmap(houndA, houndPalette)
        karaburaB = buildBitmap(houndB, houndPalette)

        // Alkarisi (Steppe Turquoise Wraith)
        val wraithPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF06131D.toInt(),
            'S' to 0xFF0F3B4C.toInt(), // deep teal shroud
            'M' to 0xFF155E75.toInt(), // mid teal
            'T' to 0xFF22D3EE.toInt(), // glowing turquoise
            'L' to 0xFFA5F3FC.toInt(),
            'B' to 0xFFB47B38.toInt(), // bronze mask fragment
        )
        val wraithA = arrayOf(
            "....KKKKK.....",
            "...KSSSSSK....",
            "..KSMMBMMSK...",
            "..KMBTBTBMK...",
            "..KSMBLBMSK...",
            ".KSMMMMMMMSK..",
            ".KSMTMKMTMSK..",
            "KSSMMMMMMMSSK.",
            "KSSMMSSMMMSSK.",
            ".KSSKSSKSSSK..",
            "..KS.KS..KS...",
            "......K.......",
        )
        val wraithB = arrayOf(
            "....KKKKK.....",
            "...KSSSSSK....",
            "..KSMMBMMSK...",
            "..KMBTBTBMK...",
            "..KSMBLBMSK...",
            ".KSMMMMMMMSK..",
            "KSSMTMKMTMSSK.",
            "KSSMMMMMMMSSK.",
            ".KSSSMSSMSSK..",
            "..KS.KS..KS...",
            "..K..K....K...",
            "..............",
        )
        alkarisiA = buildBitmap(wraithA, wraithPalette)
        alkarisiB = buildBitmap(wraithB, wraithPalette)

        // Gulyabani (Iron-horned Bronze Brute)
        val brutePalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF090D14.toInt(),
            'S' to 0xFF283548.toInt(), // basalt body
            'L' to 0xFF475569.toInt(), // rock highlight
            'B' to 0xFF9A6627.toInt(), // bronze armor
            'G' to 0xFFE5B443.toInt(), // gold trim
            'E' to 0xFFF97316.toInt(), // ember eyes
            'H' to 0xFFCBD5E1.toInt(), // iron horns
        )
        val bruteA = arrayOf(
            "..HH........HH..",
            "..KHK.KKKK.KHK..",
            "...KKKKLLKKKK...",
            "...KLSEKKESLK...",
            ".KKBGGSSSSGGBKK.",
            "KBBGGBBBBBBGGBBK",
            "KBBSSSLSSSLSSBBK",
            "KSKSSBBGGBBSSKSK",
            "KSK.KBBBBBBK.KSK",
            "KK..KSSKKSSK..KK",
            "....KSSK.KSSK...",
            "....KBBK.KBBK...",
            "....KKKK.KKKK...",
        )
        val bruteB = arrayOf(
            "..HH........HH..",
            "..KHK.KKKK.KHK..",
            "...KKKKLLKKKK...",
            "...KLSEKKESLK...",
            ".KKBGGSSSSGGBKK.",
            "KBBGGBBBBBBGGBBK",
            "KBBSSSLSSSLSSBBK",
            "KSKSSBBGGBBSSKSK",
            ".KK.KBBBBBBK.KK.",
            "....KSSKKSSK....",
            "...KSSK..KSSK...",
            "...KBBK..KBBK...",
            "...KKKK..KKKK...",
        )
        gulyabaniA = buildBitmap(bruteA, brutePalette)
        gulyabaniB = buildBitmap(bruteB, brutePalette)

        // Demir Kurt (Stage 1 Boss: Ancient Armored Iron Wolf, 24x20)
        // Features dark iron armor plates, glowing turquoise eyes, golden tamga runes & metallic claws
        val demirKurtPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF05080F.toInt(), // deep ink outline
            'D' to 0xFF141C2B.toInt(), // dark charcoal fur/shadow
            'M' to 0xFF283548.toInt(), // cold steel fur
            'I' to 0xFF4B5E78.toInt(), // forged iron armor plate
            'L' to 0xFF94A3B8.toInt(), // steel edge highlight / claws
            'G' to 0xFFF2C94C.toInt(), // ancient golden tamga runic markings
            'B' to 0xFFB47B38.toInt(), // bronze trim
            'T' to 0xFF22D3EE.toInt(), // glowing turquoise eye & spirit core
            'C' to 0xFFA5F3FC.toInt(), // bright turquoise iris highlight
            'W' to 0xFFF1F5F9.toInt(), // razor fangs
        )
        val wolfFrameA = arrayOf(
            ".................KK.KK..",
            "................KMIKIK..",
            "....KKK........KMILMIK..",
            "...KMMMK..KKKKKMIIMIIK..",
            "..KMDDMMKKIIIIIIMIMTCKK.",
            ".KMDMDMMKIBGGGBBIIIMMMK.",
            ".KDDMMMMKIIIBIIIMMMLWMK.",
            "KDDMIIIMKMIGGGIMMMMMKK..",
            "KDDMIIIMKMMITIMMDMMWWK..",
            "KDDMMMMMKMMIIIMMMDMMMKK.",
            ".KDDMMMMMKMMBMMKMMMWWK..",
            "..KKDDDDMMKMMMMKMMKKK...",
            "...KDDKDDDDMMMMKKDK.....",
            "...KMIK.KDDMKDDKMIK.....",
            "..KMILK.KMIKKMIKILK.....",
            "..KIIK..KILKKILKKIK.....",
            "..KLLK..KLLKKLLKLLK.....",
            ".KLLLK.KLLLKLLLKLLK.....",
            ".KKKKK.KKKKKKKKKKKK.....",
            "........................",
        )
        val wolfFrameB = arrayOf(
            ".................KK.KK..",
            "...KKK..........KMIKIK..",
            "..KMMMK........KMILMIK..",
            ".KMDMDMKK.KKKKKMIIMIIK..",
            "KMDMDMMMKKIIIIIIMIMTCKK.",
            "KDDMMMMMKIBGGGBBIIIMMMK.",
            ".KDDMMMMKIIIBIIIMMMLWMK.",
            ".KDDIIIMKMIGGGIMMMMMKK..",
            "..KMIIIMKMMITIMMDMMWWK..",
            "..KMMMMMKMMIIIMMMDMMMKK.",
            "..KKMMMMMKMMBMMKMMMWWK..",
            "...KDDDDMMKMMMMKMMKKK...",
            "..KDDK.DDDDMMMMKKDK.....",
            "..KMIK..KDDMKDDKMIK.....",
            ".KMILK..KMIK.KMIKILK....",
            ".KIIK...KILK.KILKKIK....",
            ".KLLK...KLLK.KLLKLLK....",
            "KLLLK..KLLLK.KLLKLLK....",
            "KKKKK..KKKKK.KKKKKKK....",
            "........................",
        )
        demirKurtA = buildBitmap(wolfFrameA, demirKurtPalette)
        demirKurtB = buildBitmap(wolfFrameB, demirKurtPalette)
        demirKurtFlash = buildSolidSilhouette(wolfFrameA, 0xFFE2F9FF.toInt())

        // Phase 4 Enemy 1: Root Stalker (Cursed Forest Vine Beast)
        val rootPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF050B09.toInt(),
            'D' to 0xFF1A2E22.toInt(),
            'M' to 0xFF2F5239.toInt(),
            'V' to 0xFF4ADE80.toInt(), // glowing forest spore/vine
            'B' to 0xFF78522E.toInt(), // dead bark
            'G' to 0xFFD4A34A.toInt(),
        )
        val rootA = arrayOf(
            "...K.K..K.K...",
            "..KBK.KK.KBK..",
            "..KBDMMMMDBK..",
            ".KKDMVMMVMDKK.",
            "KBDMMMMMMMMDBK",
            "KBDMDGDDGDMDMK",
            ".KDDMMMMMMDDK.",
            "..KBDKDDKDBK..",
            "..KBK.KK.KBK..",
            ".KBK..KB..KBK.",
            ".KK...KK...KK.",
        )
        val rootB = arrayOf(
            "..K..K..K..K..",
            "..KBK.KK.KBK..",
            ".KKBDMMMMDBKK.",
            ".KDDMVMMVMDDK.",
            "KBDMMMMMMMMDBK",
            "KBDMDGDDGDMDMK",
            ".KDDMMMMMMDDK.",
            ".KBDK.DD.KDBK.",
            ".KBK..KK..KBK.",
            "..KK..KB..KK..",
            "......KK......",
        )
        rootStalkerA = buildBitmap(rootA, rootPalette)
        rootStalkerB = buildBitmap(rootB, rootPalette)

        // Phase 4 Enemy 2: Frost Hound (Ice Plateau Stalker)
        val frostHoundPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF061322.toInt(),
            'D' to 0xFF1E3A5F.toInt(),
            'M' to 0xFF3B82A6.toInt(),
            'L' to 0xFFBAE6FD.toInt(),
            'E' to 0xFF38BDF8.toInt(),
            'V' to 0xFFC084FC.toInt(),
        )
        val fHoundA = arrayOf(
            "..........KL..",
            "....K.K..KMK..",
            "...KMKK.KMMLK.",
            "..KMMLKMMMEMK.",
            ".KMMMMMDMMMMKK",
            "KMDMMMMMDMMLVK",
            "KDDMMMMDDMMKK.",
            ".KKDDDDDDDK...",
            ".KLK.KDDKLK...",
            "KDK..KDK.KDK..",
            "KK...KK..KK...",
        )
        val fHoundB = arrayOf(
            "..........KL..",
            "...K..K..KMK..",
            "..KMKK..KMMLK.",
            ".KMMLKKMMMEMK.",
            "KMMMMMMDMMMMKK",
            "KMDMMMMMDMMLVK",
            ".KKDDDDDDMMKK.",
            "..KDDDDDDDK...",
            "..KLK..KLK....",
            "...KDK..KDK...",
            "...KK...KK....",
        )
        frostHoundA = buildBitmap(fHoundA, frostHoundPalette)
        frostHoundB = buildBitmap(fHoundB, frostHoundPalette)

        // Phase 4 Enemy 3: Steppe Raider (Crimson Ash Warrior)
        val raiderPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF140909.toInt(),
            'R' to 0xFF7F1D1D.toInt(),
            'C' to 0xFFDC2626.toInt(),
            'B' to 0xFF92400E.toInt(),
            'G' to 0xFFF59E0B.toInt(),
            'S' to 0xFF475569.toInt(),
            'L' to 0xFFE2E8F0.toInt(),
        )
        val raiderA = arrayOf(
            ".....KKKK...L.",
            "....KRRRRK.LL.",
            "....KRGGRK.SL.",
            "...KBBBBBBKSS.",
            "..KBBCRRCBBKS.",
            "..KBBBBBBBBKK.",
            "..KRRKGGKRRK..",
            "..KSSK..KSSK..",
            ".KSSK...KSSK..",
            ".KBBK...KBBK..",
            ".KKKK...KKKK..",
        )
        val raiderB = arrayOf(
            ".....KKKK..L..",
            "....KRRRRK.LL.",
            "....KRGGRKSSL.",
            "...KBBBBBBKS..",
            "..KBBCRRCBBK..",
            "..KBBBBBBBBK..",
            "..KRRKGGKRRK..",
            "...KSSKKSSK...",
            "..KSSK..KSSK..",
            "..KBBK..KBBK..",
            "..KKKK..KKKK..",
        )
        steppeRaiderA = buildBitmap(raiderA, raiderPalette)
        steppeRaiderB = buildBitmap(raiderB, raiderPalette)

        // Phase 4 Enemy 4: Shadow Wraith (Erlik's Spectral Echo)
        val shadowPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF06040D.toInt(),
            'D' to 0xFF1E1336.toInt(),
            'M' to 0xFF4C1D95.toInt(),
            'V' to 0xFFA855F7.toInt(),
            'L' to 0xFFE9D5FF.toInt(),
            'G' to 0xFFF2C94C.toInt(),
        )
        val sWraithA = arrayOf(
            "....KVVVK.....",
            "...KDDDDDK....",
            "..KDMVGVMKD...",
            "..KDVLLLVKD...",
            "..KDMMMMMKD...",
            ".KDMMVMVMMKD..",
            ".KDMMMVMMMKD..",
            "KDDMMLMMLMDDK.",
            ".KDDMMMMMDDK..",
            "..KDK.KD.KDK..",
            "...K..K...K...",
        )
        val sWraithB = arrayOf(
            "....KVVVK.....",
            "...KDDDDDK....",
            "..KDMVGVMKD...",
            "..KDVLLLVKD...",
            "..KDMMMMMKD...",
            "KDDMMVMVMMKDD.",
            ".KDMMMVMMMKD..",
            ".KDDMMLMMLDK..",
            "..KDDMMMMDK...",
            "..KD..KD..KD..",
            "......K.......",
        )
        shadowWraithA = buildBitmap(sWraithA, shadowPalette)
        shadowWraithB = buildBitmap(sWraithB, shadowPalette)

        // Phase 4 Boss 2: BUZUL CADISI / Frost Witch (22x22)
        val witchPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF06101F.toInt(),
            'I' to 0xFF0EA5E9.toInt(), // frost core
            'L' to 0xFFE0F2FE.toInt(), // ice highlight
            'C' to 0xFF7DD3FC.toInt(), // crystalline teal
            'D' to 0xFF1E293B.toInt(), // slate robes
            'V' to 0xFF7C3AED.toInt(), // restrained violet mantle
            'P' to 0xFFC4B5FD.toInt(), // pale violet glow
            'W' to 0xFFFFFFFF.toInt(),
        )
        val witchA = arrayOf(
            "......L...W...L.......",
            ".....KIL.KIK.LIK......",
            "......KKKLLCKKK.......",
            "......KCCDDDCCK.......",
            ".....KCDLWWLDCK.......",
            ".....KCDICCIDCK.......",
            "....KKVCDDDDDCVKK.....",
            "...KVVVVCCCCCCVVVK..L.",
            "..KVPVVDDLCCDDVPVK.WL.",
            "..KVVVDDCLLLCDDVVK.CI.",
            ".KVVVDDDDLCCDDDDVVKI..",
            ".KVVDDDDDCCCCDDDVVKI..",
            "..KKDDDDDCICCDDDKKKI..",
            "...KDDDDICCCIDDDK.KI..",
            "...KDDDICCCCCIDDK.K...",
            "..KDDDICCCICCCIDDK....",
            "..KDDICCC.K.CCCIDK....",
            ".KDDCCCK.....KCCDDK...",
            ".KCCKK.........KKCK...",
            "..KK.............K....",
        )
        val witchB = arrayOf(
            ".....L....W....L......",
            ".....KIL.KIK.LIK......",
            "......KKKLLCKKK.......",
            "......KCCDDDCCK.......",
            ".....KCDLWWLDCK.......",
            ".....KCDICCIDCK.......",
            "...KKKVCDDDDDCVKKK....",
            "..KVVVVVCCCCCCVVVVK.L.",
            ".KVPVVVDDLCCDDVVPVKWL.",
            ".KVVVVDDCLCCCDDVVK.CI.",
            ".KVVVDDDDLCCDDDDVVKI..",
            "..KVVDDDDCCCCDDDVVKI..",
            "...KDDDDDCICCDDDKKKI..",
            "...KDDDDICCCIDDDK.KI..",
            "..KDDDICCCCCIDDDK.K...",
            "..KDDICCCICCCIDDK.....",
            ".KDDICCC..K..CCIDK....",
            ".KDDCCK.......KCCDK...",
            "..KKK...........KKK...",
            "......................",
        )
        buzulCadisiA = buildBitmap(witchA, witchPalette)
        buzulCadisiB = buildBitmap(witchB, witchPalette)

        // Phase 4 Boss 3: KIZIL GULYABANİ / Crimson Ghoul (22x20)
        val ghoulPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF0E0505.toInt(),
            'D' to 0xFF3F1212.toInt(),
            'R' to 0xFF991B1B.toInt(),
            'C' to 0xFFDC2626.toInt(),
            'B' to 0xFF92400E.toInt(), // oxidized bronze armor
            'G' to 0xFFF59E0B.toInt(), // molten gold trim
            'H' to 0xFFE2E8F0.toInt(), // bone horns
            'O' to 0xFFFB923C.toInt(), // ember core
        )
        val ghoulA = arrayOf(
            "..HH..............HH..",
            "..KHK...KKKKKK...KHK..",
            "...KHK.KRRRRRRK.KHK...",
            "...KKKKRRDGGDRRKKKK...",
            "..KBBKRRDOOODRRKBBK...",
            ".KGBBKRDRCCCCRDRKBBGK.",
            "KGBBBRRRCBBBBCRRBBBGGK",
            "KBBBBDRRBBGGBBRRDBBBBK",
            "KDRRRDRRBBBBBBBRRDRRRK",
            "KDK.KDRRRRRRRRRRDK.KDK",
            "KK..KDRRKBGGKBBRDK..KK",
            "....KDRRK.KK.KRRDK....",
            "....KBRRK....KRRBK....",
            "...KBBBBK....KBBBBK...",
            "...KGGGGK....KGGGGK...",
            "...KKKKKK....KKKKKK...",
        )
        val ghoulB = arrayOf(
            "..HH..............HH..",
            "..KHK...KKKKKK...KHK..",
            "...KHK.KRRRRRRK.KHK...",
            "...KKKKRRDGGDRRKKKK...",
            "..KBBKRRDOOODRRKBBK...",
            ".KGBBKRDRCCCCRDRKBBGK.",
            "KGBBBRRRCBBBBCRRBBBGGK",
            "KBBBBDRRBBGGBBRRDBBBBK",
            ".KDRRDRRBBBBBBBRRDRRK.",
            ".KK.KDRRRRRRRRRRDK.KK.",
            "....KDRRKBGGKBBRDK....",
            "...KDRRK..KK..KRRDK...",
            "...KBRRK......KRRBK...",
            "..KBBBBK......KBBBBK..",
            "..KGGGGK......KGGGGK..",
            "..KKKKKK......KKKKKK..",
        )
        kizilGulyabaniA = buildBitmap(ghoulA, ghoulPalette)
        kizilGulyabaniB = buildBitmap(ghoulB, ghoulPalette)

        // Phase 4 Boss 4: ERLİK GÖLGESİ / Shadow of Erlik (24x22)
        val erlikPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF04030A.toInt(),
            'D' to 0xFF140D26.toInt(),
            'M' to 0xFF2E1065.toInt(),
            'V' to 0xFF7C3AED.toInt(),
            'L' to 0xFFC084FC.toInt(),
            'W' to 0xFFF5F3FF.toInt(),
            'G' to 0xFFF2C94C.toInt(),
            'B' to 0xFF92400E.toInt(),
        )
        val erlikA = arrayOf(
            "....KG..KGGK..GK........",
            "...KGLK.KGGK.KLGK.......",
            "....KKK.KKKK.KKK........",
            ".....KKKMMMMKKK.........",
            "....KMMGLWWLGMMK........",
            "....KMMVVVVVVMMK........",
            "...KMMMBGGGGMBMMK...G...",
            "..KDDMMMBBBBMDDDMK.GLG..",
            ".KDDMMMMVLLVMMMMDDKGLG..",
            ".KDMMVVVMGGMVVVMMDKLGL..",
            "KDDMVVVVMMVVVVVVMDKKGK..",
            "KDDMVVVMMLLMMVVVMDK.K...",
            ".KDMMVVVMMMMVVVMMDK.....",
            ".KDDMMVVVMMVVVMMDDK.....",
            "..KDDMMMVVVVMMMDDK......",
            "...KDDMMMMMMMMDDK.......",
            "...KDDK.KDDK.KDDK.......",
            "..KDDK..KDDK..KDDK......",
            "...KK....KK....KK.......",
        )
        val erlikB = arrayOf(
            "....KG..KGGK..GK........",
            "...KGLK.KGGK.KLGK.......",
            "....KKK.KKKK.KKK........",
            ".....KKKMMMMKKK.........",
            "....KMMGLWWLGMMK........",
            "....KMMVVVVVVMMK........",
            "..KKMMMBGGGGMBMMKK..G...",
            ".KDDMMMMBBBBMMMMDDKGLG..",
            ".KDDMMMMVLLVMMMMDDKLGL..",
            "KDDMMVVVMGGMVVVMMDKGLG..",
            "KDDMVVVVMMVVVVVVMDKKGK..",
            ".KDMVVVMMLLMMVVVMDK.K...",
            ".KDMMVVVMMMMVVVMMDK.....",
            "..KDMMVVVMMVVVMMDK......",
            "..KDDMMMVVVVMMMDDK......",
            "...KDDMMMMMMMMDDK.......",
            "...KD..KDDK..KD.........",
            "...KK...KK...KK.........",
            "........................",
        )
        erlikGolgesiA = buildBitmap(erlikA, erlikPalette)
        erlikGolgesiB = buildBitmap(erlikB, erlikPalette)
        bossWhiteFlash = buildSolidSilhouette(erlikA, 0xFFF5F3FF.toInt())

        // ============================================================
        // Phase 9: Regions 5–8 Enemies (12 distinct regional variants)
        // ============================================================
        val ashStalkerPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF140905.toInt(),
            'D' to 0xFF291712.toInt(),
            'M' to 0xFF572B1F.toInt(),
            'E' to 0xFFF97316.toInt(),
            'W' to 0xFFFDE68A.toInt(),
        )
        ashStalkerA = buildBitmap(houndA, ashStalkerPalette)
        ashStalkerB = buildBitmap(houndB, ashStalkerPalette)

        val magmaBrutePalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF120705.toInt(),
            'S' to 0xFF271B19.toInt(),
            'L' to 0xFF57362D.toInt(),
            'B' to 0xFF9A3412.toInt(),
            'G' to 0xFFFB923C.toInt(),
            'E' to 0xFFFACC15.toInt(),
            'H' to 0xFF78716C.toInt(),
        )
        magmaBruteA = buildBitmap(bruteA, magmaBrutePalette)
        magmaBruteB = buildBitmap(bruteB, magmaBrutePalette)

        val emberWraithPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF1A0904.toInt(),
            'S' to 0xFF7C2D12.toInt(),
            'M' to 0xFFC2410C.toInt(),
            'T' to 0xFFF97316.toInt(),
            'L' to 0xFFFEF08A.toInt(),
            'B' to 0xFF451A03.toInt(),
        )
        emberWraithA = buildBitmap(wraithA, emberWraithPalette)
        emberWraithB = buildBitmap(wraithB, emberWraithPalette)

        val mireLurkerPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF07110B.toInt(),
            'D' to 0xFF1C3022.toInt(),
            'M' to 0xFF365314.toInt(),
            'E' to 0xFFA3E635.toInt(),
            'W' to 0xFFECFCCB.toInt(),
        )
        mireLurkerA = buildBitmap(houndA, mireLurkerPalette)
        mireLurkerB = buildBitmap(houndB, mireLurkerPalette)

        val bogStalkerPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF071009.toInt(),
            'D' to 0xFF1A2E20.toInt(),
            'M' to 0xFF3F6212.toInt(),
            'V' to 0xFF84CC16.toInt(),
            'B' to 0xFF4D3A21.toInt(),
            'G' to 0xFFBEF264.toInt(),
        )
        bogStalkerA = buildBitmap(rootA, bogStalkerPalette)
        bogStalkerB = buildBitmap(rootB, bogStalkerPalette)

        val plagueWraithPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF08140C.toInt(),
            'S' to 0xFF14532D.toInt(),
            'M' to 0xFF166534.toInt(),
            'T' to 0xFF84CC16.toInt(),
            'L' to 0xFFD9F99D.toInt(),
            'B' to 0xFF57534E.toInt(),
        )
        plagueWraithA = buildBitmap(wraithA, plagueWraithPalette)
        plagueWraithB = buildBitmap(wraithB, plagueWraithPalette)

        val stormSentinelPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF071224.toInt(),
            'S' to 0xFF334155.toInt(),
            'L' to 0xFF94A3B8.toInt(),
            'B' to 0xFF0284C7.toInt(),
            'G' to 0xFFE0F2FE.toInt(),
            'E' to 0xFF38BDF8.toInt(),
            'H' to 0xFFFDE047.toInt(),
        )
        stormSentinelA = buildBitmap(bruteA, stormSentinelPalette)
        stormSentinelB = buildBitmap(bruteB, stormSentinelPalette)

        val skyRaiderPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF091426.toInt(),
            'R' to 0xFF0369A1.toInt(),
            'C' to 0xFF38BDF8.toInt(),
            'B' to 0xFFCBD5E1.toInt(),
            'G' to 0xFFFACC15.toInt(),
            'S' to 0xFF475569.toInt(),
            'L' to 0xFFF0F9FF.toInt(),
        )
        skyRaiderA = buildBitmap(raiderA, skyRaiderPalette)
        skyRaiderB = buildBitmap(raiderB, skyRaiderPalette)

        val thunderSpiritPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF061529.toInt(),
            'D' to 0xFF0C4A6E.toInt(),
            'M' to 0xFF0284C7.toInt(),
            'V' to 0xFF7DD3FC.toInt(),
            'L' to 0xFFFEF08A.toInt(),
            'G' to 0xFFFACC15.toInt(),
        )
        thunderSpiritA = buildBitmap(sWraithA, thunderSpiritPalette)
        thunderSpiritB = buildBitmap(sWraithB, thunderSpiritPalette)

        val abyssGuardPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF05020A.toInt(),
            'R' to 0xFF4C0519.toInt(),
            'C' to 0xFF9F1239.toInt(),
            'B' to 0xFF3B0764.toInt(),
            'G' to 0xFFF2C94C.toInt(),
            'S' to 0xFF1F2937.toInt(),
            'L' to 0xFFE879F9.toInt(),
        )
        abyssGuardA = buildBitmap(raiderA, abyssGuardPalette)
        abyssGuardB = buildBitmap(raiderB, abyssGuardPalette)

        val soulDevourerPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF07020D.toInt(),
            'D' to 0xFF2E1065.toInt(),
            'M' to 0xFF581C87.toInt(),
            'V' to 0xFFBE123C.toInt(),
            'L' to 0xFFFDA4AF.toInt(),
            'G' to 0xFFFACC15.toInt(),
        )
        soulDevourerA = buildBitmap(sWraithA, soulDevourerPalette)
        soulDevourerB = buildBitmap(sWraithB, soulDevourerPalette)

        val erliksChosenPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF05020A.toInt(),
            'S' to 0xFF1E1B2E.toInt(),
            'L' to 0xFF4C1D95.toInt(),
            'B' to 0xFF881337.toInt(),
            'G' to 0xFFF2C94C.toInt(),
            'E' to 0xFFFB7185.toInt(),
            'H' to 0xFFFDE047.toInt(),
        )
        erliksChosenA = buildBitmap(bruteA, erliksChosenPalette)
        erliksChosenB = buildBitmap(bruteB, erliksChosenPalette)

        // ============================================================
        // Phase 9: Region 5–8 Bosses (distinct silhouettes & palettes)
        // ============================================================
        // Region 5 Boss: KOR EJDERHASI (Ash-Armored Magma Dragon, 26x20)
        val dragonPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF100604.toInt(),
            'D' to 0xFF2D1614.toInt(),
            'S' to 0xFF4A2520.toInt(),
            'R' to 0xFF9A1B1B.toInt(),
            'O' to 0xFFEA580C.toInt(),
            'Y' to 0xFFFACC15.toInt(),
            'W' to 0xFFFEF9C3.toInt(),
            'H' to 0xFFD6D3D1.toInt(),
        )
        val dragonA = arrayOf(
            ".HH..................HH...",
            "KROK.....KKKKKK.....KORK..",
            "KDOOK...KDDDDDDK...KOODK..",
            "KDDROK.KSSSRRSSSK.KORDDK..",
            ".KDDRRKSRYOWWOYRSKRRDDK...",
            ".KKDDSRSSROOOORSSRSDDKK...",
            "..KDDSSSSROYYORSSSSDDK....",
            "...KKKDDSSOOOOSSDDKKK.....",
            ".....KDDSSSSSSSSDKK.......",
            "....KSSDSROOOORSDSSK......",
            "...KSSDDSSROORSSDDSSK.....",
            "...KDDK.KDDSSDDK.KDDK.....",
            "..KSSK..KDDKKDDK..KSSK....",
            "..KHHK..KSS..SSK..KHHK....",
            "..KKKK..KHH..HHK..KKKK....",
            "........KKK..KKK..........",
        )
        val dragonB = arrayOf(
            "..........................",
            ".HH..................HH...",
            "KROK.....KKKKKK.....KORK..",
            "KDOOK...KDDDDDDK...KOODK..",
            "KDDROK.KSSSRRSSSK.KORDDK..",
            ".KDDRRKSRYOWWOYRSKRRDDK...",
            ".KKDDSRSSROOOORSSRSDDKK...",
            "..KDDSSSSROYYORSSSSDDK....",
            "...KKKDDSSOOOOSSDDKKK.....",
            ".....KDDSSSSSSSSDKK.......",
            "....KSSDSROOOORSDSSK......",
            "...KSSDDSSROORSSDDSSK.....",
            "...KDDK.KDDSSDDK.KDDK.....",
            "..KDDK..KSS..SSK..KDDK....",
            "..KHHK..KHH..HHK..KHHK....",
            "..KKKK..KKK..KKK..KKKK....",
        )
        korEjderhasiA = buildBitmap(dragonA, dragonPalette)
        korEjderhasiB = buildBitmap(dragonB, dragonPalette)

        // Region 6 Boss: BATAKLIK ANA (Swamp Sovereign / Root Queen, 24x20)
        val swampBossPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF050E07.toInt(),
            'D' to 0xFF1A2E20.toInt(),
            'B' to 0xFF422F1B.toInt(),
            'M' to 0xFF3F6212.toInt(),
            'G' to 0xFF84CC16.toInt(),
            'L' to 0xFFD9F99D.toInt(),
            'P' to 0xFF16A34A.toInt(),
            'W' to 0xFFFEF08A.toInt(),
        )
        val swampA = arrayOf(
            "...K.K..KK..KK..K.K...",
            "..KBK..KMMKKMMK..KBK..",
            "..KBBK.KMGLLGMK.KBBK..",
            "...KBBKKMGGGGMKKBBK...",
            "....KBBDMLWWLMDDBK....",
            "...KBBDDMMPPMMDDBBK...",
            "..KBBDDMMGGGGMMDDDBK..",
            ".KBMDDDDMPPPPMDDDMBK..",
            ".KBMDDDMMPGGPMMDDMBK..",
            "KBBMMDDMMPPPMMMDDMBBK.",
            "KBDMMDDDDMPPMDDDDMDBK.",
            ".KKDDDDMMPPPPMMDDKK...",
            "...KDDMMMPGGPMMDDK....",
            "...KDDM.KMPPMK.MDK....",
            "..KBBK..KDDDK..KBBK...",
            "..KBK...KBBBK...KBK...",
            "..KK....KKKKK....KK...",
        )
        val swampB = arrayOf(
            "..K..K..KK..KK..K..K..",
            "..KBK..KMMKKMMK..KBK..",
            ".KKBBK.KMGLLGMK.KBBKK.",
            "..KKBBKKMGGGGMKKBBKK..",
            "....KBBDMLWWLMDDBK....",
            "...KBBDDMMPPMMDDBBK...",
            "..KBBDDMMGGGGMMDDDBK..",
            ".KBMDDDDMPPPPMDDDMBK..",
            "KBBMDDDMMPGGPMMDDMBBK.",
            "KBDMMDDMMPPPMMMDDMDBK.",
            ".KKDDMDDDMPPMDDDMDKK..",
            "..KDDDDMMPPPPMMDDDK...",
            "...KDDMMMPGGPMMDDK....",
            "...KDM..KMPPMK..MDK...",
            "..KBBK..KDDDK..KBBK...",
            "...KK...KBBBK...KK....",
            "........KKKKK.........",
        )
        bataklikAnaA = buildBitmap(swampA, swampBossPalette)
        bataklikAnaB = buildBitmap(swampB, swampBossPalette)

        // Region 7 Boss: YILDIRIM HANI (Thunder Khan of the Sky Temple, 24x20)
        val stormBossPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF061124.toInt(),
            'D' to 0xFF1E293B.toInt(),
            'M' to 0xFF0369A1.toInt(),
            'C' to 0xFF38BDF8.toInt(),
            'L' to 0xFFE0F2FE.toInt(),
            'G' to 0xFFFACC15.toInt(),
            'W' to 0xFFFFFFFF.toInt(),
            'S' to 0xFFCBD5E1.toInt(),
        )
        val stormA = arrayOf(
            ".......G.G..G.G.....W...",
            "......KGGK..KGGK...WGL..",
            "......KSSGGGGSSK...WGL..",
            ".....KSDDCCLCCDDS..GCK..",
            ".....KSDCWGGWCDDS..CK...",
            "....KMMDSSCCSSDMMK.CK...",
            "...KCMMDGGWWGGDMMK.CK...",
            "..KCCMMMMCCCCMMMMK.CK...",
            "..KCDMMSSGGGGSSMMK.CK...",
            ".KCDDDMMCCCCCCMMDK.CK...",
            ".KCMDDMMSSGGSSMMDK.CK...",
            "..KKDDMMDDDDDDMMDK.CK...",
            "...KDDMMK.KK.KMMDK.K....",
            "...KSSMK..KK..KSSK......",
            "..KSSGGK......KGGSSK....",
            "..KKKKKK......KKKKKK....",
        )
        val stormB = arrayOf(
            ".......G.G..G.G....W....",
            "......KGGK..KGGK..WGL...",
            "......KSSGGGGSSK..WGL...",
            ".....KSDDCCLCCDDS.GCK...",
            ".....KSDCWGGWCDDS.CK....",
            "....KMMDSSCCSSDMMKCK....",
            "...KCMMDGGWWGGDMMKCK....",
            "..KCCMMMMCCCCMMMMKCK....",
            "..KCDMMSSGGGGSSMMKCK....",
            ".KCDDDMMCCCCCCMMDKCK....",
            ".KCMDDMMSSGGSSMMDKCK....",
            "..KKDDMMDDDDDDMMDKCK....",
            "...KDDM.K.KK.K.MDK.K....",
            "...KSSK...KK...KSSK.....",
            "..KGGSSK......KSSGGK....",
            "..KKKKKK......KKKKKK....",
        )
        yildirimHaniA = buildBitmap(stormA, stormBossPalette)
        yildirimHaniB = buildBitmap(stormB, stormBossPalette)

        // Region 8 Final Boss: ERLİK HAN (Sovereign of the Underworld, 24x22)
        val erlikHanPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF040208.toInt(),
            'D' to 0xFF14071F.toInt(),
            'M' to 0xFF3B0764.toInt(),
            'V' to 0xFF7E22CE.toInt(),
            'R' to 0xFFBE123C.toInt(),
            'L' to 0xFFFB7185.toInt(),
            'G' to 0xFFF2C94C.toInt(),
            'W' to 0xFFFEF08A.toInt(),
            'B' to 0xFF92400E.toInt(),
        )
        val erlikHanRowsA = arrayOf(
            "...KG..KGGWWGGK..GK.....",
            "..KGLK.KGRGGRGK.KLGK....",
            "..KGGK.KKGGGGKK.KGGK....",
            "...KKK..KMMMMK..KKK..W..",
            "....KMMKGLWWLGKMMK..WGL.",
            "...KMMMVRRRRRRVMMMK.GCK.",
            "..KDDMMMBGGGGMBMMDK.GRK.",
            ".KDDMMMMMRRLLRMMMDK.GRK.",
            ".KDDMMVVVMGGMVVVMDK.GRK.",
            "KDDMRRVVVMWWMVVVRDK.GRK.",
            "KDDMRVVVMMLLMMVVVDK.GRK.",
            ".KDMMVVVMRRRMVVVMDK..K..",
            ".KDDMMVVVMMMMVVVMDK.....",
            "..KDDMMMVRRRRMMMDDK.....",
            "...KDDMMMMMMMMMMDDK.....",
            "...KDRRK.KDDK.KRRDK.....",
            "..KDRRK..KGGK..KRRDK....",
            "..KGGGK..KKKK..KGGGK....",
            "..KKKKK........KKKKK....",
        )
        val erlikHanRowsB = arrayOf(
            "...KG..KGGWWGGK..GK.....",
            "..KGLK.KGRGGRGK.KLGK....",
            "..KGGK.KKGGGGKK.KGGK....",
            "...KKK..KMMMMK..KKK.W...",
            "....KMMKGLWWLGKMMK.WGL..",
            "...KMMMVRRRRRRVMMMKGCK..",
            "..KDDMMMBGGGGMBMMDKGRK..",
            ".KDDMMMMMRRLLRMMMDKGRK..",
            "KDDMMMVVVMGGMVVVMDKGRK..",
            "KDDMRRVVVMWWMVVVRDKGRK..",
            ".KDMRVVVMMLLMMVVVDKGRK..",
            ".KDMMVVVMRRRMVVVMDK.K...",
            "..KDDMMVVMMMMVVMMDK.....",
            "..KDDMMMVRRRRMMMDDK.....",
            "...KDDMMMMMMMMMMDDK.....",
            "...KDDK..KRRK..KDDK.....",
            "...KRRK..KGGK..KRRK.....",
            "...KGGK..KKKK..KGGK.....",
            "...KKKK........KKKK.....",
        )
        erlikHanA = buildBitmap(erlikHanRowsA, erlikHanPalette)
        erlikHanB = buildBitmap(erlikHanRowsB, erlikHanPalette)

        // XP Crystals
        gemTurquoise = buildBitmap(
            arrayOf(
                "...K...",
                "..KTK..",
                ".KTLTK.",
                "KTLWLTK",
                ".KTDTK.",
                "..KDK..",
                "...K...",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF042F3E.toInt(),
                'D' to 0xFF0891B2.toInt(),
                'T' to 0xFF22D3EE.toInt(),
                'L' to 0xFFA5F3FC.toInt(),
                'W' to 0xFFFFFFFF.toInt(),
            ),
        )
        gemGold = buildBitmap(
            arrayOf(
                "...K...",
                "..KGK..",
                ".KGLGK.",
                "KGLWLGK",
                ".KGOGK.",
                "..KOK..",
                "...K...",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF3E2707.toInt(),
                'O' to 0xFFB45309.toInt(),
                'G' to 0xFFF2C94C.toInt(),
                'L' to 0xFFFEF08A.toInt(),
                'W' to 0xFFFFFFFF.toInt(),
            ),
        )
        gemRadiant = buildBitmap(
            arrayOf(
                "....K....",
                "...KLK...",
                ".K.KWLK..",
                ".KKTLGKK.",
                "KLWTTGWLK",
                ".KKDLGKK.",
                ".K.KDK.K.",
                "...KDK...",
                "....K....",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF082F49.toInt(),
                'D' to 0xFF0284C7.toInt(),
                'T' to 0xFF22D3EE.toInt(),
                'G' to 0xFFF2C94C.toInt(),
                'L' to 0xFFFEF9C3.toInt(),
                'W' to 0xFFFFFFFF.toInt(),
            ),
        )

        // Ancient Bronze Brazier (2 flickering frames)
        val brazierPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF0A0E16.toInt(),
            'B' to 0xFF9C6B32.toInt(),
            'G' to 0xFFD49B4B.toInt(),
            'D' to 0xFF5A3714.toInt(),
            'O' to 0xFFEA580C.toInt(),
            'Y' to 0xFFFACC15.toInt(),
            'W' to 0xFFFEF9C3.toInt(),
        )
        brazierA = buildBitmap(
            arrayOf(
                ".....Y......",
                "....OYO.....",
                "...OYYYO....",
                "...OYWYO....",
                "..OYYYYYO...",
                ".KGGGGGGGK..",
                ".KBBBBBBBK..",
                "..KDDDDDK...",
                "..K.KBK.K...",
                ".K..KBK..K..",
                ".K..KDK..K..",
                "KK..KKK..KK.",
            ),
            brazierPalette,
        )
        brazierB = buildBitmap(
            arrayOf(
                "......Y.....",
                ".....OYO....",
                "....OYYO....",
                "...OYWYOO...",
                "..OYYYYYO...",
                ".KGGGGGGGK..",
                ".KBBBBBBBK..",
                "..KDDDDDK...",
                "..K.KBK.K...",
                ".K..KBK..K..",
                ".K..KDK..K..",
                "KK..KKK..KK.",
            ),
            brazierPalette,
        )

        // Carved Stone Obelisk with Glowing Turkic Runes
        obelisk = buildBitmap(
            arrayOf(
                "....KKKK....",
                "...KLLLLK...",
                "..KLSSSSSK..",
                "..KSSTTSSK..",
                "..KSSSTSSK..",
                "..KSSTTSSK..",
                "..KSSSTSSK..",
                "..KSTTTSSK..",
                "..KSSSTSSK..",
                "..KSTSTSSK..",
                "..KSSSTSSK..",
                ".KKBBBBBBKK.",
                ".KDDDDDDDDK.",
                "KSSSSSSSSSSK",
                "KKKKKKKKKKKK",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF060B13.toInt(),
                'S' to 0xFF1F324B.toInt(),
                'L' to 0xFF3A5678.toInt(),
                'T' to 0xFF22D3EE.toInt(),
                'B' to 0xFF9C6B32.toInt(),
                'D' to 0xFF4D3112.toInt(),
            ),
        )

        // Gök Kılıcı orbiting sky blade (points right along +X)
        gokBlade = buildBitmap(
            arrayOf(
                "............LL..",
                "..........LLTTK.",
                "....G...LLTTWWK.",
                "...KGGLLTTWWTTK.",
                "..KBBBBTTWWTTK..",
                "..KGGDDTTTTK....",
                "...KG..TTKK.....",
                "........K.......",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF061621.toInt(),
                'T' to 0xFF22D3EE.toInt(),
                'L' to 0xFF67E8F9.toInt(),
                'W' to 0xFFECFEFF.toInt(),
                'G' to 0xFFF2C94C.toInt(),
                'B' to 0xFFB47B38.toInt(),
                'D' to 0xFF6B421A.toInt(),
            ),
        )

        // Tengri'nin Gazabı evolved blade
        tengriBlade = buildBitmap(
            arrayOf(
                "...............W..",
                "............LLGGK.",
                ".....G....LLGGWWK.",
                "....KGG.LLGGTTWWK.",
                "...KGGGLGGTTWWWWK.",
                "..KBBBGGTTWWTTGK..",
                "..KGGDDTTTTGGK....",
                "...KGG.TTTGGK.....",
                "....K...GGKK......",
                ".........K........",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF0A1220.toInt(),
                'T' to 0xFF22D3EE.toInt(),
                'L' to 0xFFA5F3FC.toInt(),
                'W' to 0xFFFFFFFF.toInt(),
                'G' to 0xFFF2C94C.toInt(),
                'B' to 0xFFD97706.toInt(),
                'D' to 0xFF78350F.toInt(),
            ),
        )

        // Ateş Oku (fire arrow pointing right)
        fireArrow = buildBitmap(
            arrayOf(
                "RR.......OO..",
                ".ROBBBBBBYYYK",
                "ROOBBBBBBYYWK",
                ".ROBBBBBBYYYK",
                "RR.......OO..",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF450A0A.toInt(),
                'B' to 0xFF7C2D12.toInt(),
                'R' to 0xFFEF4444.toInt(),
                'O' to 0xFFF97316.toInt(),
                'Y' to 0xFFFACC15.toInt(),
                'W' to 0xFFFEF9C3.toInt(),
            ),
        )

        // Bozkurt'un Alevi (blazing wolf-fire arrow pointing right)
        flameArrow = buildBitmap(
            arrayOf(
                "RR..OR....ROO..",
                "ORROOORROOYYWWK",
                ".ROOYYYYYYYWWWK",
                "ORROOORROOYYWWK",
                "RR..OR....ROO..",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF450A0A.toInt(),
                'R' to 0xFFDC2626.toInt(),
                'O' to 0xFFF97316.toInt(),
                'Y' to 0xFFFDE047.toInt(),
                'W' to 0xFFFFFFFF.toInt(),
            ),
        )

        // Demir Balta (heavy spinning steel axe)
        ironAxe = buildBitmap(
            arrayOf(
                "....KKK..KKK...",
                "...KLLK..KLLK..",
                "..KLLSSKKSSLLK.",
                "..KLLSSBBSSLLK.",
                "..KLLSSBBSSLLK.",
                "...KLKKBBKKLK..",
                "....K..BB..K...",
                ".......DD......",
                ".......BB......",
                ".......DD......",
                ".......GG......",
                ".......KK......",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF0A0F18.toInt(),
                'S' to 0xFF64748B.toInt(),
                'L' to 0xFFCBD5E1.toInt(),
                'B' to 0xFF9C6B32.toInt(),
                'D' to 0xFF5A3714.toInt(),
                'G' to 0xFFD99B43.toInt(),
            ),
        )

        // Dağ Parçalayan (molten golden-orange evolved battleaxe)
        mountainAxe = buildBitmap(
            arrayOf(
                "...KKKK..KKKK...",
                "..KYYOOKKOOYYK..",
                ".KYYOOOGGOOOYYK.",
                ".KYYOGGWWGGGOYK.",
                ".KYYOOGBBGOOYYK.",
                "..KOOOKBBKOOOK..",
                "...KK..GG..KK...",
                ".......BB.......",
                ".......DD.......",
                ".......GG.......",
                ".......OO.......",
                ".......KK.......",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF1C0F06.toInt(),
                'O' to 0xFFEA580C.toInt(),
                'Y' to 0xFFFACC15.toInt(),
                'W' to 0xFFFEF9C3.toInt(),
                'G' to 0xFFF59E0B.toInt(),
                'B' to 0xFFB45309.toInt(),
                'D' to 0xFF78350F.toInt(),
            ),
        )

        // Ancient Bronze-Gold Runic Treasure Chest
        treasureChest = buildBitmap(
            arrayOf(
                "..KKKKKKKKKK..",
                ".KGGGGGGGGGGK.",
                "KGBBBBBBBBBBGK",
                "KGDDTTGGTTDDGK",
                "KKKKKKKKKKKKKK",
                "KGBBGGWWGGBBGK",
                "KGDDGGYYGGDDGK",
                "KGBBBBBBBBBBGK",
                "KDDDDDDDDDDDDK",
                ".KKKKKKKKKKKK.",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF0A0D14.toInt(),
                'G' to 0xFFF2C94C.toInt(),
                'Y' to 0xFFFACC15.toInt(),
                'W' to 0xFFFEF9C3.toInt(),
                'B' to 0xFFA46B2A.toInt(),
                'D' to 0xFF5A3714.toInt(),
                'T' to 0xFF22D3EE.toInt(),
            ),
        )
    }

    fun heroSprites(classId: HeroClassId): HeroSpriteSet = when (classId) {
        HeroClassId.WARRIOR -> warriorSet
        HeroClassId.ARCHER -> archerSet
        HeroClassId.SHAMAN -> shamanSet
        HeroClassId.BERSERKER -> berserkerSet
    }

    private fun buildBitmap(rows: Array<String>, palette: Map<Char, Int>): ImageBitmap {
        val height = rows.size
        val width = rows.maxOf { it.length }
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val row = rows[y]
            for (x in 0 until width) {
                val ch = if (x < row.length) row[x] else '.'
                pixels[y * width + x] = palette[ch] ?: 0
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private fun buildSolidSilhouette(rows: Array<String>, color: Int): ImageBitmap {
        val height = rows.size
        val width = rows.maxOf { it.length }
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val row = rows[y]
            for (x in 0 until width) {
                val ch = if (x < row.length) row[x] else '.'
                pixels[y * width + x] = if (ch != '.') color else 0
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}
