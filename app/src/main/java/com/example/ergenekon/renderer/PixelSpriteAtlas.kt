package com.example.ergenekon.renderer

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Procedural pixel-art sprite atlas compiled once into crisp ImageBitmaps.
 * Drawn with FilterQuality.None for razor-sharp authentic 16-bit pixel art.
 */
class PixelSpriteAtlas {

    val alpIdle: ImageBitmap
    val alpWalkA: ImageBitmap
    val alpWalkB: ImageBitmap
    val alpFlash: ImageBitmap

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
